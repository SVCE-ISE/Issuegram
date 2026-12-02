package com.svce.issuegram.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import com.svce.issuegram.ui.theme.ExpressiveTextStyles

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Text(
        text = text.toUpperCase(Locale.current),
        style = ExpressiveTextStyles.eyebrow,
        color = color,
        modifier = modifier
    )
}
