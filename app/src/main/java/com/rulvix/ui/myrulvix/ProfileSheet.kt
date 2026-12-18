package com.rulvix.ui.myrulvix

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rulvix.data.profile.ProfileRepository
import com.rulvix.data.profile.UserProfile
import com.rulvix.ui.profile.ProfileAvatarImage
import com.rulvix.ui.theme.pressable
import kotlinx.coroutines.launch

private val SheetGray = Color(0xFF232323)
private val RowGray = Color(0xFF2B2B2B)

/**
 * Bottom sheet opened by tapping the profile name on My Rulvix-: current profile card, other profiles
 * (tap to switch), Manage Profiles, App Settings and Help.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    activeProfile: UserProfile,
    profiles: List<UserProfile>,
    onDismiss: () -> Unit,
    onManageProfiles: () -> Unit,
    onSwitchLocked: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenHelp: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val appContext = LocalContext.current
    var confirmSignOut by remember { mutableStateOf(false) }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            containerColor = Color(0xFF1C1C1C),
            title = { Text("Sign out of Rulvix-?", color = Color.White) },
            text = {
                Text(
                    "You will go back to the Welcome page. Your profiles and lists stay on this phone.",
                    color = Color(0xFFD0D0D0)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    scope.launch {
                        try {
                            com.rulvix.data.sync.supabase.SupabaseSyncManager.getInstance(appContext).signOut()
                        } catch (_: Throwable) {
                        }
                        com.rulvix.ui.auth.GoogleSignIn.clearState(appContext)
                        com.rulvix.ui.auth.LocalAccountStore.signOutFromApp(appContext)
                    }
                }) { Text("Sign Out", color = Color(0xFFE50914)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel", color = Color.White) }
            }
        )
    }
    fun close(after: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { after() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetGray,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(
                    "Profile", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
                Icon(
                    Icons.Filled.Close, contentDescription = "Close", tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF4A4A4A))
                        .pressable(scaleDown = 0.9f) { close(onDismiss) }
                        .padding(10.dp)
                )
            }
            Spacer(Modifier.height(16.dp))

            // Current profile card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(36.dp))
                    .background(RowGray)
                    .padding(vertical = 28.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    ProfileAvatarImage(
                        avatarId = activeProfile.avatarId, size = 140.dp, modifier = Modifier.size(140.dp),
                        borderColor = null, contentDescription = null, animate = false
                    )
                    Text(
                        activeProfile.name, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 14.dp)
                    )
                }
                Icon(
                    Icons.Filled.Edit, contentDescription = "Edit profile", tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 28.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .pressable(scaleDown = 0.9f) { close(onManageProfiles) }
                        .padding(10.dp)
                )
            }

            // Other profiles
            val others = profiles.filter { it.id != activeProfile.id }
            if (others.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    others.take(4).forEach { p ->
                        Column(
                            modifier = Modifier
                                .width(86.dp)
                                .pressable(scaleDown = 0.93f) {
                                    if (p.isPinLocked) {
                                        // PIN-protected: go through the full chooser, which asks for the PIN.
                                        close(onSwitchLocked)
                                    } else {
                                        ProfileRepository.selectProfile(p.id)
                                        close(onDismiss)
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ProfileAvatarImage(
                                avatarId = p.avatarId, size = 86.dp, modifier = Modifier.size(86.dp),
                                borderColor = null, contentDescription = p.name, animate = false
                            )
                            Text(
                                p.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(36.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "Manage Profiles", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(30.dp))
                        .background(RowGray)
                        .pressable(scaleDown = 0.95f) { close(onManageProfiles) }
                        .padding(horizontal = 46.dp, vertical = 20.dp)
                )
            }

            Spacer(Modifier.height(40.dp))
            SheetRow(Icons.Filled.Settings, "App Settings") { close(onOpenAppSettings) }
            Spacer(Modifier.height(14.dp))
            SheetRow(Icons.Filled.HelpOutline, "Help") { close(onOpenHelp) }
            Spacer(Modifier.height(24.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "Sign Out", color = Color(0xFFB3B3B3), fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .pressable(scaleDown = 0.95f) { confirmSignOut = true }
                        .padding(horizontal = 32.dp, vertical = 14.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SheetRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(RowGray)
            .pressable(scaleDown = 0.98f) { onClick() }
            .padding(horizontal = 18.dp, vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(18.dp))
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.ChevronRight, null, tint = Color.White, modifier = Modifier.size(30.dp))
    }
}
