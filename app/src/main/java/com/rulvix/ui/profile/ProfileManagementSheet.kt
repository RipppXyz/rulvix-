package com.rulvix.ui.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * "Manage profiles" entry point. Opens the shared Netflix-style chooser already in Edit mode
 * (pencil overlays, Add Profile, Edit Profile, Delete Profile).
 */
@Composable
fun ProfileManagementSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ProfileChooserScreen(
            canGoBack = true,
            startInEdit = true,
            onFinished = onDismiss,
            modifier = modifier
        )
    }
}
