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
        const val TOP_COUNT = 4
    }
}

private data class StoredSection(val name: String, val color: AccentColor?, val top: List<String>, val more: Int)

enum class WidgetKind { BOTH, MINE, NEXT }

/**
 * Home-screen widgets. Three sizes in the widget picker:
 *  - BOTH: top items of both lists (3x2)
 *  - MINE: top items of your own list (2x2)
 *  - NEXT: just the #1 item of each list (2x1)
 */
abstract class ListsWidget(private val kind: WidgetKind) : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sections = load(context)
        val style = LookPrefs.widgetStyle(context)
        provideContent { GlanceTheme { Content(sections, style) } }
    }

    private var style = WidgetStyle.CLEAR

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
                    if (i > 0) Spacer(GlanceModifier.height(10.dp))
                    Section(s)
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
    private fun Section(s: StoredSection) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(s.color)
            Spacer(GlanceModifier.width(6.dp))
            Text(s.name, style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, color = nameColor(s.color)))
        }
        Spacer(GlanceModifier.height(2.dp))
        if (s.top.isEmpty()) {
            Text("All clear!", style = TextStyle(fontSize = 13.sp, color = subtleColor()))
        }
        s.top.forEachIndexed { n, text ->
            Text(
                "${n + 1}. $text",
                maxLines = 1,
                style = TextStyle(fontSize = 13.sp, color = textColor()),
                modifier = GlanceModifier.fillMaxWidth(),
            )
        }
        if (s.more > 0) {
            Text("+${s.more} more", style = TextStyle(fontSize = 12.sp, color = subtleColor()))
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
