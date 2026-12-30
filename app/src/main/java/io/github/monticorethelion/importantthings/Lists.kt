@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.monticorethelion.importantthings

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
    val scope = rememberCoroutineScope()
    val messages = remember { Messages(SnackbarHostState(), scope) }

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
    var openItem by rememberSaveable { mutableStateOf<String?>(null) } // the item to scroll to on the list being opened
    var menuOpen by remember { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val myColor = myProfile?.color
    val partnerColor = partnerProfile?.color

    // After jumping from Reminders to an item, Back returns to Reminders.
    var jumped by rememberSaveable { mutableStateOf(false) }
    BackHandler(jumped) {
        jumped = false
        tab = MainActivity.TAB_REMINDERS
    }

    // A tap on a notification or a widget list opens its tab, also if Settings was open.
    LaunchedEffect(activity?.requestedTab, activity?.editing) {
        activity?.takeIf { !it.editing }?.let { a -> a.requestedTab?.let { tab = it; jumped = false; showSettings = false; a.requestedTab = null } }
    }

    // Save my display name so the other phone can label my tab.
    LaunchedEffect(me, myName) { repo.saveProfile(me, myName) }
    LaunchedEffect(Unit) { RefreshWorker.start(context) }
    LaunchedEffect(myState) { myState?.takeIf { it.error == null }?.let { PutAwayAlerts.sync(context, it.items) } }
    LaunchedEffect(myState, partnerState) {
        // Only with both lists loaded: a reminder on a missing list would be cancelled.
        val lists = listOfNotNull(myState, partnerState)
        if (lists.size == (if (partner == null) 1 else 2) && lists.all { it.error == null }) {
            TimedReminders.sync(context, lists.flatMap { it.items }, me)
        }
    }
    LaunchedEffect(myProfile?.schedule) { myProfile?.let { Digest.sync(context, it.schedule) } }
    LaunchedEffect(myState, partnerState, partnerName, myProfile?.color, partnerProfile?.color) {
        val mine = myState?.takeIf { it.error == null } ?: return@LaunchedEffect
        val sections = buildList {
            add(WidgetSection(LIST_ME, myName, myProfile?.color, mine.items))
            partnerState?.takeIf { it.error == null }?.let {
                add(WidgetSection(LIST_PARTNER, partnerName, partnerProfile?.color, it.items))
            }
        }
        val partnerMissing = partner != null && sections.none { it.key == LIST_PARTNER }
        runCatching { ListsWidget.update(context, sections, keepPartner = partnerMissing) }
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val owner = LocalActivity.current as androidx.activity.ComponentActivity
    var updateLater by remember { androidx.lifecycle.ViewModelProvider(owner)[UpdateLater::class.java].version }
    var checkUpdates by remember { mutableLongStateOf(0L) }
    var update by remember { mutableStateOf<Updater.Release?>(null) }
    LaunchedEffect(checkUpdates) {
        val result = runCatching { Updater.newerRelease(BuildConfig.VERSION_NAME) }
        if (result.isSuccess) update = result.getOrNull()
        if (checkUpdates > 0) {
            if (result.isFailure) messages.show("Couldn't check for updates. Are you online?")
            else if (update == null) messages.show("You have the latest version")
        }
    }

    val tabs = buildList {
        add(TAB_ME to myName)
        if (partner != null) add(TAB_PARTNER to partnerName)
        add(TAB_TOP to "Top")
        add(MainActivity.TAB_REMINDERS to "Reminders")
    }
    val selected = tabs.indexOfFirst { it.first == tab }.coerceAtLeast(0)

    // "What's changed": what the other person did since you last tapped Got it.
    var changesSeen by remember { mutableStateOf(ChangesSeen.get(context)) }
    val changesNow = rememberNow()
    val changes = remember(myState, partnerState, changesSeen, changesNow, partnerName) {
        val all = listOfNotNull(myState, partnerState).filter { it.error == null }.flatMap { it.items }
        // Not changesNow alone: it can be a minute old, and would hide what just came in.
        changesSince(all, changesSeen, maxOf(changesNow, System.currentTimeMillis()), me, nameOf)
    }
    // Keeps each tab's half-typed text and scroll position while you're on another one.
    val tabStates = rememberSaveableStateHolder()

    if (showSettings) {
        BackHandler { showSettings = false }
        AccentTheme(myColor) {
            SettingsScreen(
                myColor = myColor,
                onColor = { repo.saveColor(me, it) },
                onBack = { showSettings = false },
            )
        }
        return
    }

    val accent = if (tabs[selected].first == TAB_PARTNER) partnerColor else myColor
    AccentTheme(accent) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = TopAndSides,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Important Things",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    actions = {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { menuOpen = false; showSettings = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Check for updates") },
                                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                onClick = { menuOpen = false; updateLater = null; checkUpdates = System.currentTimeMillis() },
                            )
                            DropdownMenuItem(
                                text = { Text("Sign out") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, null) },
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
            snackbarHost = { SnackbarHost(messages.host, Modifier.navigationBarsPadding().imePadding()) },
        ) { padding ->
            Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                update?.takeIf { it.version != updateLater }?.let { UpdateBanner(it, onLater = { updateLater = it.version }) }
                ChangesCard(changes) {
                    // Up to the newest one shown, so a change you haven't seen yet still appears.
                    changes.maxOfOrNull { it.at }?.let { ChangesSeen.set(context, it) }
                    changesSeen = ChangesSeen.get(context)
                }
                PrimaryTabRow(
                    selectedTabIndex = selected,
                    containerColor = MaterialTheme.colorScheme.background,
                ) {
                    tabs.forEach { (id, label) ->
                        val tabColor = when (id) {
                            TAB_ME -> myColor
                            TAB_PARTNER -> partnerColor
                            else -> null
                        }
                        Tab(
                            selected = tab == id,
                            onClick = { tab = id; jumped = false },
                            selectedContentColor = MaterialTheme.colorScheme.primary,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (tabColor != null) {
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(tabColor.main))
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                }
                            },
                        )
                    }
                }
                tabStates.SaveableStateProvider(tabs[selected].first) {
                    when (tabs[selected].first) {
                        TAB_ME -> ListTab(myState, "Your list", openItem) { inside, onOpen ->
                            val forHere = openItem?.takeIf { id ->
                                val w = myState?.items?.firstOrNull { it.id == id }
                                w == null || w.parent == inside?.id
                            }
                            ListScreen(me, myState, inside, onOpen, me, myProfile?.schedule, nameOf, repo, messages, forHere) { openItem = null }
                        }
                        TAB_PARTNER -> ListTab(partnerState, "$partnerName's list", openItem) { inside, onOpen ->
                            val forHere = openItem?.takeIf { id ->
                                val w = partnerState?.items?.firstOrNull { it.id == id }
                                w == null || w.parent == inside?.id
                            }
                            ListScreen(partner!!, partnerState, inside, onOpen, me, myProfile?.schedule, nameOf, repo, messages, forHere) { openItem = null }
                        }
                        TAB_TOP -> OverviewScreen(
                            sections = listOfNotNull(
                                OverviewSection(TAB_ME, myName, myColor, myState),
                                partner?.let { OverviewSection(TAB_PARTNER, partnerName, partnerColor, partnerState) },
                            ),
                            onOpen = { tab = it },
                        )
                        else -> RemindersScreen(
                            me = me,
                            partner = partner,
                            lists = listOfNotNull(myState, partnerState),
                            schedule = myProfile?.schedule,
                            onSchedule = { repo.saveSchedule(me, it) },
                            nameOf = nameOf,
                            repo = repo,
                            messages = messages,
                            onOpen = { item ->
                                openItem = item.id
                                jumped = true
                                tab = if (item.owner == me) TAB_ME else TAB_PARTNER
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The version you answered "Later" to. Its card is hidden until the app starts again, or you ask.
 * A ViewModel, because it survives a rotation but not the end of the app.
 */
class UpdateLater : androidx.lifecycle.ViewModel() {
    val version = mutableStateOf<String?>(null)
}

@Composable
private fun UpdateBanner(release: Updater.Release, onLater: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    // A check during a download can find a newer version, but the card stays on the one it's downloading.
    var downloading by remember { mutableStateOf<Updater.Release?>(null) }
    Card(
        Modifier.fillMaxWidth().padding(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Update available: ${(downloading ?: release).version}", fontWeight = FontWeight.Bold)
                Text(status ?: "Tap Update to install it.", style = MaterialTheme.typography.bodySmall)
            }
            val idle = status == null || status!!.startsWith("Allow") || status!!.startsWith("Download failed")
            if (idle) {
                TextButton(
                    onClick = onLater,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                ) { Text("Later") }
            }
            Button(
                enabled = idle,
                onClick = {
                    if (!Updater.canInstall(context)) {
                        status = "Allow installs from this app, then come back and tap Update again."
                        Updater.openInstallPermission(context)
                        return@Button
                    }
                    scope.launch {
                        downloading = release
                        status = "Downloading…"
                        try {
                            val apk = Updater.download(context, release.apkUrl) { status = "Downloading $it%" }
                            status = "Opening installer…"
                            // Android silently blocks the installer while another app is in front.
                            lifecycle.withResumed { Updater.install(context, apk) }
                            status = null
                        } catch (e: Exception) {
                            status = "Download failed: ${e.message}"
                        }
                        downloading = null
                    }
                },
            ) { Text("Update") }
        }
    }
}

/**
 * Current time, refreshed as each minute starts and when the app comes back to the front, so put-away items
 * reappear on time and a reminder that just rang isn't still listed as coming up.
 */
@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = System.currentTimeMillis()
        }
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis()
        onPauseOrDispose { }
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
private fun SwipeBackground(direction: SwipeToDismissBoxValue) {
    val (color, icon, label, align) = when (direction) {
        SwipeToDismissBoxValue.StartToEnd ->
            listOf(MaterialTheme.colorScheme.primary, Icons.Default.Check, "Done", Alignment.CenterStart)
        SwipeToDismissBoxValue.EndToStart ->
            listOf(MaterialTheme.colorScheme.primaryContainer, Icons.Default.DateRange, "Put away", Alignment.CenterEnd)
        SwipeToDismissBoxValue.Settled -> listOf(Color.Transparent, null, "", Alignment.Center)
    }
    color as Color
    val onColor = if (direction == SwipeToDismissBoxValue.StartToEnd) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium).background(color).padding(horizontal = 20.dp),
        contentAlignment = align as Alignment,
    ) {
        if (icon != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon as ImageVector, null, tint = onColor)
                Spacer(Modifier.width(6.dp))
                Text(label as String, color = onColor, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun BellButton(on: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        if (on) {
            Icon(Icons.Filled.Notifications, "Change my reminder", tint = MaterialTheme.colorScheme.primary)
        } else {
            Icon(Icons.Outlined.Notifications, "Remind me")
        }
    }
}

/** The items of a list: the main one, or those inside the item [inside]. [onOpen] opens an item that is a list. */
@Composable
private fun ListScreen(
    owner: String,
    state: ListState?,
    inside: Item?,
    onOpen: (String) -> Unit,
    me: String,
    schedule: Schedule?,
    nameOf: (String) -> String,
    repo: Repo,
    messages: Messages,
    /** An item to scroll to and point out, once. */
    target: String?,
    onTargetShown: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val now = rememberNow()

    val all = state?.items.orEmpty().filter { !it.deleted && it.parent == inside?.id }
    val active = all.filter { it.isActive(now) }
    val away = all.filter { it.isPutAway(now) }.sortedBy { it.putAwayUntil }
    val done = all.filter { it.done }.sortedByDescending { it.doneAt }

    // Local copy so dragging feels instant; saved to Firestore when the drag ends.
    var ordered by remember(owner) { mutableStateOf(active) }
    var dragging by remember { mutableStateOf(false) }
    var completingIds by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(active, completingIds) {
        if (dragging) return@LaunchedEffect
        // Items just ticked off stay in place a moment, so you see the strike-through.
        val activeIds = active.map { it.id }.toSet()
        val next = active.toMutableList()
        ordered.forEachIndexed { i, item ->
            if (item.id in completingIds && item.id !in activeIds) next.add(minOf(i, next.size), item)
        }
        ordered = next
    }

    val tipContext = LocalContext.current
    var swipeTip by remember { mutableStateOf(LookPrefs.swipeTip(tipContext)) }
    fun hideSwipeTip() {
        if (swipeTip) LookPrefs.hideSwipeTip(tipContext)
        swipeTip = false
    }

    var showAway by rememberSaveable { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var bellingId by rememberSaveable { mutableStateOf<String?>(null) }
    var puttingAway by remember { mutableStateOf<Item?>(null) }
    var finishingId by rememberSaveable { mutableStateOf<String?>(null) }

    /** Saves right away (so leaving the screen can't lose it), then lets the strike-through show for a moment. */
    fun complete(item: Item) {
        if (item.id in completingIds) return
        completingIds = completingIds + item.id
        repo.setDone(owner, item.id, true, me)
        scope.launch {
            delay(600)
            completingIds = completingIds - item.id
        }
        messages.undoable("Finished", item.text) {
            completingIds = completingIds - item.id
            repo.restore(item)
        }
    }

    fun putAway(item: Item, until: Date) {
        repo.putAway(owner, item.id, until, me)
        messages.undoable("Put away", item.text, " until ${formatDay(until)}") { repo.restore(item) }
    }

    fun bringBack(item: Item) {
        repo.bringBack(owner, item.id)
        messages.undoable("Brought back", item.text) { repo.restore(item) }
    }

    fun reopen(item: Item) {
        repo.setDone(owner, item.id, false, me)
        messages.undoable("Back on the list:", item.text) { repo.restore(item) }
    }

    /** A list with unfinished items inside asks first. */
    fun tick(item: Item) {
        if (item.insideOpen > 0) finishingId = item.id else complete(item)
    }

    fun toggleList(item: Item) {
        repo.setIsList(owner, item.id, !item.isList)
        if (!item.isList) onOpen(item.id)
    }

    fun byWho(email: String?) = when {
        email.isNullOrBlank() -> ""
        email == me -> " by you"
        else -> " by ${nameOf(email)}"
    }

    fun deleteWithUndo(item: Item) {
        repo.delete(owner, item.id, me)
        messages.undoable("Deleted", item.text) { repo.undelete(owner, item.id) }
    }

    fun belled(item: Item) = me in item.watchers || item.reminderFor(me, now) != null

    /** Who else has belled it, e.g. "In Monti's reminders". */
    fun othersWatching(item: Item): String? =
        item.watchers.filter { it != me }.takeIf { it.isNotEmpty() }
            ?.joinToString(" and ") { nameOf(it) + "'s" }?.let { "In $it reminders" }

    /** Moves an item without dragging it. */
    fun move(item: Item, to: Int) {
        val from = ordered.indexOfFirst { it.id == item.id }
        if (from < 0 || to !in ordered.indices || from == to) return
        ordered = ordered.toMutableList().apply { add(to, removeAt(from)) }
        repo.reorder(owner, ordered.map { it.id })
    }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val f = ordered.indexOfFirst { it.id == from.key }
        val t = ordered.indexOfFirst { it.id == to.key }
        if (f >= 0 && t >= 0) ordered = ordered.toMutableList().apply { add(t, removeAt(f)) }
    }

    var pointedOut by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(target) {
        if (target == null) return@LaunchedEffect
        val row = ordered.indexOfFirst { it.id == target }
        val awayRow = away.indexOfFirst { it.id == target }
        if (awayRow >= 0) showAway = true
        val prefix = 1 + (if (state?.error != null) 1 else 0)
        val emptyRows = if (state != null && ordered.isEmpty() && state.error == null) 1 else 0
        val tipRows = if (swipeTip && ordered.isNotEmpty()) 1 else 0
        // Row 0 is the add field. After the items (or the empty picture) and optional swipe tip comes "Put away".
        val index = if (row >= 0) prefix + row else if (awayRow >= 0) prefix + emptyRows + ordered.size + tipRows + 1 + awayRow else -1
        if (index >= 0) {
            pointedOut = target
            // Put-away rows are only there after the list has opened them.
            snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > index }
            listState.scrollToItem(index - 1) // with the row above it still in view
            // Unless there's no room for both, e.g. with the phone on its side.
            val view = listState.layoutInfo
            val shown = view.visibleItemsInfo.any { it.index == index && it.offset + it.size <= view.viewportEndOffset }
            if (!shown) listState.scrollToItem(index)
        }
        onTargetShown()
    }
    LaunchedEffect(pointedOut) {
        delay(2_500)
        pointedOut = null
    }

    // `ordered` stands still during a drag, so a drop goes into the list as it is by then.
    val latest by rememberUpdatedState(active)
    var idsBeforeDrag by remember { mutableStateOf(emptyList<String>()) }

    fun drop(id: String) {
        val ids = ordered.map { it.id }
        val dropped = latest.find { it.id == id }
        ordered = latest
        if (dropped == null || ids == idsBeforeDrag) return
        val others = latest - dropped
        val above = ids.take(ids.indexOf(id)).lastOrNull { a -> others.any { it.id == a } }
        ordered = others.toMutableList().apply { add(indexOfFirst { it.id == above } + 1, dropped) }
        repo.reorder(owner, ordered.map { it.id })
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
    ) {
        item(key = "add") {
            AddRow(if (inside == null) "Add something important…" else "Add to this list…") { text ->
                val order = (state?.items?.maxOfOrNull { it.order } ?: 0.0) + 1
                repo.add(owner, text, me, order, inside?.id)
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
                Column(
                    Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(painterResource(R.drawable.illustration_empty), null, Modifier.size(180.dp, 158.dp))
                    Spacer(Modifier.height(12.dp))
                    val fresh = inside != null && all.isEmpty()
                    Text(
                        if (fresh) "A new list" else "All clear!",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Subtle(if (fresh) "Add what belongs in it above." else "Add something above, or enjoy the calm.")
                }
            }
        }
        items(ordered, key = { it.id }) { item ->
            ReorderableItem(reorderState, key = item.id) { isDragging ->
                val completing = item.id in completingIds
                val current by rememberUpdatedState(item) // the swipe state keeps its first callback
                val swipe = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value != SwipeToDismissBoxValue.Settled) hideSwipeTip()
                        when (value) {
                            SwipeToDismissBoxValue.StartToEnd -> tick(current)
                            SwipeToDismissBoxValue.EndToStart -> puttingAway = current
                            SwipeToDismissBoxValue.Settled -> {}
                        }
                        false
                    },
                )
                val elevation by animateDpAsState(if (isDragging) 10.dp else 1.dp, label = "drag")
                val alpha by animateFloatAsState(if (completing) 0.45f else 1f, label = "complete")
                SwipeToDismissBox(
                    state = swipe,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    backgroundContent = { SwipeBackground(swipe.dismissDirection) },
                ) {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDragging) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
                        border = if (item.id == pointedOut) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().alpha(alpha).padding(start = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = completing, onCheckedChange = { tick(item) })
                            Column(
                                Modifier.weight(1f)
                                    .clickable { if (item.isList) onOpen(item.id) else editingId = item.id }
                                    .padding(vertical = 14.dp),
                            ) {
                                Text(
                                    item.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textDecoration = if (completing) TextDecoration.LineThrough else null,
                                )
                                if (item.isList) InsideCount(item)
                                item.reminderFor(me, now)?.let { Subtle("Reminder ${formatDayTime(it)}") }
                                othersWatching(item)?.let { Subtle(it) }
                            }
                            BellButton(belled(item)) { bellingId = item.id }
                            ItemMenu(
                                item = item,
                                onRename = { editingId = item.id },
                                onToggleList = { toggleList(item) },
                                position = ordered.indexOfFirst { it.id == item.id },
                                count = ordered.size,
                                onMove = { to -> move(item, to) },
                                onPutAway = { puttingAway = item },
                                onDelete = { deleteWithUndo(item) },
                            )
                            IconButton(
                                onClick = {},
                                modifier = Modifier.draggableHandle(
                                    onDragStarted = {
                                        dragging = true
                                        idsBeforeDrag = ordered.map { it.id }
                                    },
                                    onDragStopped = {
                                        dragging = false
                                        drop(item.id)
                                    },
                                ),
                            ) {
                                Icon(Icons.Default.Menu, "Drag to reorder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (swipeTip && ordered.isNotEmpty()) {
            item(key = "swipe-tip") {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Subtle("Tip: swipe an item right to finish it, or left to put it away.") }
                    TextButton(onClick = { hideSwipeTip() }) { Text("Hide tip") }
                }
            }
        }

        if (away.isNotEmpty()) {
            item(key = "away-header") {
                SectionHeader("Put away (${away.size})", showAway) { showAway = !showAway }
            }
            if (showAway) {
                items(away, key = { "away-" + it.id }) { item ->
                    Card(
                        modifier = Modifier.animateItem().padding(horizontal = 14.dp, vertical = 4.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = if (item.id == pointedOut) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                Modifier.weight(1f).then(
                                    if (item.isList) Modifier.clickable { onOpen(item.id) } else Modifier
                                ),
                            ) {
                                Text(item.text)
                                if (item.isList) InsideCount(item)
                                Subtle(
                                    "Put away ${formatDay(item.putAwayAt)}${byWho(item.putAwayBy)} · " +
                                        "back ${formatDay(item.putAwayUntil)}"
                                )
                            }
                            TextButton(onClick = { bringBack(item) }) { Text("Bring back") }
                            BellButton(belled(item)) { bellingId = item.id }
                            IconButton(onClick = { deleteWithUndo(item) }) { Icon(Icons.Default.Delete, "Delete") }
                        }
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
                    Card(
                        modifier = Modifier.animateItem().padding(horizontal = 14.dp, vertical = 4.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = true, onCheckedChange = { reopen(item) })
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(
                                    item.text,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (item.isList) Subtle(insideCount(item))
                                Subtle("Completed ${formatDay(item.doneAt)}${byWho(item.doneBy)}")
                            }
                            IconButton(onClick = { deleteWithUndo(item) }) { Icon(Icons.Default.Delete, "Delete") }
                        }
                    }
                }
            }
        }
        item(key = "nav-space") { BottomBarSpacer() }
    }

    all.firstOrNull { it.id == editingId }?.let { item ->
        // Tied to the item, so text saved for one item can't be restored into another's dialog.
        key(item.id) {
            EditDialog(item.text, onDismiss = { editingId = null }) {
                repo.setText(owner, item.id, it)
                editingId = null
            }
        }
    }
    all.firstOrNull { it.id == bellingId }?.let { item ->
        key(item.id) {
            BellDialog(item, me, schedule, repo, messages, onDismiss = { bellingId = null })
        }
    }
    all.firstOrNull { it.id == finishingId }?.let { item ->
        FinishListDialog(item, onDismiss = { finishingId = null }) {
            finishingId = null
            complete(item)
        }
    }
    puttingAway?.let { item ->
        key(item.id) {
            PutAwayDialog(onDismiss = { puttingAway = null }) { until ->
                putAway(item, until)
                puttingAway = null
            }
        }
    }
}

private class OverviewSection(val tab: String, val name: String, val color: AccentColor?, val state: ListState?)

@Composable
private fun OverviewScreen(sections: List<OverviewSection>, onOpen: (String) -> Unit) {
    val now = rememberNow()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        items(sections, key = { it.tab }) { section ->
            val items = section.state?.items.orEmpty().filter { !it.deleted && it.parent == null }
            val active = items.filter { it.isActive(now) }.sortedBy { it.order }
            val away = items.count { it.isPutAway(now) }
            AccentTheme(section.color) {
                Card(
                    onClick = { onOpen(section.tab) },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(section.color?.main ?: MaterialTheme.colorScheme.primary))
                            Spacer(Modifier.width(8.dp))
                            Text(section.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (section.state == null) Subtle("Loading…")
                        else if (active.isEmpty()) Subtle("All clear!")
                        active.take(5).forEachIndexed { i, item ->
                            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${i + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.width(22.dp),
                                )
                                Text(item.text, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (item.insideOpen > 0) {
                                    Spacer(Modifier.width(6.dp))
                                    Subtle("${item.insideOpen} left")
                                }
                            }
                        }
                        val extra = listOfNotNull(
                            (active.size - 5).takeIf { it > 0 }?.let { "+$it more" },
                            away.takeIf { it > 0 }?.let { "$it put away" },
                        )
                        if (extra.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Subtle(extra.joinToString(" · "))
                        }
                    }
                }
            }
        }
        item {
            Subtle("Tip: long-press your home screen → Widgets → Important Things to see this at a glance.")
        }
        item(key = "nav-space") { BottomBarSpacer() }
    }
}

@Composable
private fun SettingsScreen(myColor: AccentColor?, onColor: (AccentColor) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = TopAndSides,
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.headlineSmall) },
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
            Text("Your color", style = MaterialTheme.typography.titleMedium)
            Subtle("Tints your list, your tab and your part of the widget, on both phones.")
            Spacer(Modifier.height(12.dp))
            AccentColor.entries.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { c ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).background(c.main)
                                    .then(
                                        if (c == myColor) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { onColor(c) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (c == myColor) Icon(Icons.Default.Check, null, tint = Color.White)
                            }
                            Text(c.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("Theme", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(
                        selected = LookPrefs.themeMode == m,
                        onClick = { LookPrefs.setThemeMode(context, m) },
                        label = { Text(m.label) },
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= 31) {
                Spacer(Modifier.height(24.dp))
                Text("Background colors", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !LookPrefs.wallpaperColors,
                        onClick = { LookPrefs.setWallpaperColors(context, false) },
                        label = { Text("App palette") },
                    )
                    FilterChip(
                        selected = LookPrefs.wallpaperColors,
                        onClick = { LookPrefs.setWallpaperColors(context, true) },
                        label = { Text("Match wallpaper") },
                    )
                }
                Subtle("Theme and background apply to this phone only.")
            }

            Spacer(Modifier.height(24.dp))
            Text("Widget", style = MaterialTheme.typography.titleMedium)
            Subtle("Widget settings live on the widget: long-press it on your home screen → Settings.")
            Spacer(Modifier.height(24.dp))
            BottomBarSpacer()
        }
    }
}

@Composable
private fun RemindersScreen(
    me: String,
    partner: String?,
    lists: List<ListState>,
    schedule: Schedule?,
    onSchedule: (Schedule) -> Unit,
    nameOf: (String) -> String,
    repo: Repo,
    messages: Messages,
    onOpen: (Item) -> Unit,
) {
    val context = LocalContext.current
    val now = rememberNow()
    var bellingId by rememberSaveable { mutableStateOf<String?>(null) }
    fun rang(item: Item) = TimedReminders.rangFor(context, item, me, now)
    val all = lists.flatMap { it.items }
    // Finishing an item takes it out of here. It's back if the item is, and deleted ones stay to say so.
    val open = all.filter { it.endedBy?.done != true }
    val listsByOwner = all.groupBy { it.owner }
    // What rang comes first and stays a week, so a reminder you swiped away can still be found.
    val mine = open.filter { me in it.watchers || it.reminderFor(me, now) != null || rang(it) != null }
        .sortedBy { rang(it) ?: it.reminderFor(me, now) ?: Long.MAX_VALUE }
    val theirs = partner?.let { p -> open.filter { p in it.watchers } }.orEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
        item(key = "schedule") { ScheduleCard(schedule ?: Schedule(), onSchedule) }
        item(key = "mine-header") {
            Text(
                "Your reminders",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
            )
        }
        if (mine.isEmpty()) {
            item(key = "mine-empty") {
                Subtle("Tap the bell on any item, on either list, and pick when to be reminded.")
            }
        }
        items(mine, key = { "mine-" + it.owner + it.id }) { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier.weight(1f)
                        .clickable(enabled = item.endedBy == null, onClickLabel = "Show it on the list") { onOpen(item) },
                ) {
                    Text(
                        item.text,
                        textDecoration = if (item.endedBy != null) TextDecoration.LineThrough else null,
                    )
                    item.reminderFor(me, now)?.let { Subtle("Reminder ${formatDayTime(it)}") }
                    rang(item)?.let {
                        Text(
                            "${if (TimedReminders.wasBlocked(context, item)) "Was due" else "Rang"} ${formatDayTime(it)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Subtle(statusLine(item, now, me, nameOf, positionOf(item, listsByOwner[item.owner].orEmpty(), now)))
                }
                BellButton(true) {
                    if (item.endedBy != null) {
                        repo.setWatching(item.owner, item.id, me, false)
                        messages.undoable("Took", item.text, " out of your check-in") {
                            repo.setWatching(item.owner, item.id, me, true)
                        }
                    } else {
                        bellingId = item.id
                    }
                }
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
                Column(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = item.endedBy == null, onClickLabel = "Show it on the list") { onOpen(item) }
                        .padding(vertical = 4.dp),
                ) {
                    Text(item.text)
                    Subtle(statusLine(item, now, me, nameOf, positionOf(item, listsByOwner[item.owner].orEmpty(), now)))
                }
            }
        }
        item(key = "nav-space") { BottomBarSpacer() }
    }

    all.firstOrNull { it.id == bellingId }?.let { item ->
        key(item.id) {
            BellDialog(item, me, schedule, repo, messages, onDismiss = { bellingId = null })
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

    // Checked again on every return to the app, e.g. from the phone's settings.
    var notificationsOn by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsOn = Notify.allowed(context)
        onPauseOrDispose {}
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            if (!notificationsOn) {
                Text(
                    "Notifications are blocked on this phone, so no reminder can reach you.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = { Notify.openSettings(context) }) { Text("Turn on notifications") }
            }
            Text("Regular check-in", style = MaterialTheme.typography.titleMedium)
            Subtle("A notification about one of the items in your check-in. They take turns, so each one comes up.")
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Repeat.entries.forEach { r ->
                    FilterChip(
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
                schedule.nextAfter(Instant.ofEpochMilli(rememberNow()).atZone(ZoneId.systemDefault()))?.let { next ->
                    Subtle("Next: ${formatDay(Date.from(next.toInstant()))} at $timeText")
                }
                TextButton(enabled = notificationsOn, onClick = { DigestPreview.sendNow(context) }) { Text("Send me one now") }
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
private fun AddRow(hint: String, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        val t = text.trim()
        if (t.isNotEmpty()) onAdd(t)
        text = ""
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        TextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(hint) },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        FilledIconButton(onClick = submit, enabled = text.isNotBlank(), modifier = Modifier.size(52.dp)) {
            Icon(Icons.Default.Add, "Add")
        }
    }
}

@Composable
private fun ItemMenu(
    item: Item,
    position: Int,
    count: Int,
    onMove: (Int) -> Unit,
    onRename: () -> Unit,
    onToggleList: () -> Unit,
    onPutAway: () -> Unit,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box { // so the menu opens at the button, not at the start of the row
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, "More") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            // Tapping a list opens it, so its name is edited from here.
            if (item.isList) DropdownMenuItem(text = { Text("Rename…") }, onClick = { open = false; onRename() })
            if (!item.isList) {
                DropdownMenuItem(text = { Text("Turn into a list") }, onClick = { open = false; onToggleList() })
            } else if (item.insideTotal == 0) {
                DropdownMenuItem(text = { Text("Turn back into an item") }, onClick = { open = false; onToggleList() })
            }
            if (position > 0) {
                DropdownMenuItem(text = { Text("Move to top") }, onClick = { open = false; onMove(0) })
                DropdownMenuItem(text = { Text("Move up") }, onClick = { open = false; onMove(position - 1) })
            }
            if (position < count - 1) {
                DropdownMenuItem(text = { Text("Move down") }, onClick = { open = false; onMove(position + 1) })
            }
            DropdownMenuItem(text = { Text("Put away…") }, onClick = { open = false; onPutAway() })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { open = false; onDelete() })
        }
    }
}

@Composable
private fun SectionHeader(title: String, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clickable(onClick = onToggle).padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(
            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            if (expanded) "Hide" else "Show",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EditDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = askBeforeDiscarding(changed = isEdited(text, initial), onDiscard = onDismiss),
        // A stray tap next to the dialog shouldn't throw an edit away.
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = !isEdited(text, initial)),
        title = { Text("Edit") },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }) },
        confirmButton = {
            // Without an edit there's nothing to save, and saving could undo the other person's.
            val opened = rememberSaveable { initial }
            TextButton(enabled = text.isNotBlank(), onClick = { if (text == opened) onDismiss() else onSave(text.trim()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    val activity = LocalActivity.current as? MainActivity
    DisposableEffect(activity) {
        activity?.editing = true
        onDispose { activity?.editing = false }
    }
}

/** Whether you changed [text] since the dialog opened. The other person can change [initial] meanwhile. */
@Composable
private fun isEdited(text: String, initial: String): Boolean = text != rememberSaveable { initial }

/** What Back does in a dialog: closes it, or asks first if something was [changed]. */
@Composable
private fun askBeforeDiscarding(changed: Boolean, onDiscard: () -> Unit): () -> Unit {
    var asking by remember { mutableStateOf(false) }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Discard your changes?") },
            confirmButton = { TextButton(onClick = onDiscard) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Keep editing") } },
        )
    }
    return { if (changed) asking = true else onDiscard() }
}

/** Put-away times are 9 AM local on the chosen day. */
private fun morningOf(date: LocalDate): Date =
    Date.from(date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant())

@Composable
private fun PutAwayDialog(onDismiss: () -> Unit, onPick: (Date) -> Unit) {
    var pickDate by remember { mutableStateOf(false) }
    // The dialog can stay open past midnight.
    val today = Instant.ofEpochMilli(rememberNow()).atZone(ZoneId.systemDefault()).toLocalDate()

    if (pickDate) {
        val todayUtc by rememberUpdatedState(today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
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
                    enabled = pickerState.selectedDateMillis.let { it != null && it > todayUtc },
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
