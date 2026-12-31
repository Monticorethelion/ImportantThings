package io.github.monticorethelion.importantthings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit

/** What's new in one version of the app, in everyday words. */
data class PatchNote(val version: String, val lines: List<String>) {
    constructor(version: String, vararg lines: String) : this(version, lines.toList())
}

/**
 * Newest first. Add an entry here whenever `appVersion` goes up: it shows on a card after the update, and
 * under Patch notes in the menu. Two or three short lines about what you'd notice, with no technical words.
 */
val PATCH_NOTES = listOf(
    PatchNote(
        "1.8.0",
        "After each update, a card above your list tells you what's new.",
        "To see older notes, tap the ⋮ menu, then Patch notes.",
    ),
    PatchNote(
        "1.7.1",
        "Finishing an item now stops its reminders, whichever of you finished it.",
    ),
    PatchNote(
        "1.7.0",
        "Undo now also works after finishing an item, putting it away or changing its reminder.",
        "Move items up or down from their menu, without dragging.",
        "Tap a list on the widget to open that list.",
        "The app asks before it throws away an edit you haven't saved.",
    ),
    PatchNote(
        "1.6.0",
        "Turn an item into its own list, like “Clean the house” with a line for each room.",
    ),
    PatchNote(
        "1.5.1",
        "Fixed text from one edit showing up in another item.",
    ),
    PatchNote(
        "1.5.0",
        "Tap the bell to choose when to be reminded: in an hour, this evening, tomorrow or a time you pick.",
        "Bell reminders ring only on the phone that set them.",
    ),
    PatchNote(
        "1.4.0",
        "Check-ins arrive on time and ask about one item at a time.",
        "The “What's changed” card shows what the other person did on your lists.",
    ),
    PatchNote(
        "1.3.1",
        "The buttons at the bottom of the phone no longer cover your list.",
    ),
    PatchNote(
        "1.3.0",
        "Set up the widget your way: which lists it shows, how many items, its background and text size.",
    ),
    PatchNote(
        "1.2.0",
        "A new look, with a dark theme and a color for each of you.",
        "Swipe an item right to finish it, or left to put it away.",
    ),
    PatchNote(
        "1.1.0",
        "Reminders, and a home-screen widget to see your lists at a glance.",
    ),
)

/** Which version's notes this phone has already seen, for the card after an update. */
object PatchNotesSeen {
    private fun prefs(context: Context) = context.getSharedPreferences("patchnotes", Context.MODE_PRIVATE)

    /** The notes to show on the card, newest first. Empty on a new install: everything is new then. */
    fun unseen(context: Context, current: String = BuildConfig.VERSION_NAME): List<PatchNote> {
        val seen = prefs(context).getString("seen", null)
        if (seen == null) {
            val app = context.packageManager.getPackageInfo(context.packageName, 0)
            if (app.firstInstallTime == app.lastUpdateTime) {
                markSeen(context, current)
                return emptyList()
            }
            // Updated from a version without patch notes, so there's no telling which one.
            return PATCH_NOTES.filter { it.version == current }
        }
        return PATCH_NOTES.filter { Updater.isNewer(it.version, seen) && !Updater.isNewer(it.version, current) }
    }

    fun markSeen(context: Context, current: String = BuildConfig.VERSION_NAME) =
        prefs(context).edit { putString("seen", current) }
}

/** Shown once after an update, until "Got it" or "See all". */
@Composable
fun PatchNotesCard(notes: List<PatchNote>, onSeeAll: () -> Unit, onDismiss: () -> Unit) {
    if (notes.isEmpty()) return
    // The card sits above the list, so after several updates at once the rest waits under "See all".
    val lines = notes.flatMap { it.lines }.take(4)
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                "New in the app (${notes.first().version})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            lines.forEach { NoteLine(it) }
            val colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onSeeAll, colors = colors) { Text("See all") }
                TextButton(onClick = onDismiss, colors = colors) { Text("Got it") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatchNotesScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = TopAndSides,
        topBar = {
            TopAppBar(
                title = { Text("Patch notes", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = 20.dp).fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            PATCH_NOTES.forEach { note ->
                val here = note.version == BuildConfig.VERSION_NAME
                Text(
                    "Version ${note.version}" + if (here) " (yours)" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                )
                note.lines.forEach { NoteLine(it) }
                Spacer(Modifier.height(20.dp))
            }
            BottomBarSpacer()
        }
    }
}

@Composable
private fun NoteLine(text: String) {
    Row(Modifier.padding(top = 4.dp, end = 8.dp)) {
        Text("•  ", style = MaterialTheme.typography.bodyMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
