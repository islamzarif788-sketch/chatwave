package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalChatWaveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userProfile: UserProfile,
    settings: UserSettings,
    onBack: () -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onUpdateSettings: (darkMode: String, wallpaperKey: String, readReceipts: Boolean, notificationsEnabled: Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)
    val chatColors = LocalChatWaveColors.current

    var showProfileDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            // Profile Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showProfileDialog = true }
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .testTag("edit_profile_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = userProfile.displayName.ifBlank { "Me" },
                    photoUrl = userProfile.photoUrl,
                    size = 64.dp
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userProfile.displayName.ifBlank { "ChatWave User" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = userProfile.about,
                        style = MaterialTheme.typography.bodyMedium,
                        color = chatColors.secondaryText
                    )
                    if (settings.email.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = settings.email,
                            style = MaterialTheme.typography.labelMedium,
                            color = chatColors.brandAccent
                        )
                    }
                }
                Icon(Icons.Filled.Edit, contentDescription = "Edit profile", tint = chatColors.brandAccent)
            }

            HorizontalDivider(color = chatColors.divider, thickness = 0.7.dp)

            SettingsRow(
                icon = Icons.Filled.DarkMode,
                title = "Theme",
                subtitle = settings.darkMode.replaceFirstChar { it.uppercase() },
                onClick = { showThemeDialog = true }
            )
            SettingsRow(
                icon = Icons.Filled.Wallpaper,
                title = "Chat wallpaper",
                subtitle = settings.wallpaperKey.replaceFirstChar { it.uppercase() },
                onClick = { showWallpaperDialog = true }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = chatColors.secondaryText)
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Read receipts", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Show blue checkmarks when messages are read",
                        style = MaterialTheme.typography.bodyMedium,
                        color = chatColors.secondaryText
                    )
                }
                Switch(
                    checked = settings.readReceipts,
                    onCheckedChange = { checked ->
                        onUpdateSettings(
                            settings.darkMode,
                            settings.wallpaperKey,
                            checked,
                            settings.notificationsEnabled
                        )
                    }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = chatColors.secondaryText)
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Notifications", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Message alerts and call ringtones",
                        style = MaterialTheme.typography.bodyMedium,
                        color = chatColors.secondaryText
                    )
                }
                Switch(
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { checked ->
                        onUpdateSettings(
                            settings.darkMode,
                            settings.wallpaperKey,
                            settings.readReceipts,
                            checked
                        )
                    }
                )
            }

            HorizontalDivider(color = chatColors.divider, thickness = 0.7.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSignOutConfirm = true }
                    .padding(horizontal = 16.dp, vertical = 18.dp)
                    .testTag("sign_out_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Sign out",
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(18.dp))
                Text(
                    text = stringResource(R.string.sign_out),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showProfileDialog) {
        var name by remember { mutableStateOf(userProfile.displayName) }
        var about by remember { mutableStateOf(userProfile.about) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 50) name = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = about,
                        onValueChange = { if (it.length <= 140) about = it },
                        label = { Text("About") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showProfileDialog = false
                        onUpdateProfile(name.trim(), about.trim())
                    },
                    enabled = name.trim().isNotEmpty()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showThemeDialog) {
        val options = listOf("system" to "System default", "light" to "Light", "dark" to "Dark")
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Choose theme", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    options.forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showThemeDialog = false
                                    onUpdateSettings(key, settings.wallpaperKey, settings.readReceipts, settings.notificationsEnabled)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.darkMode == key,
                                onClick = {
                                    showThemeDialog = false
                                    onUpdateSettings(key, settings.wallpaperKey, settings.readReceipts, settings.notificationsEnabled)
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    if (showWallpaperDialog) {
        val options = listOf(
            "default" to "Classic Doodle",
            "emerald" to "Soft Mint",
            "midnight" to "Midnight Slate",
            "sand" to "Warm Sand"
        )
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            title = { Text("Chat Wallpaper", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    options.forEach { (key, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showWallpaperDialog = false
                                    onUpdateSettings(settings.darkMode, key, settings.readReceipts, settings.notificationsEnabled)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.wallpaperKey == key,
                                onClick = {
                                    showWallpaperDialog = false
                                    onUpdateSettings(settings.darkMode, key, settings.readReceipts, settings.notificationsEnabled)
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWallpaperDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text("Sign out of ChatWave?") },
            text = { Text("Your chats and status updates will stay synced to your Google account.") },
            confirmButton = {
                Button(
                    onClick = { showSignOutConfirm = false; onSignOut() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sign out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val chatColors = LocalChatWaveColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = chatColors.secondaryText)
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = chatColors.secondaryText)
        }
    }
}
