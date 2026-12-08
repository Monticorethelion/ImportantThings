@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.monticorethelion.importantthings

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var config by remember { mutableStateOf(initial) }
    var previewHeight by remember { mutableIntStateOf(250) }
    val order = (config.order + sections.map { it.key }).distinct().filter { key -> sections.any { it.key == key } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = TopAndSides,
        topBar = {
            TopAppBar(
                title = { Text("Widget settings", style = MaterialTheme.typography.headlineSmall) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(onClick = { onSave(config.copy(order = order)) }, modifier = Modifier.weight(1f)) { Text("Save") }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = 20.dp).fillMaxSize().verticalScroll(rememberScrollState()),
        ) {
            Text("Lists", style = MaterialTheme.typography.titleMedium)
            Text(
                "Top of this list is top of the widget. Fixed numbers get their space first; " +
                    "\"As many as fit\" lists share the rest.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            Text("Background", style = MaterialTheme.typography.titleMedium)
            ChipRow(WidgetStyle.entries, config.style ?: WidgetStyle.CLEAR, { it.label }) { config = config.copy(style = it) }

            Spacer(Modifier.height(16.dp))
            Text("Text size", style = MaterialTheme.typography.titleMedium)
            ChipRow(WidgetTextSize.entries, config.textSize, { it.label }) { config = config.copy(textSize = it) }

            Spacer(Modifier.height(16.dp))
            Text("Preview", style = MaterialTheme.typography.titleMedium)
            Text(
                "Resize the widget on your home screen any time; it re-fits itself.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChipRow(previewSizes.map { it.second }, previewHeight, { h -> previewSizes.first { it.second == h }.first }) {
                previewHeight = it
            }
            Spacer(Modifier.height(8.dp))
            WidgetPreview(sections, config.copy(order = order), previewHeight)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onPick(o) }, label = { Text(label(o)) })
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
                IconButton(onClick = { onMove(-1) }, enabled = canMoveUp, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.KeyboardArrowUp, "Move up")
                }
                IconButton(onClick = { onMove(1) }, enabled = canMoveDown, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown, "Move down")
                }
            }
            Box(Modifier.size(12.dp).clip(CircleShape).background(section.color?.main ?: MaterialTheme.colorScheme.primary))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(section.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box {
                    TextButton(onClick = { menu = true }, enabled = shown, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text(if (count == FILL) "As many as fit ▾" else "$count item${if (count == 1) "" else "s"} ▾")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("As many as fit") }, onClick = { menu = false; onCount(FILL) })
                        (1..9).forEach { n ->
                            DropdownMenuItem(text = { Text("$n") }, onClick = { menu = false; onCount(n) })
                        }
                    }
                }
            }
            Switch(checked = shown, onCheckedChange = onShown)
        }
    }
}

/** A close copy of the home-screen widget, drawn with regular Compose. */
@Composable
private fun WidgetPreview(all: List<StoredSection>, config: WidgetConfig, heightDp: Int) {
    val sections = config.apply(all)
    val fontScale = LocalDensity.current.fontScale
    val plan = planWidget(sections, config, heightDp.toFloat(), fontScale)
    val style = config.style ?: WidgetStyle.CLEAR
    val solid = style == WidgetStyle.SOLID
    val text = if (solid) MaterialTheme.colorScheme.onSurface else Color.White
    val subtle = if (solid) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xD9FFFFFF)
    Box(
        Modifier.fillMaxWidth().height((heightDp + 32).dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2A1638), Color(0xFF7A2F66), Color(0xFF3B1F4A)))),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.width(190.dp).height(heightDp.dp).clip(RoundedCornerShape(20.dp)).background(
                when (style) {
                    WidgetStyle.CLEAR -> Color.Transparent
                    WidgetStyle.GLASS -> Color(0x66000000)
                    WidgetStyle.SOLID -> MaterialTheme.colorScheme.surfaceContainerLowest
                }
            ).padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column {
                if (sections.isEmpty()) Text("No lists shown", color = subtle, fontSize = 13.sp)
                sections.forEachIndexed { i, s ->
                    if (i > 0) Spacer(Modifier.height(8.dp))
                    val font = plan.fontSize
                    val nameColor = s.color?.let { if (solid) it.deep else it.main } ?: if (solid) Color(0xFF6A4BC4) else Color(0xFFC9B3FF)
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
                            Text("${n + 1}. $t", color = text, fontSize = font.sp, maxLines = 1, overflow = TextOverflow.Clip)
                        }
                        if (showMore) Text("+${s.total - itemCount} more", color = subtle, fontSize = (font - 1).sp)
                    }
                }
            }
        }
    }
}
