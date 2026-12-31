package io.github.monticorethelion.importantthings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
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

/** One person's list as the widget shows it. [key] is [LIST_ME] or [LIST_PARTNER]. */
class WidgetSection(val key: String, val name: String, val color: AccentColor?, items: List<Item>) {
    private val active = items.filter { it.parent == null && it.isActive(System.currentTimeMillis()) }.sortedBy { it.order }
    val top: List<String> = active.take(TOP_COUNT).map { if (it.insideOpen > 0) "${it.text} (${it.insideOpen} left)" else it.text }
    val more: Int = (active.size - TOP_COUNT).coerceAtLeast(0)

    companion object {
        const val TOP_COUNT = 9
    }
}

data class StoredSection(val key: String, val name: String, val color: AccentColor?, val top: List<String>, val more: Int) {
    val total get() = top.size + more
}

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
        .put("counts", JSONObject(counts.mapValues { it.value }))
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
                val order = o.getJSONArray("order").let { a -> (0 until a.length()).map { a.getString(it) } }
                val hidden = o.getJSONArray("hidden").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                val countsJson = o.getJSONObject("counts")
                val counts = countsJson.keys().asSequence().associateWith { countsJson.getInt(it) }
                val style = runCatching { WidgetStyle.valueOf(o.getString("style")) }.getOrNull()
                val textSize = runCatching { WidgetTextSize.valueOf(o.getString("textSize")) }.getOrDefault(WidgetTextSize.NORMAL)
                WidgetConfig(order, hidden, counts, style, textSize)
            }.getOrDefault(WidgetConfig())
        }
    }
}

/** Behind the "Dark glass" widget. Dark enough for white text on a white wallpaper (7:1). */
val GLASS_COLOR = Color(0xA6000000)

/**
 * A person's name on a clear or glass widget. On glass it's a lighter tint of
 * their color, which stays readable (4.9:1 or better) on any wallpaper.
 */
fun nameColor(style: WidgetStyle, color: AccentColor?): Color {
    val main = color?.main ?: Color(0xFFC9B3FF)
    return if (style == WidgetStyle.GLASS) lerp(main, Color.White, 0.7f) else main
}

/** A person's name on the "Solid" widget, whose background follows the phone's theme, not the app's. */
fun solidNameColor(color: AccentColor?, dark: Boolean): Color =
    if (dark) lerp(color?.main ?: Color(0xFFC9B3FF), Color.White, 0.25f) else lerp(color?.deep ?: Color(0xFF6A4BC4), Color.Black, 0.05f)

/** A widget Column holds at most 10 children. */
const val MAX_LINES = 10

/** Lines each list gets, and the text size that makes it fit. Lists past the end of [lines] don't fit at all. */
class WidgetPlan(val fontSize: Float, val lines: List<Int>)

/**
 * Shares the widget's height between the lists:
 *  - lists with a fixed number get that many lines first, in widget order;
 *  - "as many as fit" lists share what's left (round-robin);
 *  - every list keeps at least 1 line; text shrinks a little before items drop;
 *  - if even that doesn't fit, the last list is left out rather than cut off.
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
    if (n > 1 && budgetFor(sizes.last()) < n) return planWidget(sections.dropLast(1), config, heightDp, fontScale)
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
        // Always a drawable, never a color or nothing: a placed widget is updated in place, and after a
        // color, Android kept that color when the style changed. (They're also round before Android 12.)
        val background = when (style) {
            WidgetStyle.CLEAR -> R.drawable.widget_clear
            WidgetStyle.GLASS -> R.drawable.widget_glass
            WidgetStyle.SOLID -> R.drawable.widget_solid
        }
        Column(
            base.background(ImageProvider(background)).padding(horizontal = 14.dp, vertical = 12.dp).clickable(actionStartActivity<MainActivity>()),
        ) {
            if (sections.isEmpty()) {
                Text(
                    if (ListsWidget.hasData) "No lists shown. Long-press here, then tap Settings or the pencil."
                    else "Open Important Things to load your lists",
                    style = TextStyle(color = colors.text(), fontSize = 13.sp),
                )
            }
            sections.take(plan.lines.size).forEachIndexed { i, s ->
                if (i > 0) Spacer(GlanceModifier.height(8.dp))
                Section(s, plan.lines.getOrElse(i) { 1 }, plan.fontSize, config.count(s.key) == FILL, colors)
            }
        }
    }

    private class WidgetColors(val style: WidgetStyle) {
        @Composable
        fun text(): GlanceColor =
            if (style == WidgetStyle.SOLID) GlanceTheme.colors.onSurface
            else ColorProvider(day = Color.White, night = Color.White)

        @Composable
        fun subtle(): GlanceColor =
            if (style == WidgetStyle.SOLID) GlanceTheme.colors.onSurfaceVariant
            else ColorProvider(day = Color(0xD9FFFFFF), night = Color(0xD9FFFFFF))

        fun name(color: AccentColor?): GlanceColor =
            if (style == WidgetStyle.SOLID) {
                ColorProvider(day = solidNameColor(color, false), night = solidNameColor(color, true))
            } else {
                val c = nameColor(style, color)
                ColorProvider(day = c, night = c)
            }
    }

    @Composable
    private fun Section(s: StoredSection, lines: Int, font: Float, allowMore: Boolean, colors: WidgetColors) {
        // Each list gets its own Column: a widget Column shows at most 10 children.
        // A tap opens that list.
        val open = actionStartActivity<MainActivity>(actionParametersOf(TAB_KEY to s.key))
        Column(GlanceModifier.fillMaxWidth().clickable(open)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dot = s.color?.main ?: Color(0xFF9C7BF2)
                Image(
                    ImageProvider(R.drawable.widget_dot),
                    contentDescription = null,
                    modifier = GlanceModifier.size(10.dp),
                    colorFilter = ColorFilter.tint(ColorProvider(day = dot, night = dot)),
                )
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
                val cap = lines.coerceIn(1, MAX_LINES)
                val hiddenIfAllLines = s.total - minOf(cap, s.top.size)
                val showMoreLine = allowMore && hiddenIfAllLines > 0 && cap >= 4
                val itemCount = minOf(if (showMoreLine) cap - 1 else cap, s.top.size)
                Column(GlanceModifier.fillMaxWidth()) {
                    s.top.take(itemCount).forEachIndexed { n, text ->
                        Text(
                            "${n + 1}. $text",
                            maxLines = 1,
                            style = TextStyle(fontSize = font.sp, color = colors.text()),
                            modifier = GlanceModifier.fillMaxWidth(),
                        )
                    }
                    if (showMoreLine) {
                        Text(
                            "+${s.total - itemCount} more",
                            style = TextStyle(fontSize = (font - 1).sp, color = colors.subtle()),
                        )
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
    private const val PREFS = "widget"

    /** Saved, but its redraw hasn't finished. If that was cancelled, the next update draws it. */
    private var undrawn: String? = null

    /** Goes up whenever the widget is updated or cleared, so a background refresh doesn't overwrite newer lists. */
    @Volatile
    var changes = 0

    var hasData = false
        private set

    private val _version = MutableStateFlow(0)

    /** Goes up whenever the saved lists or a widget's settings change. */
    val version: StateFlow<Int> = _version

    /** Saves the latest lists and redraws the widgets. */
    suspend fun update(context: Context, sections: List<WidgetSection>, keepPartner: Boolean = false) {
        changes++
        val json = JSONArray()
        val latest = sections.map { StoredSection(it.key, it.name, it.color, it.top, it.more) }
        // The other person's list hasn't loaded: the widget keeps the one it has.
        val kept = if (keepPartner) load(context).filter { it.key == LIST_PARTNER } else emptyList()
        (latest + kept).forEach { s ->
            json.put(
                JSONObject().put("key", s.key).put("name", s.name).put("color", s.color?.name ?: "")
                    .put("top", JSONArray(s.top)).put("more", s.more)
            )
        }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val data = json.toString()
        if (prefs.getString("data", null) == data && undrawn != data) return
        undrawn = data
        prefs.edit { putString("data", data) }
        redrawAll(context)
        if (undrawn == data) undrawn = null
    }

    /** True if there's one on the home screen already. */
    fun isPlaced(context: Context): Boolean =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, QuickViewWidgetReceiver::class.java)).isNotEmpty()

    /** Clears the widget data, e.g. after signing out (settings are kept). */
    suspend fun clear(context: Context) {
        changes++
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { remove("data") }
        redrawAll(context)
    }

    suspend fun redrawAll(context: Context) {
        _version.update { it + 1 }
        QuickViewWidget().updateAll(context)
    }

    fun config(context: Context, appWidgetId: Int): WidgetConfig =
        WidgetConfig.fromJson(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("config-$appWidgetId", null))

    suspend fun saveConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString("config-$appWidgetId", config.toJson()) }
        _version.update { it + 1 }
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
        QuickViewWidget().update(context, glanceId)
    }

    fun load(context: Context): List<StoredSection> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("data", null)
            ?: return emptyList<StoredSection>().also { hasData = false }
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val top = o.getJSONArray("top")
                StoredSection(
                    // Older saved data had no key: first list is mine.
                    o.optString("key").ifEmpty { if (i == 0) LIST_ME else LIST_PARTNER },
                    o.getString("name"),
                    AccentColor.from(o.optString("color")),
                    (0 until top.length()).map { top.getString(it) },
                    o.getInt("more"),
                )
            }
        }.getOrDefault(emptyList()).also { hasData = it.isNotEmpty() }
    }
}
