package com.svce.issuegram.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import com.svce.issuegram.ui.screens.FeedScreenV6
import com.svce.issuegram.ui.screens.LoginScreen
import com.svce.issuegram.ui.theme.IssuegramTheme

/**
 * Multi-form-factor preview annotation covering Phone, Foldable, Tablet, and Desktop
 * per the Android Adaptive UI guidelines.
 */
@Preview(name = "Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "Foldable", device = Devices.FOLDABLE, showBackground = true)
@Preview(name = "Tablet", device = Devices.TABLET, showBackground = true)
@Preview(name = "Desktop", device = Devices.DESKTOP, showBackground = true)
annotation class FormFactorPreviews

@FormFactorPreviews
@Composable
private fun FeedScreenFormFactorPreview() {
    IssuegramTheme {
        FeedScreenV6()
    }
}

@FormFactorPreviews
@Composable
private fun LoginScreenFormFactorPreview() {
    IssuegramTheme {
        LoginScreen()
    }
}
