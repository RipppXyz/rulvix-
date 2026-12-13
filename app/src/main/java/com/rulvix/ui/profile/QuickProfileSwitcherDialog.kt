package com.rulvix.ui.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.chrisbanes.haze.HazeState

/**
 * Profile switcher. Shows the same chooser as the cold-start screen, with a back arrow at the
 * top-left; picking a profile or pressing back closes it.
 */
@Composable
fun QuickProfileSwitcherDialog(
    onDismissRequest: () -> Unit,
    onManageProfilesClick: () -> Unit,
    hazeState: HazeState? = null,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        ProfileChooserScreen(
            canGoBack = true,
            startInEdit = false,
            onFinished = onDismissRequest
        )
    }
}
