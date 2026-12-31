package io.github.monticorethelion.importantthings

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

const val DAY_MS = 86_400_000L

/** Settings and memory kept on this phone only. */
fun Context.prefs(name: String) = getSharedPreferences(name, Context.MODE_PRIVATE)

inline fun <reified T : Enum<T>> String?.toEnum(): T? = enumValues<T>().firstOrNull { it.name == this }

fun Timestamp?.millis(): Long = if (this == null) 0L else toDate().time

data class Item(
    val id: String,
    val owner: String,
    val text: String,
    val order: Double,
    val createdAt: Timestamp?,
    val createdBy: String,
    val done: Boolean,
    val doneAt: Timestamp?,
    val doneBy: String?,
    val putAwayUntil: Timestamp?,
    val putAwayAt: Timestamp?,
    val putAwayBy: String?,
    val deleted: Boolean,
    val deletedAt: Timestamp?,
    val deletedBy: String?,
    /** People who included this item in their regular check-in. */
    val watchers: List<String>,
    /** One-time reminders: email -> when that person's own phone should ring. */
    val remindAt: Map<String, Timestamp> = emptyMap(),
    /** The id of the item (a list itself) this one is inside, or null on the main list. */
    val parent: String? = null,
    /** Opens as a list of its own. */
    val isList: Boolean = false,
    // The rest isn't stored: [linkItems] works it out from the whole list.
    /** Names of the lists this item is inside, outermost first. */
    val trail: List<String> = emptyList(),
    /** The finished or deleted list this item is inside, if any: it's out of sight along with it. */
    val closedBy: Item? = null,
    /** How many items are directly inside this one, and how many of those are finished. */
    val insideTotal: Int = 0,
    val insideDone: Int = 0,
) {
    val insideOpen: Int get() = insideTotal - insideDone

    /** The name with the list it's inside, for places that don't show where it is. */
    val label: String get() = if (trail.isEmpty()) text else "${trail.last()}: $text"

    /** What finished or removed this item: itself, or the list it's inside. Null while it's open. */
    val endedBy: Item? get() = if (done || deleted) this else closedBy

    fun isPutAway(now: Long): Boolean = !deleted && !done && putAwayUntil.millis() > now

    fun isActive(now: Long): Boolean = !deleted && !done && !isPutAway(now)

    /** When [who]'s one-time reminder rings, or null if there is none still to come. */
    fun reminderFor(who: String, now: Long): Long? =
        remindAt[who]?.millis()?.takeIf { it > now && endedBy == null }

    /**
     * When [who]'s one-time reminder was due, if that was in the last week and the item is still to do.
     * It may not have rung, e.g. if the item was done then: see [TimedReminders.rangFor].
     */
    fun rangFor(who: String, now: Long): Long? =
        remindAt[who]?.millis()?.takeIf { it <= now && now - it < 7 * DAY_MS && endedBy == null }
}

private fun DocumentSnapshot.toItem(owner: String) = Item(
    id = id,
    owner = owner,
    text = getString("text") ?: "",
    order = getDouble("order") ?: 0.0,
    createdAt = getTimestamp("createdAt"),
    createdBy = getString("createdBy") ?: "",
    done = getBoolean("done") ?: false,
    doneAt = getTimestamp("doneAt"),
    doneBy = getString("doneBy"),
    putAwayUntil = getTimestamp("putAwayUntil"),
    putAwayAt = getTimestamp("putAwayAt"),
    putAwayBy = getString("putAwayBy"),
    deleted = getBoolean("deleted") ?: false,
    deletedAt = getTimestamp("deletedAt"),
    deletedBy = getString("deletedBy"),
    watchers = (get("watchers") as? List<*>).orEmpty().filterIsInstance<String>(),
    remindAt = (get("remindAt") as? Map<*, *>).orEmpty().entries.mapNotNull { (who, at) ->
        if (who is String && at is Timestamp) who to at else null
    }.toMap(),
    parent = getString("parent"),
    isList = getBoolean("isList") ?: false,
)

/** Fills in how the items of one person's list are nested. Pass all of them, also deleted ones. */
fun linkItems(items: List<Item>): List<Item> {
    val byId = items.associateBy { it.id }
    val inside = items.filter { !it.deleted && it.parent != null }.groupBy { it.parent }

    /** The lists [item] is inside, innermost first. */
    fun listsAround(item: Item): List<Item> {
        if (item.parent == null) return emptyList()
        val seen = mutableSetOf(item.id)
        return generateSequence(byId[item.parent]) { byId[it.parent] }.takeWhile { seen.add(it.id) }.toList()
    }
    return items.map { item ->
        val around = listsAround(item)
        val children = inside[item.id].orEmpty()
        item.copy(
            // An item whose list is gone would be out of reach, so it goes on the main list.
            parent = item.parent?.takeIf { around.isNotEmpty() },
            // Someone may add to a list just as the other turns it back into an item: keep that in reach.
            isList = item.isList || children.any { !it.done },
            trail = around.map { it.text }.reversed(),
            closedBy = around.lastOrNull { it.done || it.deleted },
            insideTotal = children.size,
            insideDone = children.count { it.done },
        )
    }
}

/** Includes deleted items: the UI hides them, reminders still report on them. */
data class ListState(val items: List<Item>, val error: String? = null)

/** Who may use the app, from the private `allowed` collection in Firestore. */
sealed interface Access {
    data object Checking : Access
    data object Denied : Access
    data class Error(val message: String) : Access
    data class Granted(val emails: List<String>) : Access
}

enum class Repeat(val label: String) { OFF("Off"), DAILY("Daily"), WEEKLY("Weekly"), MONTHLY("Monthly") }

/**
 * When someone's reminder notification goes off.
 * dayOfWeek: 1 = Monday .. 7 = Sunday. dayOfMonth: 1..31 (clamped to short months).
 */
data class Schedule(
    val repeat: Repeat = Repeat.OFF,
    val hour: Int = 9,
    val minute: Int = 0,
    val dayOfWeek: Int = 1,
    val dayOfMonth: Int = 1,
) {
    fun toMap() = mapOf(
        "repeat" to repeat.name, "hour" to hour, "minute" to minute,
        "dayOfWeek" to dayOfWeek, "dayOfMonth" to dayOfMonth,
    )

    companion object {
        fun from(map: Map<*, *>?): Schedule {
            if (map == null) return Schedule()
            fun int(key: String, default: Int) = (map[key] as? Number)?.toInt() ?: default
            return Schedule(
                repeat = (map["repeat"] as? String).toEnum<Repeat>() ?: Repeat.OFF,
                hour = int("hour", 9),
                minute = int("minute", 0),
                dayOfWeek = int("dayOfWeek", 1),
                dayOfMonth = int("dayOfMonth", 1),
            )
        }
    }
}

data class Profile(val name: String?, val schedule: Schedule, val color: AccentColor? = null) {
    fun nameOr(email: String) = name ?: email.substringBefore("@")
}

private var lastDayFormat = DateTimeFormatter.ofPattern("EEE, MMM d")

/** Made anew when the phone's language changes, because a format keeps the language it was made in. */
private val dayFormat: DateTimeFormatter
    get() = lastDayFormat.takeIf { it.locale == Locale.getDefault(Locale.Category.FORMAT) }
        ?: DateTimeFormatter.ofPattern("EEE, MMM d").also { lastDayFormat = it }

private val timeFormat = DateTimeFormatter.ofPattern("h:mm a")

private fun Date.format(format: DateTimeFormatter) = toInstant().atZone(ZoneId.systemDefault()).format(format)

fun formatDay(date: Date): String = date.format(dayFormat)

/** e.g. "Thu, Dec 24 at 2:00 PM". */
fun formatDayTime(at: Long): String = "${formatDay(Date(at))} at ${Date(at).format(timeFormat)}"

fun formatDay(ts: Timestamp?): String = ts?.let { formatDay(it.toDate()) } ?: "recently"

/**
 * One line saying what has happened to an item, as seen by [me], e.g.
 * "Put away Mon, Dec 7 by you · back Mon, Dec 14".
 * [nameOf] turns an email into a first name. [position] is its place on the list.
 */
fun statusLine(item: Item, now: Long, me: String, nameOf: (String) -> String, position: Int?): String {
    fun byWho(email: String?) = when {
        email.isNullOrBlank() -> ""
        email == me -> " by you"
        else -> " by ${nameOf(email)}"
    }
    val list = placeOf(item, me, nameOf)
    return when {
        item.deleted -> "Deleted ${formatDay(item.deletedAt)}${byWho(item.deletedBy)}"
        item.done -> "Completed ${formatDay(item.doneAt)}${byWho(item.doneBy)}"
        item.closedBy != null -> "In “${item.closedBy.text}”: " +
            statusLine(item.closedBy, now, me, nameOf, null).replaceFirstChar { it.lowercase() }
        item.isPutAway(now) ->
            "Put away ${formatDay(item.putAwayAt)}${byWho(item.putAwayBy)} · back ${formatDay(item.putAwayUntil)}"
        position != null -> "#$position ${if (item.trail.isEmpty()) "on" else "in"} $list"
        else -> "${if (item.trail.isEmpty()) "On" else "In"} $list"
    }
}

/** "your list", or "“Clean the house” on your list" for an item inside another one. */
fun placeOf(item: Item, me: String, nameOf: (String) -> String): String {
    val list = if (item.owner == me) "your list" else "${nameOf(item.owner)}'s list"
    return if (item.trail.isEmpty()) list else "“${item.trail.last()}” on $list"
}

/** The 1-based place of each active item among those next to it, by item id. */
fun positions(items: List<Item>, now: Long): Map<String, Int> {
    val last = mutableMapOf<Pair<String, String?>, Int>()
    return items.filter { it.isActive(now) }.sortedBy { it.order }.associate { item ->
        val list = item.owner to item.parent
        val place = (last[list] ?: 0) + 1
        last[list] = place
        item.id to place
    }
}

/**
 * Firestore layout:
 *   allowed/{email}               (created by hand in the Firebase console; not in the repo)
 *   users/{email}                 { name, email, schedule, color }
 *   lists/{ownerEmail}/items/{id} { text, order, createdAt, createdBy, done, doneAt, doneBy,
 *                                   putAwayUntil, putAwayAt, putAwayBy,
 *                                   deleted, deletedAt, deletedBy, watchers[],
 *                                   remindAt{email: time}, isList, parent }
 *
 * An item can be a list too: the items inside it are in the same collection,
 * with its id as their `parent`.
 *
 * Deleting only marks an item deleted, so reminders can still say what happened.
 * Writes don't need awaiting: Firestore applies them locally at once and syncs
 * in the background (also when offline).
 */
class Repo(private val db: FirebaseFirestore = Firebase.firestore) {

    private fun items(owner: String) =
        db.collection("lists").document(owner).collection("items")

    private fun item(owner: String, id: String) = items(owner).document(id)

    private fun update(owner: String, id: String, vararg fields: Pair<String, Any?>) {
        item(owner, id).update(mapOf(*fields))
    }

    private fun QuerySnapshot.toItems(owner: String) = linkItems(documents.map { it.toItem(owner) }).sortedBy { it.order }

    private fun QuerySnapshot.toEmails() = documents.map { it.id.lowercase() }

    fun itemsFlow(owner: String): Flow<ListState> = callbackFlow {
        val reg = items(owner).addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(ListState(emptyList(), err.message ?: "Couldn't load the list"))
            } else if (snap != null) {
                trySend(ListState(snap.toItems(owner)))
            }
        }
        awaitClose { reg.remove() }
    }

    suspend fun getItems(owner: String): List<Item> = items(owner).get().await().toItems(owner)

    /**
     * The allowed accounts. The security rules only let allowed accounts read
     * this list, so a permission error means "not allowed".
     */
    fun accessFlow(me: String): Flow<Access> = callbackFlow {
        val reg = db.collection("allowed").addSnapshotListener { snap, err ->
            when {
                err is FirebaseFirestoreException &&
                    err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(Access.Denied)
                err != null -> trySend(Access.Error(err.message ?: "Couldn't check access"))
                snap != null -> {
                    val emails = snap.toEmails()
                    trySend(
                        when {
                            me in emails -> Access.Granted(emails)
                            // Nothing saved on this phone yet and no connection: we don't know.
                            snap.metadata.isFromCache ->
                                Access.Error("you're offline. Your lists will load once you're connected.")
                            else -> Access.Denied
                        }
                    )
                }
            }
        }
        awaitClose { reg.remove() }
    }

    suspend fun getAllowed(): List<String> = db.collection("allowed").get().await().toEmails()

    private fun user(email: String) = db.collection("users").document(email)

    private fun DocumentSnapshot.toProfile() =
        Profile(getString("name"), Schedule.from(get("schedule") as? Map<*, *>), getString("color").toEnum<AccentColor>())

    fun profileFlow(email: String): Flow<Profile> = callbackFlow {
        val reg = user(email).addSnapshotListener { snap, _ ->
            // On an error keep what we had: a made-up profile would switch the schedule off.
            if (snap != null) trySend(snap.toProfile())
        }
        awaitClose { reg.remove() }
    }

    suspend fun getProfile(email: String): Profile = user(email).get().await().toProfile()

    fun saveProfile(email: String, name: String) = saveUser(email, "name" to name, "email" to email)

    fun saveColor(email: String, color: AccentColor) = saveUser(email, "color" to color.name)

    fun saveSchedule(email: String, schedule: Schedule) = saveUser(email, "schedule" to schedule.toMap())

    private fun saveUser(email: String, vararg fields: Pair<String, Any>) {
        user(email).set(mapOf(*fields), SetOptions.merge())
    }

    /** [parent] is the id of the item to add it inside, or null for the main list. */
    fun add(owner: String, text: String, by: String, order: Double, parent: String? = null) {
        items(owner).add(
            mapOf(
                "text" to text,
                "order" to order,
                "createdAt" to FieldValue.serverTimestamp(),
                "createdBy" to by,
                "done" to false,
                "deleted" to false,
                "watchers" to emptyList<String>(),
            ) + (if (parent != null) mapOf("parent" to parent) else emptyMap())
        )
    }

    fun setText(owner: String, id: String, text: String) = update(owner, id, "text" to text)

    /** Turns an item into a list, or an empty list back into a plain item. */
    fun setIsList(owner: String, id: String, isList: Boolean) = update(owner, id, "isList" to isList)

    fun setDone(owner: String, id: String, done: Boolean, by: String) = update(
        owner, id,
        "done" to done,
        "doneAt" to if (done) FieldValue.serverTimestamp() else null,
        "doneBy" to if (done) by else null,
        "putAwayUntil" to null,
    )

    fun putAway(owner: String, id: String, until: Date, by: String) = update(
        owner, id,
        "putAwayUntil" to Timestamp(until),
        "putAwayAt" to FieldValue.serverTimestamp(),
        "putAwayBy" to by,
    )

    fun bringBack(owner: String, id: String) = update(owner, id, "putAwayUntil" to null)

    /**
     * Undo: puts back whether, when and by whom [item] was finished or put away.
     * The time of a change that hasn't been sent yet reads as null, so the server sets it then.
     */
    fun restore(item: Item) = update(
        item.owner, item.id,
        "done" to item.done,
        "doneAt" to (item.doneAt ?: if (item.done) FieldValue.serverTimestamp() else null),
        "doneBy" to item.doneBy,
        "putAwayUntil" to item.putAwayUntil,
        "putAwayAt" to (item.putAwayAt ?: if (item.putAwayUntil != null) FieldValue.serverTimestamp() else null),
        "putAwayBy" to item.putAwayBy,
    )

    fun delete(owner: String, id: String, by: String) =
        update(owner, id, "deleted" to true, "deletedAt" to FieldValue.serverTimestamp(), "deletedBy" to by)

    fun undelete(owner: String, id: String) =
        update(owner, id, "deleted" to false, "deletedAt" to null, "deletedBy" to null)

    fun setWatching(owner: String, id: String, me: String, watching: Boolean) =
        update(owner, id, "watchers" to if (watching) FieldValue.arrayUnion(me) else FieldValue.arrayRemove(me))

    /** Sets (or with null, cancels) [me]'s one-time reminder about an item. */
    fun setReminder(owner: String, id: String, me: String, at: Date?) {
        // FieldPath, because emails contain dots.
        item(owner, id).update(FieldPath.of("remindAt", me), at?.let { Timestamp(it) } ?: FieldValue.delete())
    }

    /** Saves a new priority order: first id = top of the list. */
    fun reorder(owner: String, ids: List<String>) {
        val batch = db.batch()
        ids.forEachIndexed { i, id -> batch.update(item(owner, id), "order", i.toDouble()) }
        batch.commit()
    }
}
