package com.rulvix.ui.myrulvix

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rulvix.core.model.MediaType
import com.rulvix.data.profile.ProfileManager
import com.rulvix.ui.components.AppAsyncImage
import com.rulvix.ui.components.CardDimensions
import com.rulvix.ui.components.ContinueWatchingRow
import com.rulvix.ui.components.LocalCardScaleMode
import com.rulvix.ui.profile.ProfileAvatarImage
import com.rulvix.ui.profile.ProfileManagementSheet
import com.rulvix.ui.theme.pressable

private val CardGray = Color(0xFF232323)

/**
 * "My Rulvix-" tab, laid out like the reference app's profile page: profile header with download and
 * notification icons, a Downloads card, Continue Watching, My List and Recently Watched shelves.
 * All app configuration lives in App Settings (menu under the profile name).
 */
@Composable
fun MyRulvixScreen(
    onOpenMedia: (mediaId: String, type: MediaType) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenMyList: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenHelp: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: MyRulvixViewModel = viewModel()
) {
    val context = LocalContext.current
    val profileManager = remember { ProfileManager.getInstance(context) }
    val activeProfile by profileManager.activeProfile.collectAsState()
    val continueWatching by viewModel.continueWatching.collectAsState()
    val myList by viewModel.myList.collectAsState()
    val recent by viewModel.recentlyWatched.collectAsState()
    val downloadCount by viewModel.downloadCount.collectAsState()
    val liked by viewModel.liked.collectAsState()
    val trailers by viewModel.trailers.collectAsState()
    val behind by viewModel.behindScenes.collectAsState()
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.refreshTrailers() }

    var menuOpen by remember { mutableStateOf(false) }
    var showManage by remember { mutableStateOf(false) }
    var showSwitcher by remember { mutableStateOf(false) }
    val unread by com.rulvix.data.notifications.ReleaseNotifications.unread.collectAsState()

    val enter = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        enter.animateTo(1f, androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 28.dp.toPx()
            }
    ) {
        // Header: avatar + name + menu, download and bell
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f).pressable(scaleDown = 0.97f) { menuOpen = true },
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatarImage(
                    avatarId = activeProfile.avatarId,
                    size = 44.dp,
                    modifier = Modifier.size(44.dp),
                    borderColor = null,
                    contentDescription = null,
                    animate = false
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = activeProfile.name,
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = "Profiles", tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Icon(
                Icons.Filled.Download, contentDescription = "Downloads", tint = Color.White,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).pressable(scaleDown = 0.88f) { onOpenDownloads() }.padding(10.dp)
            )
            Box(modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Filled.Notifications, contentDescription = "Notifications", tint = Color.White,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).pressable(scaleDown = 0.88f) { onOpenNotifications() }.padding(10.dp)
                )
                if (unread > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Color(0xFFE50914)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (unread > 9) "9+" else unread.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Icon(
                Icons.Filled.Settings, contentDescription = "App Settings", tint = Color.White,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).pressable(scaleDown = 0.88f) { onOpenAppSettings() }.padding(10.dp)
            )
        }

        // Downloads card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(12.dp))
                .pressable(scaleDown = 0.98f) { onOpenDownloads() }
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Filled.Download, null, tint = Color.White, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Downloads", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (downloadCount == 0) "Movies and shows that you download appear here."
                    else "$downloadCount ${if (downloadCount == 1) "download" else "downloads"}",
                    color = Color(0xFFB3B3B3),
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Icon(Icons.Filled.ChevronRight, null, tint = Color.White, modifier = Modifier.size(28.dp))
        }

        if (continueWatching.isNotEmpty()) {
            SectionTitle("Continue Watching")
            ContinueWatchingRow(
                items = continueWatching,
                onItemClick = { item ->
                    val type = if (item.seasonNumber != null) MediaType.TV_SERIES else MediaType.MOVIE
                    onOpenMedia(item.mediaId, type)
                }
            )
        }

        if (myList.isNotEmpty()) {
            SectionTitle("My List", actionLabel = "See All", onAction = onOpenMyList)
            val width = CardDimensions.verticalWidth(LocalCardScaleMode.current)
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(myList.take(30), key = { "list_${it.mediaId}" }) { w ->
                    AppAsyncImage(
                        model = w.posterUrl ?: w.backdropUrl,
                        contentDescription = w.title,
                        titleForFallback = w.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(width)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .pressable(scaleDown = 0.96f) { onOpenMedia(w.mediaId, parseType(w.mediaType)) }
                    )
                }
            }
        }

        if (recent.isNotEmpty()) {
            SectionTitle("Recently Watched")
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recent, key = { "recent_${it.id}" }) { h ->
                    Column(
                        modifier = Modifier
                            .width(300.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardGray)
                            .pressable(scaleDown = 0.96f) { onOpenMedia(h.mediaId, parseType(h.mediaType, h.seasonNumber)) }
                    ) {
                        AppAsyncImage(
                            model = h.backdropUrl ?: h.posterUrl,
                            contentDescription = h.title,
                            titleForFallback = h.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        )
                        Text(
                            text = episodeLabel(h.seasonNumber, h.episodeNumber, h.episodeTitle, h.title),
                            color = Color.White,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    }
                }
            }
        }


        if (liked.isNotEmpty()) {
            SectionTitle("Shows & Movies You have Liked")
            val width = CardDimensions.verticalWidth(LocalCardScaleMode.current)
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(liked, key = { "liked_${it.id}" }) { w ->
                    Column(modifier = Modifier.width(width).clip(RoundedCornerShape(8.dp)).background(CardGray)) {
                        AppAsyncImage(
                            model = w.posterUrl,
                            contentDescription = w.title,
                            titleForFallback = w.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).pressable(scaleDown = 0.96f) { onOpenMedia(w.id, parseType(w.type)) }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { shareTitle(context, w.title) }.padding(vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Share, null, tint = Color.White, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share", color = Color.White, fontSize = 16.sp)
                        }
                    }
                }
            }
        }

        if (trailers.isNotEmpty()) {
            SectionTitle("Trailers You Have Watched")
            val width = CardDimensions.verticalWidth(LocalCardScaleMode.current)
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(trailers, key = { "trailer_${it.id}" }) { w ->
                    AppAsyncImage(
                        model = w.posterUrl,
                        contentDescription = w.title,
                        titleForFallback = w.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(width)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(8.dp))
                            .pressable(scaleDown = 0.96f) { onOpenMedia(w.id, parseType(w.type)) }
                    )
                }
            }
        }

        if (behind.isNotEmpty()) {
            Text("Go Behind the Scenes", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, top = 28.dp))
            Text(
                "Get exclusive content: sneak peeks, insider news, bonus videos and extras",
                color = Color(0xFFB3B3B3), fontSize = 17.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp)
            )
            val width = CardDimensions.verticalWidth(LocalCardScaleMode.current)
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(behind, key = { "behind_${it.id}" }) { w ->
                    Column(modifier = Modifier.width(width).clip(RoundedCornerShape(8.dp)).background(Color(0xFFB20710)).pressable(scaleDown = 0.96f) { onOpenMedia(w.id, parseType(w.type)) }) {
                        AppAsyncImage(
                            model = w.posterUrl,
                            contentDescription = w.title,
                            titleForFallback = w.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1.4f)
                        )
                        Text("Discover More", color = Color.White, fontSize = 18.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
                    }
                }
            }
        }

        if (continueWatching.isEmpty() && myList.isEmpty() && recent.isEmpty() && liked.isEmpty() && trailers.isEmpty()) {
            Text(
                "Titles you watch and add to My List will show up here.",
                color = Color(0xFFB3B3B3),
                fontSize = 16.sp,
                modifier = Modifier.padding(24.dp)
            )
        }

        Spacer(Modifier.height(140.dp).navigationBarsPadding())
    }

    if (menuOpen) {
        val allProfiles by profileManager.profiles.collectAsState()
        ProfileSheet(
            activeProfile = activeProfile,
            profiles = allProfiles,
            onDismiss = { menuOpen = false },
            onManageProfiles = { menuOpen = false; showManage = true },
            onSwitchLocked = { menuOpen = false; showSwitcher = true },
            onOpenAppSettings = { menuOpen = false; onOpenAppSettings() },
            onOpenHelp = { menuOpen = false; onOpenHelp() }
        )
    }
    if (showSwitcher) {
        com.rulvix.ui.profile.QuickProfileSwitcherDialog(
            onDismissRequest = { showSwitcher = false },
            onManageProfilesClick = { showSwitcher = false; showManage = true }
        )
    }
    if (showManage) {
        ProfileManagementSheet(onDismiss = { showManage = false })
    }
}

@Composable
private fun SectionTitle(title: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (actionLabel != null) {
            Row(modifier = Modifier.clickable { onAction() }, verticalAlignment = Alignment.CenterVertically) {
                Text(actionLabel, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.ChevronRight, null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
    }
}

private fun shareTitle(context: android.content.Context, title: String) {
    try {
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TEXT, title)
        context.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

private fun parseType(raw: String?, season: Int? = null): MediaType =
    try {
        if (raw != null) MediaType.valueOf(raw) else if (season != null) MediaType.TV_SERIES else MediaType.MOVIE
    } catch (_: Exception) {
        MediaType.MOVIE
    }

private fun episodeLabel(season: Int?, episode: Int?, episodeTitle: String?, title: String): String =
    when {
        season != null && episode != null -> "S$season:E$episode ${episodeTitle.orEmpty()}".trim()
        !episodeTitle.isNullOrBlank() -> episodeTitle
        else -> title
    }
