package com.rulvix.ui.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rulvix.ui.settings.SettingsRootScreen

@Composable
fun ProfileScreen(
    onNavigateToPage: (String) -> Unit,
    onOpenLibrary: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    SettingsRootScreen(
        onNavigateToPage = onNavigateToPage,
        onOpenLibrary = onOpenLibrary,
        modifier = modifier
    )
}
