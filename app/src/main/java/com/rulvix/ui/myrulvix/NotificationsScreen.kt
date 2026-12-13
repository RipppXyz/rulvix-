package com.rulvix.ui.myrulvix

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rulvix.core.model.MediaType
import com.rulvix.data.notifications.AppNotification
import com.rulvix.data.notifications.ReleaseNotifications
import com.rulvix.ui.components.AppAsyncImage
import com.rulvix.ui.theme.pressable

/** In-app list of new movie / series / anime release notifications. The bottom navbar stays visible on this page. */
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onOpenMedia: (mediaId: String, type: MediaType) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val items by ReleaseNotifications.items.collectAsState()
    var permissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissionGranted = it }

    val navbarVisible = com.rulvix.ui.navigation.LocalNavbarVisible.current
    LaunchedEffect(Unit) {
        navbarVisible.value = true
        try { ReleaseNotifications.checkForNewReleases(context, push = false) } catch (_: Exception) {}
        ReleaseNotifications.markAllRead(context)
    }

    Column(modifier = modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White,
                modifier = Modifier.size(48.dp).clip(CircleShape).pressable(scaleDown = 0.88f) { onBack() }.padding(12.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text("Notifications", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        }

        if (!permissionGranted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF232323))
                    .pressable(scaleDown = 0.98f) {
                        if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.NotificationsNone, null, tint = Color.White, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Turn on notifications", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Get told when a new movie, series or anime is released.", color = Color(0xFFB3B3B3), fontSize = 15.sp)
                }
            }
        }

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("You're all caught up.", color = Color(0xFFB3B3B3), fontSize = 18.sp)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)
            ) {
                items(items, key = { it.id }) { n ->
                    NotificationRow(n) { onOpenMedia(n.mediaId, parse(n.mediaType)) }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(n: AppNotification, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A1A1A))
            .pressable(scaleDown = 0.98f) { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppAsyncImage(
            model = n.imageUrl,
            contentDescription = n.title,
            titleForFallback = n.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(150.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(ReleaseNotifications.labelFor(n.mediaType), color = Color(0xFFE50914), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                n.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
            )
            Text(relativeTime(n.timeMs), color = Color(0xFFB3B3B3), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private fun parse(raw: String): MediaType = try { MediaType.valueOf(raw) } catch (_: Exception) { MediaType.MOVIE }

private fun relativeTime(ms: Long): String {
    val diff = (System.currentTimeMillis() - ms).coerceAtLeast(0)
    val mins = diff / 60_000
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        mins < 60 * 24 -> "${mins / 60}h ago"
        else -> "${mins / (60 * 24)}d ago"
    }
}
