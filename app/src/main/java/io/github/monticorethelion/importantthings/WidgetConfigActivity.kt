@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.monticorethelion.importantthings

import android.app.UiModeManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.R as GlanceR
import kotlinx.coroutines.launch

/**
 * Settings for one placed widget. Opens from long-press → Settings on the
 * widget (and is optional when the widget is first added).
 */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        LookPrefs.init(this)
        val sections = ListsWidget.load(this).ifEmpty { sampleSections }
        val saved = ListsWidget.config(this, id)
        val initial = if (saved.style == null) saved.copy(style = LookPrefs.widgetStyle(this)) else saved
        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize()) {
                    val scope = rememberCoroutineScope()
                    WidgetConfigScreen(
                        sections = sections,
                        initial = initial,
                        onCancel = { finish() },
                        onSave = { config ->
                            scope.launch {
                                runCatching { ListsWidget.saveConfig(this@WidgetConfigActivity, id, config) }
                                setResult(RESULT_OK, result)
                                finish()
                            }
                        },
                    )
                }
            }
        }
    }
}

private val sampleSections = listOf(
    StoredSection(LIST_ME, "Me", null, listOf("Example item", "Another one", "Third thing"), 2),
    StoredSection(LIST_PARTNER, "Partner", null, listOf("Their first item", "Their second item"), 0),
)

private val previewSizes = listOf("2×1" to 72, "2×2" to 160, "2×3" to 250, "2×4" to 340)

@Composable
private fun WidgetConfigScreen(
    sections: List<StoredSection>,
    initial: WidgetConfig,
    onCancel: () -> Unit,
    onSave: (WidgetConfig) -> Unit,
) {
    var config by rememberSaveable(
        stateSaver = Saver<WidgetConfig, String>(save = { it.toJson() }, restore = { WidgetConfig.fromJson(it) }),
    ) { mutableStateOf(initial) }
    var previewHeight by rememberSaveable { mutableIntStateOf(250) }
    val order = (config.order + sections.map { it.key }).distinct().filter { key -> sections.any { it.key == key } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = TopAndSides,
        topBar = {
            TopAppBar(
                title = { ScreenTitle("Widget settings") },
                windowInsets = TopAndSides,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(onClick = { onSave(config.copy(order = order)) }, modifier = Modifier.weight(1f)) { Text("Save") }
            }
        },
    ) { padding ->
        val preview = @Composable { modifier: Modifier ->
            Column(modifier) {
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                    WidgetPreview(sections, config.copy(order = order), previewHeight, maxHeight)
                }
                Spacer(Modifier.height(8.dp))
                Subtle("Preview at another size. Your widget stays as big as you made it.")
                ChipRow(previewSizes, previewSizes.first { it.second == previewHeight }, { it.first }) {
                    previewHeight = it.second
                }
            }
        }
        val settings = @Composable { modifier: Modifier ->
            Column(modifier.verticalScroll(rememberScrollState())) {
                SectionTitle("Lists")
                Subtle(
                    "Top of this list is top of the widget. Fixed numbers get their space first; " +
                        "\"As many as fit\" lists share the rest.",
                )
                Spacer(Modifier.height(8.dp))
                order.forEachIndexed { index, key ->
                    val section = sections.first { it.key == key }
                    ListSettingsCard(
                        section = section,
                        shown = key !in config.hidden,
                        count = config.count(key),
                        canMoveUp = index > 0,
                        canMoveDown = index < order.lastIndex,
                        onShown = { show ->
                            config = config.copy(hidden = if (show) config.hidden - key else config.hidden + key)
                        },
                        onCount = { n -> config = config.copy(counts = config.counts + (key to n)) },
                        onMove = { delta ->
                            val list = order.toMutableList()
                            list.add(index + delta, list.removeAt(index))
                            config = config.copy(order = list)
                        },
                    )
                }

                Spacer(Modifier.height(16.dp))
                SectionTitle("Background")
                ChipRow(WidgetStyle.entries, config.style ?: WidgetStyle.CLEAR, { it.label }) { config = config.copy(style = it) }
                if (config.style == WidgetStyle.CLEAR) Subtle("On a light wallpaper, Dark glass is easier to read.")

                Spacer(Modifier.height(16.dp))
                SectionTitle("Text size")
                ChipRow(WidgetTextSize.entries, config.textSize, { it.label }) { config = config.copy(textSize = it) }

                Spacer(Modifier.height(16.dp))
                Subtle("Resize the widget on your home screen any time; it re-fits itself.")
                Spacer(Modifier.height(24.dp))
            }
        }

        // The preview stays in view while you change things: beside the settings on a wide screen, above them otherwise.
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            if (maxWidth >= 600.dp) {
                Row(Modifier.fillMaxSize().padding(horizontal = MARGIN), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    settings(Modifier.weight(1f))
                    preview(Modifier.weight(1f))
                }
            } else {
                val previewMax = maxHeight * 0.45f
                Column(Modifier.fillMaxSize().padding(horizontal = MARGIN)) {
                    preview(Modifier.heightIn(max = previewMax))
                    Spacer(Modifier.height(8.dp))
                    settings(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ListSettingsCard(
    section: StoredSection,
    shown: Boolean,
    count: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onShown: (Boolean) -> Unit,
    onCount: (Int) -> Unit,
    onMove: (Int) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column {
                IconButton(onClick = { onMove(-1) }, enabled = canMoveUp) {
                    Icon(Icons.Default.KeyboardArrowUp, "Move ${section.name} up")
                }
                IconButton(onClick = { onMove(1) }, enabled = canMoveDown) {
                    Icon(Icons.Default.KeyboardArrowDown, "Move ${section.name} down")
                }
            }
            Box(Modifier.size(12.dp).clip(CircleShape).background(section.color?.main ?: MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(section.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box {
                    TextButton(onClick = { menu = true }, enabled = shown, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text(if (count == FILL) "As many as fit" else "$count item${if (count == 1) "" else "s"}")
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("As many as fit") }, onClick = { menu = false; onCount(FILL) }, trailingIcon = { if (count == FILL) ChosenMark() })
                        (1..9).forEach { n ->
                            DropdownMenuItem(text = { Text("$n") }, onClick = { menu = false; onCount(n) }, trailingIcon = { if (count == n) ChosenMark() })
                        }
                    }
                }
            }
            Switch(
                checked = shown,
                onCheckedChange = onShown,
                modifier = Modifier.semantics { contentDescription = "Show ${section.name}" },
            )
        }
    }
}

/** Whether the phone itself is in dark theme. The app's own choice also changes what [isSystemInDarkTheme] says. */
@Composable
private fun phoneIsDark(): Boolean {
    val app = isSystemInDarkTheme()
    if (LookPrefs.themeMode == ThemeMode.SYSTEM) return app
    return when (LocalContext.current.getSystemService(UiModeManager::class.java).nightMode) {
        UiModeManager.MODE_NIGHT_YES -> true
        UiModeManager.MODE_NIGHT_NO -> false
        else -> app // on a schedule, and Android doesn't say which it is now
    }
}

/** A close copy of the home-screen widget, drawn with regular Compose and shrunk to fit [maxHeight]. */
@Composable
private fun WidgetPreview(all: List<StoredSection>, config: WidgetConfig, heightDp: Int, maxHeight: Dp) {
    val sections = config.apply(all)
    val fontScale = LocalDensity.current.fontScale
    val plan = planWidget(sections, config, heightDp.toFloat(), fontScale)
    val style = config.style ?: WidgetStyle.CLEAR
    val solid = style == WidgetStyle.SOLID
    val dark = phoneIsDark() // as on the home screen, whatever the app's own theme is
    val context = LocalContext.current
    val phone = remember(context, dark) {
        val mode = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        context.createConfigurationContext(Configuration().apply { uiMode = mode })
    }
    val fullHeight = (heightDp + 32).dp
    val scale = if (maxHeight < fullHeight) maxHeight / fullHeight else 1f
    val text = if (solid) Color(phone.getColor(GlanceR.color.glance_colorOnSurface)) else Color.White
    val subtle = if (solid) Color(phone.getColor(GlanceR.color.glance_colorOnSurfaceVariant)) else Color(0xD9FFFFFF)
    val shown = sections.take(plan.lines.size)
    Box(
        // One description for the whole picture, not every line of it.
        Modifier.clearAndSetSemantics {
            contentDescription = if (shown.isEmpty()) "Preview: no lists shown" else "Preview: " + shown.joinToString(", then ") { it.name }
        }.fillMaxWidth().height(fullHeight * scale).clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2A1638), Color(0xFF7A2F66), Color(0xFF3B1F4A)))),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.requiredSize(190.dp, heightDp.dp).scale(scale).clip(RoundedCornerShape(20.dp)).background(
                when (style) {
                    WidgetStyle.CLEAR -> Color.Transparent
                    WidgetStyle.GLASS -> GLASS_COLOR
                    WidgetStyle.SOLID -> Color(phone.getColor(GlanceR.color.glance_colorWidgetBackground))
                }
            ).padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column {
                if (sections.isEmpty()) Text("No lists shown", color = subtle, fontSize = 13.sp)
                shown.forEachIndexed { i, s ->
                    if (i > 0) Spacer(Modifier.height(8.dp))
                    val font = plan.fontSize
                    val nameColor = if (solid) solidNameColor(s.color, dark) else nameColor(style, s.color)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(s.color?.main ?: Color(0xFF9C7BF2)))
                        Spacer(Modifier.width(6.dp))
                        Text(s.name, color = nameColor, fontWeight = FontWeight.Bold, fontSize = (font + 1).sp, maxLines = 1)
                    }
                    if (s.top.isEmpty()) {
                        Text("All clear!", color = subtle, fontSize = font.sp)
                    } else {
                        val cap = plan.lines.getOrElse(i) { 1 }.coerceIn(1, MAX_LINES)
                        val allowMore = config.count(s.key) == FILL
                        val showMore = allowMore && s.total - minOf(cap, s.top.size) > 0 && cap >= 4
                        val itemCount = minOf(if (showMore) cap - 1 else cap, s.top.size)
                        s.top.take(itemCount).forEachIndexed { n, t ->
                            Text("${n + 1}. $t", color = text, fontSize = font.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (showMore) Text("+${s.total - itemCount} more", color = subtle, fontSize = (font - 1).sp)
                    }
                }
            }
        }
    }
}
