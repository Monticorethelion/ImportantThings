package io.github.monticorethelion.importantthings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColor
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
import org.json.JSONArray
import org.json.JSONObject

/** One person's list as the widgets and overview show it. */
class WidgetSection(val name: String, val color: AccentColor?, items: List<Item>) {
    private val active = items.filter { it.isActive(System.currentTimeMillis()) }.sortedBy { it.order }
    val top: List<String> = active.take(TOP_COUNT).map { it.text }
    val more: Int = (active.size - TOP_COUNT).coerceAtLeast(0)

    companion object {
        /** Stored per list; the widget shows as many as fit. */
        const val TOP_COUNT = 10
    }
}

private data class StoredSection(val name: String, val color: AccentColor?, val top: List<String>, val more: Int) {
    val total get() = top.size + more
}

/** A widget Column holds at most 10 children. */
private const val MAX_LINES = 10

/** How many lines each list gets, and the text size that makes it fit. */
private class Plan(val fontSize: Float, val lines: List<Int>)

/**
 * Fits the lists into [heightDp]: every list gets at least 3 lines (or as many
 * items as it has), then spare lines go round-robin to lists with more items.
 * Shrinks the text a little if 3 each won't fit.
 */
private fun plan(sections: List<StoredSection>, heightDp: Float, fontScale: Float): Plan {
    val n = sections.size
    // Lines a list could use: its stored items, plus a "+N more" line if there are more.
    val wanted = sections.map { s -> if (s.top.isEmpty()) 1 else minOf(MAX_LINES, s.top.size + if (s.more > 0) 1 else 0) }
    var last = Plan(11f, wanted.map { minOf(it, 3) })
    for (font in listOf(13f, 12f, 11f)) {
        val lineH = font * 1.5f * fontScale
        val headerH = (font + 1) * 1.5f * fontScale + 2f
        val usable = heightDp - 24f - n * headerH - (n - 1).coerceAtLeast(0) * 8f
        var budget = (usable / lineH).toInt()
        val lines = wanted.map { minOf(it, 3) }.toMutableList()
        budget -= lines.sum()
        if (budget < 0) {
            last = Plan(font, lines)
            continue
        }
        var gave = true
        while (budget > 0 && gave) {
            gave = false
            for (i in 0 until n) {
                if (budget > 0 && lines[i] < wanted[i]) {
                    lines[i]++
                    budget--
                    gave = true
                }
            }
        }
        return Plan(font, lines)
    }
    return last
}

enum class WidgetKind { BOTH, MINE, NEXT }

/**
 * Home-screen widgets. Three sizes in the widget picker:
 *  - BOTH: top items of both lists (3x2)
 *  - MINE: top items of your own list (2x2)
 *  - NEXT: just the #1 item of each list (2x1)
 */
abstract class ListsWidget(private val kind: WidgetKind) : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sections = load(context)
        val style = LookPrefs.widgetStyle(context)
        fontScale = context.resources.configuration.fontScale
        provideContent { GlanceTheme { Content(sections, style) } }
    }

    private var style = WidgetStyle.CLEAR
    private var fontScale = 1f

    /** Text colors: white over the wallpaper for Clear and Dark glass, theme colors for Solid. */
    @Composable
    private fun textColor(): GlanceColor =
        if (style == WidgetStyle.SOLID) GlanceTheme.colors.onSurface else ColorProvider(day = Color.White, night = Color.White)

    @Composable
    private fun subtleColor(): GlanceColor =
        if (style == WidgetStyle.SOLID) GlanceTheme.colors.onSurfaceVariant
        else ColorProvider(day = Color(0xD9FFFFFF), night = Color(0xD9FFFFFF))

    @Composable
    private fun Content(all: List<StoredSection>, widgetStyle: WidgetStyle) {
        style = widgetStyle
        val base = GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(20.dp)
        val withBackground = when (widgetStyle) {
            WidgetStyle.CLEAR -> base
            WidgetStyle.GLASS -> base.background(ColorProvider(day = Color(0x66000000), night = Color(0x66000000)))
            WidgetStyle.SOLID -> base.background(GlanceTheme.colors.widgetBackground)
        }
        val sections = if (kind == WidgetKind.MINE) all.take(1) else all
        val layout = plan(sections, LocalSize.current.height.value, fontScale)
        Column(
            withBackground
                .padding(horizontal = 14.dp, vertical = if (kind == WidgetKind.NEXT) 8.dp else 12.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = if (kind == WidgetKind.NEXT) Alignment.CenterVertically else Alignment.Top,
        ) {
            if (sections.isEmpty()) {
                Text("Open Important Things to load your lists", style = TextStyle(color = textColor(), fontSize = 13.sp))
            }
            sections.forEachIndexed { i, s ->
                if (kind == WidgetKind.NEXT) {
                    NextUpRow(s)
                    if (i < sections.lastIndex) Spacer(GlanceModifier.height(4.dp))
                } else {
                    if (i > 0) Spacer(GlanceModifier.height(8.dp))
                    Section(s, layout.lines.getOrElse(i) { 3 }, layout.fontSize)
                }
            }
        }
    }

    @Composable
    private fun Dot(color: AccentColor?) {
        Box(
            GlanceModifier.size(10.dp).cornerRadius(5.dp)
                .background(ColorProvider(day = color?.main ?: Color(0xFF9C7BF2), night = color?.main ?: Color(0xFF9C7BF2))),
        ) {}
    }

    private fun nameColor(color: AccentColor?) =
        if (style == WidgetStyle.SOLID) {
            ColorProvider(day = color?.deep ?: Color(0xFF6A4BC4), night = color?.main ?: Color(0xFFC9B3FF))
        } else {
            ColorProvider(day = color?.main ?: Color(0xFFC9B3FF), night = color?.main ?: Color(0xFFC9B3FF))
        }

    @Composable
    private fun Section(s: StoredSection, lines: Int, font: Float) {
        // Each list gets its own Column: a widget Column shows at most 10 children,
        // so putting both lists' lines in one Column cut off the second list.
        Column(GlanceModifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(s.color)
                Spacer(GlanceModifier.width(6.dp))
                Text(s.name, maxLines = 1, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = (font + 1).sp, color = nameColor(s.color)))
            }
            if (s.top.isEmpty()) {
                Text("All clear!", style = TextStyle(fontSize = font.sp, color = subtleColor()))
            } else {
                SectionItems(s, lines.coerceAtMost(MAX_LINES), font)
            }
        }
    }

    @Composable
    private fun SectionItems(s: StoredSection, lines: Int, font: Float) {
        // Use the last line for "+N more" when something is hidden and there's room for it.
        val hiddenIfAllLines = s.total - minOf(lines, s.top.size)
        val showMoreLine = hiddenIfAllLines > 0 && lines >= 4
        val itemCount = minOf(if (showMoreLine) lines - 1 else lines, s.top.size)
        Column(GlanceModifier.fillMaxWidth()) {
            s.top.take(itemCount).forEachIndexed { n, text ->
                Text(
                    "${n + 1}. $text",
                    maxLines = 1,
                    style = TextStyle(fontSize = font.sp, color = textColor()),
                    modifier = GlanceModifier.fillMaxWidth(),
                )
            }
            if (showMoreLine) {
                Text("+${s.total - itemCount} more", style = TextStyle(fontSize = (font - 1).sp, color = subtleColor()))
            }
        }
    }

    @Composable
    private fun NextUpRow(s: StoredSection) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Dot(s.color)
            Spacer(GlanceModifier.width(6.dp))
            Text(
                s.top.firstOrNull() ?: "All clear!",
                maxLines = 1,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = textColor()),
            )
        }
    }

    companion object {
        private const val PREFS = "widget"

        /** Saves the latest lists and redraws any widgets on the home screen. */
        suspend fun update(context: Context, sections: List<WidgetSection>) {
            val json = JSONArray()
            sections.forEach { s ->
                json.put(
                    JSONObject().put("name", s.name).put("color", s.color?.name ?: "")
                        .put("top", JSONArray(s.top)).put("more", s.more)
                )
            }
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getString("data", null) == json.toString()) return
            prefs.edit { putString("data", json.toString()) }
            redrawAll(context)
        }

        /** Clears the widgets, e.g. after signing out. */
        suspend fun clear(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { clear() }
            redrawAll(context)
        }

        suspend fun redrawAll(context: Context) {
            QuickViewWidget().updateAll(context)
            MyListWidget().updateAll(context)
            NextUpWidget().updateAll(context)
        }

        private fun load(context: Context): List<StoredSection> {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("data", null)
                ?: return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val top = o.getJSONArray("top")
                    StoredSection(
                        o.getString("name"),
                        AccentColor.from(o.optString("color")),
                        (0 until top.length()).map { top.getString(it) },
                        o.getInt("more"),
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}

class QuickViewWidget : ListsWidget(WidgetKind.BOTH)
class MyListWidget : ListsWidget(WidgetKind.MINE)
class NextUpWidget : ListsWidget(WidgetKind.NEXT)

class QuickViewWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickViewWidget()
}

class MyListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MyListWidget()
}

class NextUpWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextUpWidget()
}
