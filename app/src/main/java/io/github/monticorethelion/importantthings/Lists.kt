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
import androidx.compose.ui.text.style.TextDecoration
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
import java.time.format.DateTimeFormatter
import java.util.Date

@Composable
fun MainScreen(repo: Repo, me: String, partner: String?, myName: String, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val partnerName by remember(partner) { partner?.let { repo.nameFlow(it) } ?: flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }

    // Save my display name so the other phone can label my tab.
    LaunchedEffect(me, myName) { repo.saveProfile(me, myName) }

    // Keep "put away" reminders for my own list scheduled on this phone.
    LaunchedEffect(me) {
        repo.itemsFlow(me).collect { if (it.error == null) Reminders.sync(context, it.items) }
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
            PrimaryTabRow(selectedTabIndex = if (partner == null) 0 else tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("$myName (me)") })
                if (partner != null) {
                    Tab(
                        selected = tab == 1, onClick = { tab = 1 },
                        text = { Text(partnerName ?: partner.substringBefore("@")) },
                    )
                }
            }
            val owner = if (tab == 1 && partner != null) partner else me
            ListScreen(owner = owner, me = me, repo = repo, snackbar = snackbar)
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

@Composable
private fun ListScreen(owner: String, me: String, repo: Repo, snackbar: SnackbarHostState) {
    val state by remember(owner) { repo.itemsFlow(owner) }
        .collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()

    // Re-check every minute so put-away items reappear on time while the app is open.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    val all = state?.items.orEmpty()
    val active = all.filter { !it.done && !it.isPutAway(now) }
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

    fun deleteWithUndo(item: Item) {
        repo.delete(owner, item.id)
        scope.launch {
            val result = snackbar.showSnackbar("Deleted \"${item.text}\"", actionLabel = "Undo")
            if (result == SnackbarResult.ActionPerformed) repo.restore(owner, item)
        }
    }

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
                val order = (all.maxOfOrNull { it.order } ?: 0.0) + 1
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
        if (state != null && ordered.isEmpty() && state?.error == null) {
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
                Surface(tonalElevation = if (isDragging) 6.dp else 0.dp, shadowElevation = if (isDragging) 6.dp else 0.dp) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = false, onCheckedChange = { repo.setDone(owner, item.id, true) })
                        Text(
                            item.text,
                            modifier = Modifier.weight(1f).clickable { editing = item }.padding(vertical = 12.dp),
                        )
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
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.text)
                            Text(
                                "Back ${formatDate(item.putAwayUntil!!.toDate())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { repo.putAway(owner, item.id, null) }) { Text("Bring back") }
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
                        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = true, onCheckedChange = { repo.setDone(owner, item.id, false) })
                        Text(
                            item.text,
                            modifier = Modifier.weight(1f),
                            textDecoration = TextDecoration.LineThrough,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
            repo.putAway(owner, item.id, until)
            puttingAway = null
            scope.launch { snackbar.showSnackbar("Put away until ${formatDate(until)}") }
        }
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
            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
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
                Text(
                    "It's hidden until then, and you'll get a reminder that morning.",
                    style = MaterialTheme.typography.bodySmall,
                )
                choices.forEach { (label, day) ->
                    TextButton(onClick = { onPick(morningOf(day)) }, modifier = Modifier.fillMaxWidth()) {
                        Text("$label (${formatDate(morningOf(day))})", modifier = Modifier.fillMaxWidth())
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

private val dateFormat = DateTimeFormatter.ofPattern("EEE, MMM d")

private fun formatDate(date: Date): String =
    date.toInstant().atZone(ZoneId.systemDefault()).format(dateFormat)
