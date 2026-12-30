@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.monticorethelion.importantthings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/*
 * Pieces that several screens share.
 */

/**
 * Current time, refreshed as each minute starts and when the app comes back to the front, so put-away items
 * reappear on time and a reminder that just rang isn't still listed as coming up.
 */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = System.currentTimeMillis()
        }
    }
    LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis()
        onPauseOrDispose { }
    }
    return now
}

@Composable
fun Subtle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.titleMedium)
}

@Composable
fun Dot(color: Color, size: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, top: Dp = 8.dp, gap: Dp = 8.dp, onPick: (T) -> Unit) {
    Row(Modifier.padding(top = top), horizontalArrangement = Arrangement.spacedBy(gap)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onPick(o) }, label = { Text(label(o)) })
        }
    }
}

/** A line in a [Menu]. Tapping it closes the menu, then does [action]. */
class MenuEntry(val label: String, val icon: ImageVector? = null, val enabled: Boolean = true, val action: () -> Unit = {})

/** A [button] with the menu it opens. */
@Composable
fun Menu(entries: List<MenuEntry>, button: @Composable (onOpen: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box { // so the menu opens at the button, not at the start of the row
        button { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            entries.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(entry.label) },
                    leadingIcon = entry.icon?.let { { Icon(it, null) } },
                    enabled = entry.enabled,
                    onClick = { open = false; entry.action() },
                )
            }
        }
    }
}

/** A dialog with text buttons. Without [confirm], the only one is [dismiss]. */
@Composable
fun SimpleDialog(
    title: String,
    onDismiss: () -> Unit,
    dismiss: String = "Cancel",
    confirm: String? = null,
    enabled: Boolean = true,
    onConfirm: () -> Unit = {},
    content: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = content,
        confirmButton = { if (confirm != null) TextButton(enabled = enabled, onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}

/** One of the things to pick in a [SimpleDialog]. */
@Composable
fun Choice(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.fillMaxWidth())
    }
}

/** Picks a day, [first] or later. */
@Composable
fun DayDialog(first: LocalDate, confirm: String, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    // The dialog can stay open past midnight, and the state keeps the first dates it gets.
    val firstUtc by rememberUpdatedState(first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    val state = rememberDatePickerState(
        initialSelectedDateMillis = firstUtc,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= firstUtc
        },
    )
    val picked = state.selectedDateMillis?.takeIf { it >= firstUtc }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = picked != null,
                onClick = { if (picked != null) onPick(Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate()) },
            ) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state) }
}

/** A scrolling page with settings. */
@Composable
fun SettingsPage(
    title: String,
    navigationIcon: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = TopAndSides,
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = navigationIcon,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = bottomBar,
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = 20.dp).fillMaxSize().verticalScroll(rememberScrollState()),
            content = content,
        )
    }
}
