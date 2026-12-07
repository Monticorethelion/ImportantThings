@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.monticorethelion.importantthings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date

private const val TAB_ME = "me"
private const val TAB_PARTNER = "partner"
private const val TAB_TOP = "top"

@Composable
fun MainScreen(repo: Repo, me: String, partner: String?, myName: String, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val snackbar = remember { SnackbarHostState() }

    val myState by remember(me) { repo.itemsFlow(me) }.collectAsStateWithLifecycle(initialValue = null)
    val partnerState by remember(partner) { partner?.let { repo.itemsFlow(it) } ?: flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    val myProfile by remember(me) { repo.profileFlow(me) }.collectAsStateWithLifecycle(initialValue = null)
    val partnerProfile by remember(partner) { partner?.let { repo.profileFlow(it) } ?: flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    val partnerName = partnerProfile?.name ?: partner?.substringBefore("@") ?: ""
    val nameOf: (String) -> String = { email ->
        when (email) {
            me -> myName
            partner -> partnerName
            else -> email.substringBefore("@")
        }
    }

    var tab by rememberSaveable { mutableStateOf(TAB_ME) }
    var menuOpen by remember { mutableStateOf(false) }

    // A tap on the reminder notification opens the Reminders tab.
    LaunchedEffect(activity?.requestedTab) {
        activity?.let { a -> a.requestedTab?.let { tab = it; a.requestedTab = null } }
    }

    // Save my display name so the other phone can label my tab.
    LaunchedEffect(me, myName) { repo.saveProfile(me, myName) }
    LaunchedEffect(Unit) { RefreshWorker.start(context) }
    LaunchedEffect(myState) { myState?.takeIf { it.error == null }?.let { PutAwayAlerts.sync(context, it.items) } }
    LaunchedEffect(myProfile?.schedule) { myProfile?.let { Digest.sync(context, it.schedule) } }
    LaunchedEffect(myState, partnerState, partnerName) {
        val mine = myState?.takeIf { it.error == null } ?: return@LaunchedEffect
        val sections = buildList {
            add(WidgetSection(myName, mine.items))
            partnerState?.takeIf { it.error == null }?.let { add(WidgetSection(partnerName, it.items)) }
        }
        runCatching { QuickViewWidget.update(context, sections) }
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    var checkUpdates by remember { mutableLongStateOf(0L) }
    var update by remember { mutableStateOf<Updater.Release?>(null) }
    LaunchedEffect(checkUpdates) {
        update = runCatching { Updater.newerRelease(BuildConfig.VERSION_NAME) }.getOrNull()
        if (checkUpdates > 0 && update == null) snackbar.showSnackbar("You have the latest version")
    }

    val tabs = buildList {
        add(TAB_ME to myName)
        if (partner != null) add(TAB_PARTNER to partnerName)
        add(TAB_TOP to "Top")
        add(MainActivity.TAB_REMINDERS to "Reminders")
    }
    val selected = tabs.indexOfFirst { it.first == tab }.coerceAtLeast(0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Important Things") },
                actions = {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Check for updates") },
                            onClick = { menuOpen = false; checkUpdates = System.currentTimeMillis() },
                        )
                        DropdownMenuItem(
                            text = { Text("Sign out ($me)") },
                            onClick = { menuOpen = false; onSignOut() },
                        )
                        DropdownMenuItem(
                            text = { Text("Version ${BuildConfig.VERSION_NAME}") },
                            enabled = false,
                            onClick = {},
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            update?.let { UpdateBanner(it) }
            PrimaryTabRow(selectedTabIndex = selected) {
                tabs.forEach { (id, label) ->
                    Tab(
                        selected = tab == id,
                        onClick = { tab = id },
                        text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
            when (tabs[selected].first) {
                TAB_ME -> ListScreen(me, myState, me, nameOf, repo, snackbar)
                TAB_PARTNER -> ListScreen(partner!!, partnerState, me, nameOf, repo, snackbar)
                TAB_TOP -> OverviewScreen(
                    sections = listOfNotNull(
                        Triple(TAB_ME, myName, myState),
                        partner?.let { Triple(TAB_PARTNER, partnerName, partnerState) },
                    ),
                    onOpen = { tab = it },
                )
                else -> RemindersScreen(
                    me = me,
                    partner = partner,
                    lists = listOfNotNull(myState, partnerState),
                    schedule = myProfile?.schedule ?: Schedule(),
                    onSchedule = { repo.saveSchedule(me, it) },
                    nameOf = nameOf,
                    repo = repo,
                )
            }
        }
    }
}

@Composable
private fun UpdateBanner(release: Updater.Release) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    Card(
        Modifier.fillMaxWidth().padding(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Update available: ${release.version}", fontWeight = FontWeight.Bold)
                Text(status ?: "Tap Update to install it.", style = MaterialTheme.typography.bodySmall)
            }
            Button(
                enabled = status == null || status!!.startsWith("Allow") || status!!.startsWith("Download failed"),
                onClick = {
                    if (!Updater.canInstall(context)) {
                        status = "Allow installs from this app, then come back and tap Update again."
                        Updater.openInstallPermission(context)
                        return@Button
                    }
                    scope.launch {
                        status = "Downloading…"
                        try {
                            val apk = Updater.download(context, release.apkUrl) { status = "Downloading $it%" }
                            status = "Opening installer…"
                            Updater.install(context, apk)
                            status = null
                        } catch (e: Exception) {
                            status = "Download failed: ${e.message}"
                        }
                    }
                },
            ) { Text("Update") }
        }
    }
}

/** Current time, refreshed every minute so put-away items reappear on time. */
@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
private fun Subtle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun BellButton(watching: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        if (watching) {
            Icon(Icons.Filled.Notifications, "Remove from my reminders", tint = MaterialTheme.colorScheme.primary)
        } else {
            Icon(Icons.Outlined.Notifications, "Include in my reminders")
        }
    }
}

@Composable
private fun ListScreen(
    owner: String,
    state: ListState?,
    me: String,
    nameOf: (String) -> String,
    repo: Repo,
    snackbar: SnackbarHostState,
) {
    val scope = rememberCoroutineScope()
    val now = rememberNow()

    val all = state?.items.orEmpty().filter { !it.deleted }
    val active = all.filter { it.isActive(now) }
    val away = all.filter { it.isPutAway(now) }.sortedBy { it.putAwayUntil }
    val done = all.filter { it.done }.sortedByDescending { it.doneAt }

    // Local copy so dragging feels instant; saved to Firestore when the drag ends.
    var ordered by remember(owner) { mutableStateOf(active) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (!dragging) ordered = active }

    var showAway by rememberSaveable { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Item?>(null) }
    var puttingAway by remember { mutableStateOf<Item?>(null) }

    fun byWho(email: String?) = when {
        email.isNullOrBlank() -> ""
        email == me -> " by you"
        else -> " by ${nameOf(email)}"
    }

    fun deleteWithUndo(item: Item) {
        repo.delete(owner, item.id, me)
        scope.launch {
            val result = snackbar.showSnackbar("Deleted \"${item.text}\"", actionLabel = "Undo")
            if (result == SnackbarResult.ActionPerformed) repo.undelete(owner, item.id)
        }
    }

    fun toggleBell(item: Item) {
        val watching = me !in item.watchers
        repo.setWatching(owner, item.id, me, watching)
        if (watching) scope.launch { snackbar.showSnackbar("Added to your reminders") }
    }

    /** Who else has belled it, e.g. "In Monti's reminders". */
    fun othersWatching(item: Item): String? =
        item.watchers.filter { it != me }.takeIf { it.isNotEmpty() }
            ?.joinToString(" and ") { nameOf(it) + "'s" }?.let { "In $it reminders" }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val f = ordered.indexOfFirst { it.id == from.key }
        val t = ordered.indexOfFirst { it.id == to.key }
        if (f >= 0 && t >= 0) ordered = ordered.toMutableList().apply { add(t, removeAt(f)) }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item(key = "add") {
            AddRow { text ->
                val order = (state?.items?.maxOfOrNull { it.order } ?: 0.0) + 1
                repo.add(owner, text, me, order)
            }
        }
        state?.error?.let { err ->
            item(key = "error") {
                Text(
                    "Couldn't load this list: $err",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        if (state != null && ordered.isEmpty() && state.error == null) {
            item(key = "empty") {
                Text(
                    "Nothing here right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        items(ordered, key = { it.id }) { item ->
            ReorderableItem(reorderState, key = item.id) { isDragging ->
                Surface(
                    tonalElevation = if (isDragging) 6.dp else 0.dp,
                    shadowElevation = if (isDragging) 6.dp else 0.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = false, onCheckedChange = { repo.setDone(owner, item.id, true, me) })
                        Column(
                            Modifier.weight(1f).clickable { editing = item }.padding(vertical = 12.dp),
                        ) {
                            Text(item.text)
                            othersWatching(item)?.let { Subtle(it) }
                        }
                        BellButton(me in item.watchers) { toggleBell(item) }
                        ItemMenu(
                            onPutAway = { puttingAway = item },
                            onDelete = { deleteWithUndo(item) },
                        )
                        IconButton(
                            onClick = {},
                            modifier = Modifier.draggableHandle(
                                onDragStarted = { dragging = true },
                                onDragStopped = {
                                    dragging = false
                                    repo.reorder(owner, ordered.map { it.id })
                                },
                            ),
                        ) { Icon(Icons.Default.Menu, "Drag to reorder") }
                    }
                }
            }
        }

        if (away.isNotEmpty()) {
            item(key = "away-header") {
                SectionHeader("Put away (${away.size})", showAway) { showAway = !showAway }
            }
            if (showAway) {
                items(away, key = { "away-" + it.id }) { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.text)
                            Subtle(
                                "Put away ${formatDay(item.putAwayAt)}${byWho(item.putAwayBy)} · " +
                                    "back ${formatDay(item.putAwayUntil)}"
                            )
                        }
                        TextButton(onClick = { repo.bringBack(owner, item.id) }) { Text("Bring back") }
                        BellButton(me in item.watchers) { toggleBell(item) }
                        IconButton(onClick = { deleteWithUndo(item) }) { Icon(Icons.Default.Delete, "Delete") }
                    }
                }
            }
        }

        if (done.isNotEmpty()) {
            item(key = "done-header") {
                SectionHeader("Done (${done.size})", showDone) { showDone = !showDone }
            }
            if (showDone) {
                items(done, key = { "done-" + it.id }) { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = true, onCheckedChange = { repo.setDone(owner, item.id, false, me) })
                        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                            Text(
                                item.text,
                                textDecoration = TextDecoration.LineThrough,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Subtle("Completed ${formatDay(item.doneAt)}${byWho(item.doneBy)}")
                        }
                        IconButton(onClick = { deleteWithUndo(item) }) { Icon(Icons.Default.Delete, "Delete") }
                    }
                }
            }
        }
    }

    editing?.let { item ->
        EditDialog(item.text, onDismiss = { editing = null }) {
            repo.setText(owner, item.id, it)
            editing = null
        }
    }
    puttingAway?.let { item ->
        PutAwayDialog(onDismiss = { puttingAway = null }) { until ->
            repo.putAway(owner, item.id, until, me)
            puttingAway = null
            scope.launch { snackbar.showSnackbar("Put away until ${formatDay(until)}") }
        }
    }
}

@Composable
private fun OverviewScreen(sections: List<Triple<String, String, ListState?>>, onOpen: (String) -> Unit) {
    val now = rememberNow()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
        items(sections, key = { it.first }) { (tab, name, state) ->
            val items = state?.items.orEmpty().filter { !it.deleted }
            val active = items.filter { it.isActive(now) }.sortedBy { it.order }
            val away = items.count { it.isPutAway(now) }
            Card(Modifier.fillMaxWidth().padding(bottom = 12.dp).clickable { onOpen(tab) }) {
                Column(Modifier.padding(16.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.padding(top = 4.dp))
                    if (state == null) Subtle("Loading…")
                    else if (active.isEmpty()) Subtle("Nothing right now")
                    active.take(5).forEachIndexed { i, item ->
                        Text("${i + 1}. ${item.text}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val extra = listOfNotNull(
                        (active.size - 5).takeIf { it > 0 }?.let { "+$it more" },
                        away.takeIf { it > 0 }?.let { "$it put away" },
                    )
                    if (extra.isNotEmpty()) Subtle(extra.joinToString(" · "))
                }
            }
        }
        item {
            Subtle("Tip: add the Important Things widget to your home screen to see this at a glance.")
        }
    }
}

@Composable
private fun RemindersScreen(
    me: String,
    partner: String?,
    lists: List<ListState>,
    schedule: Schedule,
    onSchedule: (Schedule) -> Unit,
    nameOf: (String) -> String,
    repo: Repo,
) {
    val now = rememberNow()
    val all = lists.flatMap { it.items }
    val listsByOwner = all.groupBy { it.owner }
    val mine = all.filter { me in it.watchers }
    val theirs = partner?.let { p -> all.filter { p in it.watchers } }.orEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
        item(key = "schedule") { ScheduleCard(schedule, onSchedule) }
        item(key = "mine-header") {
            Text(
                "Your reminders",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
            )
        }
        if (mine.isEmpty()) {
            item(key = "mine-empty") {
                Subtle("Tap the bell on any item, on either list, to include it in your reminders.")
            }
        }
        items(mine, key = { "mine-" + it.owner + it.id }) { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.text,
                        textDecoration = if (item.deleted || item.done) TextDecoration.LineThrough else null,
                    )
                    Subtle(statusLine(item, now, me, nameOf, positionOf(item, listsByOwner[item.owner].orEmpty(), now)))
                }
                BellButton(true) { repo.setWatching(item.owner, item.id, me, false) }
            }
        }
        if (partner != null && theirs.isNotEmpty()) {
            item(key = "theirs-header") {
                Text(
                    "${nameOf(partner)}'s reminders",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                )
            }
            items(theirs, key = { "theirs-" + it.owner + it.id }) { item ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(item.text)
                    Subtle(statusLine(item, now, me, nameOf, positionOf(item, listsByOwner[item.owner].orEmpty(), now)))
                }
            }
        }
    }
}

@Composable
private fun ScheduleCard(schedule: Schedule, onSchedule: (Schedule) -> Unit) {
    val context = LocalContext.current
    var pickTime by remember { mutableStateOf(false) }
    var dayMenu by remember { mutableStateOf(false) }
    val time = java.time.LocalTime.of(schedule.hour, schedule.minute)
    val timeText = time.format(java.time.format.DateTimeFormatter.ofPattern("h:mm a"))
    val weekdays = java.time.DayOfWeek.entries

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Reminder schedule", style = MaterialTheme.typography.titleMedium)
            Subtle("One notification listing the items you belled and what has happened to them.")
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Repeat.entries.forEach { r ->
                    androidx.compose.material3.FilterChip(
                        selected = schedule.repeat == r,
                        onClick = { onSchedule(schedule.copy(repeat = r)) },
                        label = { Text(r.label) },
                    )
                }
            }
            if (schedule.repeat != Repeat.OFF) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (schedule.repeat) {
                        Repeat.WEEKLY -> {
                            Text("Every")
                            Column {
                                TextButton(onClick = { dayMenu = true }) {
                                    Text(weekdays[schedule.dayOfWeek - 1].getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()))
                                }
                                DropdownMenu(expanded = dayMenu, onDismissRequest = { dayMenu = false }) {
                                    weekdays.forEach { d ->
                                        DropdownMenuItem(
                                            text = { Text(d.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())) },
                                            onClick = { dayMenu = false; onSchedule(schedule.copy(dayOfWeek = d.value)) },
                                        )
                                    }
                                }
                            }
                        }
                        Repeat.MONTHLY -> {
                            Text("On day")
                            Column {
                                TextButton(onClick = { dayMenu = true }) { Text("${schedule.dayOfMonth}") }
                                DropdownMenu(expanded = dayMenu, onDismissRequest = { dayMenu = false }) {
                                    (1..31).forEach { d ->
                                        DropdownMenuItem(
                                            text = { Text("$d") },
                                            onClick = { dayMenu = false; onSchedule(schedule.copy(dayOfMonth = d)) },
                                        )
                                    }
                                }
                            }
                        }
                        else -> Text("Every day")
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("at")
                    TextButton(onClick = { pickTime = true }) { Text(timeText) }
                }
                schedule.nextAfter(java.time.ZonedDateTime.now())?.let { next ->
                    Subtle("Next: ${formatDay(Date.from(next.toInstant()))} at $timeText")
                }
                TextButton(onClick = { DigestPreview.sendNow(context) }) { Text("Send me one now") }
            }
        }
    }

    if (pickTime) {
        val state = androidx.compose.material3.rememberTimePickerState(schedule.hour, schedule.minute, false)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text("Reminder time") },
            text = { androidx.compose.material3.TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    pickTime = false
                    onSchedule(schedule.copy(hour = state.hour, minute = state.minute))
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AddRow(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        val t = text.trim()
        if (t.isNotEmpty()) onAdd(t)
        text = ""
    }
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("Add something important") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = submit, enabled = text.isNotBlank()) { Icon(Icons.Default.Add, "Add") }
    }
}

@Composable
private fun ItemMenu(onPutAway: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, "More") }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        DropdownMenuItem(text = { Text("Put away…") }, onClick = { open = false; onPutAway() })
        DropdownMenuItem(text = { Text("Delete") }, onClick = { open = false; onDelete() })
    }
}

@Composable
private fun SectionHeader(title: String, expanded: Boolean, onToggle: () -> Unit) {
    Column {
        HorizontalDivider(Modifier.padding(top = 8.dp))
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(if (expanded) "Hide" else "Show", color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun EditDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit") },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }) },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onSave(text.trim()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Put-away times are 9 AM local on the chosen day. */
private fun morningOf(date: LocalDate): Date =
    Date.from(date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant())

@Composable
private fun PutAwayDialog(onDismiss: () -> Unit, onPick: (Date) -> Unit) {
    var pickDate by remember { mutableStateOf(false) }
    val today = LocalDate.now()

    if (pickDate) {
        val todayUtc = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis > todayUtc
            },
        )
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        val day = Instant.ofEpochMilli(pickerState.selectedDateMillis!!)
                            .atZone(ZoneOffset.UTC).toLocalDate()
                        onPick(morningOf(day))
                    },
                ) { Text("Put away") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        ) { DatePicker(pickerState) }
        return
    }

    val choices = listOf(
        "Tomorrow" to today.plusDays(1),
        "In 3 days" to today.plusDays(3),
        "In a week" to today.plusWeeks(1),
        "In 2 weeks" to today.plusWeeks(2),
        "In a month" to today.plusMonths(1),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Put away until…") },
        text = {
            Column {
                Subtle("It's hidden until then, and the list's owner gets a notification that morning.")
                choices.forEach { (label, day) ->
                    TextButton(onClick = { onPick(morningOf(day)) }, modifier = Modifier.fillMaxWidth()) {
                        Text("$label (${formatDay(morningOf(day))})", modifier = Modifier.fillMaxWidth())
                    }
                }
                TextButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Pick a date…", modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
