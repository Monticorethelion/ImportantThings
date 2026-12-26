@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.monticorethelion.importantthings

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerLayoutType
import androidx.compose.material3.TimePickerSelectionMode
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import java.time.LocalTime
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

    /** A message that isn't worth losing an Undo for: skipped while one is showing. */
    fun note(text: String) {
        if (undos.isEmpty()) show(text)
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
    var step by rememberSaveable { mutableStateOf(BellStep.MENU) }
    var day by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    // Back after a while: don't offer "in an hour" from back then.
    LifecycleResumeEffect(Unit) {
        now = ZonedDateTime.now()
        onPauseOrDispose {}
    }
    val current = item.reminderFor(me, now.toInstant().toEpochMilli())
    val rang = TimedReminders.rangFor(context, item, me, now.toInstant().toEpochMilli())
    val watching = me in item.watchers

    /** [channel] is the kind of notification it will be, which may be blocked by itself. */
    fun confirm(text: String, channel: String = Notify.DIGEST_CHANNEL) {
        if (Notify.allowed(context, channel)) messages.show(text)
        else messages.show("Saved, but notifications are blocked on this phone", "Turn on") { Notify.openSettings(context) }
        onDismiss()
    }

    fun remind(at: ZonedDateTime) {
        // The choices were worked out when the dialog opened, which can be a while ago.
        if (!at.isAfter(ZonedDateTime.now())) {
            now = ZonedDateTime.now()
            messages.show("That time has already passed. Pick again.")
            return
        }
        val millis = at.toInstant().toEpochMilli()
        repo.setReminder(item.owner, item.id, me, Date(millis))
        confirm("Reminder set for ${formatDayTime(context, millis)}", Notify.TIMED_CHANNEL)
    }

    when (step) {
        BellStep.MENU -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("When should I remind you?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ItemName(item.text)
                    Subtle("Only your phone will ring. The item stays on the list.")
                    if (current != null) {
                        Choice("Cancel the reminder for ${formatDayTime(context, current)}") {
                            repo.setReminder(item.owner, item.id, me, null)
                            messages.undoable("Cancelled the reminder for", item.text) {
                                repo.setReminder(item.owner, item.id, me, Date(current))
                            }
                            onDismiss()
                        }
                    }
                    if (rang != null) {
                        Choice("Clear the reminder from ${formatDayTime(context, rang)}") {
                            repo.setReminder(item.owner, item.id, me, null)
                            messages.show("Reminder cleared")
                            onDismiss()
                        }
                    }
                    quickTimes(now).forEach { (label, at) ->
                        Choice("$label (${formatDayTime(context, at.toInstant().toEpochMilli())})") { remind(at) }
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
                        // Off until the schedule has loaded: we don't know yet if there is a check-in to join.
                        Choice("Include in my regular check-in", enabled = schedule != null) {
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
                initialSelectedDateMillis = utc(maxOf(day, today)),
                initialDisplayMode = dateMode(),
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= utc(today)
                },
            )
            val back = { step = BellStep.MENU }
            DatePickerDialog(
                onDismissRequest = back,
                confirmButton = {
                    TextButton(
                        enabled = state.selectedDateMillis != null,
                        onClick = {
                            day = Instant.ofEpochMilli(state.selectedDateMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
                            step = BellStep.TIME
                        },
                    ) { Text("Next") }
                },
                dismissButton = { TextButton(onClick = back) { Text("Back") } },
            ) { DatePicker(state, Modifier.verticalScroll(rememberScrollState())) }
        }

        BellStep.TIME -> {
            // The next full hour, or the last minute of today if that's already tomorrow.
            val start = remember {
                val soon = ZonedDateTime.now().plusHours(1)
                if (day.isBefore(soon.toLocalDate())) LocalTime.of(23, 59) else LocalTime.of(soon.hour, 0)
            }
            val state = rememberTimePickerState(start.hour, start.minute, DateFormat.is24HourFormat(context))
            val at = day.atTime(state.hour, state.minute).atZone(now.zone)
            val passed = !at.isAfter(now)
            TimeDialog(
                title = "What time?",
                state = state,
                error = passed,
                note = if (passed) "That time has already passed. Pick a later one." else formatDayTime(context, at.toInstant().toEpochMilli()),
                confirm = "Set reminder",
                enabled = !passed,
                dismiss = "Back",
                onDismiss = { step = BellStep.DATE },
                onConfirm = { remind(at) },
            )
        }

        BellStep.CHECK_IN -> {
            val base = schedule ?: Schedule()
            val state = rememberTimePickerState(base.hour, base.minute, DateFormat.is24HourFormat(context))
            TimeDialog(
                title = "When should I check in?",
                state = state,
                note = "Your check-ins are off. Pick a daily time to turn them on. " +
                    "You can change it to weekly or monthly under Reminders.",
                confirm = "Turn on",
                dismiss = "Back",
                onDismiss = { step = BellStep.MENU },
                onConfirm = {
                    repo.saveSchedule(me, base.copy(repeat = Repeat.DAILY, hour = state.hour, minute = state.minute))
                    repo.setWatching(item.owner, item.id, me, true)
                    confirm("Added to your daily check-in")
                },
            )
        }
    }
}

/** Which item a dialog is about. */
@Composable
fun ItemName(text: String) {
    Text(
        text,
        modifier = Modifier.padding(bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun Choice(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.fillMaxWidth())
    }
}

/** True if the window is too low for a clock face, e.g. a phone on its side. */
@Composable
fun isShortWindow(): Boolean = LocalConfiguration.current.screenHeightDp < 480

/** A calendar, or a date field where a month wouldn't fit. */
@Composable
fun dateMode(): DisplayMode = if (isShortWindow()) DisplayMode.Input else DisplayMode.Picker

/** Whether a whole clock face fits in a dialog: about 610 dp of height, and more with larger text. */
@Composable
private fun clockFits(): Boolean =
    LocalConfiguration.current.run { screenHeightDp >= 440 + 170 * fontScale }

/** A clock face, or two number fields where that wouldn't fit. [onHourMissing] says if the hour field has no hour in it. */
@Composable
private fun ClockPicker(state: TimePickerState, onHourMissing: (Boolean) -> Unit) {
    if (clockFits()) {
        TimePicker(state, layoutType = TimePickerLayoutType.Vertical)
    } else {
        TimeInput(remember(state) { TypedTime(state, onHourMissing) })
        // The clock face always has an hour, and new fields start with one.
        DisposableEffect(state) { onDispose { onHourMissing(false) } }
    }
}

/**
 * Lets [TimeInput] type an hour without changing AM or PM: it passes on the bare number, which
 * [state] would take for a time on the 24-hour clock. An emptied field arrives as 0, which only
 * the 24-hour clock has.
 */
private class TypedTime(
    private val state: TimePickerState,
    private val onHourMissing: (Boolean) -> Unit,
) : TimePickerState by state {
    override var hour: Int
        get() = state.hour
        set(value) {
            val missing = !is24hour && value == 0
            onHourMissing(missing)
            if (!missing) state.hour = if (is24hour) value else value % 12 + if (isAfternoon) 12 else 0
        }
}

@Composable
fun TimeDialog(
    title: String,
    state: TimePickerState,
    confirm: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    note: String? = null,
    /** Shows [note] as a problem, and reads it out when it appears. */
    error: Boolean = false,
    enabled: Boolean = true,
    dismiss: String = "Cancel",
) {
    var hourMissing by remember { mutableStateOf(false) }
    // In the minutes, the hour field shows the hour that will be saved.
    val complete = !hourMissing || state.selection == TimePickerSelectionMode.Minute
    AlertDialog(
        onDismissRequest = onDismiss,
        // Android's usual dialog width squeezes the clock and the number fields a little.
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                note?.let {
                    Text(
                        it,
                        modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (error) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                }
                ClockPicker(state) { hourMissing = it }
            }
        },
        confirmButton = { TextButton(enabled = enabled && complete, onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}
