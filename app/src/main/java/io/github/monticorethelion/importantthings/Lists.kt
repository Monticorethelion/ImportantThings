@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.monticorethelion.importantthings

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.stateDescription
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date

internal const val TAB_ME = "me"
private const val TAB_PARTNER = "partner"
private const val TAB_TOP = "top"

/** Setting alarms takes several system calls per item. One at a time, so an older list can't win. */
internal val alarmWork = Dispatchers.IO.limitedParallelism(1)

@Composable
fun MainScreen(repo: Repo, me: String, partner: String?, myName: String, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val scope = rememberCoroutineScope()
    val messages = remember { Messages(SnackbarHostState(), scope) }

    var attempt by remember { mutableIntStateOf(0) } // "Try again" on a list that failed starts a new connection
    val retry = { attempt++ ; Unit }
    // In key(), so that trying again starts from "Loading…" instead of leaving the old error up.
    val myState by key(me, attempt) { remember { repo.itemsFlow(me) }.collectAsStateWithLifecycle(initialValue = null) }
    val partnerState by key(partner, attempt) {
        remember { partner?.let { repo.itemsFlow(it) } ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    }
    val myProfile by remember(me, attempt) { repo.profileFlow(me) }.collectAsStateWithLifecycle(initialValue = null)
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
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val myColor = myProfile?.color
    val partnerColor = partnerProfile?.color

    // A tap on a notification or a widget list opens its tab, also if Settings was open.
    LaunchedEffect(activity?.requestedTab, activity?.editing) {
        activity?.takeIf { !it.editing }?.let { a -> a.requestedTab?.let { tab = it; showSettings = false; a.requestedTab = null } }
    }

    // Save my display name so the other phone can label my tab.
    LaunchedEffect(me, myName) { repo.saveProfile(me, myName) }
    LaunchedEffect(Unit) { RefreshWorker.start(context) }
    LaunchedEffect(myState) { myState?.takeIf { it.error == null }?.let { withContext(alarmWork) { PutAwayAlerts.sync(context, it.items) } } }
    LaunchedEffect(myState, partnerState) {
        // Only with both lists loaded: a reminder on a missing list would be cancelled.
        val lists = listOfNotNull(myState, partnerState)
        if (lists.size == (if (partner == null) 1 else 2) && lists.all { it.error == null }) {
            withContext(alarmWork) { TimedReminders.sync(context, lists.flatMap { it.items }, me) }
        }
    }
    LaunchedEffect(myProfile?.schedule) { myProfile?.let { withContext(alarmWork) { Digest.sync(context, it.schedule) } } }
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

    LaunchedEffect(repo) {
        repo.writeFailures.collect { messages.show(it) }
    }

    // Every start shows the saved copy for a moment, so only mention it if it lasts.
    val fromPhone = listOfNotNull(myState, partnerState).any { it.offline }
    var offline by remember { mutableStateOf(false) }
    LaunchedEffect(fromPhone) {
        if (fromPhone) delay(4_000)
        offline = fromPhone
    }

    val owner = LocalActivity.current as androidx.activity.ComponentActivity
    var updateLater by remember { androidx.lifecycle.ViewModelProvider(owner)[UpdateLater::class.java].version }
    var checkUpdates by remember { mutableLongStateOf(0L) }
    var update by remember { mutableStateOf<Updater.Release?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val install = remember { UpdateInstall(context, scope, lifecycle) }
    LaunchedEffect(checkUpdates) {
        if (checkUpdates > 0) messages.show("Checking for updates…")
        val result = runCatching { Updater.newerRelease(BuildConfig.VERSION_NAME) }
        if (result.isSuccess) update = result.getOrNull()
        if (checkUpdates > 0) {
            if (result.isFailure) messages.show("Couldn't check for updates. Are you online?")
            else messages.show(update?.let { "Version ${it.version} is available. Update at the top of the list." } ?: "You have the latest version")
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
    val short = isShortWindow()
    // Keeps each tab's half-typed text and scroll position while you're on another one.
    val tabStates = rememberSaveableStateHolder()

    if (showSettings) {
        BackHandler { showSettings = false }
        AccentTheme(myColor) {
            SettingsScreen(
                myColor = myColor,
                onColor = { repo.saveColor(me, it) },
                messages = messages,
                onBack = { showSettings = false },
            )
        }
        return
    }

    // On top of every tab, and scrolling with it, so the list never has to share the screen with them.
    val cards = @Composable {
        (install.release ?: update)?.takeIf { install.busy || it.version != updateLater }?.let {
            UpdateBanner(it, install, short, onLater = { install.forgetRequest(); updateLater = it.version })
        }
        ChangesCard(changes, compact = short) {
            // Up to the newest one shown, so a change you haven't seen yet still appears.
            changes.maxOfOrNull { it.at }?.let { ChangesSeen.set(context, it) }
            changesSeen = ChangesSeen.get(context)
        }
    }

    val typing = WindowInsets.isImeVisible
    val accent = if (tabs[selected].first == TAB_PARTNER) partnerColor else myColor
    AccentTheme(accent) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = TopAndSides,
            topBar = {
                // With the keyboard open on a phone on its side, there's only room for what you're typing.
                if (!typing || !short) TopAppBar(
                    title = {
                        ScreenTitle("Important Things", MaterialTheme.colorScheme.primary)
                    },
                    windowInsets = TopAndSides,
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
                            HorizontalDivider()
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
                MainTabs(
                    tabs = tabs.map { (id, label) ->
                        MainTab(id, label, when (id) { TAB_ME -> myColor?.main; TAB_PARTNER -> partnerColor?.main; else -> null })
                    },
                    selected = selected,
                    onSelect = { tab = it },
                )
                if (offline) {
                    Subtle(
                        "You're offline. Changes are saved on this phone and sync once you're connected.",
                        Modifier.padding(horizontal = MARGIN, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                tabStates.SaveableStateProvider(tabs[selected].first) {
                    when (tabs[selected].first) {
                        TAB_ME -> ListTab(myState, "Your list") { inside, onOpen ->
                            ListScreen(cards, me, myState, inside, onOpen, me, myProfile?.schedule, nameOf, repo, messages, retry, offline)
                        }
                        TAB_PARTNER -> ListTab(partnerState, "$partnerName's list") { inside, onOpen ->
                            ListScreen(cards, partner!!, partnerState, inside, onOpen, me, myProfile?.schedule, nameOf, repo, messages, retry, offline)
                        }
                        TAB_TOP -> OverviewScreen(
                            cards,
                            offline,
                            sections = listOfNotNull(
                                OverviewSection(TAB_ME, myName, myColor, myState),
                                partner?.let { OverviewSection(TAB_PARTNER, partnerName, partnerColor, partnerState) },
                            ),
                            onOpen = { tab = it },
                        )
                        else -> RemindersScreen(
                            cards = cards,
                            me = me,
                            partner = partner,
                            lists = if (partner == null) listOf(myState) else listOf(myState, partnerState),
                            schedule = myProfile?.schedule,
                            onSchedule = { repo.saveSchedule(me, it) },
                            nameOf = nameOf,
                            repo = repo,
                            messages = messages,
                            onRetry = retry,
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
private fun UpdateBanner(release: Updater.Release, install: UpdateInstall, compact: Boolean, onLater: () -> Unit) {
    // Back from allowing installs: carry on without another tap.
    LifecycleResumeEffect(release) {
        install.resume(release)
        onPauseOrDispose {}
    }
    DisposableEffect(install) { onDispose { install.forgetRequest() } }
    Card(
        Modifier.fillMaxWidth().padding(vertical = if (compact) 4.dp else 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (compact) 8.dp else 16.dp, bottom = 8.dp)) {
            Column {
                SectionTitle("Update available: ${release.version}")
                // Read out when it changes, but not for every percent.
                val quiet = install.busy && install.progress != null
                Text(
                    install.status ?: "Tap Update to install it.",
                    Modifier.semantics { if (!quiet) liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodySmall,
                )
                if (install.busy) {
                    val bar = Modifier.fillMaxWidth().padding(top = 8.dp)
                    val done = install.progress
                    if (done == null) LinearProgressIndicator(bar) else LinearProgressIndicator({ done }, bar)
                }
            }
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!install.busy) {
                    TextButton(
                        onClick = onLater,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                    ) { Text("Later") }
                }
                Button(enabled = !install.busy, onClick = { install.start(release) }) { Text("Update") }
            }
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

/** [item] is the item's text, so a screen reader says which bell this is. */
@Composable
private fun BellButton(item: String, on: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        if (on) {
            Icon(Icons.Filled.Notifications, "Change my reminder about $item", tint = MaterialTheme.colorScheme.primary)
        } else {
            Icon(Icons.Outlined.Notifications, "Remind me about $item")
        }
    }
}

/** The items of a list: the main one, or those inside the item [inside]. [onOpen] opens an item that is a list. */
@Composable
private fun ListScreen(
    cards: @Composable () -> Unit,
    owner: String,
    state: ListState?,
    inside: Item?,
    onOpen: (String) -> Unit,
    me: String,
    schedule: Schedule?,
    nameOf: (String) -> String,
    repo: Repo,
    messages: Messages,
    onRetry: () -> Unit,
    /** The phone has been offline for a while, not just since the app started. */
    offline: Boolean,
) {
    if (state == null) {
        // Nothing below runs until there is a list: it would look empty, and lose its scroll position.
        Subtle("Loading…", Modifier.padding(MARGIN))
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = rememberNow()

    val all = remember(state, inside?.id) { state.items.filter { !it.deleted && it.parent == inside?.id } }
    val active = remember(all, now) { all.filter { it.isActive(now) } }
    val away = remember(all, now) { all.filter { it.isPutAway(now) }.sortedBy { it.putAwayUntil } }
    val done = remember(all) { all.filter { it.done }.sortedByDescending { it.doneAt?.toDate()?.time ?: Long.MAX_VALUE } } // no time yet: just now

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
    var puttingAwayId by rememberSaveable { mutableStateOf<String?>(null) }
    var finishingId by rememberSaveable { mutableStateOf<String?>(null) }
    // If the other person deletes the item, its dialog closes for good, also if they undo it.
    // Not while the list is still loading: an open dialog comes back after a rotation or a restart.
    LaunchedEffect(state) {
        if (state.error != null || state.offline) return@LaunchedEffect
        val ids = all.map { it.id }
        if (editingId !in ids) editingId = null
        if (bellingId !in ids) bellingId = null
        if (puttingAwayId !in ids) puttingAwayId = null
        if (finishingId !in ids) finishingId = null
    }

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

    /** Whose regular check-in it's in, e.g. "In your check-in" or "In your and Monti's check-ins". */
    fun checkIns(item: Item): String? {
        val whose = item.watchers.sortedBy { it != me }.map { if (it == me) "your" else nameOf(it) + "'s" }
        return if (whose.isEmpty()) null
        else "In ${whose.joinToString(" and ")} check-in${if (whose.size > 1) "s" else ""}"
    }

    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val f = ordered.indexOfFirst { it.id == from.key }
        val t = ordered.indexOfFirst { it.id == to.key }
        if (f >= 0 && t >= 0) ordered = ordered.toMutableList().apply { add(t, removeAt(f)) }
    }

    /** Moves an item without dragging, from the item menu or screen reader actions. */
    fun move(item: Item, to: Int): Boolean {
        val from = ordered.indexOfFirst { it.id == item.id }
        if (from < 0 || to !in ordered.indices || from == to) return false
        ordered = ordered.toMutableList().apply { add(to, removeAt(from)) }
        repo.reorder(owner, ordered.map { it.id })
        return true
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

    /** True if an item added to the end of the list shows up without scrolling. */
    fun endInView(): Boolean {
        val last = ordered.lastOrNull() ?: return true
        val row = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == last.id } ?: return false
        return row.offset + 2 * row.size <= listState.layoutInfo.viewportEndOffset
    }

    // The four controls and margins take 226 dp. If that leaves too little for the text, they go under it.
    val configuration = LocalConfiguration.current
    val stacked = (configuration.screenWidthDp - 226) / configuration.fontScale < 115
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp), // so a message at the bottom can't cover the last row,
    ) {
        if (state.error == null) {
            item(key = "add") {
                // In one item with the field: a card that arrives later would otherwise appear above the screen.
                Column(Modifier.padding(horizontal = MARGIN)) { cards() }
                AddRow(if (inside == null) "Add something important…" else "Add to this list…") { text ->
                    val order = (state.items.maxOfOrNull { it.order } ?: 0.0) + 1
                    if (!endInView()) messages.note("Added at the bottom, as #${ordered.size + 1}")
                    repo.add(owner, text, me, order, inside?.id)
                }
            }
        } else {
            item(key = "error") {
                Column(Modifier.padding(horizontal = MARGIN)) { cards() }
                LoadError("Couldn't load this list. ${state.error}", onRetry, Modifier.padding(MARGIN))
            }
        }
        if (state.items.isEmpty() && state.offline) {
            // The copy on this phone is empty, which doesn't mean the list is.
            item(key = "empty") {
                Subtle(if (offline) "Nothing saved on this phone yet. Connect to see this list." else "Loading…", Modifier.padding(MARGIN))
            }
        } else if (ordered.isEmpty() && state.error == null) {
            item(key = "empty") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Illustration(Modifier.size(180.dp, 158.dp))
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
                            SwipeToDismissBoxValue.EndToStart -> puttingAwayId = current.id
                            SwipeToDismissBoxValue.Settled -> {}
                        }
                        false
                    },
                )
                val controls = @Composable {
                    BellButton(item.text, belled(item)) { bellingId = item.id }
                    ItemMenu(
                        item = item,
                        position = ordered.indexOfFirst { it.id == item.id },
                        count = ordered.size,
                        onMove = { to -> move(item, to) },
                        onRename = { editingId = item.id },
                        onToggleList = { toggleList(item) },
                        onPutAway = { puttingAwayId = item.id },
                        onDelete = { deleteWithUndo(item) },
                    )
                    Box(
                        Modifier.draggableHandle(
                            onDragStarted = {
                                dragging = true
                                idsBeforeDrag = ordered.map { it.id }
                                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            },
                            onDragStopped = {
                                dragging = false
                                haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                drop(item.id)
                            },
                        ).size(48.dp).semantics {
                            contentDescription = "Drag to reorder ${item.text}"
                            stateDescription = "Number ${ordered.indexOfFirst { it.id == item.id } + 1} of ${ordered.size}"
                            customActions = listOf(
                                CustomAccessibilityAction("Move to top") { move(item, 0) },
                                CustomAccessibilityAction("Move up") { move(item, ordered.indexOfFirst { it.id == item.id } - 1) },
                                CustomAccessibilityAction("Move down") { move(item, ordered.indexOfFirst { it.id == item.id } + 1) },
                            )
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_drag_handle), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val elevation by animateDpAsState(if (isDragging) 10.dp else 1.dp, label = "drag")
                val alpha by animateFloatAsState(if (completing) 0.45f else 1f, label = "complete")
                SwipeToDismissBox(
                    state = swipe,
                    modifier = Modifier.padding(horizontal = MARGIN, vertical = 4.dp),
                    backgroundContent = { SwipeBackground(swipe.dismissDirection) },
                ) {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isDragging) MaterialTheme.colorScheme.primaryContainer
                            else activeCardColor(),
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
                    ) {
                        Column(Modifier.alpha(alpha)) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = completing,
                                    onCheckedChange = { tick(item) },
                                    modifier = Modifier.semantics { contentDescription = item.text },
                                )
                                Column(
                                    Modifier.weight(1f)
                                        .clickable(onClickLabel = if (item.isList) "Open list" else "Edit") {
                                            if (item.isList) onOpen(item.id) else editingId = item.id
                                        }
                                        .padding(vertical = 14.dp),
                                ) {
                                    Text(
                                        item.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        textDecoration = if (completing) TextDecoration.LineThrough else null,
                                    )
                                    if (item.isList) InsideCount(item)
                                    item.reminderFor(me, now)?.let { Subtle("Reminder ${formatDayTime(context, it)}") }
                                    checkIns(item)?.let { Subtle(it) }
                                }
                                if (!stacked) controls()
                            }
                            if (stacked) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { controls() }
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
                        modifier = Modifier.animateItem().padding(horizontal = MARGIN, vertical = 4.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    ) {
                        // The buttons go under the text, which would otherwise get only a third of the width.
                        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            Column(
                                Modifier.fillMaxWidth()
                                    .then(if (item.isList) Modifier.clickable(onClickLabel = "Open list") { onOpen(item.id) } else Modifier)
                                    .padding(horizontal = 16.dp),
                            ) {
                                Text(item.text, style = MaterialTheme.typography.bodyLarge)
                                if (item.isList) InsideCount(item)
                                Subtle(
                                    "Put away ${formatDay(item.putAwayAt)}${byWho(item.putAwayBy)} · " +
                                        "back ${formatDay(item.putAwayUntil)}"
                                )
                            }
                            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { bringBack(item) }) { Text("Bring back") }
                                Spacer(Modifier.weight(1f))
                                BellButton(item.text, belled(item)) { bellingId = item.id }
                                IconButton(onClick = { deleteWithUndo(item) }) {
                                    Icon(Icons.Default.Delete, "Delete ${item.text}")
                                }
                            }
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
                        modifier = Modifier.animateItem().padding(horizontal = MARGIN, vertical = 4.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = doneCardColor()),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = true,
                                onCheckedChange = { reopen(item) },
                                modifier = Modifier.semantics { contentDescription = item.text },
                            )
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(
                                    item.text,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (item.isList) Subtle(insideCount(item))
                                Subtle("Completed ${formatDay(item.doneAt)}${byWho(item.doneBy)}")
                            }
                            IconButton(onClick = { deleteWithUndo(item) }) {
                                Icon(Icons.Default.Delete, "Delete ${item.text}")
                            }
                        }
                    }
                }
            }
        }
        item(key = "nav-space") { BottomBarSpacer() }
    }

    // With a key, what you typed or picked for one item can't turn up in the next item's dialog.
    all.firstOrNull { it.id == editingId }?.let { item ->
        key(item.id) {
            EditDialog(item.text, onDismiss = { editingId = null }) {
                repo.setText(owner, item.id, it)
                editingId = null
            }
        }
    }
    all.firstOrNull { it.id == bellingId }?.let { item ->
        key(item.id) { BellDialog(item, me, schedule, repo, messages, onDismiss = { bellingId = null }) }
    }
    all.firstOrNull { it.id == finishingId }?.let { item ->
        FinishListDialog(item, onDismiss = { finishingId = null }) {
            finishingId = null
            complete(item)
        }
    }
    all.firstOrNull { it.id == puttingAwayId }?.let { item ->
        key(item.id) {
            PutAwayDialog(item.text, mine = owner == me, onDismiss = { puttingAwayId = null }) { until ->
                putAway(item, until)
                puttingAwayId = null
            }
        }
    }
}

private class OverviewSection(val tab: String, val name: String, val color: AccentColor?, val state: ListState?)

@Composable
private fun OverviewScreen(
    cards: @Composable () -> Unit,
    offline: Boolean,
    sections: List<OverviewSection>,
    onOpen: (String) -> Unit,
) {
    val now = rememberNow()
    val context = LocalContext.current
    val hasWidget = remember { ListsWidget.isPlaced(context) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(MARGIN)) {
        item(key = "cards") { Column { cards() } }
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
                            SectionTitle(section.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (section.state == null) Subtle("Loading…")
                        else if (section.state.error != null) Text(
                            "Couldn't load this list. Tap to open it and try again.",
                            color = MaterialTheme.colorScheme.error,
                        )
                        else if (active.isEmpty()) Subtle(if (!section.state.offline || section.state.items.isNotEmpty()) "All clear!" else if (offline) "Nothing saved on this phone yet" else "Loading…")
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
        if (!hasWidget) item(key = "widget-tip") {
            Subtle("Tip: long-press your home screen → Widgets → Important Things to see this at a glance.")
        }
        item(key = "nav-space") { BottomBarSpacer() }
    }
}

@Composable
private fun SettingsScreen(myColor: AccentColor?, onColor: (AccentColor) -> Unit, messages: Messages, onBack: () -> Unit) {
    val context = LocalContext.current
    Scaffold(
        modifier = Modifier.semantics { paneTitle = "Settings" },
        snackbarHost = { SnackbarHost(messages.host, Modifier.navigationBarsPadding()) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = TopAndSides,
        topBar = {
            TopAppBar(
                title = { ScreenTitle("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                windowInsets = TopAndSides,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = MARGIN).fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            SectionTitle("Your color")
            Subtle("Tints your list, your tab and your part of the widget, on both phones.")
            Spacer(Modifier.height(12.dp))
            Column(Modifier.selectableGroup()) {
                AccentColor.entries.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { c ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.small)
                                    .selectable(selected = c == myColor, role = Role.RadioButton) { onColor(c) }
                                    .padding(vertical = 6.dp),
                            ) {
                                Box(
                                    Modifier.size(48.dp).clip(CircleShape).background(c.main)
                                        .then(
                                            if (c == myColor) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (c == myColor) Icon(Icons.Default.Check, null, tint = readableOn(c.main))
                                }
                                FitText(c.label, MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionTitle("Theme")
            ChipRow(ThemeMode.entries, LookPrefs.themeMode, { it.label }) { LookPrefs.setThemeMode(context, it) }

            if (Build.VERSION.SDK_INT >= 31) {
                Spacer(Modifier.height(24.dp))
                SectionTitle("Background colors")
                ChipRow(listOf(false, true), LookPrefs.wallpaperColors, { if (it) "Match wallpaper" else "App palette" }) {
                    LookPrefs.setWallpaperColors(context, it)
                }
                Subtle("Theme and background apply to this phone only.")
            }

            Spacer(Modifier.height(24.dp))
            SectionTitle("Widget")
            Subtle("Each widget has its own: long-press it on your home screen, then tap Settings or the pencil.")
            Spacer(Modifier.height(24.dp))
            BottomBarSpacer()
        }
    }
}

@Composable
private fun RemindersScreen(
    cards: @Composable () -> Unit,
    me: String,
    partner: String?,
    /** Null for a list that is still loading. */
    lists: List<ListState?>,
    schedule: Schedule?,
    onSchedule: (Schedule) -> Unit,
    nameOf: (String) -> String,
    repo: Repo,
    messages: Messages,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    val now = rememberNow()
    val loading = lists.any { it == null }
    val failed = lists.any { it?.error != null }
    var bellingId by rememberSaveable { mutableStateOf<String?>(null) }
    fun rang(item: Item) = TimedReminders.rangFor(context, item, me, now)
    val all = lists.filterNotNull().flatMap { it.items }
    // Finishing an item takes it out of here. It's back if the item is, and deleted ones stay to say so.
    val open = all.filter { it.endedBy?.done != true }
    val listsByOwner = all.groupBy { it.owner }
    // What rang comes first and stays a week, so a reminder you swiped away can still be found.
    val mine = open.filter { me in it.watchers || it.reminderFor(me, now) != null || rang(it) != null }
        .sortedBy { rang(it) ?: it.reminderFor(me, now) ?: Long.MAX_VALUE }
    val checkInCount = open.count { me in it.watchers }
    val theirs = partner?.let { p -> open.filter { p in it.watchers } }.orEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(MARGIN, MARGIN, MARGIN, 88.dp)) {
        item(key = "schedule") {
            Column { cards() }
            if (schedule == null) Subtle("Loading…") else ScheduleCard(schedule, checkInCount, messages, onSchedule)
        }
        item(key = "mine-header") {
            SectionTitle("Your reminders", Modifier.padding(top = 16.dp, bottom = 4.dp))
        }
        if (failed) {
            item(key = "mine-error") {
                LoadError("Couldn't load every list. ${lists.firstNotNullOf { it?.error }}", onRetry)
            }
        } else if (loading) {
            item(key = "mine-loading") { Subtle("Loading…") }
        } else if (mine.isEmpty()) {
            item(key = "mine-empty") {
                Subtle("Tap the bell on any item, on either list, and pick when to be reminded.")
            }
        }
        items(mine, key = { "mine-" + it.owner + it.id }) { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.text,
                        textDecoration = if (item.endedBy != null) TextDecoration.LineThrough else null,
                    )
                    item.reminderFor(me, now)?.let { Subtle("Reminder ${formatDayTime(context, it)}") }
                    rang(item)?.let {
                        Text(
                            "${if (TimedReminders.wasBlocked(context, item)) "Was due" else "Rang"} ${formatDayTime(context, it)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (me in item.watchers) Subtle("In your check-in")
                    Subtle(statusLine(item, now, me, nameOf, positionOf(item, listsByOwner[item.owner].orEmpty(), now)))
                }
                if (item.endedBy != null) {
                    IconButton(onClick = {
                        repo.setWatching(item.owner, item.id, me, false)
                        messages.undoable("Took", item.text, " out of your check-in") {
                            repo.setWatching(item.owner, item.id, me, true)
                        }
                    }) {
                        Icon(Icons.Default.Close, "Remove ${item.text} from my check-in")
                    }
                } else {
                    BellButton(item.text, true) { bellingId = item.id }
                }
            }
        }
        if (partner != null && theirs.isNotEmpty()) {
            item(key = "theirs-header") {
                SectionTitle("In ${nameOf(partner)}'s check-in", Modifier.padding(top = 16.dp, bottom = 4.dp))
            }
            items(theirs, key = { "theirs-" + it.owner + it.id }) { item ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(item.text, textDecoration = if (item.deleted || item.done) TextDecoration.LineThrough else null)
                    Subtle(statusLine(item, now, me, nameOf, positionOf(item, listsByOwner[item.owner].orEmpty(), now)))
                }
            }
        }
        item(key = "nav-space") { BottomBarSpacer() }
    }

    LaunchedEffect(all) { if (all.any { it.id == bellingId && it.endedBy != null }) bellingId = null }
    all.firstOrNull { it.id == bellingId && it.endedBy == null }?.let { item ->
        key(item.id) { BellDialog(item, me, schedule, repo, messages, onDismiss = { bellingId = null }) }
    }
}

/** e.g. "check-ins, reminders and put-away items". */
private fun inWords(list: List<String>): String =
    if (list.size < 2) list.joinToString() else list.dropLast(1).joinToString(", ") + " and " + list.last()

@Composable
private fun ScheduleCard(schedule: Schedule, itemCount: Int, messages: Messages, onSchedule: (Schedule) -> Unit) {
    val context = LocalContext.current
    var pickTime by rememberSaveable { mutableStateOf(false) }
    var dayMenu by remember { mutableStateOf(false) }
    val time = java.time.LocalTime.of(schedule.hour, schedule.minute)
    val timeText = formatTime(context, time)
    val weekdays = java.time.DayOfWeek.entries

    // Checked again on every return to the app, e.g. from the phone's settings.
    var blocked by remember { mutableStateOf(emptyList<String>()) }
    LifecycleResumeEffect(Unit) {
        blocked = Notify.blocked(context)
        onPauseOrDispose {}
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = activeCardColor())) {
        Column(Modifier.padding(16.dp)) {
            if (blocked.isNotEmpty()) {
                Text(
                    "This phone blocks notifications for ${inWords(blocked)}, so those can't reach you.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = { Notify.openSettings(context) }) { Text("Turn on notifications") }
            }
            SectionTitle("Regular check-in")
            Subtle("A notification about one of the items in your check-in. They take turns, so each one comes up.")
            ChipRow(Repeat.entries, schedule.repeat, { it.label }, spacing = 4.dp) { onSchedule(schedule.copy(repeat = it)) }
            if (schedule.repeat != Repeat.OFF) {
                FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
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
                                            trailingIcon = { if (d.value == schedule.dayOfWeek) ChosenMark() },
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
                                            trailingIcon = { if (d == schedule.dayOfMonth) ChosenMark() },
                                        )
                                    }
                                }
                            }
                        }
                        else -> Text("Every day")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("at", Modifier.padding(start = 8.dp))
                        TextButton(onClick = { pickTime = true }) { Text(timeText) }
                    }
                }
                if (itemCount == 0) {
                    Subtle("Nothing to check in about yet. Tap the bell on an item and choose your regular check-in.")
                } else schedule.nextAfter(Instant.ofEpochMilli(rememberNow()).atZone(ZoneId.systemDefault()))?.let { next ->
                    Subtle("Next: ${formatDay(Date.from(next.toInstant()))} at $timeText")
                }
                TextButton(enabled = "check-ins" !in blocked, onClick = {
                    DigestPreview.sendNow(context)
                    messages.show("Your check-in is on its way")
                }) { Text("Send me one now") }
            }
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(schedule.hour, schedule.minute, DateFormat.is24HourFormat(context))
        TimeDialog(
            title = "Check-in time",
            state = state,
            confirm = "OK",
            onDismiss = { pickTime = false },
            onConfirm = {
                pickTime = false
                onSchedule(schedule.copy(hour = state.hour, minute = state.minute))
            },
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
    Row(Modifier.fillMaxWidth().padding(horizontal = MARGIN, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        TextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, "More for ${item.text}") }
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
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Delete") }, onClick = { open = false; onDelete() })
        }
    }
}

@Composable
private fun SectionHeader(title: String, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp)
            .clickable(onClickLabel = if (expanded) "Hide" else "Show", role = Role.Button, onClick = onToggle)
            .semantics {
                heading()
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .padding(horizontal = MARGIN, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(
            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EditDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    // Opens ready to type, with the cursor at the end.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    val text = field.text
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = askBeforeDiscarding(changed = isEdited(text, initial), onDiscard = onDismiss),
        // A stray tap next to the dialog shouldn't throw an edit away.
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = !isEdited(text, initial)),
        title = { Text("Edit") },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { field = it },
                label = { Text("Item") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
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
private fun PutAwayDialog(item: String, mine: Boolean, onDismiss: () -> Unit, onPick: (Date) -> Unit) {
    var pickDate by rememberSaveable { mutableStateOf(false) }
    // The dialog can stay open past midnight.
    val today = Instant.ofEpochMilli(rememberNow()).atZone(ZoneId.systemDefault()).toLocalDate()

    if (pickDate) {
        val todayUtc by rememberUpdatedState(today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            initialDisplayMode = dateMode(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis > todayUtc
            },
        )
        val back = { pickDate = false }
        DatePickerDialog(
            onDismissRequest = back,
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
            dismissButton = { TextButton(onClick = back) { Text("Back") } },
        ) { DatePicker(pickerState, Modifier.verticalScroll(rememberScrollState())) }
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
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ItemName(item)
                Subtle("It's hidden until then, and ${if (mine) "you get" else "the list's owner gets"} a notification that morning.")
                choices.forEach { (label, day) ->
                    Choice("$label (${formatDay(morningOf(day))})") { onPick(morningOf(day)) }
                }
                Choice("Pick a date…") { pickDate = true }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
