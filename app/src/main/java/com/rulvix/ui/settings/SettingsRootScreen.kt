package com.rulvix.ui.settings

import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Download
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rulvix.data.profile.ProfileManager
import com.rulvix.ui.components.tvFocusable
import com.rulvix.ui.profile.AvatarWithThinRing
import com.rulvix.ui.profile.ProfileGlassChip
import com.rulvix.ui.profile.ProfileGlassPill
import com.rulvix.ui.profile.ProfileManagementSheet
import com.rulvix.ui.profile.SettingsHairlineRow
import com.rulvix.ui.settings.components.settingsPressable
import com.rulvix.ui.settings.models.SettingsCategory
import com.rulvix.ui.settings.models.SettingsPage
import com.rulvix.ui.settings.models.isVisibleFor
import com.rulvix.ui.settings.search.SettingsSearchBar
import com.rulvix.ui.settings.search.getAllSettingsSearchEntries
import com.rulvix.ui.theme.AppFontFamily
import com.rulvix.ui.theme.AppGlassTypography
import com.rulvix.ui.theme.AppTypography
import com.rulvix.ui.theme.Dimens
import com.rulvix.ui.theme.EuthopiarColors
import com.rulvix.ui.theme.EuthopiarGlassTokens
import com.rulvix.ui.theme.EuthopiarMotionTokens
import com.rulvix.ui.theme.GoldAccent
import com.rulvix.ui.theme.LocalAmoledMode
import com.rulvix.ui.theme.LocalNavigationLayout
import com.rulvix.ui.theme.LocalReduceMotion
import com.rulvix.ui.theme.Motion
import com.rulvix.ui.theme.ShapeCard
import com.rulvix.ui.theme.ShapeM
import com.rulvix.ui.theme.gpuStaggeredEntrance
import com.rulvix.ui.theme.rememberCenteredContentPadding
import com.rulvix.ui.theme.tabularNumbers

@Composable
fun SettingsRootScreen(
    onNavigateToPage: (String) -> Unit,
    onOpenLibrary: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val profileManager = remember { ProfileManager.getInstance(context) }
    val activeProfile by profileManager.activeProfile.collectAsState()

    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current

    var showProfileSheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val allSearchEntries = remember { getAllSettingsSearchEntries() }
    val filteredSearchEntries = remember(searchQuery, activeProfile) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            val q = searchQuery.trim().lowercase()
            allSearchEntries.filter { entry ->
                entry.page.isVisibleFor(activeProfile) && entry.searchableText.contains(q)
            }
        }
    }

    // One-shot GPU entrance tracking across scroll/subpage returns
    val revealedKeys = remember { mutableSetOf<Any>() }
    var hasAnimatedHeader by rememberSaveable { mutableStateOf(false) }
    var headerTriggered by remember { mutableStateOf(hasAnimatedHeader || reduceMotion) }

    LaunchedEffect(Unit) {
        if (!hasAnimatedHeader && !reduceMotion) {
            headerTriggered = true
            hasAnimatedHeader = true
        }
    }

    val headerAlpha by animateFloatAsState(
        targetValue = if (headerTriggered || hasAnimatedHeader || reduceMotion) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationEnter, easing = Motion.EaseOutQuint),
        label = "headerAlpha"
    )
    val headerTranslationY by animateFloatAsState(
        targetValue = if (headerTriggered || hasAnimatedHeader || reduceMotion) 0f else 10f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringSnappy,
        label = "headerTranslationY"
    )

    val backgroundColor = if (isAmoled) EuthopiarColors.AmoledBackground else EuthopiarColors.Background

    val navLayout = LocalNavigationLayout.current
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = if (navLayout.hasBottomNav) {
        Dimens.bottomClearanceFloating + Dimens.spacing24 + navBarBottomInset
    } else {
        Dimens.spacing24 + navBarBottomInset
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .then(
                if (!isAmoled) {
                    Modifier.drawBehind {
                        val maxDim = maxOf(size.width, size.height)
                        drawRect(
                            brush = Brush.radialGradient(
                                0.00f to EuthopiarColors.AmbientIndigo.copy(alpha = 0.14f),
                                0.45f to EuthopiarColors.AmbientIndigo.copy(alpha = 0.06f),
                                0.80f to Color.Transparent,
                                center = Offset(size.width * 0.90f, size.height * 0.15f),
                                radius = maxDim * 0.90f
                            )
                        )
                    }
                } else Modifier
            )
    ) {
        val centeredPadding = rememberCenteredContentPadding(
            maxContentWidth = Dimens.maxContentWidth,
            bottom = listBottomPadding
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = centeredPadding
        ) {
            // 1. Headline "Settings"
            item(key = "header_title") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = Dimens.spacing20)
                        .padding(top = Dimens.spacing24, bottom = Dimens.spacing16)
                        .graphicsLayer {
                            alpha = headerAlpha
                            translationY = headerTranslationY * density
                        }
                ) {
                    Text(
                        text = "Settings",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 38.sp,
                            lineHeight = 40.sp,
                            letterSpacing = (-0.8).sp,
                            color = EuthopiarColors.TextWhite96
                        ),
                        modifier = Modifier.semantics { heading() }
                    )
                }
            }

            // 2. Search Field
            item(key = "header_search") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing20)
                        .padding(bottom = Dimens.spacing20)
                        .graphicsLayer {
                            alpha = headerAlpha
                            translationY = headerTranslationY * density
                        }
                ) {
                    SettingsSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it }
                    )
                }
            }

            // Search Results Mode
            if (searchQuery.isNotBlank()) {
                if (filteredSearchEntries.isEmpty()) {
                    item(key = "search_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing48),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "No matching settings",
                                style = AppTypography.titleSmall.copy(color = EuthopiarColors.TextWhite96),
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(Dimens.spacing8))

                            Text(
                                text = "Try searching for card scale, glass style, or plugins",
                                style = AppGlassTypography.caption,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(filteredSearchEntries, key = { "search_${it.id}" }) { entry ->
                        Box(modifier = Modifier.animateItem()) {
                            Column {
                                SettingsHairlineRow(
                                    title = entry.title,
                                    subtitle = "${entry.page.title}: ${entry.description}",
                                    icon = entry.icon,
                                    onClick = {
                                        searchQuery = ""
                                        onNavigateToPage(entry.page.route)
                                    }
                                )
                                SettingsRowHairline()
                            }
                        }
                    }
                }
            } else {
                // Normal Hub Categories Mode

                // My list / library / downloads live under the profile, like the reference app.
                item(key = "my_library_group") {
                    Column(modifier = Modifier.fillMaxWidth().padding(bottom = Dimens.spacing24)) {
                        SettingsHairlineRow(
                            title = "My List & Library",
                            subtitle = "Watchlist, history, playlists",
                            icon = androidx.compose.material.icons.Icons.Filled.VideoLibrary,
                            onClick = { onOpenLibrary("library") }
                        )
                        SettingsRowHairline()
                        SettingsHairlineRow(
                            title = "Downloads",
                            subtitle = "Watch offline",
                            icon = androidx.compose.material.icons.Icons.Filled.Download,
                            onClick = { onOpenLibrary("library?filter=downloads") }
                        )
                    }
                }

                // 3. Account Row
                item(key = "account_row") {
                    val entitlements = com.rulvix.data.gifts.LocalEntitlements.current
                    val rawBannerKey = activeProfile.equippedPixelBannerKey()
                    val hasUnlockedBanner = !rawBannerKey.isNullOrBlank() &&
                        entitlements.hasCosmetic(com.rulvix.core.gifts.CosmeticSlot.PIXEL_BANNER, rawBannerKey)
                    val activeBannerTitle = remember(rawBannerKey, hasUnlockedBanner) {
                        if (hasUnlockedBanner) {
                            com.rulvix.data.gifts.PixelArtCatalog.resolveBanner(rawBannerKey!!).title
                        } else {
                            null
                        }
                    }
                    val hasCollectorAvatar = activeProfile.avatarId.startsWith("gift:") &&
                        entitlements.hasCosmetic(com.rulvix.core.gifts.CosmeticSlot.AVATAR_PRESET, activeProfile.avatarId)
                    val profileCardBg = if (isAmoled) {
                        EuthopiarColors.GlassAmoledBase.copy(alpha = 0.92f)
                    } else {
                        EuthopiarColors.SurfaceLow.copy(alpha = 0.86f)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing20)
                            .gpuStaggeredEntrance(
                                key = "account_row",
                                index = 0,
                                revealedKeys = revealedKeys
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ShapeCard)
                                .background(profileCardBg)
                                .border(
                                    width = EuthopiarGlassTokens.HairlineWidth,
                                    color = if (hasUnlockedBanner) {
                                        GoldAccent.copy(alpha = 0.34f)
                                    } else {
                                        EuthopiarGlassTokens.HairlineBorder
                                    },
                                    shape = ShapeCard
                                )
                        ) {
                            if (hasUnlockedBanner) {
                                com.rulvix.ui.gifts.PixelArtBannerBackdrop(
                                    bannerKey = rawBannerKey,
                                    animate = true,
                                    topScrimAlpha = 0.18f,
                                    bottomScrimAlpha = 0.62f,
                                    horizontalLeftScrimAlpha = 0.68f,
                                    showBottomAccentHairline = true,
                                    modifier = Modifier.matchParentSize()
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .settingsPressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                        role = Role.Button,
                                        onClickLabel = "Switch or manage accounts",
                                        onClick = { showProfileSheet = true }
                                    )
                                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing16)
                                    .tvFocusable(shape = ShapeCard),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarWithThinRing(
                                    avatarId = activeProfile.avatarId,
                                    avatarSize = 50.dp,
                                    ringGap = Dimens.spacing4,
                                    ringBorderWidth = if (hasCollectorAvatar || hasUnlockedBanner) 1.dp else Dimens.HairlineWidth,
                                    ringColor = if (hasCollectorAvatar || hasUnlockedBanner) {
                                        GoldAccent.copy(alpha = 0.65f)
                                    } else {
                                        Color.White.copy(alpha = 0.30f)
                                    }
                                )

                                Spacer(modifier = Modifier.width(Dimens.spacing16))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                    ) {
                                        Text(
                                            text = activeProfile.name,
                                            style = AppTypography.titleMedium.copy(
                                                fontWeight = FontWeight.Medium,
                                                color = EuthopiarColors.TextWhite96
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )

                                        ProfileGlassChip(
                                            text = if (activeProfile.isKids) "Kids" else activeProfile.type.displayName,
                                            showLockIcon = activeProfile.isPinLocked
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(Dimens.spacing4))

                                    if (activeBannerTitle != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(GoldAccent)
                                            )
                                            Text(
                                                text = activeBannerTitle,
                                                style = AppGlassTypography.caption.copy(
                                                    color = EuthopiarColors.TextWhite82,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Switch or manage accounts",
                                            style = AppGlassTypography.caption,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(Dimens.spacing12))

                                ProfileGlassPill(
                                    text = "Switch",
                                    onClick = { showProfileSheet = true },
                                    visualHeight = 32.dp,
                                    horizontalPadding = Dimens.spacing16,
                                    fontSize = 13
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                    }
                }

                // 4. Settings Groups

                // Group 1: General
                item(key = "group_general_header") {
                    SettingsSectionHeader(title = SettingsCategory.General.title)
                }

                item(key = "row_appearance") {
                    Box(
                        modifier = Modifier.gpuStaggeredEntrance(
                            key = "row_appearance",
                            index = 3,
                            revealedKeys = revealedKeys
                        )
                    ) {
                        SettingsHairlineRow(
                            title = SettingsPage.Appearance.title,
                            subtitle = SettingsPage.Appearance.subtitle,
                            icon = SettingsPage.Appearance.icon,
                            onClick = { onNavigateToPage(SettingsPage.Appearance.route) }
                        )
                    }
                    Spacer(modifier = Modifier.height(Dimens.spacing24))
                }

                // Group 2: Ecosystem & Plugins (Hidden for Kids)
                if (SettingsPage.Plugins.isVisibleFor(activeProfile)) {
                    item(key = "group_ecosystem_header") {
                        SettingsSectionHeader(title = SettingsCategory.Ecosystem.title)
                    }

                    item(key = "row_plugins") {
                        val rowDensity = LocalDensity.current
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .gpuStaggeredEntrance(
                                    key = "row_plugins",
                                    index = 5,
                                    revealedKeys = revealedKeys
                                )
                                .clip(ShapeCard)
                                .onGloballyPositioned { coordinates ->
                                    val bounds = coordinates.boundsInRoot()
                                    val radiusPx = with(rowDensity) { 16.dp.toPx() }
                                    com.rulvix.ui.walkthrough.WalkthroughCoordinator.instance.reportTarget(
                                        step = com.rulvix.ui.walkthrough.WalkthroughStep.STEP_2_PLUGINS_TILE,
                                        bounds = bounds,
                                        cornerRadiusPx = radiusPx,
                                        isInteractive = false
                                    )
                                }
                        ) {
                            SettingsHairlineRow(
                                title = SettingsPage.Plugins.title,
                                subtitle = SettingsPage.Plugins.subtitle,
                                icon = SettingsPage.Plugins.icon,
                                contentPadding = PaddingValues(horizontal = Dimens.spacing20, vertical = Dimens.spacing16),
                                onClick = {
                                    com.rulvix.ui.walkthrough.WalkthroughCoordinator.instance.onTargetTapped(
                                        com.rulvix.ui.walkthrough.WalkthroughStep.STEP_2_PLUGINS_TILE
                                    )
                                    onNavigateToPage(SettingsPage.Plugins.route)
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(Dimens.spacing24))
                    }
                }

                // Group 4: About
                item(key = "group_about_header") {
                    SettingsSectionHeader(title = SettingsCategory.About.title)
                }

                item(key = "row_updates") {
                    Box(
                        modifier = Modifier.gpuStaggeredEntrance(
                            key = "row_updates",
                            index = 6,
                            revealedKeys = revealedKeys
                        )
                    ) {
                        SettingsHairlineRow(
                            title = SettingsPage.Updates.title,
                            subtitle = SettingsPage.Updates.subtitle,
                            icon = SettingsPage.Updates.icon,
                            onClick = { onNavigateToPage(SettingsPage.Updates.route) }
                        )
                    }
                    SettingsRowHairline()
                }

                // App version caption
                item(key = "app_version_caption") {
                    val appVersionCaption = remember(context) {
                        try {
                            val ver = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
                            "Rulvix- v$ver (Production)"
                        } catch (_: Exception) {
                            "Rulvix- (Production)"
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Dimens.spacing12),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = appVersionCaption,
                            style = AppTypography.labelSmall.tabularNumbers().copy(
                                color = EuthopiarColors.TextWhite42
                            )
                        )
                    }
                }
            }
        }
    }

    if (showProfileSheet) {
        ProfileManagementSheet(
            onDismiss = { showProfileSheet = false }
        )
    }
}

/**
 * Clean sentence-case section label followed by a 0.5dp hairline divider.
 */
@Composable
private fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing20)
    ) {
        Text(
            text = title,
            style = AppGlassTypography.sectionLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(modifier = Modifier.height(Dimens.spacing8))

        HorizontalDivider(
            thickness = Dimens.HairlineWidth,
            color = EuthopiarColors.HairlineDivider
        )
    }
}

/**
 * Hairline separator between setting rows.
 */
@Composable
private fun SettingsRowHairline() {
    Box(modifier = Modifier.padding(horizontal = Dimens.spacing20)) {
        HorizontalDivider(
            thickness = Dimens.HairlineWidth,
            color = EuthopiarColors.HairlineDivider
        )
    }
}

