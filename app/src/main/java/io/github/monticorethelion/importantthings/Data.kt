package io.github.monticorethelion.importantthings

import android.content.Context
import android.text.format.DateFormat
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date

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

    fun isPutAway(now: Long): Boolean =
        !deleted && !done && (putAwayUntil?.toDate()?.time ?: 0L) > now

    fun isActive(now: Long): Boolean = !deleted && !done && !isPutAway(now)

    /** When [who]'s one-time reminder rings, or null if there is none still to come. */
    fun reminderFor(who: String, now: Long): Long? =
        remindAt[who]?.toDate()?.time?.takeIf { it > now && endedBy == null }

    /**
     * When [who]'s one-time reminder was due, if that was in the last week and the item is still to do.
     * It may not have rung, e.g. if the item was done then: see [TimedReminders.rangFor].
     */
    fun rangFor(who: String, now: Long): Long? =
        remindAt[who]?.toDate()?.time?.takeIf { it <= now && now - it < 7 * 86_400_000L && endedBy == null }
}

private const val TAG = "ImportantThings"

/** One at a time, so snapshots stay in order. */
private val parsing = Dispatchers.Default.limitedParallelism(1).asExecutor()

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

/**
 * Includes deleted items: the UI hides them, reminders still report on them.
 * [error] says what to do about a list that couldn't be loaded; [items] is then what was last known.
 * [offline] means this is the copy saved on the phone, so the other person's latest changes may be missing.
 */
data class ListState(val items: List<Item>, val error: String? = null, val offline: Boolean = false)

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
                repeat = runCatching { Repeat.valueOf(map["repeat"] as String) }.getOrDefault(Repeat.OFF),
                hour = int("hour", 9),
                minute = int("minute", 0),
                dayOfWeek = int("dayOfWeek", 1),
                dayOfMonth = int("dayOfMonth", 1),
            )
        }
    }
}

data class Profile(val name: String?, val schedule: Schedule, val color: AccentColor? = null)

/** Made anew each time, because a format keeps the language it was made in. */
private val dayFormat get() = DateTimeFormatter.ofPattern("EEE, MMM d")
private val dayYearFormat get() = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")

/** e.g. "Thu, Dec 24", with the year if it isn't this one. */
fun formatDay(date: Date): String {
    val day = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
    return day.format(if (day.year == LocalDate.now().year) dayFormat else dayYearFormat)
}

private val time12 get() = DateTimeFormatter.ofPattern("h:mm a")
private val time24 get() = DateTimeFormatter.ofPattern("HH:mm")

/** e.g. "2:00 PM", or "14:00" if the phone uses the 24-hour clock. */
fun formatTime(context: Context, time: LocalTime): String =
    time.format(if (DateFormat.is24HourFormat(context)) time24 else time12)

/** e.g. "Thu, Dec 24 at 2:00 PM". */
fun formatDayTime(context: Context, at: Long): String =
    formatDay(Date(at)) + " at " + formatTime(context, Date(at).toInstant().atZone(ZoneId.systemDefault()).toLocalTime())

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

/** 1-based place of [item] among the active items next to it. */
fun positionOf(item: Item, list: List<Item>, now: Long): Int? =
    list.filter { it.parent == item.parent && it.isActive(now) }.sortedBy { it.order }.indexOfFirst { it.id == item.id }
        .takeIf { it >= 0 }?.plus(1)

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

    private val _writeFailures = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** What to say when the server refuses a change. Being offline is not a failure: the change waits. */
    val writeFailures: SharedFlow<String> = _writeFailures

    /** [what] completes "Couldn't …". */
    private fun Task<*>.reportFailure(what: String) {
        addOnFailureListener {
            Log.w(TAG, "A change was refused", it)
            _writeFailures.tryEmit("Couldn't $what. The change was undone, so try it again.")
        }
    }

    /** What the user can do about [e]. The technical message only goes to the log. */
    private fun advice(e: FirebaseFirestoreException): String {
        Log.w(TAG, "Couldn't load", e)
        return if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            "This account may no longer open it. Sign out and in again, or ask whoever set up the app."
        } else "Check your connection and try again."
    }

    private fun items(owner: String) =
        db.collection("lists").document(owner).collection("items")

    private fun item(owner: String, id: String) = items(owner).document(id)

    fun itemsFlow(owner: String): Flow<ListState> = callbackFlow {
        var last = emptyList<Item>()
        // Off the main thread: a list keeps its finished and deleted items, so it only grows.
        val reg = items(owner).addSnapshotListener(parsing, MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) {
                trySend(ListState(last, advice(err)))
            } else if (snap != null) {
                last = linkItems(snap.documents.map { it.toItem(owner) }).sortedBy { it.order }
                trySend(ListState(last, offline = snap.metadata.isFromCache))
            }
        }
        awaitClose { reg.remove() }
    }

    suspend fun getItems(owner: String): List<Item> =
        linkItems(items(owner).get().await().documents.map { it.toItem(owner) }).sortedBy { it.order }

    /**
     * The allowed accounts. The security rules only let allowed accounts read
     * this list, so a permission error means "not allowed".
     */
    fun accessFlow(me: String): Flow<Access> = callbackFlow {
        val reg = db.collection("allowed").addSnapshotListener { snap, err ->
            when {
                err is FirebaseFirestoreException &&
                    err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(Access.Denied)
                err != null -> trySend(Access.Error(advice(err)))
                snap != null -> {
                    val emails = snap.documents.map { it.id.lowercase() }
                    trySend(
                        when {
                            me in emails -> Access.Granted(emails)
                            // Nothing saved on this phone yet and no connection: we don't know.
                            snap.metadata.isFromCache ->
                                Access.Error("You're offline. Your lists will load once you're connected.")
                            else -> Access.Denied
                        }
                    )
                }
            }
        }
        awaitClose { reg.remove() }
    }

    suspend fun getAllowed(): List<String> =
        db.collection("allowed").get().await().documents.map { it.id.lowercase() }

    private fun DocumentSnapshot.toProfile() =
        Profile(getString("name"), Schedule.from(get("schedule") as? Map<*, *>), AccentColor.from(getString("color")))

    fun profileFlow(email: String): Flow<Profile> = callbackFlow {
        val reg = db.collection("users").document(email).addSnapshotListener { snap, _ ->
            // On an error keep what we had: a made-up profile would switch the schedule off.
            if (snap != null) trySend(snap.toProfile())
        }
        awaitClose { reg.remove() }
    }

    suspend fun getProfile(email: String): Profile =
        db.collection("users").document(email).get().await().toProfile()

    fun saveProfile(email: String, name: String) {
        db.collection("users").document(email)
            .set(mapOf("name" to name, "email" to email), SetOptions.merge()).reportFailure("save your name")
    }

    fun saveColor(email: String, color: AccentColor) {
        db.collection("users").document(email)
            .set(mapOf("color" to color.name), SetOptions.merge()).reportFailure("save your color")
    }

    fun saveSchedule(email: String, schedule: Schedule) {
        db.collection("users").document(email)
            .set(mapOf("schedule" to schedule.toMap()), SetOptions.merge()).reportFailure("save your check-in schedule")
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
        ).reportFailure("add \"$text\"")
    }

    fun setText(owner: String, id: String, text: String) {
        item(owner, id).update("text", text).reportFailure("change it to \"$text\"")
    }

    /** Turns an item into a list, or an empty list back into a plain item. */
    fun setIsList(owner: String, id: String, isList: Boolean) {
        item(owner, id).update("isList", isList).reportFailure(if (isList) "turn that into a list" else "turn that back into an item")
    }

    fun setDone(owner: String, id: String, done: Boolean, by: String) {
        item(owner, id).update(
            mapOf(
                "done" to done,
                "doneAt" to if (done) FieldValue.serverTimestamp() else null,
                "doneBy" to if (done) by else null,
                "putAwayUntil" to null,
            )
        ).reportFailure("${if (done) "finish" else "reopen"} that item")
    }

    fun putAway(owner: String, id: String, until: Date, by: String) {
        item(owner, id).update(
            mapOf(
                "putAwayUntil" to Timestamp(until),
                "putAwayAt" to FieldValue.serverTimestamp(),
                "putAwayBy" to by,
            )
        ).reportFailure("put that item away")
    }

    fun bringBack(owner: String, id: String) {
        item(owner, id).update("putAwayUntil", null).reportFailure("bring that item back")
    }

    /**
     * Undo: puts back whether, when and by whom [item] was finished or put away.
     * The time of a change that hasn't been sent yet reads as null, so the server sets it then.
     */
    fun restore(item: Item) {
        item(item.owner, item.id).update(
            mapOf(
                "done" to item.done,
                "doneAt" to (item.doneAt ?: if (item.done) FieldValue.serverTimestamp() else null),
                "doneBy" to item.doneBy,
                "putAwayUntil" to item.putAwayUntil,
                "putAwayAt" to (item.putAwayAt ?: if (item.putAwayUntil != null) FieldValue.serverTimestamp() else null),
                "putAwayBy" to item.putAwayBy,
            )
        ).reportFailure("undo that")
    }

    fun delete(owner: String, id: String, by: String) {
        item(owner, id).update(
            mapOf("deleted" to true, "deletedAt" to FieldValue.serverTimestamp(), "deletedBy" to by)
        ).reportFailure("delete that item")
    }

    fun undelete(owner: String, id: String) {
        item(owner, id).update(mapOf("deleted" to false, "deletedAt" to null, "deletedBy" to null)).reportFailure("bring that item back")
    }

    fun setWatching(owner: String, id: String, me: String, watching: Boolean) {
        item(owner, id).update(
            "watchers",
            if (watching) FieldValue.arrayUnion(me) else FieldValue.arrayRemove(me),
        ).reportFailure("change your check-in")
    }

    /** Sets (or with null, cancels) [me]'s one-time reminder about an item. */
    fun setReminder(owner: String, id: String, me: String, at: Date?) {
        // FieldPath, because emails contain dots.
        item(owner, id).update(FieldPath.of("remindAt", me), at?.let { Timestamp(it) } ?: FieldValue.delete()).reportFailure("save your reminder")
    }

    /** Saves a new priority order: first id = top of the list. */
    fun reorder(owner: String, ids: List<String>) {
        val batch = db.batch()
        ids.forEachIndexed { i, id -> batch.update(item(owner, id), "order", i.toDouble()) }
        batch.commit().reportFailure("save the new order")
    }
}
