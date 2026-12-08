package io.github.monticorethelion.importantthings

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

/*
 * How the app handles Android's bars (edge-to-edge):
 *  - The status and navigation bars are see-through, with icons matching the
 *    app's light/dark setting (not the phone's), and no white scrim behind
 *    3-button navigation.
 *  - Screens pad only their top and sides (status bar, camera cutout, and the
 *    side nav bar in landscape).
 *  - Scrolling content draws behind the bottom bar but ends with BottomBarSpacer,
 *    so the last item always scrolls fully above it.
 *  - Content columns use imePadding, so the keyboard pushes them up; snackbars and
 *    bottom buttons pad themselves above the bar and keyboard.
 */

/** Keeps system bar icons readable for the app's own light/dark choice. Called from AppTheme. */
@Composable
fun SystemBarsFollowTheme(dark: Boolean) {
    val activity = LocalContext.current as? ComponentActivity ?: return
    LaunchedEffect(dark) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        if (Build.VERSION.SDK_INT >= 29) activity.window.isNavigationBarContrastEnforced = false
    }
}

/** Insets a screen pads itself by: everything except the bottom, which lists handle. */
val TopAndSides: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

/** Put at the end of scrolling content so its last item can scroll above the navigation bar. */
@Composable
fun BottomBarSpacer() {
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}
