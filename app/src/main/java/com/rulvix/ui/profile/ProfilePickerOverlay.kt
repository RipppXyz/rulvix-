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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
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
        exit = fadeOut(animationSpec = tween(250)),
        modifier = modifier
    ) {
        val profiles by ProfileRepository.profiles.collectAsState()
        var pendingUnlock by remember { mutableStateOf<UserProfile?>(null) }
        var showEdit by remember { mutableStateOf(false) }

        val scope = rememberCoroutineScope()
        val density = LocalDensity.current
        val cfg = LocalConfiguration.current
        val pick = remember { Animatable(0f) }
        var pickedId by remember { mutableStateOf<String?>(null) }
        var pickedCenter by remember { mutableStateOf(Offset.Zero) }
        var posters by remember { mutableStateOf<List<String>>(emptyList()) }

        LaunchedEffect(Unit) {
            posters = try {
                com.rulvix.core.util.TmdbBridge.fetchTrendingAll()
                    .mapNotNull { it.posterUrl }
                    .distinct()
                    .take(12)
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun commitPick(profile: UserProfile) {
            if (pickedId != null) return
            ProfileRepository.unlockProfile(profile.id)
            ProfileRepository.selectProfile(profile.id)
            pickedId = profile.id
            scope.launch {
                pick.animateTo(1f, tween(1250, easing = androidx.compose.animation.core.LinearEasing))
                onPicked()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val t = ((pick.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
                    drawRect(Color.Black, alpha = 1f - t * t * (3f - 2f * t))
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
        ) {
            // Trending poster wall (top), dimmed into black like the reference app.
            if (posters.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp)
                        .graphicsLayer { alpha = 0.55f * (1f - (pick.value / 0.25f).coerceIn(0f, 1f)) }
                ) {
                    val rows = posters.chunked(4).take(2)
                    rows.forEachIndexed { rowIdx, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(start = if (rowIdx % 2 == 1) 40.dp else 0.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { url ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(bottom = 6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .graphicsLayer { alpha = 1f - (pick.value / 0.25f).coerceIn(0f, 1f) }
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x66000000), Color(0xCC000000), Color.Black)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer { alpha = 1f - (pick.value / 0.22f).coerceIn(0f, 1f) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(28.dp))
                Image(
                    painter = painterResource(id = R.drawable.reu_logo),
                    contentDescription = null,
                    modifier = Modifier.height(56.dp)
                )
                Spacer(Modifier.height(140.dp))
                Text(
                    text = "Who's watching?",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(22.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        val isPicked = pickedId == profile.id
                        ProfileTile(
                            name = profile.name,
                            onClick = {
                                if (profile.isPinLocked && !ProfileRepository.isProfileUnlocked(profile.id)) {
                                    pendingUnlock = profile
                                } else {
                                    commitPick(profile)
                                }
                            },
                            modifier = Modifier
                                .onGloballyPositioned {
                                    if (isPicked || pickedId == null) {
                                        pickedCenter = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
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
                    item(key = "add_tile") {
                        ProfileTile(name = "Add profile", onClick = { showEdit = true }) {
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF2A2A2A)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .clickable { showEdit = true }
                        .padding(horizontal = 22.dp, vertical = 10.dp)
                ) {
                    Text("Manage Profiles", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Selected avatar: moves to the centre and grows, holds for a beat, then glides into the
            // bottom-right profile tab while the screen dissolves (Netflix-style hand-off).
            val chosen = profiles.firstOrNull { it.id == pickedId }
            if (chosen != null) {
                val screenW = with(density) { cfg.screenWidthDp.dp.toPx() }
                val screenH = with(density) { cfg.screenHeightDp.dp.toPx() }
                val tabX = screenW - with(density) { 44.dp.toPx() }
                val tabY = screenH - with(density) { 64.dp.toPx() }
                val sizePx = with(density) { 88.dp.toPx() }
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .graphicsLayer {
                            fun smooth(x: Float): Float { val c = x.coerceIn(0f, 1f); return c * c * (3f - 2f * c) }
                            val t = pick.value
                            val toCenter = smooth(t / 0.30f)
                            val toTab = smooth((t - 0.58f) / 0.42f)
                            val cx0 = pickedCenter.x + (screenW / 2f - pickedCenter.x) * toCenter
                            val cy0 = pickedCenter.y + (screenH / 2f - pickedCenter.y) * toCenter
                            val cx = cx0 + (tabX - cx0) * toTab
                            val cy = cy0 + (tabY - cy0) * toTab
                            translationX = cx - sizePx / 2f
                            translationY = cy - sizePx / 2f
                            val breathe = 0.03f * kotlin.math.sin(((t - 0.3f) / 0.28f).coerceIn(0f, 1f) * Math.PI.toFloat())
                            val sc = 1f + 0.45f * toCenter + breathe - (1.45f - 0.3f) * toTab
                            scaleX = sc
                            scaleY = sc
                            alpha = 1f - ((t - 0.92f) / 0.08f).coerceIn(0f, 1f)
                        }
                ) {
                    ProfileAvatarImage(
                        avatarId = chosen.avatarId,
                        size = 88.dp,
                        modifier = Modifier.size(88.dp),
                        borderColor = null,
                        contentDescription = chosen.name,
                        animate = false
                    )
                }
            }
        }

        pendingUnlock?.let { target ->
            DetroitProfileUnlockDialog(
                profile = target,
                onDismissRequest = { pendingUnlock = null },
                onUnlocked = {
                    pendingUnlock = null
                    commitPick(target)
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
    modifier: Modifier = Modifier,
    avatar: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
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
