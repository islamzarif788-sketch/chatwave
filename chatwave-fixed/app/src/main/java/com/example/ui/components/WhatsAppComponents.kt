package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.ActiveCallSession
import com.example.data.model.UserProfile
import com.example.ui.theme.LocalChatWaveColors
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val AvatarPalette = listOf(
    Color(0xFF008069),
    Color(0xFF1565C0),
    Color(0xFF6A1B9A),
    Color(0xFFC62828),
    Color(0xFFEF6C00),
    Color(0xFF2E7D32),
    Color(0xFF00838F)
)

fun avatarColorFor(seed: String): Color {
    val index = kotlin.math.abs(seed.hashCode()) % AvatarPalette.size
    return AvatarPalette[index]
}

@Composable
fun UserAvatar(
    name: String,
    photoUrl: String,
    size: Dp = 50.dp,
    isGroup: Boolean = false,
    showOnlineDot: Boolean = false,
    statusRingColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val chatColors = LocalChatWaveColors.current
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val bg = avatarColorFor(name.ifBlank { "ChatWave" })

    Box(modifier = modifier.size(size)) {
        val ringModifier = if (statusRingColor != null) {
            Modifier
                .fillMaxSize()
                .border(2.5.dp, statusRingColor, CircleShape)
                .padding(3.5.dp)
        } else {
            Modifier.fillMaxSize()
        }

        Box(
            modifier = ringModifier
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            if (photoUrl.isNotBlank() && !isGroup) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "$name avatar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else if (isGroup) {
                Icon(
                    imageVector = Icons.Filled.Group,
                    contentDescription = "$name group icon",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.52f)
                )
            } else {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.38f).sp
                )
            }
        }

        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(chatColors.brandAccent)
            )
        }
    }
}

@Composable
fun MessageTicks(
    isRead: Boolean,
    isDelivered: Boolean = true,
    tintOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val chatColors = LocalChatWaveColors.current
    val tint = tintOverride ?: if (isRead) chatColors.readTickBlue else chatColors.bubbleTimeText
    Icon(
        imageVector = if (isDelivered || isRead) Icons.Filled.DoneAll else Icons.Filled.Done,
        contentDescription = if (isRead) "Read" else "Delivered",
        tint = tint,
        modifier = modifier.size(16.dp)
    )
}

fun formatChatListTime(timestamp: Timestamp?): String {
    if (timestamp == null) return ""
    val date = timestamp.toDate()
    val cal = Calendar.getInstance().apply { time = date }
    val now = Calendar.getInstance()

    return when {
        cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        }
        cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) - 1 -> {
            "Yesterday"
        }
        else -> {
            SimpleDateFormat("dd/MM/yy", Locale.getDefault()).format(date)
        }
    }
}

fun formatMessageTime(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: Date()
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

fun formatCallTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return "Just now"
    return SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(timestamp.toDate())
}

fun formatDuration(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmojiGridBar(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val emojis = remember {
        listOf(
            "😀", "😂", "🥰", "😍", "😎", "🤩", "🥳", "😭",
            "🙏", "👍", "👎", "❤️", "🔥", "🎉", "✨", "💯",
            "🤝", "👏", "🤔", "😴", "☕", "🍕", "🚀", "🌟"
        )
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            emojis.forEach { emoji ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onEmojiSelected(emoji) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = emoji, fontSize = 24.sp)
                }
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    session: ActiveCallSession,
    onEndCall: () -> Unit
) {
    var elapsedSeconds by remember(session) { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    var speaker by remember { mutableStateOf(false) }
    var videoEnabled by remember(session) { mutableStateOf(session.callType == "video") }

    LaunchedEffect(session) {
        while (true) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF073B33), Color(0xFF0B141A))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (session.callType == "video") "ChatWave Video Call" else "ChatWave Voice Call",
                    color = Color(0xFF8696A0),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = session.peerName,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (elapsedSeconds < 2) "Calling…" else formatDuration(elapsedSeconds.toLong()),
                    color = Color(0xFFD8FDD2),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            UserAvatar(
                name = session.peerName,
                photoUrl = session.peerPhotoUrl,
                size = 136.dp
            )

            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color(0xFF1F2C34),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { speaker = !speaker },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (speaker) Color.White else Color(0xFF2A3942))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Speaker",
                            tint = if (speaker) Color(0xFF0B141A) else Color.White
                        )
                    }

                    IconButton(
                        onClick = { videoEnabled = !videoEnabled },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (videoEnabled) Color.White else Color(0xFF2A3942))
                    ) {
                        Icon(
                            imageVector = if (videoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            contentDescription = "Toggle Video",
                            tint = if (videoEnabled) Color(0xFF0B141A) else Color.White
                        )
                    }

                    IconButton(
                        onClick = { muted = !muted },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (muted) Color.White else Color(0xFF2A3942))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MicOff,
                            contentDescription = "Mute",
                            tint = if (muted) Color(0xFF0B141A) else Color.White
                        )
                    }

                    IconButton(
                        onClick = onEndCall,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE53935))
                            .testTag("end_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "End Call",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreatePollDialog(
    onDismiss: () -> Unit,
    onCreatePoll: (String, List<String>) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Poll", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 200) question = it },
                    label = { Text("Ask a question") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                options.forEachIndexed { index, option ->
                    OutlinedTextField(
                        value = option,
                        onValueChange = { if (it.length <= 80) options[index] = it },
                        label = { Text("Option ${index + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < 4) {
                    TextButton(onClick = { options.add("") }) {
                        Text("+ Add option")
                    }
                }
            }
        },
        confirmButton = {
            val validOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
            Button(
                onClick = { onCreatePoll(question.trim(), validOptions) },
                enabled = question.trim().isNotEmpty() && validOptions.size >= 2
            ) {
                Text("Send Poll")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ShareLocationDialog(
    onDismiss: () -> Unit,
    onShareLocation: (String) -> Unit
) {
    var locationLabel by remember { mutableStateOf("Dhaka, Bangladesh") }
    val quickPlaces = remember {
        listOf("Home", "Office", "Coffee Shop", "Gulshan 2, Dhaka", "City Center")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Share Location", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { if (it.length <= 120) locationLabel = it },
                    label = { Text("Place name or address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                quickPlaces.forEach { place ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { locationLabel = place }
                    ) {
                        Text(
                            text = place,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onShareLocation(locationLabel.trim()) },
                enabled = locationLabel.trim().isNotEmpty()
            ) {
                Text("Send")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ShareContactDialog(
    contacts: List<UserProfile>,
    onDismiss: () -> Unit,
    onSelectContact: (UserProfile) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Contact", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(contacts, key = { it.uid }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectContact(user) }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, fontWeight = FontWeight.Medium)
                            Text(
                                user.about,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
