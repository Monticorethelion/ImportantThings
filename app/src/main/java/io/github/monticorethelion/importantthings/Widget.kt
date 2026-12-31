package io.github.monticorethelion.importantthings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import androidx.glance.unit.ColorProvider as GlanceColor

/** A list's key is also the id of its tab in the app. */
const val LIST_ME = "me"
const val LIST_PARTNER = "partner"

/** One person's list as the widgets store and show it. [key] is [LIST_ME] or [LIST_PARTNER], [more] counts what [top] leaves out. */
data class StoredSection(val key: String, val name: String, val color: AccentColor?, val top: List<String>, val more: Int) {
    /** What fits in [lines] lines: the items, and how many are left if there's a line to say so. */
    fun fit(lines: Int, fill: Boolean): Pair<List<String>, Int?> {
        val cap = lines.coerceIn(1, MAX_LINES)
        val showMore = fill && cap >= 4 && (more > 0 || top.size > cap)
        val shown = top.take(if (showMore) cap - 1 else cap).mapIndexed { i, text -> "${i + 1}. $text" }
        return shown to if (showMore) top.size + more - shown.size else null
    }

    companion object {
        private const val TOP_COUNT = 9

        fun of(key: String, name: String, color: AccentColor?, items: List<Item>): StoredSection {
            val now = System.currentTimeMillis()
            val active = items.filter { it.parent == null && it.isActive(now) }.sortedBy { it.order }
            val top = active.take(TOP_COUNT).map { if (it.insideOpen > 0) "${it.text} (${it.insideOpen} left)" else it.text }
            return StoredSection(key, name, color, top, active.size - top.size)
        }
    }
}

private fun JSONArray.strings() = List(length()) { getString(it) }

enum class WidgetTextSize(val label: String, val scale: Float) { SMALL("Small", 0.88f), NORMAL("Normal", 1f), LARGE("Large", 1.15f) }

/** 0 items means "as many as fit". */
const val FILL = 0

/** One widget's settings: which lists, in what order, how many items each, and its background. */
data class WidgetConfig(
    val order: List<String> = listOf(LIST_ME, LIST_PARTNER),
    val hidden: Set<String> = emptySet(),
    val counts: Map<String, Int> = emptyMap(),
    val style: WidgetStyle? = null,
    val textSize: WidgetTextSize = WidgetTextSize.NORMAL,
) {
    fun count(key: String) = counts[key] ?: FILL

    fun toJson(): String = JSONObject()
        .put("order", JSONArray(order))
        .put("hidden", JSONArray(hidden.toList()))
        .put("counts", JSONObject(counts))
        .put("style", style?.name ?: "")
        .put("textSize", textSize.name)
        .toString()

    /** The lists this widget shows, in its order. */
    fun apply(sections: List<StoredSection>): List<StoredSection> =
        (order + sections.map { it.key }).distinct()
            .filter { it !in hidden }
            .mapNotNull { key -> sections.firstOrNull { it.key == key } }

    companion object {
        fun fromJson(raw: String?): WidgetConfig {
            if (raw == null) return WidgetConfig()
            return runCatching {
                val o = JSONObject(raw)
                val counts = o.getJSONObject("counts")
                WidgetConfig(
                    order = o.getJSONArray("order").strings(),
                    hidden = o.getJSONArray("hidden").strings().toSet(),
                    counts = counts.keys().asSequence().associateWith { counts.getInt(it) },
                    style = o.optString("style").toEnum<WidgetStyle>(),
                    textSize = o.optString("textSize").toEnum<WidgetTextSize>() ?: WidgetTextSize.NORMAL,
                )
            }.getOrDefault(WidgetConfig())
        }
    }
}

/** A widget Column holds at most 10 children. */
const val MAX_LINES = 10

/** Lines each shown list gets, and the text size that makes it fit. */
class WidgetPlan(val fontSize: Float, val lines: List<Int>)

/**
 * Shares the widget's height between the lists:
 *  - lists with a fixed number get that many lines first, in widget order;
 *  - "as many as fit" lists share what's left (round-robin);
 *  - every list keeps at least 1 line; text shrinks a little before items drop.
 */
fun planWidget(sections: List<StoredSection>, config: WidgetConfig, heightDp: Float, fontScale: Float): WidgetPlan {
    val n = sections.size
    if (n == 0) return WidgetPlan(13f, emptyList())
    val wanted = sections.map { s ->
        val count = config.count(s.key)
        when {
            s.top.isEmpty() -> 1
            count != FILL -> minOf(count, s.top.size)
            else -> minOf(MAX_LINES, s.top.size + if (s.more > 0) 1 else 0)
        }
    }
    // What we'd like to guarantee before shrinking text: fixed counts in full, 3 for "fill" lists.
    val comfortable = sections.mapIndexed { i, s -> if (config.count(s.key) == FILL) minOf(3, wanted[i]) else wanted[i] }

    fun budgetFor(font: Float): Int {
        val lineH = font * 1.5f * fontScale
        val headerH = (font + 1) * 1.5f * fontScale + 2f
        val usable = heightDp - 24f - n * headerH - (n - 1) * 8f
        return (usable / lineH).toInt()
    }

    val sizes = listOf(13f, 12f, 11f).map { it * config.textSize.scale }
    val font = sizes.firstOrNull { budgetFor(it) >= comfortable.sum() } ?: sizes.last()
    var budget = budgetFor(font)
    val lines = MutableList(n) { 1 }
    budget -= n
    // Fixed lists first, in order.
    for (i in 0 until n) {
        if (config.count(sections[i].key) != FILL) {
            val extra = minOf(wanted[i] - lines[i], budget).coerceAtLeast(0)
            lines[i] += extra
            budget -= extra
        }
    }
    // Then "fill" lists share the rest.
    var gave = true
    while (budget > 0 && gave) {
        gave = false
        for (i in 0 until n) {
            if (budget > 0 && config.count(sections[i].key) == FILL && lines[i] < wanted[i]) {
                lines[i]++
                budget--
                gave = true
            }
        }
    }
    return WidgetPlan(font, lines)
}

val GLASS_COLOR = Color(0x66000000)
val SUBTLE_COLOR = Color(0xD9FFFFFF)

/** The dot before a list's name. Without a color of its own it's purple, and so is the name. */
fun dotColor(accent: AccentColor?) = (accent ?: AccentColor.PURPLE).main

fun nameColor(accent: AccentColor?, onLight: Boolean): Color =
    if (onLight) (accent ?: AccentColor.PURPLE).deep else accent?.main ?: Color(0xFFC9B3FF)

private fun always(color: Color) = ColorProvider(day = color, night = color)

private val TAB_KEY = ActionParameters.Key<String>(MainActivity.EXTRA_TAB)

/** The home-screen widget. Each placed widget has its own [WidgetConfig]. */
class QuickViewWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val fontScale = context.resources.configuration.fontScale
        provideContent {
            // Read in here, keyed on the version: while a widget session is still running,
            // an update only redraws this content and doesn't call provideGlance again.
            val version by ListsWidget.version.collectAsState()
            val config = remember(version) { ListsWidget.config(context, appWidgetId) }
            val sections = remember(version) { config.apply(ListsWidget.load(context)) }
            val style = config.style ?: LookPrefs.widgetStyle(context)
            GlanceTheme {
                val plan = planWidget(sections, config, LocalSize.current.height.value, fontScale)
                Content(sections, plan, style, config)
            }
        }
    }

    @Composable
    private fun Content(sections: List<StoredSection>, plan: WidgetPlan, style: WidgetStyle, config: WidgetConfig) {
        val colors = WidgetColors(style)
        val base = GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(20.dp)
        val withBackground = when (style) {
            WidgetStyle.CLEAR -> base
            WidgetStyle.GLASS -> base.background(always(GLASS_COLOR))
            WidgetStyle.SOLID -> base.background(GlanceTheme.colors.widgetBackground)
        }
        Column(
            withBackground.padding(horizontal = 14.dp, vertical = 12.dp).clickable(actionStartActivity<MainActivity>()),
        ) {
            if (sections.isEmpty()) {
                Text(
                    if (ListsWidget.hasData) "No lists shown. Long-press → Settings to pick some."
                    else "Open Important Things to load your lists",
                    style = TextStyle(color = colors.text(), fontSize = 13.sp),
                )
            }
            sections.forEachIndexed { i, s ->
                if (i > 0) Spacer(GlanceModifier.height(8.dp))
                Section(s, plan.lines.getOrElse(i) { 1 }, plan.fontSize, config.count(s.key) == FILL, colors)
            }
        }
    }

    private class WidgetColors(style: WidgetStyle) {
        private val solid = style == WidgetStyle.SOLID

        @Composable
        fun text(): GlanceColor = if (solid) GlanceTheme.colors.onSurface else always(Color.White)

        @Composable
        fun subtle(): GlanceColor = if (solid) GlanceTheme.colors.onSurfaceVariant else always(SUBTLE_COLOR)

        fun name(color: AccentColor?): GlanceColor =
            ColorProvider(day = nameColor(color, onLight = solid), night = nameColor(color, onLight = false))
    }

    @Composable
    private fun Section(s: StoredSection, lines: Int, font: Float, fill: Boolean, colors: WidgetColors) {
        // Each list gets its own Column: a widget Column shows at most 10 children.
        // A tap opens that list.
        val open = actionStartActivity<MainActivity>(actionParametersOf(TAB_KEY to s.key))
        Column(GlanceModifier.fillMaxWidth().clickable(open)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.size(10.dp).cornerRadius(5.dp).background(always(dotColor(s.color)))) {}
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    s.name,
                    maxLines = 1,
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = (font + 1).sp, color = colors.name(s.color)),
                )
            }
            if (s.top.isEmpty()) {
                Text("All clear!", style = TextStyle(fontSize = font.sp, color = colors.subtle()))
            } else {
                val (items, left) = s.fit(lines, fill)
                Column(GlanceModifier.fillMaxWidth()) {
                    items.forEach { text ->
                        Text(
                            text,
                            maxLines = 1,
                            style = TextStyle(fontSize = font.sp, color = colors.text()),
                            modifier = GlanceModifier.fillMaxWidth(),
                        )
                    }
                    if (left != null) {
                        Text("+$left more", style = TextStyle(fontSize = (font - 1).sp, color = colors.subtle()))
                    }
                }
            }
        }
    }
}

class QuickViewWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickViewWidget()
}

/** Widget data and per-widget settings. */
object ListsWidget {
    private fun prefs(context: Context) = context.prefs("widget")

    /** Saved, but its redraw hasn't finished. If that was cancelled, the next update draws it. */
    private var undrawn: String? = null

    var hasData = false
        private set

    private val _version = MutableStateFlow(0)

    /** Goes up whenever the saved lists or a widget's settings change. */
    val version: StateFlow<Int> = _version

    /** Saves the latest lists and redraws the widgets. */
    suspend fun update(context: Context, sections: List<StoredSection>, keepPartner: Boolean = false) {
        RefreshWorker.changes++
        val json = JSONArray()
        // The other person's list hasn't loaded: the widget keeps the one it has.
        val kept = if (keepPartner) load(context).filter { it.key == LIST_PARTNER } else emptyList()
        (sections + kept).forEach { s ->
            json.put(
                JSONObject().put("key", s.key).put("name", s.name).put("color", s.color?.name ?: "")
                    .put("top", JSONArray(s.top)).put("more", s.more)
            )
        }
        val prefs = prefs(context)
        val data = json.toString()
        if (prefs.getString("data", null) == data && undrawn != data) return
        undrawn = data
        prefs.edit { putString("data", data) }
        redrawAll(context)
        if (undrawn == data) undrawn = null
    }

    /** Clears the widget data, e.g. after signing out (settings are kept). */
    suspend fun clear(context: Context) {
        RefreshWorker.changes++
        prefs(context).edit { remove("data") }
        redrawAll(context)
    }

    private suspend fun redrawAll(context: Context) {
        _version.update { it + 1 }
        QuickViewWidget().updateAll(context)
    }

    fun config(context: Context, appWidgetId: Int): WidgetConfig =
        WidgetConfig.fromJson(prefs(context).getString("config-$appWidgetId", null))

    suspend fun saveConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        prefs(context).edit { putString("config-$appWidgetId", config.toJson()) }
        _version.update { it + 1 }
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
        QuickViewWidget().update(context, glanceId)
    }

    fun load(context: Context): List<StoredSection> {
        val raw = prefs(context).getString("data", null) ?: return emptyList<StoredSection>().also { hasData = false }
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StoredSection(
                    // Older saved data had no key: first list is mine.
                    o.optString("key").ifEmpty { if (i == 0) LIST_ME else LIST_PARTNER },
                    o.getString("name"),
                    o.optString("color").toEnum<AccentColor>(),
                    o.getJSONArray("top").strings(),
                    o.getInt("more"),
                )
            }
        }.getOrDefault(emptyList()).also { hasData = it.isNotEmpty() }
    }
}
