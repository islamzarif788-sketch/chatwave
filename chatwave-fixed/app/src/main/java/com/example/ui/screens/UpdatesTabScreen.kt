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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.StatusUpdate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatCallTimestamp
import com.example.ui.theme.LocalChatWaveColors
import kotlinx.coroutines.delay

private val StatusColorHexes = listOf(
    "#008069",
    "#1565C0",
    "#5B4B8A",
    "#C85A32",
    "#1D3557",
    "#B56576"
)

private fun parseStatusColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF008069)
    }
}

private fun fontFamilyFor(style: String): FontFamily = when (style) {
    "serif" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    else -> FontFamily.SansSerif
}

@Composable
fun UpdatesTabScreen(
    statusesState: UiState<List<StatusUpdate>>,
    currentUser: UserProfile,
    searchQuery: String,
    onCreateStatus: (String, String, String) -> Unit,
    onMarkViewed: (StatusUpdate) -> Unit,
    onDeleteStatus: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val chatColors = LocalChatWaveColors.current
    var showComposer by remember { mutableStateOf(false) }
    var activeStatusToView by remember { mutableStateOf<StatusUpdate?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        when (statusesState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(statusesState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = statusesState.data.filter {
                    searchQuery.isBlank() ||
                        it.authorName.contains(searchQuery, ignoreCase = true) ||
                        it.contentText.contains(searchQuery, ignoreCase = true)
                }
                val myStatuses = filtered.filter { it.userId == currentUser.uid }
                val othersStatuses = filtered.filter { it.userId != currentUser.uid }
                val unviewed = othersStatuses.filter { currentUser.uid !in it.viewedBy }
                val viewed = othersStatuses.filter { currentUser.uid in it.viewedBy }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    item {
                        Text(
                            text = "Status",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }

                    // My Status Card
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (myStatuses.isNotEmpty()) {
                                        activeStatusToView = myStatuses.first()
                                    } else {
                                        showComposer = true
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("my_status_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(56.dp)) {
                                UserAvatar(
                                    name = currentUser.displayName.ifBlank { "Me" },
                                    photoUrl = currentUser.photoUrl,
                                    size = 54.dp,
                                    statusRingColor = if (myStatuses.isNotEmpty()) chatColors.statusRing else null
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(chatColors.brandAccent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add status",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "My status",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (myStatuses.isEmpty()) "Tap to add status update"
                                    else "${myStatuses.size} update(s) • ${formatCallTimestamp(myStatuses.first().createdAt)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = chatColors.secondaryText
                                )
                            }
                            IconButton(
                                onClick = { showComposer = true },
                                modifier = Modifier.testTag("open_status_composer")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Write text status",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (unviewed.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recent updates",
                                style = MaterialTheme.typography.labelLarge,
                                color = chatColors.secondaryText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        items(unviewed, key = { it.id }) { status ->
                            StatusRow(
                                status = status,
                                ringColor = chatColors.statusRing,
                                onClick = {
                                    onMarkViewed(status)
                                    activeStatusToView = status
                                }
                            )
                        }
                    }

                    if (viewed.isNotEmpty()) {
                        item {
                            Text(
                                text = "Viewed updates",
                                style = MaterialTheme.typography.labelLarge,
                                color = chatColors.secondaryText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        items(viewed, key = { it.id }) { status ->
                            StatusRow(
                                status = status,
                                ringColor = chatColors.secondaryText.copy(alpha = 0.5f),
                                onClick = { activeStatusToView = status }
                            )
                        }
                    }

                    if (myStatuses.isEmpty() && othersStatuses.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Share moments that disappear",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Post a colored text status update for your ChatWave contacts.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = chatColors.secondaryText,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showComposer = true },
            containerColor = chatColors.brandAccent,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_status_fab")
        ) {
            Icon(Icons.Filled.Edit, contentDescription = "New Status")
        }
    }

    if (showComposer) {
        StatusComposerDialog(
            onDismiss = { showComposer = false },
            onPost = { text, hex, style ->
                showComposer = false
                onCreateStatus(text, hex, style)
            }
        )
    }

    activeStatusToView?.let { status ->
        StatusViewerDialog(
            status = status,
            isMine = status.userId == currentUser.uid,
            onDismiss = { activeStatusToView = null },
            onDelete = {
                activeStatusToView = null
                onDeleteStatus(status.id)
            }
        )
    }
}

@Composable
private fun StatusRow(
    status: StatusUpdate,
    ringColor: Color,
    onClick: () -> Unit
) {
    val chatColors = LocalChatWaveColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("status_row_${status.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = status.authorName,
            photoUrl = status.authorPhotoUrl,
            size = 54.dp,
            statusRingColor = ringColor
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = status.authorName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${formatCallTimestamp(status.createdAt)} • ${status.contentText}",
                style = MaterialTheme.typography.bodyMedium,
                color = chatColors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusComposerDialog(
    onDismiss: () -> Unit,
    onPost: (String, String, String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
    val styles = remember { listOf("sans", "serif", "mono", "bold") }
    var styleIndex by remember { mutableIntStateOf(0) }

    val currentHex = StatusColorHexes[colorIndex % StatusColorHexes.size]
    val currentStyle = styles[styleIndex % styles.size]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(parseStatusColor(currentHex))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = Color.White)
                }
                Row {
                    IconButton(onClick = { styleIndex += 1 }) {
                        Text(
                            text = "T",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = fontFamilyFor(currentStyle)
                        )
                    }
                    IconButton(onClick = { colorIndex += 1 }) {
                        Icon(Icons.Filled.Palette, contentDescription = "Change color", tint = Color.White)
                    }
                }
            }

            TextField(
                value = text,
                onValueChange = { if (it.length <= 300) text = it },
                placeholder = {
                    Text(
                        "Type a status",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 26.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    color = Color.White,
                    fontSize = 26.sp,
                    fontFamily = fontFamilyFor(currentStyle),
                    fontWeight = if (currentStyle == "bold") FontWeight.ExtraBold else FontWeight.Medium,
                    textAlign = TextAlign.Center
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .testTag("status_text_input")
            )

            FloatingActionButton(
                onClick = {
                    if (text.trim().isNotEmpty()) {
                        onPost(text.trim(), currentHex, currentStyle)
                    }
                },
                containerColor = Color(0xFF1DAB61),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .testTag("post_status_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post status")
            }
        }
    }
}

@Composable
private fun StatusViewerDialog(
    status: StatusUpdate,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    var progress by remember(status.id) { mutableStateOf(0f) }

    LaunchedEffect(status.id) {
        val steps = 60
        for (i in 1..steps) {
            delay(85L)
            progress = i / steps.toFloat()
        }
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(parseStatusColor(status.backgroundHex))
                .clickable(onClick = onDismiss)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth().height(3.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    UserAvatar(name = status.authorName, photoUrl = status.authorPhotoUrl, size = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(status.authorName, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            formatCallTimestamp(status.createdAt),
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (isMine) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete status", tint = Color.White)
                        }
                    }
                }
            }

            Text(
                text = status.contentText,
                color = Color.White,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                fontFamily = fontFamilyFor(status.fontStyle),
                fontWeight = if (status.fontStyle == "bold") FontWeight.ExtraBold else FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Visibility, contentDescription = "Views", tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${status.viewedBy.size} view(s)",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
