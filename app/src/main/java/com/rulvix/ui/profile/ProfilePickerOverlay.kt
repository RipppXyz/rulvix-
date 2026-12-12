package com.rulvix.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rulvix.R
import com.rulvix.data.profile.ProfileRepository
import com.rulvix.data.profile.UserProfile

/**
 * Cold-start "Choose your profile" screen (reference-app style): brand on top, a grid of profile
 * tiles with names underneath and an Edit tile. Only shown when more than one profile exists.
 * Deliberately cheap: static gradient, no blur, no haptics.
 */
@Composable
fun ProfilePickerOverlay(
    visible: Boolean,
    onPicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(350)),
        modifier = modifier
    ) {
        val profiles by ProfileRepository.profiles.collectAsState()
        var pendingUnlock by remember { mutableStateOf<UserProfile?>(null) }
        var showEdit by remember { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF5A0A10), Color(0xFF1A0507), Color.Black)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(40.dp))
                Image(
                    painter = painterResource(id = R.drawable.reu_logo),
                    contentDescription = null,
                    modifier = Modifier.size(92.dp)
                )
                Spacer(Modifier.height(120.dp))
                Text(
                    text = "Choose your profile",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(18.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        ProfileTile(
                            name = profile.name,
                            onClick = {
                                if (profile.isPinLocked && !ProfileRepository.isProfileUnlocked(profile.id)) {
                                    pendingUnlock = profile
                                } else {
                                    ProfileRepository.unlockProfile(profile.id)
                                    ProfileRepository.selectProfile(profile.id)
                                    onPicked()
                                }
                            }
                        ) {
                            ProfileAvatarImage(
                                avatarId = profile.avatarId,
                                size = 88.dp,
                                modifier = Modifier.size(88.dp),
                                borderColor = null,
                                contentDescription = profile.name,
                                animate = false
                            )
                        }
                    }
                    item(key = "edit_tile") {
                        ProfileTile(name = "Edit", onClick = { showEdit = true }) {
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF3A3A3A)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        pendingUnlock?.let { target ->
            DetroitProfileUnlockDialog(
                profile = target,
                onDismissRequest = { pendingUnlock = null },
                onUnlocked = {
                    ProfileRepository.unlockProfile(target.id)
                    ProfileRepository.selectProfile(target.id)
                    pendingUnlock = null
                    onPicked()
                }
            )
        }
        if (showEdit) {
            ProfileManagementSheet(onDismiss = { showEdit = false })
        }
    }
}

@Composable
private fun ProfileTile(
    name: String,
    onClick: () -> Unit,
    avatar: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        avatar()
        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
