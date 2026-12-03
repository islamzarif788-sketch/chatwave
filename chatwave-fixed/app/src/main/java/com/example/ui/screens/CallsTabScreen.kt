package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CallLog
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatCallTimestamp
import com.example.ui.components.formatDuration
import com.example.ui.theme.IncomingCallGreen
import com.example.ui.theme.LocalChatWaveColors
import com.example.ui.theme.MissedCallRed

@Composable
fun CallsTabScreen(
    callLogsState: UiState<List<CallLog>>,
    contacts: List<UserProfile>,
    searchQuery: String,
    onStartCall: (peerUid: String, peerName: String, peerPhotoUrl: String, callType: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val chatColors = LocalChatWaveColors.current
    var showNewCallDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        when (callLogsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(callLogsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = callLogsState.data.filter {
                    searchQuery.isBlank() || it.peerName.contains(searchQuery, ignoreCase = true)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    item {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.labelLarge,
                            color = chatColors.secondaryText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(chatColors.chipSelectedContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = null,
                                        tint = chatColors.brandAccent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = "No recent calls",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Tap the call button below to place a voice or video call.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = chatColors.secondaryText
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { call ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onStartCall(call.peerUid, call.peerName, call.peerPhotoUrl, call.callType)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = call.peerName,
                                    photoUrl = call.peerPhotoUrl,
                                    size = 50.dp
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = call.peerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (call.direction == "missed") MissedCallRed else MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val dirIcon = when (call.direction) {
                                            "missed" -> Icons.AutoMirrored.Filled.CallMissed
                                            "incoming" -> Icons.AutoMirrored.Filled.CallReceived
                                            else -> Icons.AutoMirrored.Filled.CallMade
                                        }
                                        val dirTint = if (call.direction == "missed") MissedCallRed else IncomingCallGreen
                                        Icon(
                                            imageVector = dirIcon,
                                            contentDescription = call.direction,
                                            tint = dirTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${formatCallTimestamp(call.createdAt)} • ${formatDuration(call.durationSeconds)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = chatColors.secondaryText
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onStartCall(call.peerUid, call.peerName, call.peerPhotoUrl, call.callType)
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (call.callType == "video") Icons.Filled.Videocam else Icons.Filled.Call,
                                        contentDescription = "Call back",
                                        tint = chatColors.brandAccent
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = chatColors.divider.copy(alpha = 0.55f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = 80.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewCallDialog = true },
            containerColor = chatColors.brandAccent,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_call_fab")
        ) {
            Icon(Icons.Filled.AddIcCall, contentDescription = "Start Call")
        }
    }

    if (showNewCallDialog) {
        AlertDialog(
            onDismissRequest = { showNewCallDialog = false },
            title = { Text("Select contact to call", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(contacts, key = { it.uid }) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 42.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    showNewCallDialog = false
                                    onStartCall(user.uid, user.displayName, user.photoUrl, "voice")
                                }
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = chatColors.brandAccent)
                            }
                            IconButton(
                                onClick = {
                                    showNewCallDialog = false
                                    onStartCall(user.uid, user.displayName, user.photoUrl, "video")
                                }
                            ) {
                                Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = chatColors.brandAccent)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showNewCallDialog = false }) { Text("Cancel") }
            }
        )
    }
}
