package io.github.monticorethelion.importantthings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * One person's tab: their main list, or the item that is open as a list.
 * [content] shows the items inside `inside` (null = the main list).
 */
@Composable
fun ListTab(
    state: ListState?,
    listName: String,
    target: String? = null,
    content: @Composable (inside: Item?, onOpen: (String) -> Unit) -> Unit,
) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val wanted = state?.items?.firstOrNull { it.id == target }
    LaunchedEffect(target, wanted?.parent) {
        if (wanted != null) openId = wanted.parent
    }
    val target = state?.items?.firstOrNull { it.id == openId }
    // Just turned into a list, it may not say so yet: then the main list stays up for a moment.
    val open = target?.takeIf { it.isList && it.endedBy == null }
    // Finished or deleted (here or on the other phone): leave it for good, also if it's restored later.
    LaunchedEffect(target?.endedBy != null) { if (target?.endedBy != null) openId = null }

    // Keeps the scroll position and half-typed text of the list you came from.
    val states = rememberSaveableStateHolder()
    BackHandler(enabled = open != null) { openId = open?.parent }
    Column {
        if (open != null) OpenListHeader(open, listName) { openId = open.parent }
        states.SaveableStateProvider(open?.id ?: "main") { content(open) { openId = it } }
    }
}

@Composable
private fun OpenListHeader(item: Item, listName: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to ${item.trail.lastOrNull() ?: listName}") }
        Column(Modifier.weight(1f)) {
            Text(
                (listOf(listName) + item.trail).joinToString(" › "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.text,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Under an item that is a list: how far along it is, and a hint that it opens. */
@Composable
fun InsideCount(item: Item) {
    val color = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.List, null, Modifier.size(16.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text(insideCount(item), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall, color = color)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Open", Modifier.size(16.dp), tint = color)
    }
}

fun insideCount(item: Item): String = when {
    item.insideTotal == 0 -> "Empty list"
    item.insideOpen == 0 -> "All ${item.insideTotal} done"
    else -> "${item.insideDone} of ${item.insideTotal} done"
}

/** Asked before finishing a list that still has unfinished items inside. */
@Composable
fun FinishListDialog(item: Item, onDismiss: () -> Unit, onFinish: () -> Unit) {
    val left = if (item.insideOpen == 1) "1 item inside isn't" else "${item.insideOpen} items inside aren't"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Finish the whole list?") },
        text = { Text("$left done yet. “${item.text}” moves to Done with everything in it.") },
        confirmButton = { TextButton(onClick = onFinish) { Text("Finish") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
