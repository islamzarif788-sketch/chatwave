package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val about: String = "Hey there! I am using ChatWave.",
    val photoUrl: String = "",
    val online: Boolean = true,
    val searchable: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val darkMode: String = "system",
    val wallpaperKey: String = "default",
    val readReceipts: Boolean = true,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val chatType: String = "direct",
    val title: String = "",
    val groupAbout: String = "",
    val photoUrl: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberPhotos: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageType: String = "text",
    @ServerTimestamp val lastMessageTime: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val pinnedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    val favoriteBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun displayTitleFor(currentUid: String): String {
        if (chatType == "group") return title.ifBlank { "Group Chat" }
        val otherUid = memberUids.firstOrNull { it != currentUid }
        return if (otherUid == null) {
            val myName = memberNames[currentUid].orEmpty()
            if (myName.isNotBlank()) "$myName (You)" else "Message Yourself"
        } else {
            memberNames[otherUid].orEmpty().ifBlank { "ChatWave User" }
        }
    }

    fun displayPhotoFor(currentUid: String): String {
        if (chatType == "group") return photoUrl
        val otherUid = memberUids.firstOrNull { it != currentUid } ?: currentUid
        return memberPhotos[otherUid].orEmpty()
    }

    fun peerUidFor(currentUid: String): String {
        return memberUids.firstOrNull { it != currentUid } ?: currentUid
    }

    fun unreadCountFor(currentUid: String): Long {
        val raw = unreadCounts[currentUid] as? Number
        return raw?.toLong() ?: 0L
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val messageType: String = "text",
    val replyToMessageId: String = "",
    val replyToSenderName: String = "",
    val replyToText: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val readBy: List<String> = emptyList(),
    val starredBy: List<String> = emptyList(),
    val deletedForEveryone: Boolean = false,
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val sharedContactUid: String = "",
    val sharedContactName: String = "",
    val locationName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val contentText: String = "",
    val backgroundHex: String = "#008069",
    val fontStyle: String = "sans",
    val viewedBy: List<String> = emptyList(),
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val createdBy: String = "",
    val memberUids: List<String> = emptyList(),
    val announcementChatId: String = "",
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val peerUid: String = "",
    val peerName: String = "",
    val peerPhotoUrl: String = "",
    val callType: String = "voice",
    val direction: String = "outgoing",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ActiveCallSession(
    val peerUid: String,
    val peerName: String,
    val peerPhotoUrl: String,
    val callType: String,
    val startedAtMillis: Long = System.currentTimeMillis()
)

sealed interface PhoneGate {
    data object Loading : PhoneGate
    data object Missing : PhoneGate
    data class Ready(val phone: String) : PhoneGate
    data class Error(val message: String) : PhoneGate
}
