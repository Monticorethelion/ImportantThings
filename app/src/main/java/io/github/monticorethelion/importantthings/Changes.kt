package io.github.monticorethelion.importantthings

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.google.firebase.Timestamp
import kotlin.random.Random

/** Something that happened to an item, for the "What's changed" card. [key] tells it apart, also after a rename. */
data class Change(val at: Long, val text: String, val key: String)

private fun Timestamp?.millis(): Long = this?.toDate()?.time ?: 0L

/**
 * What the *other* person did, plus put-away items that came back, without the lines you dismissed.
 * Your own changes are left out: you already know about them.
 */
fun changesSince(items: List<Item>, seen: Seen, now: Long, me: String, nameOf: (String) -> String): List<Change> {
    fun who(email: String?) = if (email.isNullOrBlank()) "Someone" else nameOf(email)
    fun inside(item: Item) = if (item.trail.isEmpty()) "" else " in “${item.trail.last()}”"
    fun other(email: String?) = !email.isNullOrBlank() && email != me

    val out = mutableListOf<Change>()
    for (item in items) {
        fun report(what: String, time: Timestamp?, text: String) {
            val at = time.millis()
            val key = "$at/$what/${item.owner}/${item.id}"
            if (at in (seen.from + 1)..now && key !in seen.dismissed) out += Change(at, text, key)
        }
        val name = "“${item.text}”"
        if (other(item.createdBy)) {
            report("added", item.createdAt, "${who(item.createdBy)} added $name to ${placeOf(item, me, nameOf)}")
        }
        if (item.done && other(item.doneBy)) {
            report("completed", item.doneAt, "${who(item.doneBy)} completed $name${inside(item)}")
        }
        if (item.isPutAway(now) && other(item.putAwayBy)) {
            report(
                "putAway",
                item.putAwayAt,
                "${who(item.putAwayBy)} put away $name${inside(item)} until ${formatDay(item.putAwayUntil)}",
            )
        }
        if (item.deleted && other(item.deletedBy)) {
            report("deleted", item.deletedAt, "${who(item.deletedBy)} deleted $name${inside(item)}")
        }
        if (item.endedBy == null) {
            report("back", item.putAwayUntil, "$name is back ${if (item.trail.isEmpty()) "on" else "in"} ${placeOf(item, me, nameOf)}")
        }
    }
    return out.sortedByDescending { it.at }.also { ChangesSeen.onCard = it }
}

/** What you've already seen: everything up to [from], and the [dismissed] lines (their keys) after it. */
data class Seen(val from: Long, val dismissed: Set<String>)

/**
 * What "Got it" dismissed on this phone. Starts at the first launch, so old history isn't dumped on you.
 *
 * It keeps the lines themselves, not just the time of the tap: a change can reach this phone
 * long after it was made, and must still show then.
 */
object ChangesSeen {
    private const val PREFS = "changes"

    /** How long a change can take to reach this phone and still show. Older dismissed lines are forgotten. */
    private const val KEEP_MS = 90L * 24 * 60 * 60 * 1000

    /** The lines on the card now, set by [changesSince]: the ones "Got it" is about. */
    internal var onCard: List<Change> = emptyList()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun dismissed(context: Context) = prefs(context).getStringSet("dismissed", null).orEmpty()

    fun get(context: Context): Seen {
        val prefs = prefs(context)
        if (!prefs.contains("seen")) prefs.edit { putLong("seen", System.currentTimeMillis()) }
        return Seen(prefs.getLong("seen", System.currentTimeMillis()), dismissed(context))
    }

    /** "Got it" was tapped, on a card with lines up to [at]. */
    fun set(context: Context, at: Long) {
        val from = maxOf(prefs(context).getLong("seen", at), at - KEEP_MS)
        val keys = (dismissed(context) + onCard.map { it.key }).filter { it.substringBefore('/').toLong() > from }
        prefs(context).edit { putLong("seen", from).putStringSet("dismissed", keys.toSet()) }
    }
}

/** [compact] keeps it to one row until it's opened, for a phone on its side. */
@Composable
fun ChangesCard(changes: List<Change>, compact: Boolean = false, onDismiss: () -> Unit) {
    if (changes.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val few = if (compact) 0 else 4
    val shown = if (expanded) changes else changes.take(few)
    val buttons = @Composable {
        if (changes.size > few) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Show less" else "Show all ${changes.size}")
            }
        }
        TextButton(onClick = onDismiss) { Text("Got it") }
    }
    Card(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = if (compact) 4.dp else 12.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("What's changed", Modifier.weight(1f), MaterialTheme.typography.titleSmall)
                if (compact) buttons()
            }
            shown.forEach { change ->
                Row(Modifier.padding(top = 4.dp, end = 8.dp)) {
                    Text("•  ", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        change.text,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!compact) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) { buttons() }
            }
        }
    }
}

/**
 * The daily check-in: one belled item, taking turns so each one comes up.
 * Items that were completed or deleted (or whose list was) get one last mention, then drop out.
 */
object CheckIn {
    private const val PREFS = "checkin"

    data class Message(val title: String, val body: String, val itemKey: String)

    fun pick(context: Context, mine: List<Item>): Item? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun key(item: Item) = item.owner + "/" + item.id
        // A time still to come is from when the clock was ahead, and would keep the item waiting until then.
        val now = System.currentTimeMillis()
        fun last(item: Item) = prefs.getLong(key(item), 0L).takeIf { it <= now } ?: 0L
        // What ended before the app was on this phone is old news here.
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
        // Versions before "/told" only kept the time of the check-in.
        fun told(item: Item) = prefs.getLong(key(item) + "/told", prefs.getLong(key(item), installed))
        val candidates = mine.filter { item ->
            val ended = item.endedBy
            when {
                ended == null -> true
                ended.deleted -> ended.deletedAt.millis() > told(item)
                else -> ended.doneAt.millis() > told(item)
            }
        }
        // Least recently shown first; never shown counts as oldest.
        return candidates.minByOrNull { last(it) }
    }

    /**
     * Besides the time, keeps which completion or deletion was mentioned (0 for none): one from before
     * [now] can reach this phone later, and still gets its last mention.
     */
    fun markShown(context: Context, item: Item, now: Long) {
        val ended = item.endedBy
        val end = if (ended?.deleted == true) ended.deletedAt else ended?.doneAt
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putLong(item.owner + "/" + item.id, now)
            putLong(item.owner + "/" + item.id + "/told", end.millis())
        }
    }

    fun message(item: Item, now: Long, me: String, nameOf: (String) -> String, status: String, random: Random = Random): Message {
        val ended = item.endedBy
        val x = "“${(ended ?: item).label}”"
        val owner = nameOf(item.owner)
        fun who(email: String?) = if (email == me) "You" else nameOf(email ?: item.owner)
        val title = when {
            ended?.deleted == true -> "${who(ended.deletedBy)} removed $x"
            ended != null -> "${who(ended.doneBy)} finished $x 🎉"
            item.isPutAway(now) -> "$x is put away until ${formatDay(item.putAwayUntil)}"
            item.owner == me -> listOf(
                "How's $x going?",
                "Any progress on $x?",
                "Still on your list: $x",
            ).random(random)
            else -> listOf(
                "Ask $owner about $x",
                "How's $x going for $owner?",
                "Check in with $owner about $x",
            ).random(random)
        }
        return Message(title, status, item.owner + "/" + item.id)
    }
}
