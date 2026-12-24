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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.google.firebase.Timestamp
import kotlin.random.Random

/** Something that happened to an item, for the "What's changed" card. */
data class Change(val at: Long, val text: String)

private fun Timestamp?.millis(): Long = this?.toDate()?.time ?: 0L

/**
 * What the *other* person did since [since], plus put-away items that came back.
 * Your own changes are left out: you already know about them.
 */
fun changesSince(items: List<Item>, since: Long, now: Long, me: String, nameOf: (String) -> String): List<Change> {
    fun who(email: String?) = if (email.isNullOrBlank()) "Someone" else nameOf(email)
    fun inside(item: Item) = if (item.trail.isEmpty()) "" else " in “${item.trail.last()}”"
    fun fresh(t: Timestamp?) = t.millis() in (since + 1)..now
    fun other(email: String?) = !email.isNullOrBlank() && email != me

    val out = mutableListOf<Change>()
    for (item in items) {
        val name = "“${item.text}”"
        if (fresh(item.createdAt) && other(item.createdBy)) {
            out += Change(item.createdAt.millis(), "${who(item.createdBy)} added $name to ${placeOf(item, me, nameOf)}")
        }
        if (item.done && fresh(item.doneAt) && other(item.doneBy)) {
            out += Change(item.doneAt.millis(), "${who(item.doneBy)} completed $name${inside(item)}")
        }
        if (item.isPutAway(now) && fresh(item.putAwayAt) && other(item.putAwayBy)) {
            out += Change(
                item.putAwayAt.millis(),
                "${who(item.putAwayBy)} put away $name${inside(item)} until ${formatDay(item.putAwayUntil)}",
            )
        }
        if (item.deleted && fresh(item.deletedAt) && other(item.deletedBy)) {
            out += Change(item.deletedAt.millis(), "${who(item.deletedBy)} deleted $name${inside(item)}")
        }
        if (item.endedBy == null && fresh(item.putAwayUntil)) {
            out += Change(item.putAwayUntil.millis(), "$name is back ${if (item.trail.isEmpty()) "on" else "in"} ${placeOf(item, me, nameOf)}")
        }
    }
    return out.sortedByDescending { it.at }
}

/** When you last tapped "Got it" on this phone. Starts at the first launch, so old history isn't dumped on you. */
object ChangesSeen {
    private const val PREFS = "changes"

    fun get(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains("seen")) prefs.edit { putLong("seen", System.currentTimeMillis()) }
        return prefs.getLong("seen", System.currentTimeMillis())
    }

    fun set(context: Context, at: Long) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putLong("seen", at) }
}

@Composable
fun ChangesCard(changes: List<Change>, onDismiss: () -> Unit) {
    if (changes.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val shown = if (expanded) changes else changes.take(4)
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text("What's changed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            shown.forEach { change ->
                Row(Modifier.padding(top = 4.dp, end = 8.dp)) {
                    Text("•  ", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        change.text,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (expanded) 3 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (changes.size > 4) {
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) "Show less" else "Show all ${changes.size}")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Got it") }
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
        fun last(item: Item) = prefs.getLong(key(item), 0L)
        val candidates = mine.filter { item ->
            val ended = item.endedBy
            when {
                ended == null -> true
                ended.deleted -> ended.deletedAt.millis() > last(item)
                else -> ended.doneAt.millis() > last(item)
            }
        }
        // Least recently shown first; never shown counts as oldest.
        return candidates.minByOrNull { last(it) }
    }

    fun markShown(context: Context, item: Item, now: Long) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putLong(item.owner + "/" + item.id, now) }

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
