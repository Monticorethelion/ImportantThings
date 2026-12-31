@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package io.github.monticorethelion.importantthings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The clipboard, in the version for the app's current theme (which can differ from the phone's). */
@Composable
fun Illustration(modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Image(painterResource(if (dark) R.drawable.illustration_empty_dark else R.drawable.illustration_empty), null, modifier)
}

/** The space beside everything on the main screens. */
val MARGIN = 16.dp

/** Small secondary text. */
@Composable
fun Subtle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** One line that shrinks to fit instead of being cut off. For places that can't grow with large text. */
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    BasicText(
        text,
        modifier = modifier,
        style = style.copy(color = color),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
    )
}

/** The title in the top bar, which has a fixed height. */
@Composable
fun ScreenTitle(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    FitText(text, MaterialTheme.typography.headlineSmall, Modifier.semantics { heading() }, color)
}

/** The title of a part of a screen. Screen readers can jump between these. */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
) {
    Text(text, modifier = modifier.semantics { heading() }, style = style, color = color)
}

/**
 * Pick one of a few options. The chosen one is filled, so it stands out on any
 * card, and the chips wrap onto a new line when they don't fit.
 */
@Composable
fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    onPick: (T) -> Unit,
) {
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
        options.forEach { o ->
            FilterChip(
                selected = o == selected,
                onClick = { onPick(o) },
                label = { Text(label(o)) },
                modifier = Modifier.semantics { role = Role.RadioButton }, // it's a choice of one, not a checkbox
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

/** Marks the current choice in a menu. */
@Composable
fun ChosenMark() {
    Icon(Icons.Default.Check, "Chosen")
}

/** A list that didn't load: what happened, what to do, and a way to do it. */
@Composable
fun LoadError(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
        OutlinedButton(onClick = onRetry) { Text("Try again") }
    }
}

/** One of the main tabs. [color] is the person's dot, or null for a shared tab. */
class MainTab(val id: String, val label: String, val color: Color?)

private val TAB_PADDING = 6.dp // on each side; Material's own 16 dp pushes the last tab off a small phone
private val TAB_DOT = 8.dp
private val TAB_DOT_GAP = 6.dp

/** The main tabs, equally wide. If a label wouldn't fit (small phone, large text) they scroll sideways instead. */
@Composable
fun MainTabs(tabs: List<MainTab>, selected: Int, onSelect: (String) -> Unit) {
    val style = MaterialTheme.typography.titleSmall
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(tabs.map { it.label to (it.color != null) }, style, density) {
        with(density) {
            tabs.maxOf { t ->
                val dot = if (t.color != null) TAB_DOT + TAB_DOT_GAP else 0.dp
                measurer.measure(t.label, style, maxLines = 1).size.width.toDp() + dot + TAB_PADDING * 2
            }
        }
    }
    val content = @Composable {
        tabs.forEachIndexed { i, t ->
            Tab(
                selected = i == selected,
                onClick = { onSelect(t.id) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Row(
                    Modifier.heightIn(min = 48.dp).padding(horizontal = TAB_PADDING),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (t.color != null) {
                        Box(Modifier.size(TAB_DOT).clip(CircleShape).background(t.color))
                        Spacer(Modifier.width(TAB_DOT_GAP))
                    }
                    Text(
                        t.label,
                        modifier = Modifier.widthIn(max = 200.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = style,
                    )
                }
            }
        }
    }
    BoxWithConstraints {
        val background = MaterialTheme.colorScheme.background
        if (widest * tabs.size <= maxWidth) {
            PrimaryTabRow(
                selectedTabIndex = selected,
                containerColor = background,
                indicator = {
                    TabRowDefaults.PrimaryIndicator(
                        Modifier.tabIndicatorOffset(selected, matchContentSize = true),
                        width = Dp.Unspecified,
                    )
                },
            ) { content() }
        } else {
            // The row's own line is only as wide as the tabs, which can be narrower than the screen.
            HorizontalDivider(Modifier.align(Alignment.BottomStart))
            PrimaryScrollableTabRow(
                selectedTabIndex = selected,
                containerColor = Color.Transparent,
                edgePadding = 0.dp,
                divider = {},
            ) { content() }
        }
    }
}
