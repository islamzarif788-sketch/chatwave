package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.MessageTicks
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatChatListTime
import com.example.ui.theme.LocalChatWaveColors

private enum class ChatFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    FAVORITES("Favorites"),
    GROUPS("Groups")
}

@Composable
fun ChatsTabScreen(
    chatsState: UiState<List<ChatThread>>,
    publicUsers: List<UserProfile>,
    currentUserId: String,
    searchQuery: String,
    selectedChatId: String?,
    onChatClick: (ChatThread) -> Unit,
    onTogglePin: (ChatThread) -> Unit,
    onToggleMute: (ChatThread) -> Unit,
    onToggleFavorite: (ChatThread) -> Unit,
    onDeleteChat: (ChatThread) -> Unit,
    modifier: Modifier = Modifier
) {
    val chatColors = LocalChatWaveColors.current
    var activeFilter by remember { mutableStateOf(ChatFilter.ALL) }

    Column(modifier = modifier.fillMaxSize()) {
        // WhatsApp filter chips bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatFilter.entries.forEach { filter ->
                val selected = activeFilter == filter
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) chatColors.chipSelectedContainer else chatColors.chipContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { activeFilter = filter }
                        .testTag("chat_filter_${filter.name.lowercase()}")
                ) {
                    Text(
                        text = filter.label,
                        color = if (selected) chatColors.chipSelectedText else chatColors.secondaryText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        when (chatsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = chatsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is UiState.Success -> {
                val filteredChats = remember(chatsState.data, activeFilter, searchQuery, currentUserId) {
                    chatsState.data.filter { chat ->
                        val matchesFilter = when (activeFilter) {
                            ChatFilter.ALL -> true
                            ChatFilter.UNREAD -> chat.unreadCountFor(currentUserId) > 0L
                            ChatFilter.FAVORITES -> currentUserId in chat.favoriteBy
                            ChatFilter.GROUPS -> chat.chatType == "group"
                        }
                        val title = chat.displayTitleFor(currentUserId)
                        val matchesQuery = searchQuery.isBlank() ||
                            title.contains(searchQuery, ignoreCase = true) ||
                            chat.lastMessageText.contains(searchQuery, ignoreCase = true)
                        matchesFilter && matchesQuery
                    }
                }

                if (filteredChats.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = chatColors.chipSelectedContainer,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = null,
                                        tint = chatColors.brandAccent,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "No matching chats" else stringResource(R.string.no_chats_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "Try searching another name or message." else stringResource(R.string.no_chats_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = chatColors.secondaryText
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(filteredChats, key = { it.id }) { chat ->
                            val peerUid = chat.peerUidFor(currentUserId)
                            val peerOnline = if (chat.chatType == "direct") {
                                publicUsers.firstOrNull { it.uid == peerUid }?.online == true
                            } else false

                            ChatListRow(
                                chat = chat,
                                currentUserId = currentUserId,
                                isSelected = chat.id == selectedChatId,
                                peerOnline = peerOnline,
                                onClick = { onChatClick(chat) },
                                onTogglePin = { onTogglePin(chat) },
                                onToggleMute = { onToggleMute(chat) },
                                onToggleFavorite = { onToggleFavorite(chat) },
                                onDeleteChat = { onDeleteChat(chat) }
                            )
                            HorizontalDivider(
                                color = chatColors.divider.copy(alpha = 0.55f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(start = 82.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListRow(
    chat: ChatThread,
    currentUserId: String,
    isSelected: Boolean,
    peerOnline: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteChat: () -> Unit
) {
    val chatColors = LocalChatWaveColors.current
    var showMenu by remember { mutableStateOf(false) }

    val title = chat.displayTitleFor(currentUserId)
    val photo = chat.displayPhotoFor(currentUserId)
    val unreadCount = chat.unreadCountFor(currentUserId)
    val isPinned = currentUserId in chat.pinnedBy
    val isMuted = currentUserId in chat.mutedBy
    val isFav = currentUserId in chat.favoriteBy
    val sentByMe = chat.lastMessageSenderId == currentUserId && chat.lastMessageText.isNotBlank()

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isSelected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    else Color.Transparent
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { showMenu = true }
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("chat_row_${chat.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = title,
                photoUrl = photo,
                size = 54.dp,
                isGroup = chat.chatType == "group",
                showOnlineDot = peerOnline
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isFav) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = "Favorite",
                                tint = chatColors.brandAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatChatListTime(chat.lastMessageTime ?: chat.updatedAt),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (unreadCount > 0) chatColors.unreadBadge else chatColors.secondaryText,
                        fontWeight = if (unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sentByMe) {
                        MessageTicks(
                            isRead = true,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                    Text(
                        text = chat.lastMessageText.ifBlank { "Tap to start chatting" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = chatColors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isMuted) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Muted",
                            tint = chatColors.secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned",
                            tint = chatColors.secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(chatColors.unreadBadge),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin chat" else "Pin chat") },
                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                onClick = { showMenu = false; onTogglePin() }
            )
            DropdownMenuItem(
                text = { Text(if (isMuted) "Unmute notifications" else "Mute notifications") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null) },
                onClick = { showMenu = false; onToggleMute() }
            )
            DropdownMenuItem(
                text = { Text(if (isFav) "Remove from favorites" else "Add to favorites") },
                leadingIcon = { Icon(Icons.Filled.Favorite, contentDescription = null) },
                onClick = { showMenu = false; onToggleFavorite() }
            )
            if (chat.createdBy == currentUserId) {
                DropdownMenuItem(
                    text = { Text("Delete chat", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    onClick = { showMenu = false; onDeleteChat() }
                )
            }
        }
    }
}
