package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.ui.theme.LocalChatWaveColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatMessageBubble(
    message: ChatMessage,
    currentUserId: String,
    isGroupChat: Boolean,
    readReceiptsEnabled: Boolean,
    onReply: (ChatMessage) -> Unit,
    onReact: (ChatMessage, String) -> Unit,
    onToggleStar: (ChatMessage) -> Unit,
    onVotePoll: (ChatMessage, Int) -> Unit,
    onDeleteForEveryone: (ChatMessage) -> Unit,
    onSharedContactClick: (String, String) -> Unit
) {
    val chatColors = LocalChatWaveColors.current
    val clipboard = LocalClipboardManager.current
    var showMenu by remember { mutableStateOf(false) }

    if (message.messageType == "system") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                tonalElevation = 1.dp
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
        return
    }

    val isMine = message.senderId == currentUserId
    val bubbleBg = if (isMine) chatColors.outgoingBubble else chatColors.incomingBubble
    val textColor = if (isMine) chatColors.outgoingText else chatColors.incomingText
    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 14.dp, topEnd = 4.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
    }

    val isStarred = currentUserId in message.starredBy
    val isReadByPeer = message.readBy.any { it != currentUserId } || message.memberUids.size <= 1

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box {
            Surface(
                shape = bubbleShape,
                color = bubbleBg,
                shadowElevation = 1.dp,
                modifier = Modifier
                    .widthIn(min = 96.dp, max = 300.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { if (!message.deletedForEveryone) showMenu = true }
                    )
                    .testTag("message_bubble_${message.id}")
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                    if (isGroupChat && !isMine) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = avatarColorFor(message.senderName)
                        )
                        Spacer(Modifier.height(2.dp))
                    }

                    // Reply quote box
                    if (message.replyToMessageId.isNotBlank() && !message.deletedForEveryone) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = if (chatColors.isDark) 0.25f else 0.06f))
                                .padding(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(chatColors.brandAccent)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = message.replyToSenderName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = chatColors.brandAccent,
                                    maxLines = 1
                                )
                                Text(
                                    text = message.replyToText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textColor.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Body by message type
                    when {
                        message.deletedForEveryone -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Block,
                                    contentDescription = "Deleted",
                                    tint = chatColors.bubbleTimeText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "This message was deleted",
                                    color = chatColors.bubbleTimeText,
                                    fontStyle = FontStyle.Italic,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        message.messageType == "poll" -> {
                            PollBubbleContent(
                                message = message,
                                currentUserId = currentUserId,
                                textColor = textColor,
                                onVote = { idx -> onVotePoll(message, idx) }
                            )
                        }
                        message.messageType == "location" -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(chatColors.brandAccent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = "Location",
                                        tint = chatColors.brandAccent
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = message.locationName,
                                        color = textColor,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "Shared location",
                                        color = chatColors.bubbleTimeText,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        message.messageType == "contact" -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (message.sharedContactUid.isNotBlank()) {
                                            onSharedContactClick(message.sharedContactUid, message.sharedContactName)
                                        }
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                UserAvatar(
                                    name = message.sharedContactName.ifBlank { "Contact" },
                                    photoUrl = "",
                                    size = 38.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = message.sharedContactName,
                                        color = textColor,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "Tap to message contact",
                                        color = chatColors.brandAccent,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = message.text,
                                color = textColor,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }

                    Spacer(Modifier.height(3.dp))

                    // Timestamp + Star + Ticks row
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isStarred) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Starred",
                                tint = chatColors.bubbleTimeText,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = formatMessageTime(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = chatColors.bubbleTimeText,
                            fontSize = 11.sp
                        )
                        if (isMine && !message.deletedForEveryone) {
                            MessageTicks(isRead = readReceiptsEnabled && isReadByPeer)
                        }
                    }
                }
            }

            // Context menu on long-press
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 22.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    showMenu = false
                                    onReact(message, emoji)
                                }
                                .padding(6.dp)
                        )
                    }
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Reply") },
                    onClick = { showMenu = false; onReply(message) }
                )
                DropdownMenuItem(
                    text = { Text(if (isStarred) "Unstar" else "Star") },
                    onClick = { showMenu = false; onToggleStar(message) }
                )
                DropdownMenuItem(
                    text = { Text("Copy") },
                    onClick = {
                        showMenu = false
                        clipboard.setText(AnnotatedString(message.text))
                    }
                )
                if (isMine) {
                    DropdownMenuItem(
                        text = { Text("Delete for everyone", color = MaterialTheme.colorScheme.error) },
                        onClick = { showMenu = false; onDeleteForEveryone(message) }
                    )
                }
            }
        }

        // Reaction pills
        if (message.reactions.isNotEmpty() && !message.deletedForEveryone) {
            val grouped = message.reactions.values.groupingBy { it }.eachCount()
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    grouped.forEach { (emoji, count) ->
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PollBubbleContent(
    message: ChatMessage,
    currentUserId: String,
    textColor: Color,
    onVote: (Int) -> Unit
) {
    val chatColors = LocalChatWaveColors.current
    val votesMap = message.pollVotes
    val myVote = (votesMap[currentUserId] as? Number)?.toInt()
    val totalVotes = votesMap.size

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message.pollQuestion,
            color = textColor,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))
        message.pollOptions.forEachIndexed { index, option ->
            val optionVotes = votesMap.values.count { (it as? Number)?.toInt() == index }
            val ratio = if (totalVotes > 0) optionVotes / totalVotes.toFloat() else 0f
            val selected = myVote == index

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onVote(index) }
                    .padding(vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (selected) chatColors.brandAccent else chatColors.bubbleTimeText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = option,
                        color = textColor,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = optionVotes.toString(),
                        color = chatColors.bubbleTimeText,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { ratio },
                    color = chatColors.brandAccent,
                    trackColor = chatColors.bubbleTimeText.copy(alpha = 0.2f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}
