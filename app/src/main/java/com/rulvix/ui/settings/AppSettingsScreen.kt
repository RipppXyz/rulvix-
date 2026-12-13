package com.rulvix.ui.settings

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rulvix.ui.settings.components.LocalSettingsEmbedded
import com.rulvix.ui.settings.pages.AboutSettingsPage
import com.rulvix.ui.settings.pages.AppearanceSettingsPage
import com.rulvix.ui.settings.pages.IntegrationsSettingsPage
import com.rulvix.ui.settings.pages.PlaybackSettingsPage
import com.rulvix.ui.settings.pages.StorageSettingsPage
import com.rulvix.ui.settings.pages.UpdateSettingsPage

private val Gray = Color(0xFF232323)
private const val REPO_URL = "https://github.com/RipppXyz/rulvix-"

/**
 * One scrolling "App Settings" page like the reference app. Every settings group (Appearance, Video Playback,
 * Downloads & Storage, Integrations, Help ...) is shown directly under its own title, so nothing needs a second tap.
 */
@Composable
fun AppSettingsScreen(
    onBack: () -> Unit,
    onOpenPluginManager: () -> Unit,
    onOpenCatalogRegions: () -> Unit,
    onOpenSupporters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable { onBack() }.padding(12.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text("App Settings", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // ---------------- Plugins ----------------
            Title("Plugins")
            Row1(Icons.Filled.Extension, "Plugins & repositories", "Sync, add repositories and install scrapers", chevron = true) { onOpenPluginManager() }

            // ---------------- About ----------------
            Title("About")
            DeviceCard(context)
            Spacer(Modifier.height(10.dp))

            // ---------------- Diagnostics ----------------
            Title("Diagnostics")
            Row1(Icons.Filled.Wifi, "Check network") { checkNetwork(context) }
            Spacer(Modifier.height(10.dp))
            Row1(Icons.Filled.Speed, "Internet speed test", external = true) { openUrl(context, "https://fast.com") }

            // ---------------- Notifications ----------------
            Title("Notifications")
            val enabled = remember { androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled() }
            SwitchRow(Icons.Filled.Notifications, "Allow notifications", enabled) { openNotificationSettings(context) }

            // ---------------- Embedded settings groups ----------------
            CompositionLocalProvider(LocalSettingsEmbedded provides true) {
                PlaybackSettingsPage(onBack = {}, modifier = Modifier.fillMaxWidth())
                StorageBar()
                StorageSettingsPage(onBack = {}, modifier = Modifier.fillMaxWidth())
                AppearanceSettingsPage(onBack = {}, onOpenCatalogRegions = onOpenCatalogRegions, modifier = Modifier.fillMaxWidth())
                IntegrationsSettingsPage(onBack = {}, modifier = Modifier.fillMaxWidth())
            }

            // ---------------- Help ----------------
            Title("Help")
            CompositionLocalProvider(LocalSettingsEmbedded provides true) {
                // "Check for updates" and the app info live here.
                UpdateSettingsPage(onBack = {}, modifier = Modifier.fillMaxWidth())
                AboutSettingsPage(
                    onBack = {},
                    modifier = Modifier.fillMaxWidth(),
                    onNavigateToUpdates = null,
                    onNavigateToSupporters = onOpenSupporters
                )
            }

            // ---------------- Legal ----------------
            Title("Legal")
            Row1(Icons.Filled.Description, "Open Source Licences (GPL-3.0)", external = true) { openUrl(context, "$REPO_URL/blob/main/LICENSE") }
            Spacer(Modifier.height(10.dp))
            Row1(Icons.Filled.Description, "Credits", external = true) { openUrl(context, "$REPO_URL#credits") }

            Spacer(Modifier.height(140.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))
}

@Composable
private fun Row1(icon: ImageVector, title: String, subtitle: String? = null, external: Boolean = false, chevron: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Gray)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = Color(0xFFB3B3B3), fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
        }
        if (external) Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Color.White, modifier = Modifier.size(24.dp))
        if (chevron) Icon(Icons.Filled.ChevronRight, null, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, checked: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Gray)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(18.dp))
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { onClick() })
    }
}

@Composable
private fun DeviceCard(context: Context) {
    val info = remember {
        val pm = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) pm.longVersionCode else @Suppress("DEPRECATION") pm.versionCode.toLong()
        "Version: ${pm.versionName} (code $code), OS API: ${Build.VERSION.SDK_INT}, ${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}\n" +
            "Model: ${Build.MODEL}\nBuild: ${Build.DISPLAY}"
    }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Gray).padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Filled.PhoneAndroid, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(18.dp))
        Column {
            Text("Device", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(info, color = Color(0xFFB3B3B3), fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Internal storage bar (used / free) shown under the downloads settings. */
@Composable
private fun StorageBar() {
    val (used, free) = remember {
        val st = StatFs(Environment.getDataDirectory().path)
        val total = st.totalBytes
        val avail = st.availableBytes
        (total - avail) to avail
    }
    val total = (used + free).coerceAtLeast(1L)
    Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("Internal Storage", color = Color(0xFFB3B3B3), fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("Default", color = Color(0xFFB3B3B3), fontSize = 15.sp)
        }
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(8.dp)) {
            Box(Modifier.weight(used.toFloat() / total).fillMaxSize().background(Color(0xFF4A4A4A)))
            Box(Modifier.weight(free.toFloat() / total).fillMaxSize().background(Color(0xFFB3B3B3)))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("Used • ${fmt(used)}", color = Color(0xFFB3B3B3), fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("Free • ${fmt(free)}", color = Color(0xFFB3B3B3), fontSize = 15.sp)
        }
    }
}

private fun fmt(bytes: Long): String = "%.0f GB".format(bytes / 1_073_741_824.0)

private fun checkNetwork(context: Context) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
    val msg = when {
        caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> "No internet connection"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Connected over Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Connected over mobile data"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Connected over Ethernet"
        else -> "Connected"
    }
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

private fun openNotificationSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}
