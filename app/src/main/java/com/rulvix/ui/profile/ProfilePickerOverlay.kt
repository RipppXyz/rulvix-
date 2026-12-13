package com.rulvix.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Cold-start "Choose your profile" screen. Rendered over the app until a profile is picked.
 */
@Composable
fun ProfilePickerOverlay(
    visible: Boolean,
    onPicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(200)),
        modifier = modifier
    ) {
        ProfileChooserScreen(
            canGoBack = false,
            startInEdit = false,
            onFinished = onPicked
        )
    }
}
