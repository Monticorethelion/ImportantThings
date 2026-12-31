package io.github.monticorethelion.importantthings

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Each person's color. [main] is the bright swatch, [deep] is readable as text on light backgrounds. */
enum class AccentColor(val label: String, main: Long, deep: Long) {
    PINK("Pink", 0xFFF0508A, 0xFFC2185B),
    YELLOW("Yellow", 0xFFFFC928, 0xFF8F6400),
    ORANGE("Orange", 0xFFFF8A3D, 0xFFB94F00),
    RED("Red", 0xFFE5534B, 0xFFB3261E),
    PURPLE("Purple", 0xFF9C7BF2, 0xFF6A4BC4),
    BLUE("Blue", 0xFF4A8CF7, 0xFF1E5FC7),
    TEAL("Teal", 0xFF26B5A6, 0xFF00796B),
    GREEN("Green", 0xFF5DBB63, 0xFF2E7D32);

    val main = Color(main)
    val deep = Color(deep)

    companion object {
        fun from(name: String?): AccentColor? = entries.firstOrNull { it.name == name }
    }
}

enum class WidgetStyle(val label: String) { CLEAR("Clear"), GLASS("Dark glass"), SOLID("Solid") }

enum class ThemeMode(val label: String) { SYSTEM("Match phone"), LIGHT("Light"), DARK("Dark") }

/** Look-and-feel settings kept on this phone. */
object LookPrefs {
    private const val PREFS = "look"
    private var ready = false

    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set
    var wallpaperColors by mutableStateOf(false)
        private set
    var widgetStyle by mutableStateOf(WidgetStyle.CLEAR)
        private set

    /** Read directly by the widgets, which may run without the app open. */
    fun widgetStyle(context: Context): WidgetStyle =
        runCatching {
            WidgetStyle.valueOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("widget", null)!!)
        }.getOrDefault(WidgetStyle.CLEAR)

    fun setWidgetStyle(context: Context, style: WidgetStyle) {
        widgetStyle = style
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("widget", style.name).apply()
    }

    /** Until you've swiped an item, or tapped Hide tip, the list says that you can. */
    fun swipeTip(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("swipe-tip", true)

    fun hideSwipeTip(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("swipe-tip", false).apply()

    fun init(context: Context) {
        if (ready) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        themeMode = runCatching { ThemeMode.valueOf(p.getString("mode", null)!!) }.getOrDefault(ThemeMode.SYSTEM)
        wallpaperColors = p.getBoolean("wallpaper", false)
        widgetStyle = widgetStyle(context)
        ready = true
        tellAndroid(context)
    }

    /** So the launch screen, drawn before the app runs, already has the chosen theme (Android 12 and later). */
    private fun tellAndroid(context: Context) {
        if (Build.VERSION.SDK_INT < 31) return
        context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (themeMode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
            }
        )
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        themeMode = mode
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("mode", mode.name).apply()
        tellAndroid(context)
    }

    fun setWallpaperColors(context: Context, on: Boolean) {
        wallpaperColors = on
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("wallpaper", on).apply()
    }
}

@OptIn(ExperimentalTextApi::class)
private fun nunito(weight: Int) = Font(
    R.font.nunito,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Nunito = FontFamily(nunito(400), nunito(500), nunito(600), nunito(700), nunito(800), nunito(900))

private val AppTypography: Typography = Typography().run {
    fun TextStyle.n(weight: FontWeight? = null) = copy(fontFamily = Nunito, fontWeight = weight ?: fontWeight)
    Typography(
        displayLarge = displayLarge.n(FontWeight.ExtraBold),
        displayMedium = displayMedium.n(FontWeight.ExtraBold),
        displaySmall = displaySmall.n(FontWeight.ExtraBold),
        headlineLarge = headlineLarge.n(FontWeight.ExtraBold),
        headlineMedium = headlineMedium.n(FontWeight.ExtraBold),
        headlineSmall = headlineSmall.n(FontWeight.ExtraBold),
        titleLarge = titleLarge.n(FontWeight.ExtraBold),
        titleMedium = titleMedium.n(FontWeight.Bold),
        titleSmall = titleSmall.n(FontWeight.Bold),
        bodyLarge = bodyLarge.n(FontWeight.Medium),
        bodyMedium = bodyMedium.n(FontWeight.Medium),
        bodySmall = bodySmall.n(),
        labelLarge = labelLarge.n(FontWeight.Bold),
        labelMedium = labelMedium.n(FontWeight.Bold),
        labelSmall = labelSmall.n(FontWeight.Bold),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Warm, soft palette used unless "Wallpaper colors" is on. */
private val LightPalette = lightColorScheme(
    primary = Color(0xFF7A4FD6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE3FF),
    onPrimaryContainer = Color(0xFF2A1260),
    secondaryContainer = Color(0xFFF4E9EE),
    background = Color(0xFFFFF8F4),
    onBackground = Color(0xFF241A1D),
    surface = Color(0xFFFFF8F4),
    onSurface = Color(0xFF241A1D),
    surfaceVariant = Color(0xFFF3E6E8),
    onSurfaceVariant = Color(0xFF6E5C62),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFDFB),
    surfaceContainerHigh = Color(0xFFF8EEEC),
    surfaceContainerHighest = Color(0xFFF2E6E6),
    // The clock's AM/PM switch uses these; Material's own would be a stray pink.
    tertiary = Color(0xFF7A4FD6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE3FF),
    onTertiaryContainer = Color(0xFF2A1260),
    inverseSurface = Color(0xFF33272B),
    inverseOnSurface = Color(0xFFF9EEF0),
    inversePrimary = Color(0xFFC9B3FF),
    outline = Color(0xFF8A747B),
    outlineVariant = Color(0xFFEBDCDF),
)

private val DarkPalette = darkColorScheme(
    primary = Color(0xFFC9B3FF),
    onPrimary = Color(0xFF2A1260),
    primaryContainer = Color(0xFF41307A),
    onPrimaryContainer = Color(0xFFEDE3FF),
    secondaryContainer = Color(0xFF3A2D33),
    background = Color(0xFF17121A),
    onBackground = Color(0xFFF1E4EA),
    surface = Color(0xFF17121A),
    onSurface = Color(0xFFF1E4EA),
    surfaceVariant = Color(0xFF3A3038),
    onSurfaceVariant = Color(0xFFC9B9C2),
    surfaceContainerLowest = Color(0xFF120E14),
    surfaceContainerLow = Color(0xFF1F1922),
    surfaceContainer = Color(0xFF241D27),
    surfaceContainerHigh = Color(0xFF2E2631),
    surfaceContainerHighest = Color(0xFF39303C),
    tertiary = Color(0xFFC9B3FF),
    onTertiary = Color(0xFF2A1260),
    tertiaryContainer = Color(0xFF41307A),
    onTertiaryContainer = Color(0xFFEDE3FF),
    inverseSurface = Color(0xFFF1E4EA),
    inverseOnSurface = Color(0xFF33272B),
    inversePrimary = Color(0xFF6A4BC4),
    outline = Color(0xFF9A8A96),
    outlineVariant = Color(0xFF433842),
)

@Composable
fun isAppInDarkTheme(): Boolean = when (LookPrefs.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    LookPrefs.init(context)
    val dark = isAppInDarkTheme()
    val scheme = when {
        LookPrefs.wallpaperColors && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkPalette
        else -> LightPalette
    }
    SystemBarsFollowTheme(dark)
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
}

/** The person's color, readable on the current background. */
@Composable
fun AccentColor.onScreen(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) main else deep

/** Dark or white, whichever is easier to read on [color] (at least 4.8:1 on every accent used as a button). */
fun readableOn(color: Color): Color = if (color.luminance() > 0.18f) Color(0xFF1D1600) else Color.White

/** Cards of items still to do. In dark theme they're lighter than the background, or they'd have no visible edge. */
@Composable
fun activeCardColor(): Color = MaterialTheme.colorScheme.run {
    if (background.luminance() < 0.5f) surfaceContainerHigh else surfaceContainerLowest
}

/** Cards of finished items: quieter than [activeCardColor]. */
@Composable
fun doneCardColor(): Color = MaterialTheme.colorScheme.run {
    if (background.luminance() < 0.5f) surfaceContainerLow else surfaceContainerHigh
}

private fun ColorScheme.withAccent(accent: AccentColor, dark: Boolean): ColorScheme {
    // Nudged a little further from the background, so colored text is readable on tinted cards too (4.8:1 or better).
    val strong = if (dark) lerp(accent.main, Color.White, 0.15f) else lerp(accent.deep, Color.Black, 0.05f)
    val onStrong = readableOn(strong)
    return copy(
        primary = strong,
        onPrimary = onStrong,
        primaryContainer = lerp(surface, accent.main, if (dark) 0.35f else 0.28f),
        onPrimaryContainer = onSurface,
        secondaryContainer = lerp(surface, accent.main, if (dark) 0.22f else 0.14f),
        onSecondaryContainer = onSurface,
        tertiary = strong,
        onTertiary = onStrong,
        tertiaryContainer = lerp(surface, accent.main, if (dark) 0.35f else 0.28f),
        onTertiaryContainer = onSurface,
        inversePrimary = if (dark) lerp(accent.deep, Color.Black, 0.1f) else lerp(accent.main, Color.White, 0.25f), // "Undo"
        surfaceTint = accent.main,
    )
}

/** Tints everything inside with a person's color (tab, checkboxes, buttons, header). */
@Composable
fun AccentTheme(accent: AccentColor?, content: @Composable () -> Unit) {
    if (accent == null) {
        content()
        return
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.withAccent(accent, dark),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}
