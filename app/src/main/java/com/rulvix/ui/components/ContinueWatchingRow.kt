package com.rulvix.ui.components

import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.Icons
import android.os.Build
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.rulvix.data.local.PlaybackHistoryEntity
import com.rulvix.ui.icons.LucideIcons
import com.rulvix.ui.theme.AppFontFamily
import com.rulvix.ui.theme.Dimens
import com.rulvix.ui.theme.EuthopiarColors
import com.rulvix.ui.theme.EuthopiarGlassTokens
import com.rulvix.ui.theme.ItemRemovalVisualState
import com.rulvix.ui.theme.LocalAmoledMode
import com.rulvix.ui.theme.LocalReduceMotion
import com.rulvix.ui.theme.LocalUiBlurEnabled
import com.rulvix.ui.theme.QuietRecedeMotionTokens
import com.rulvix.ui.theme.ShapeM
import com.rulvix.ui.theme.SurfaceLow
import com.rulvix.ui.theme.TextPrimary
import com.rulvix.ui.theme.isLowEndHardware
import com.rulvix.ui.theme.performQuietRemovalHaptic
import com.rulvix.ui.theme.pressable
import com.rulvix.ui.theme.quietRecedeArtworkEffect
import com.rulvix.ui.theme.rememberAdaptiveHorizontalPadding
import com.rulvix.ui.theme.rememberQuietRecedeFrame
import com.rulvix.ui.theme.rememberWindowDimensions

/**
 * Modern Netflix / Apple TV style Continue Watching Row.
 * Uses 16:9 widescreen thumbnails with a crisp Accent red bottom progress line,
 * single clean title/episode label below, and dynamic scale-aware spacing across 3 card sizes.
 */
@Composable
fun ContinueWatchingRow(
    items: List<PlaybackHistoryEntity>,
    onItemClick: (PlaybackHistoryEntity) -> Unit,
    onDeleteItem: ((PlaybackHistoryEntity) -> Unit)? = null,
    onClearAll: (() -> Unit)? = null,
    sectionLabelStyle: com.rulvix.data.preferences.SectionLabelStyle = com.rulvix.data.preferences.SectionLabelStyle.AccentBar,
    removalStates: Map<String, ItemRemovalVisualState> = emptyMap(),
    isClearingAll: Boolean = false,
    onClearAllWithVisibleIds: ((List<String>) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    var itemToDelete by remember { mutableStateOf<PlaybackHistoryEntity?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    val windowDimensions = rememberWindowDimensions()
    val scaleMode = LocalCardScaleMode.current
    val horizontalGap = CardDimensions.horizontalCardGap(scaleMode)
    val bottomPadding = CardDimensions.railBottomSpacing(scaleMode)
    val reduceMotion = LocalReduceMotion.current
    val view = LocalView.current

    val continueWatchingState = androidx.compose.runtime.saveable.rememberSaveable(
        "continue_watching_row",
        saver = androidx.compose.foundation.lazy.LazyListState.Saver
    ) {
        androidx.compose.foundation.lazy.LazyListState()
    }

    val headerAlpha by animateFloatAsState(
        targetValue = if (isClearingAll) 0f else 1f,
        animationSpec = if (reduceMotion) {
            tween(durationMillis = QuietRecedeMotionTokens.ReduceMotionFadeMs, easing = LinearOutSlowInEasing)
        } else {
            tween(
                durationMillis = QuietRecedeMotionTokens.ShelfHeaderFadeDurationMs,
                delayMillis = (QuietRecedeMotionTokens.DialogHandoffMs + QuietRecedeMotionTokens.ShelfHeaderFadeStartDelayMs).toInt(),
                easing = QuietRecedeMotionTokens.AlphaFadeEasing
            )
        },
        label = "continueWatchingHeaderAlpha"
    )

    val hasClearAction = onClearAll != null || onClearAllWithVisibleIds != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding)
    ) {
        SectionHeader(
            title = "Continue Watching",
            style = sectionLabelStyle,
            actionLabel = if (hasClearAction) "Clear" else "See all",
            onSeeAll = if (hasClearAction) { { showClearAllDialog = true } } else null,
            modifier = if (isClearingAll || headerAlpha < 0.999f) {
                Modifier.graphicsLayer { alpha = headerAlpha }
            } else {
                Modifier
            }
        )

        LazyRow(
            state = continueWatchingState,
            contentPadding = rememberAdaptiveHorizontalPadding(
                baseStart = windowDimensions.horizontalMargin,
                baseEnd = windowDimensions.horizontalMargin
            ),
            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(
                items = items,
                key = { it.id }
            ) { item ->
                val visualState = removalStates[item.id] ?: ItemRemovalVisualState.Idle
                ContinueWatchingCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongClick = { itemToDelete = item },
                    visualState = visualState,
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = when {
                            isClearingAll -> null
                            reduceMotion -> QuietRecedeMotionTokens.ReduceMotionPlacementSpec
                            else -> QuietRecedeMotionTokens.RowPlacementSpring
                        }
                    )
                )
            }
        }
    }

    itemToDelete?.let { item ->
        val metadata = if (item.seasonNumber != null && item.episodeNumber != null) {
            "Season ${item.seasonNumber}, Episode ${item.episodeNumber}"
        } else {
            item.mediaType?.replaceFirstChar { it.uppercase() } ?: "Movie"
        }
        EuthopiarGlassDialog(
            onDismissRequest = { itemToDelete = null },
            title = "Remove from Continue Watching?",
            message = "This removes ${item.title} from your continue watching list.",
            confirmText = "Remove",
            dismissText = "Cancel",
            icon = LucideIcons.EyeOff,
            isDestructive = true,
            itemPreview = {
                EuthopiarDialogSingleItemRow(
                    title = item.title,
                    metadata = metadata,
                    posterUrl = item.posterUrl
                )
            },
            onConfirm = {
                performQuietRemovalHaptic(view)
                onDeleteItem?.invoke(item)
                itemToDelete = null
            },
            onDismiss = { itemToDelete = null }
        )
    }

    if (showClearAllDialog) {
        EuthopiarGlassDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = "Clear Continue Watching?",
            message = "This will remove all items from your continue watching list.",
            confirmText = "Clear All",
            dismissText = "Cancel",
            icon = LucideIcons.EyeOff,
            isDestructive = true,
            onConfirm = {
                performQuietRemovalHaptic(view)
                val visibleIds = continueWatchingState.layoutInfo.visibleItemsInfo
                    .mapNotNull { it.key as? String }
                if (onClearAllWithVisibleIds != null) {
                    onClearAllWithVisibleIds(visibleIds)
                } else {
                    onClearAll?.invoke()
                }
                showClearAllDialog = false
            },
            onDismiss = { showClearAllDialog = false }
        )
    }
}

@Composable
fun ContinueWatchingCard(
    item: PlaybackHistoryEntity,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    visualState: ItemRemovalVisualState = ItemRemovalVisualState.Idle,
    modifier: Modifier = Modifier
) {
    val scaleMode = LocalCardScaleMode.current
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val recedeFrame = rememberQuietRecedeFrame(visualState = visualState)
    val cardWidth = CardDimensions.horizontalWidth(scaleMode)
    val titleTopGap = CardDimensions.titleTopSpacing(scaleMode)
    val titleFontSize = CardDimensions.titleFontSize(scaleMode)
    val titleLineHeight = CardDimensions.titleLineHeight(scaleMode)

    val progress = if (item.durationMs > 0) {
        (item.currentPositionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val isAnime = item.mediaType?.contains("anime", ignoreCase = true) == true
    val isTv = item.seasonNumber != null || item.episodeNumber != null ||
        item.mediaType?.contains("tv", ignoreCase = true) == true ||
        item.mediaType?.contains("series", ignoreCase = true) == true ||
        isAnime
    val isSeries = isTv && (item.seasonNumber != null || item.episodeNumber != null || !item.mediaType.equals("movie", ignoreCase = true))

    val tagText = when {
        item.seasonNumber != null && item.episodeNumber != null -> "S${item.seasonNumber} · E${item.episodeNumber}"
        item.seasonNumber != null -> "Season ${item.seasonNumber}"
        item.episodeNumber != null -> "EP ${item.episodeNumber}"
        isAnime -> "Anime"
        isSeries -> "Series"
        else -> "Movie"
    }
    val tagIcon = if (tagText == "Movie") LucideIcons.Film else LucideIcons.Tv

    Column(
        modifier = modifier
            .width(cardWidth)
            .pressable(
                enabled = visualState is ItemRemovalVisualState.Idle,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .tvFocusable(shape = ShapeM)
    ) {
        // 16:9 Thumbnail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(Dimens.backdropAspectRatio)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .quietRecedeArtworkEffect(
                        frame = recedeFrame,
                        blurEnabled = uiBlurEnabled,
                        isLowEnd = isLowEnd
                    )
                    .clip(ShapeM)
                    .background(SurfaceLow)
            ) {
                AppAsyncImage(
                    model = item.backdropUrl ?: item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    titleForFallback = item.title,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Crisp 0.5dp hairline border decoupled from artwork blur/scale
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (recedeFrame.isActive) {
                            Modifier.graphicsLayer { alpha = recedeFrame.hairlineAlpha }
                        } else {
                            Modifier
                        }
                    )
                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineDividerSubtle, ShapeM)
            )

            // Centered play button (Netflix style)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Bottom Accent Red Progress Bar
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(ShapeM)
                        .then(
                            if (recedeFrame.isActive) {
                                Modifier.graphicsLayer { alpha = recedeFrame.badgeAlpha }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    ProgressBarThin(
                        progress = progress,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(titleTopGap))

        // Dynamic single clean text line below: Title
        Text(
            text = item.title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = titleFontSize,
                lineHeight = titleLineHeight,
                letterSpacing = (-0.01).em,
                color = TextPrimary,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (recedeFrame.isActive) {
                val driftPx = with(density) { recedeFrame.metadataOffsetYDpx.dp.toPx() }
                Modifier.graphicsLayer {
                    alpha = recedeFrame.metadataAlpha
                    translationY = driftPx
                }
            } else {
                Modifier
            }
        )

        // Netflix-style footer: remaining time on the left, info (i) and more (⋮) on the right.
        val remainingMin = if (item.durationMs > 0) ((item.durationMs - item.currentPositionMs) / 60000L).coerceAtLeast(0L) else 0L
        val remainingText = when {
            item.durationMs <= 0 -> tagText
            remainingMin >= 60 -> "$tagText · ${remainingMin / 60}h ${remainingMin % 60}m left"
            else -> "$tagText · ${remainingMin}m left"
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = remainingText,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.6f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = LucideIcons.Info,
                    contentDescription = "Details",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onLongClick?.invoke() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "More",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
