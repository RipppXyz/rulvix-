package com.rulvix.ui.profile

import androidx.compose.ui.geometry.Offset

/**
 * Screen position of the avatar in the bottom navbar's Profile tab. The profile chooser reads it so the
 * picked avatar lands exactly on top of the tab when the hand-off animation finishes.
 */
object ProfileTabAnchor {
    @Volatile var center: Offset? = null
    @Volatile var sizePx: Float = 0f
}
