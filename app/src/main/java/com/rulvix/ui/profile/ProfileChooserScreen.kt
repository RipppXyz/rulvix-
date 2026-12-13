package com.rulvix.ui.profile

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.rulvix.core.model.MediaItem
import com.rulvix.data.profile.ProfileManager
import com.rulvix.data.profile.ProfileRepository
import com.rulvix.data.profile.ProfileType
import com.rulvix.data.profile.UserProfile
import com.rulvix.data.profile.defaultAvatarPresets
import kotlinx.coroutines.launch

private val NetflixRed = Color(0xFFE50914)
private val FieldGray = Color(0xFF2A2A2A)
private val RowGray = Color(0xFF1C1C1C)

/**
 * Profile chooser / manager modelled on the reference app: trending backdrop on top, "Choose your
 * profile" grid underneath, Edit mode with pencil overlays, full-screen Add/Edit Profile editor
 * (name, avatar, children's profile, mandatory country, profile lock, delete) and a
 * centre-avatar-with-spinner hand-off when a profile is picked.
 */
// Where the picked avatar lands (the Profile tab of the bottom navbar). Fraction of screen width / dp above bottom.
private const val FLY_TARGET_X_FRACTION = 0.86f
private const val FLY_TARGET_BOTTOM_DP = 62f
private const val FLY_END_SCALE = 0.36f

@Composable
fun ProfileChooserScreen(
    canGoBack: Boolean,
    startInEdit: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val profiles by ProfileRepository.profiles.collectAsState()
    var editMode by remember { mutableStateOf(startInEdit) }
    var editorOpen by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<UserProfile?>(null) }
    var pendingUnlock by remember { mutableStateOf<UserProfile?>(null) }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val cfg = LocalConfiguration.current
    val pick = remember { Animatable(0f) }
    val intro = remember { Animatable(0f) }
    var pickedId by remember { mutableStateOf<String?>(null) }
    var pickedCenter by remember { mutableStateOf(Offset.Zero) }
    var hero by remember { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(Unit) {
        intro.animateTo(1f, tween(700))
    }
    LaunchedEffect(Unit) {
        hero = try {
            com.rulvix.core.util.TmdbBridge.fetchTrendingAll()
                .firstOrNull { !it.backdropUrl.isNullOrBlank() || !it.posterUrl.isNullOrBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun commitPick(profile: UserProfile) {
        if (pickedId != null) return
        ProfileRepository.unlockProfile(profile.id)
        ProfileRepository.selectProfile(profile.id)
        pickedId = profile.id
        scope.launch {
            pick.animateTo(1f, tween(2100, easing = LinearEasing))
            onFinished()
        }
    }

    BackHandler(enabled = pickedId == null) {
        when {
            editorOpen -> editorOpen = false
            editMode && !startInEdit -> editMode = false
            canGoBack -> onFinished()
        }
    }

    fun smooth(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color.Black, alpha = 1f - smooth((pick.value - 0.58f) / 0.22f))
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
    ) {
        // Backdrop + hero title
        val backdropFade = 1f - smooth(pick.value / 0.2f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.68f)
                .graphicsLayer { alpha = intro.value * backdropFade }
        ) {
            hero?.let { h ->
                AsyncImage(
                    model = h.posterUrl ?: h.backdropUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x55000000),
                            0.45f to Color.Transparent,
                            0.80f to Color(0xCC000000),
                            1f to Color.Black
                        )
                    )
            )
            hero?.let { h ->
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 36.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = h.title,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Trending now",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Bottom: heading + grid
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .graphicsLayer {
                    alpha = intro.value * (1f - smooth(pick.value / 0.2f))
                    translationY = (1f - intro.value) * 40.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (editMode) "Edit Profiles" else "Choose your profile",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp
            )
            Spacer(Modifier.height(14.dp))
            val canAdd = profiles.size < 5
            val gridItems: List<Any> = profiles + when {
                editMode -> listOf("done")
                canAdd -> listOf("add", "edit")
                else -> listOf("edit")
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                userScrollEnabled = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                items(gridItems, key = { if (it is UserProfile) it.id else it as String }) { entry ->
                    when (entry) {
                        is UserProfile -> {
                            val isPicked = pickedId == entry.id
                            ChooserTile(
                                name = entry.name,
                                onClick = {
                                    if (editMode) {
                                        editorTarget = entry
                                        editorOpen = true
                                    } else if (entry.isPinLocked && !ProfileRepository.isProfileUnlocked(entry.id)) {
                                        pendingUnlock = entry
                                    } else {
                                        commitPick(entry)
                                    }
                                },
                                modifier = Modifier.onGloballyPositioned {
                                    if (isPicked || pickedId == null) {
                                        pickedCenter = it.positionInRoot() +
                                            Offset(it.size.width / 2f, it.size.height * 0.4f)
                                    }
                                }
                            ) {
                                Box {
                                    ProfileAvatarImage(
                                        avatarId = entry.avatarId,
                                        size = 76.dp,
                                        modifier = Modifier.size(76.dp),
                                        borderColor = null,
                                        contentDescription = entry.name,
                                        animate = false
                                    )
                                    if (editMode) {
                                        Box(
                                            modifier = Modifier
                                                .size(76.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.Black.copy(alpha = 0.55f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Edit, "Edit", tint = Color.White, modifier = Modifier.size(26.dp))
                                        }
                                    }
                                }
                            }
                        }
                        "add" -> ChooserTile(name = "Add", onClick = { editorTarget = null; editorOpen = true }) {
                            GrayTile { Icon(Icons.Filled.Add, "Add profile", tint = Color.White, modifier = Modifier.size(28.dp)) }
                        }
                        "edit" -> ChooserTile(name = "Edit", onClick = { editMode = true }) {
                            GrayTile { Icon(Icons.Filled.Edit, "Edit profiles", tint = Color.White, modifier = Modifier.size(24.dp)) }
                        }
                        else -> ChooserTile(name = "Done", onClick = {
                            if (startInEdit && canGoBack) onFinished() else editMode = false
                        }) {
                            GrayTile { Icon(Icons.Filled.Close, "Done", tint = Color.White, modifier = Modifier.size(26.dp)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        if (canGoBack) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(8.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .graphicsLayer { alpha = 1f - smooth(pick.value / 0.2f) }
                    .clickable { onFinished() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }

        // Picked avatar: centre + spinner (reference-app hand-off)
        val chosen = profiles.firstOrNull { it.id == pickedId }
        if (chosen != null) {
            val screenW = with(density) { cfg.screenWidthDp.dp.toPx() }
            val screenH = with(density) { cfg.screenHeightDp.dp.toPx() }
            val sizePx = with(density) { 76.dp.toPx() }
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        // 0..0.2 glide to centre, 0.2..0.58 spin, 0.58..0.95 fly to the bottom Profile tab
                        val t = smooth(pick.value / 0.2f)
                        val f = smooth((pick.value - 0.58f) / 0.37f)
                        val midX = pickedCenter.x + (screenW / 2f - pickedCenter.x) * t
                        val midY = pickedCenter.y + (screenH * 0.46f - pickedCenter.y) * t
                        val anchor = ProfileTabAnchor.center
                        val endX = anchor?.x ?: (screenW * FLY_TARGET_X_FRACTION)
                        val endY = anchor?.y ?: (screenH - with(density) { FLY_TARGET_BOTTOM_DP.dp.toPx() })
                        val endScale = if (ProfileTabAnchor.sizePx > 0f) ProfileTabAnchor.sizePx / sizePx else FLY_END_SCALE
                        val cx = midX + (endX - midX) * f
                        val cy = midY + (endY - midY) * f
                        translationX = cx - sizePx / 2f
                        translationY = cy - sizePx / 2f
                        val sc = (1f + 0.55f * t) * (1f - f) + endScale * f
                        scaleX = sc
                        scaleY = sc
                        alpha = 1f - smooth((pick.value - 0.93f) / 0.07f)
                    }
            ) {
                ProfileAvatarImage(
                    avatarId = chosen.avatarId,
                    size = 76.dp,
                    modifier = Modifier.size(76.dp),
                    borderColor = null,
                    contentDescription = chosen.name,
                    animate = false
                )
            }
            val spin = rememberInfiniteTransition(label = "spin")
            val angle by spin.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
                label = "spinAngle"
            )
            Canvas(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 220.dp)
                    .size(44.dp)
                    .graphicsLayer {
                        alpha = smooth((pick.value - 0.2f) / 0.12f) * (1f - smooth((pick.value - 0.52f) / 0.08f))
                    }
            ) {
                drawArc(
                    color = NetflixRed,
                    startAngle = angle,
                    sweepAngle = 260f,
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                    size = Size(size.width, size.height)
                )
            }
        }

        if (editorOpen) {
            ProfileEditorScreen(
                target = editorTarget,
                existingCount = profiles.size,
                onClose = { editorOpen = false },
                onSavedNew = { created ->
                    editorOpen = false
                    editMode = false
                    commitPick(created)
                }
            )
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
    }
}

@Composable
private fun ChooserTile(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tile: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        tile()
        Spacer(Modifier.height(6.dp))
        Text(
            text = name,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GrayTile(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF3A3A3A)),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Full-screen Add / Edit Profile page. */
@Composable
private fun ProfileEditorScreen(
    target: UserProfile?,
    existingCount: Int,
    onClose: () -> Unit,
    onSavedNew: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    val manager = remember { ProfileManager.getInstance(context) }
    val isNew = target == null
    var name by remember { mutableStateOf(target?.name ?: "") }
    var avatarId by remember { mutableStateOf(target?.avatarId ?: defaultAvatarPresets[existingCount % defaultAvatarPresets.size].id) }
    var kids by remember { mutableStateOf(target?.isKidsProfile ?: false) }
    var country by remember { mutableStateOf(target?.countryCode) }
    var countryError by remember { mutableStateOf(false) }
    var showAvatars by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showPin by remember { mutableStateOf(false) }

    fun persistEdit() {
        val t = target ?: return
        if (name.isBlank()) return
        val updated = t.copy(
            name = name.trim(),
            avatarId = avatarId,
            avatarPresetId = avatarId,
            isKids = kids,
            type = if (kids) ProfileType.KIDS else if (t.type == ProfileType.KIDS) ProfileType.STANDARD else t.type,
            countryCode = country ?: t.countryCode
        )
        if (updated != t) manager.updateProfile(updated)
    }

    fun close() {
        if (!isNew) persistEdit()
        onClose()
    }

    fun saveNew() {
        if (name.isBlank()) return
        if (country == null) {
            countryError = true
            return
        }
        val created = manager.addProfile(
            UserProfile(
                name = name.trim(),
                type = if (kids) ProfileType.KIDS else ProfileType.STANDARD,
                avatarId = avatarId,
                avatarPresetId = avatarId,
                isKids = kids,
                countryCode = country
            )
        )
        onSavedNew(created)
    }

    BackHandler { close() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(44.dp).clip(CircleShape).clickable { close() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(26.dp))
                }
                Text(
                    text = if (isNew) "Add Profile" else "Edit Profile",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp).weight(1f)
                )
                if (isNew) {
                    val enabled = name.isNotBlank()
                    Text(
                        text = "Save",
                        color = if (enabled) Color(0xFF3DDC4B) else Color.White.copy(alpha = 0.3f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable(enabled = enabled) { saveNew() }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(12.dp))
                Box(modifier = Modifier.clickable { showAvatars = true }) {
                    ProfileAvatarImage(
                        avatarId = avatarId,
                        size = 96.dp,
                        modifier = Modifier.size(96.dp),
                        borderColor = null,
                        contentDescription = "Avatar",
                        animate = false
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1C1C1C)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Edit, "Change avatar", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.height(20.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(FieldGray)
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    if (name.isEmpty()) Text("Profile name", color = Color.White.copy(alpha = 0.45f), fontSize = 15.sp)
                    BasicTextField(
                        value = name,
                        onValueChange = { if (it.length <= 20) name = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(14.dp))

                // Country (mandatory)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (countryError && country == null) "Country (required)" else "Country",
                        color = if (countryError && country == null) NetflixRed else Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    CountryPickerField(
                        selectedCode = country,
                        onSelected = { country = it; countryError = false },
                        isError = countryError && country == null
                    )
                }
                Spacer(Modifier.height(14.dp))

                EditorRow(
                    title = "Children's Profile",
                    subtitle = "Made for children 12 and under, but parents have all the control.",
                    trailing = {
                        Switch(
                            checked = kids,
                            onCheckedChange = { kids = it },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = Color(0xFF2F6BFF),
                                checkedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFF4A4A4A),
                                uncheckedThumbColor = Color(0xFF9A9A9A),
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    },
                    onClick = { kids = !kids }
                )
                if (!isNew) {
                    Spacer(Modifier.height(10.dp))
                    EditorRow(
                        title = "Profile lock",
                        subtitle = if (target?.isPinLocked == true) "Locked with a 4-digit PIN" else "Add a 4-digit PIN to this profile",
                        leading = { Icon(Icons.Filled.Lock, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(22.dp)) },
                        trailing = { Icon(Icons.Outlined.ChevronRight, null, tint = Color.White.copy(alpha = 0.6f)) },
                        onClick = { showPin = true }
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
            if (!isNew) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .clickable { showDelete = true }
                        .padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Delete, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete Profile", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (showAvatars) {
            AvatarPickerDialog(
                current = avatarId,
                onPick = { avatarId = it; showAvatars = false },
                onDismiss = { showAvatars = false }
            )
        }
        if (showDelete && target != null) {
            AlertDialog(
                onDismissRequest = { showDelete = false },
                containerColor = Color(0xFF2B2B2B),
                title = { Text("Delete ${target.name}'s profile?", color = Color.White, fontSize = 18.sp) },
                text = {
                    Text(
                        "All recommendations, viewing history, My List, saved games, settings and more will be permanently deleted.",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 14.sp
                    )
                },
                dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel", color = Color.White) } },
                confirmButton = {
                    TextButton(onClick = {
                        showDelete = false
                        if (manager.deleteProfile(target.id)) {
                            onClose()
                        } else {
                            Toast.makeText(context, "You need at least one profile", Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("Delete Profile", color = Color.White) }
                }
            )
        }
        if (showPin && target != null) {
            PinDialog(
                hasPin = target.isPinLocked,
                onDismiss = { showPin = false },
                onSet = { pin ->
                    manager.updateProfile(target.copy(pin = pin))
                    showPin = false
                },
                onRemove = {
                    manager.updateProfile(target.copy(pin = null, pinHash = null, isLocked = false))
                    showPin = false
                }
            )
        }
    }
}

@Composable
private fun EditorRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(RowGray)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun AvatarPickerDialog(current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1C),
        title = { Text("Choose an icon", color = Color.White, fontSize = 18.sp) },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(defaultAvatarPresets, key = { it.id }) { preset ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onPick(preset.id) }
                    ) {
                        ProfileAvatarImage(
                            avatarId = preset.id,
                            size = 60.dp,
                            modifier = Modifier.size(60.dp),
                            borderColor = if (preset.id == current) Color.White else null,
                            borderWidth = 2.dp,
                            contentDescription = preset.label,
                            animate = false
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = Color.White) } }
    )
}

@Composable
private fun PinDialog(hasPin: Boolean, onDismiss: () -> Unit, onSet: (String) -> Unit, onRemove: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF2B2B2B),
        title = { Text("Profile lock", color = Color.White, fontSize = 18.sp) },
        text = {
            Column {
                Text("Enter a 4-digit PIN for this profile.", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(FieldGray)
                        .padding(14.dp)
                ) {
                    if (pin.isEmpty()) Text("• • • •", color = Color.White.copy(alpha = 0.4f), fontSize = 15.sp)
                    BasicTextField(
                        value = pin,
                        onValueChange = { v -> if (v.length <= 4 && v.all { it.isDigit() }) pin = v },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        dismissButton = {
            if (hasPin) TextButton(onClick = onRemove) { Text("Remove lock", color = Color.White) }
            else TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
        },
        confirmButton = {
            TextButton(onClick = { if (pin.length == 4) onSet(pin) }, enabled = pin.length == 4) {
                Text("Save", color = if (pin.length == 4) Color(0xFF3DDC4B) else Color.White.copy(alpha = 0.3f))
            }
        }
    )
}
