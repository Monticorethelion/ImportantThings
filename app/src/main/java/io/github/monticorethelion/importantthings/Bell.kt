@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.monticorethelion.importantthings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Date

/**
 * The messages at the bottom of the screen. A new one replaces the old one, and
 * they belong to the main screen, so switching tabs doesn't take Undo away.
 */
class Messages(val host: SnackbarHostState, private val scope: CoroutineScope) {
    private var job: Job? = null
    private var undos: List<Undoable> = emptyList()

    private class Undoable(val verb: String, val detail: String, val undo: () -> Unit)

    fun show(text: String, action: String? = null, onAction: () -> Unit = {}) {
        undos = emptyList()
        display(text, action, onAction)
    }

    /**
     * Something that can be taken back, e.g. [verb] "Deleted". Doing more while Undo
     * is showing adds to it, so one tap takes them all back, latest first.
     * [detail] follows the item's text, e.g. " until Fri, Dec 25", and stays if it's true of all of them.
     */
    fun undoable(verb: String, text: String, detail: String = "", undo: () -> Unit) {
        val all = undos + Undoable(verb, detail, undo)
        undos = all
        val message = when {
            all.size == 1 -> "$verb \"${if (text.length > 60) text.take(59).trimEnd() + "…" else text}\"$detail"
            all.all { it.verb == verb } -> "$verb ${all.size} items" + if (all.all { it.detail == detail }) detail else ""
            else -> "Changed ${all.size} items"
        }
        display(message, "Undo") { all.asReversed().forEach { it.undo() } }
    }

    private fun display(text: String, action: String?, onAction: () -> Unit) {
        job?.cancel()
        job = scope.launch {
            val result = host.showSnackbar(
                text,
                actionLabel = action,
                withDismissAction = action != null,
                duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            undos = emptyList()
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

/** The bell's quick choices, all later than [now]. */
fun quickTimes(now: ZonedDateTime): List<Pair<String, ZonedDateTime>> = buildList {
    add("In an hour" to now.plusHours(1).truncatedTo(ChronoUnit.MINUTES))
    val evening = now.toLocalDate().atTime(18, 0).atZone(now.zone)
    if (now.plusHours(1).isBefore(evening)) add("This evening" to evening)
    add("Tomorrow morning" to now.toLocalDate().plusDays(1).atTime(9, 0).atZone(now.zone))
}

private enum class BellStep { MENU, DATE, TIME, CHECK_IN }

/**
 * What tapping a bell opens: "When should I remind you?". Either a one-time
 * reminder on this person's phone, or the regular rotating check-in. If the
 * check-in has no schedule yet ([schedule] is Off), it asks for a time first.
 */
@Composable
fun BellDialog(
    item: Item,
    me: String,
    schedule: Schedule?,
    repo: Repo,
    messages: Messages,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(BellStep.MENU) }
    var day by remember { mutableStateOf(LocalDate.now()) }
    val now = ZonedDateTime.now()
    val current = item.reminderFor(me, now.toInstant().toEpochMilli())
    val rang = TimedReminders.rangFor(context, item, me, now.toInstant().toEpochMilli())
    val watching = me in item.watchers

    fun confirm(text: String) {
        if (Notify.allowed(context)) messages.show(text)
        else messages.show("Saved, but notifications are blocked on this phone", "Turn on") { Notify.openSettings(context) }
        onDismiss()
    }

    fun remind(at: ZonedDateTime) {
        val millis = at.toInstant().toEpochMilli()
        repo.setReminder(item.owner, item.id, me, Date(millis))
        confirm("Reminder set for ${formatDayTime(millis)}")
    }

    when (step) {
        BellStep.MENU -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("When should I remind you?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Only your phone will ring. The item stays on the list.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (current != null) {
                        Choice("Cancel the reminder for ${formatDayTime(current)}") {
                            repo.setReminder(item.owner, item.id, me, null)
                            messages.undoable("Cancelled the reminder for", item.text) {
                                repo.setReminder(item.owner, item.id, me, Date(current))
                            }
                            onDismiss()
                        }
                    }
                    if (rang != null) {
                        Choice("Clear the reminder from ${formatDayTime(rang)}") {
                            repo.setReminder(item.owner, item.id, me, null)
                            messages.show("Reminder cleared")
                            onDismiss()
                        }
                    }
                    quickTimes(now).forEach { (label, at) ->
                        Choice("$label (${formatDayTime(at.toInstant().toEpochMilli())})") { remind(at) }
                    }
                    Choice("Pick a date and time…") { step = BellStep.DATE }
                    if (watching) {
                        Choice("Remove from my regular check-in") {
                            repo.setWatching(item.owner, item.id, me, false)
                            messages.undoable("Took", item.text, " out of your check-in") {
                                repo.setWatching(item.owner, item.id, me, true)
                            }
                            onDismiss()
                        }
                    } else {
                        Choice("Include in my regular check-in") {
                            if (schedule?.repeat == Repeat.OFF) {
                                step = BellStep.CHECK_IN
                            } else {
                                repo.setWatching(item.owner, item.id, me, true)
                                confirm("Added to your check-in")
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        )

        BellStep.DATE -> {
            val today = LocalDate.now()
            fun utc(d: LocalDate) = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val state = rememberDatePickerState(
                initialSelectedDateMillis = utc(today),
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= utc(today)
                },
            )
            DatePickerDialog(
                onDismissRequest = onDismiss,
                confirmButton = {
                    TextButton(
                        enabled = state.selectedDateMillis != null,
                        onClick = {
                            day = Instant.ofEpochMilli(state.selectedDateMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
                            step = BellStep.TIME
                        },
                    ) { Text("Next") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
            ) { DatePicker(state) }
        }

        BellStep.TIME -> {
            val start = remember { ZonedDateTime.now().plusHours(1) }
            val state = rememberTimePickerState(start.hour, 0, false)
            val at = day.atTime(state.hour, state.minute).atZone(now.zone)
            val passed = !at.isAfter(now)
            TimeDialog(
                title = "What time?",
                note = if (passed) "That time has already passed." else formatDayTime(at.toInstant().toEpochMilli()),
                confirm = "Set reminder",
                enabled = !passed,
                onDismiss = onDismiss,
                // Checked again: the time may have passed while the dialog was open.
                onConfirm = { if (at.isAfter(ZonedDateTime.now())) remind(at) },
            ) { TimePicker(state) }
        }

        BellStep.CHECK_IN -> {
            val base = schedule ?: Schedule()
            val state = rememberTimePickerState(base.hour, base.minute, false)
            TimeDialog(
                title = "When should I check in?",
                note = "Your check-ins are off. Pick a daily time to turn them on. " +
                    "You can change it to weekly or monthly under Reminders.",
                confirm = "Turn on",
                enabled = true,
                onDismiss = onDismiss,
                onConfirm = {
                    repo.saveSchedule(me, base.copy(repeat = Repeat.DAILY, hour = state.hour, minute = state.minute))
                    repo.setWatching(item.owner, item.id, me, true)
                    confirm("Added to your daily check-in")
                },
            ) { TimePicker(state) }
        }
    }
}

@Composable
private fun Choice(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun TimeDialog(
    title: String,
    note: String,
    confirm: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    picker: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(note, style = MaterialTheme.typography.bodyMedium)
                picker()
            }
        },
        confirmButton = { TextButton(enabled = enabled, onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
