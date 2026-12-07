package io.github.monticorethelion.importantthings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import org.json.JSONArray
import org.json.JSONObject

/** One person's list as the widget and overview show it. */
class WidgetSection(val name: String, items: List<Item>) {
    private val active = items.filter { it.isActive(System.currentTimeMillis()) }.sortedBy { it.order }
    val top: List<String> = active.take(TOP_COUNT).map { it.text }
    val more: Int = (active.size - TOP_COUNT).coerceAtLeast(0)

    companion object {
        const val TOP_COUNT = 4
    }
}

private data class StoredSection(val name: String, val top: List<String>, val more: Int)

/** Home-screen widget showing the top few items of each list. */
class QuickViewWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sections = load(context)
        provideContent { GlanceTheme { Content(sections) } }
    }

    @Composable
    private fun Content(sections: List<StoredSection>) {
        Column(
            GlanceModifier.fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            if (sections.isEmpty()) {
                Text("Open Important Things to load your lists", style = TextStyle(color = GlanceTheme.colors.onSurface))
            }
            sections.forEachIndexed { i, s ->
                if (i > 0) Spacer(GlanceModifier.height(8.dp))
                Text(
                    s.name,
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, color = GlanceTheme.colors.primary),
                )
                if (s.top.isEmpty()) {
                    Text("Nothing right now", style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurfaceVariant))
                }
                s.top.forEachIndexed { n, text ->
                    Text("${n + 1}. $text", maxLines = 1, style = TextStyle(fontSize = 13.sp, color = GlanceTheme.colors.onSurface))
                }
                if (s.more > 0) {
                    Text("+${s.more} more", style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.onSurfaceVariant))
                }
            }
        }
    }

    companion object {
        private const val PREFS = "widget"

        /** Saves the latest lists and redraws any widgets on the home screen. */
        suspend fun update(context: Context, sections: List<WidgetSection>) {
            val json = JSONArray()
            sections.forEach { s ->
                json.put(JSONObject().put("name", s.name).put("top", JSONArray(s.top)).put("more", s.more))
            }
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getString("data", null) == json.toString()) return
            prefs.edit { putString("data", json.toString()) }
            QuickViewWidget().updateAll(context)
        }

        private fun load(context: Context): List<StoredSection> {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("data", null)
                ?: return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val top = o.getJSONArray("top")
                    StoredSection(o.getString("name"), (0 until top.length()).map { top.getString(it) }, o.getInt("more"))
                }
            }.getOrDefault(emptyList())
        }

        /** Clears the widget, e.g. after signing out. */
        suspend fun clear(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { clear() }
            QuickViewWidget().updateAll(context)
        }
    }
}

class QuickViewWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickViewWidget()
}
