@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package io.github.monticorethelion.importantthings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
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
