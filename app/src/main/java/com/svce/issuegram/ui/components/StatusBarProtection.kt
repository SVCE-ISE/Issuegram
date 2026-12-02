package com.svce.issuegram.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity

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
