package com.svce.issuegram.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Forces light (white) status bar icons while [darkTopSurface] is true (e.g. camera viewfinder,
 * full-bleed hero photo, or satellite map tiles) and restores the system light/dark polarity on exit.
 */
@Composable
fun StatusBarIconContrast(darkTopSurface: Boolean) {
    val view = LocalView.current
    val isDarkTheme = isSystemInDarkTheme()
    DisposableEffect(view, darkTopSurface, isDarkTheme) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val defaultLightIcons = !isDarkTheme
        if (controller != null) {
            controller.isAppearanceLightStatusBars = if (darkTopSurface) false else defaultLightIcons
        }
        onDispose {
            controller?.isAppearanceLightStatusBars = defaultLightIcons
        }
    }
}

/**
 * Translucent gradient covering the status bar inset so system icons remain legible
 * when scrolling content or full-bleed photos pass behind the status bar.
 */
@Composable
fun StatusBarProtection(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface
) {
    val brush = remember(color) {
        Brush.verticalGradient(
            colors = listOf(
                color.copy(alpha = 0.85f),
                color.copy(alpha = 0.45f),
                Color.Transparent
            )
        )
    }
    val statusBarHeight = with(LocalDensity.current) {
        (WindowInsets.statusBars.getTop(this) * 1.15f).toDp()
    }
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(statusBarHeight)
            .background(brush = brush)
    )
}
