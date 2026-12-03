package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.CreatePollDialog
import com.example.ui.components.EmojiGridBar
import com.example.ui.components.ShareContactDialog
import com.example.ui.components.ShareLocationDialog
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalChatWaveColors
import com.example.ui.theme.WallpaperDarkBase
import com.example.ui.theme.WallpaperEmeraldBase
import com.example.ui.theme.WallpaperLightBase
import com.example.ui.theme.WallpaperMidnightBase
import com.example.ui.theme.WallpaperSandBase
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun dateHeaderLabel(timestamp: Timestamp?): String {
    if (timestamp == null) return "Today"
    val date = timestamp.toDate()
    val cal = Calendar.getInstance().apply { time = date }
    val now = Calendar.getInstance()
    return when {
        cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) -> "Today"
        cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) - 1 -> "Yesterday"
        else -> SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(date)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    chat: ChatThread,
    messagesState: UiState<List<ChatMessage>>,
    publicUsers: List<UserProfile>,
    currentUserId: String,
    wallpaperKey: String,
    readReceiptsEnabled: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSendMessage: (String, ChatMessage?) -> Unit,
    onSendPoll: (String, List<String>) -> Unit,
    onSendContact: (UserProfile) -> Unit,
    onSendLocation: (String) -> Unit,
    onMarkRead: (List<ChatMessage>) -> Unit,
    onReact: (ChatMessage, String) -> Unit,
    onToggleStar: (ChatMessage) -> Unit,
    onVotePoll: (ChatMessage, Int) -> Unit,
    onDeleteForEveryone: (ChatMessage) -> Unit,
    onStartCall: (String) -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenSharedContact: (UserProfile) -> Unit
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val chatColors = LocalChatWaveColors.current
    var draftText by remember(chat.id) { mutableStateOf("") }
    var replyingTo by remember(chat.id) { mutableStateOf<ChatMessage?>(null) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    val title = chat.displayTitleFor(currentUserId)
    val photo = chat.displayPhotoFor(currentUserId)
    val peerUid = chat.peerUidFor(currentUserId)
    val peerProfile = publicUsers.firstOrNull { it.uid == peerUid }

    val subtitle = if (chat.chatType == "group") {
        "${chat.memberUids.size} participant(s)"
    } else if (peerUid == currentUserId) {
        "Message yourself"
    } else if (peerProfile?.online == true) {
        "online"
    } else {
        peerProfile?.about?.takeIf { it.isNotBlank() } ?: "ChatWave"
    }

    LaunchedEffect(messagesState) {
        val msgs = (messagesState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (msgs.isNotEmpty()) {
            listState.scrollToItem(msgs.lastIndex)
            onMarkRead(msgs)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(
                            name = title,
                            photoUrl = photo,
                            size = 40.dp,
                            isGroup = chat.chatType == "group",
                            showOnlineDot = chat.chatType == "direct" && peerProfile?.online == true
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (subtitle == "online") chatColors.brandAccent else chatColors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onStartCall("video") },
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video call")
                    }
                    IconButton(
                        onClick = { onStartCall("voice") },
                        modifier = Modifier.testTag("chat_voice_call_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = "Voice call")
                    }
                    Box {
                        IconButton(onClick = { showTopMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (currentUserId in chat.pinnedBy) "Unpin chat" else "Pin chat") },
                                onClick = { showTopMenu = false; onTogglePin() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (currentUserId in chat.mutedBy) "Unmute notifications" else "Mute notifications") },
                                onClick = { showTopMenu = false; onToggleMute() }
                            )
                            DropdownMenuItem(
                                text = { Text("Create poll") },
                                onClick = { showTopMenu = false; showPollDialog = true }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            // Wallpaper Backdrop
            val tintBg = when (wallpaperKey) {
                "emerald" -> if (chatColors.isDark) WallpaperMidnightBase else WallpaperEmeraldBase
                "midnight" -> WallpaperMidnightBase
                "sand" -> if (chatColors.isDark) WallpaperDarkBase else WallpaperSandBase
                else -> if (chatColors.isDark) WallpaperDarkBase else WallpaperLightBase
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tintBg)
            )
            if (wallpaperKey == "default") {
                Image(
                    painter = painterResource(
                        id = if (chatColors.isDark) R.drawable.img_wallpaper_dark else R.drawable.img_wallpaper_light
                    ),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Messages Area
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (messagesState) {
                        is UiState.Loading -> {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        is UiState.Error -> {
                            Text(
                                text = messagesState.message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.Center).padding(24.dp)
                            )
                        }
                        is UiState.Success -> {
                            val messages = messagesState.data
                            if (messages.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp)
                                ) {
                                    Text(
                                        text = "Say hello to $title 👋",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 8.dp)
                                ) {
                                    itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                                        val prevHeader = if (index > 0) dateHeaderLabel(messages[index - 1].createdAt) else null
                                        val currentHeader = dateHeaderLabel(msg.createdAt)
                                        if (prevHeader != currentHeader) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                    tonalElevation = 1.dp
                                                ) {
                                                    Text(
                                                        text = currentHeader,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = chatColors.secondaryText,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }

                                        ChatMessageBubble(
                                            message = msg,
                                            currentUserId = currentUserId,
                                            isGroupChat = chat.chatType == "group",
                                            readReceiptsEnabled = readReceiptsEnabled,
                                            onReply = { replyingTo = it },
                                            onReact = { target, emoji -> onReact(target, emoji) },
                                            onToggleStar = { onToggleStar(it) },
                                            onVotePoll = { target, optIdx -> onVotePoll(target, optIdx) },
                                            onDeleteForEveryone = { onDeleteForEveryone(it) },
                                            onSharedContactClick = { uid, name ->
                                                val found = publicUsers.firstOrNull { it.uid == uid }
                                                    ?: UserProfile(uid = uid, displayName = name)
                                                onOpenSharedContact(found)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Attachment Drawer
                AnimatedVisibility(visible = showAttachSheet) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            AttachOption(
                                icon = Icons.Filled.Poll,
                                label = "Poll",
                                color = Color(0xFF00A884),
                                onClick = { showAttachSheet = false; showPollDialog = true }
                            )
                            AttachOption(
                                icon = Icons.Filled.LocationOn,
                                label = "Location",
                                color = Color(0xFF1E88E5),
                                onClick = { showAttachSheet = false; showLocationDialog = true }
                            )
                            AttachOption(
                                icon = Icons.Filled.Person,
                                label = "Contact",
                                color = Color(0xFF8E24AA),
                                onClick = { showAttachSheet = false; showContactDialog = true }
                            )
                        }
                    }
                }

                // Reply Banner
                AnimatedVisibility(visible = replyingTo != null) {
                    replyingTo?.let { target ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(chatColors.brandAccent)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.senderName,
                                        color = chatColors.brandAccent,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = target.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { replyingTo = null }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Cancel reply")
                                }
                            }
                        }
                    }
                }

                // WhatsApp Bottom Input Pill + Circular Send Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = chatColors.inputPillBg,
                        shadowElevation = 2.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    showAttachSheet = false
                                    showEmojiBar = !showEmojiBar
                                }
                            ) {
                                Icon(
                                    imageVector = if (showEmojiBar) Icons.Filled.Keyboard else Icons.Filled.EmojiEmotions,
                                    contentDescription = "Emoji",
                                    tint = chatColors.secondaryText
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (draftText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.type_message_hint),
                                        color = chatColors.secondaryText,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                                BasicTextField(
                                    value = draftText,
                                    onValueChange = { if (it.length <= 2000) draftText = it },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(chatColors.brandAccent),
                                    maxLines = 5,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("message_input")
                                )
                            }

                            IconButton(
                                onClick = {
                                    showEmojiBar = false
                                    showAttachSheet = !showAttachSheet
                                },
                                modifier = Modifier.testTag("attach_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AttachFile,
                                    contentDescription = "Attach",
                                    tint = chatColors.secondaryText
                                )
                            }
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Surface(
                        shape = CircleShape,
                        color = chatColors.brandAccent,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .clickable {
                                val trimmed = draftText.trim()
                                if (trimmed.isNotEmpty()) {
                                    onSendMessage(trimmed, replyingTo)
                                    draftText = ""
                                    replyingTo = null
                                }
                            }
                            .testTag("send_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showEmojiBar) {
                    EmojiGridBar(
                        onEmojiSelected = { emoji ->
                            if (draftText.length + emoji.length <= 2000) {
                                draftText += emoji
                            }
                        }
                    )
                }
            }
        }
    }

    if (showPollDialog) {
        CreatePollDialog(
            onDismiss = { showPollDialog = false },
            onCreatePoll = { q, opts ->
                showPollDialog = false
                onSendPoll(q, opts)
            }
        )
    }

    if (showLocationDialog) {
        ShareLocationDialog(
            onDismiss = { showLocationDialog = false },
            onShareLocation = { place ->
                showLocationDialog = false
                onSendLocation(place)
            }
        )
    }

    if (showContactDialog) {
        ShareContactDialog(
            contacts = publicUsers,
            onDismiss = { showContactDialog = false },
            onSelectContact = { contact ->
                showContactDialog = false
                onSendContact(contact)
            }
        )
    }
}

@Composable
private fun AttachOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
