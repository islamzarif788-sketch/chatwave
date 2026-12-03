package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CallLog
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.CommunityGroup
import com.example.data.model.StatusUpdate
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logAndRethrowFirestoreError(
        operationType: OperationType,
        path: String,
        expectedUid: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- REALTIME SNAPSHOT STREAMS ---

    fun observePublicUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "publicUsers"
        emitAll(
            db.collection(path)
                .whereEqualTo("searchable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase() }
                }
                .logAndRethrowFirestoreError(OperationType.LIST, path, uid)
        )
    }

    fun observeUserSettings(userId: String): Flow<UserSettings> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/private/settings"
        emitAll(
            db.collection("users").document(userId)
                .collection("private").document("settings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserSettings(userId = userId)
                }
                .logAndRethrowFirestoreError(OperationType.GET, path, uid)
        )
    }

    fun observeChats(userId: String): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ChatThread> { userId in it.pinnedBy }
                            .thenByDescending { it.lastMessageTime ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .logAndRethrowFirestoreError(OperationType.LIST, path, uid)
        )
    }

    fun observeMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(chatId.isNotBlank()) { "chatId must not be blank" }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId)
                .collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreError(OperationType.LIST, path, uid)
        )
    }

    fun observeStatuses(): Flow<List<StatusUpdate>> = flow {
        val uid = requireUserId()
        val path = "statuses"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StatusUpdate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreError(OperationType.LIST, path, uid)
        )
    }

    fun observeCommunities(): Flow<List<CommunityGroup>> = flow {
        val uid = requireUserId()
        val path = "communities"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreError(OperationType.LIST, path, uid)
        )
    }

    fun observeCallLogs(userId: String): Flow<List<CallLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId/calls"
        emitAll(
            db.collection("users").document(userId)
                .collection("calls")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CallLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrowFirestoreError(OperationType.LIST, path, uid)
        )
    }

    // --- AUTHENTICATED USER INITIALIZATION & PROFILE MUTATIONS ---

    suspend fun ensureUserInitialized(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        val publicPath = "publicUsers/$uid"
        val settingsPath = "users/$uid/private/settings"
        return try {
            requireUserId()
            val safeName = (firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")
                ?: "ChatWave User").take(50)
            val safePhoto = (firebaseUser.photoUrl?.toString().orEmpty()).take(500)
            val safeEmail = (firebaseUser.email.orEmpty()).take(120)

            val publicRef = db.collection("publicUsers").document(uid)
            val publicSnap = publicRef.get().await()
            if (!publicSnap.exists()) {
                publicRef.set(
                    mapOf(
                        "uid" to uid,
                        "displayName" to safeName,
                        "about" to "Hey there! I am using ChatWave.",
                        "photoUrl" to safePhoto,
                        "online" to true,
                        "searchable" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                publicRef.update(
                    mapOf(
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val settingsRef = db.collection("users").document(uid)
                .collection("private").document("settings")
            val settingsSnap = settingsRef.get().await()
            if (!settingsSnap.exists()) {
                settingsRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to safeEmail,
                        "darkMode" to "system",
                        "wallpaperKey" to "default",
                        "readReceipts" to true,
                        "notificationsEnabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$publicPath | $settingsPath")
            Result.failure(e)
        }
    }

    // --- PHONE NUMBER (required at signup) & ADD FRIEND BY NUMBER ---

    suspend fun getMyPhone(): Result<String?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val snap = db.collection("userPhones").document(uid).get().await()
            Result.success(snap.getString("phone"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "userPhones/$uid")
            Result.failure(e)
        }
    }

    suspend fun savePhone(phone: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val indexRef = db.collection("phoneIndex").document(phone)
            val myRef = db.collection("userPhones").document(uid)
            if (indexRef.get().await().exists()) {
                return Result.failure(IllegalStateException("This number is already used by another account."))
            }
            db.runBatch { batch ->
                batch.set(
                    myRef,
                    mapOf(
                        "uid" to uid,
                        "phone" to phone,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    indexRef,
                    mapOf(
                        "uid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "userPhones/$uid | phoneIndex/$phone")
            Result.failure(e)
        }
    }

    suspend fun findUserByPhone(phone: String): Result<UserProfile?> {
        return try {
            requireUserId()
            val idx = db.collection("phoneIndex").document(phone).get().await()
            val targetUid = idx.getString("uid") ?: return Result.success(null)
            val snap = try {
                db.collection("publicUsers").document(targetUid).get().await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return Result.success(null)
                }
                throw e
            }
            Result.success(snap.toObject(UserProfile::class.java))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "phoneIndex/$phone")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(displayName: String, about: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "publicUsers/$uid"
        return try {
            val verifiedUid = requireUserId()
            val cleanName = displayName.trim().take(50)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
            val cleanAbout = about.trim().take(140)
            db.collection("publicUsers").document(verifiedUid).update(
                mapOf(
                    "displayName" to cleanName,
                    "about" to cleanAbout,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "publicUsers/$uid"
        return try {
            db.collection("publicUsers").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        darkMode: String,
        wallpaperKey: String,
        readReceipts: Boolean,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/private/settings"
        return try {
            val verifiedUid = requireUserId()
            require(darkMode in listOf("system", "light", "dark")) { "Invalid theme mode" }
            require(wallpaperKey in listOf("default", "emerald", "midnight", "sand")) { "Invalid wallpaper" }
            db.collection("users").document(verifiedUid)
                .collection("private").document("settings")
                .update(
                    mapOf(
                        "darkMode" to darkMode,
                        "wallpaperKey" to wallpaperKey,
                        "readReceipts" to readReceipts,
                        "notificationsEnabled" to notificationsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CHAT CREATION & MESSAGING ---

    suspend fun getOrCreateDirectChat(
        currentUser: UserProfile,
        peer: UserProfile
    ): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val peerUid = peer.uid.ifBlank { uid }
            val chatId = if (uid == peerUid) {
                "self_$uid"
            } else if (uid < peerUid) {
                "${uid}_$peerUid"
            } else {
                "${peerUid}_$uid"
            }
            path = "chats/$chatId"
            val docRef = db.collection("chats").document(chatId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val members = if (uid == peerUid) listOf(uid) else listOf(uid, peerUid)
                val names = buildMap {
                    put(uid, currentUser.displayName.ifBlank { "Me" }.take(50))
                    if (peerUid != uid) {
                        put(peerUid, peer.displayName.ifBlank { "ChatWave User" }.take(50))
                    }
                }
                val photos = buildMap {
                    put(uid, currentUser.photoUrl.take(500))
                    if (peerUid != uid) {
                        put(peerUid, peer.photoUrl.take(500))
                    }
                }
                val unread = members.associateWith { 0L }
                docRef.set(
                    mapOf(
                        "chatType" to "direct",
                        "title" to "",
                        "groupAbout" to "",
                        "photoUrl" to "",
                        "createdBy" to uid,
                        "memberUids" to members,
                        "memberNames" to names,
                        "memberPhotos" to photos,
                        "lastMessageText" to "",
                        "lastMessageSenderId" to "",
                        "lastMessageType" to "text",
                        "lastMessageTime" to FieldValue.serverTimestamp(),
                        "unreadCounts" to unread,
                        "pinnedBy" to emptyList<String>(),
                        "mutedBy" to emptyList<String>(),
                        "favoriteBy" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        currentUser: UserProfile,
        title: String,
        groupAbout: String,
        selectedPeers: List<UserProfile>
    ): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Group name cannot be empty" }
            val members = (listOf(uid) + selectedPeers.map { it.uid }).distinct().take(50)
            val names = buildMap {
                put(uid, currentUser.displayName.ifBlank { "Me" }.take(50))
                selectedPeers.forEach { p ->
                    put(p.uid, p.displayName.ifBlank { "Member" }.take(50))
                }
            }
            val photos = buildMap {
                put(uid, currentUser.photoUrl.take(500))
                selectedPeers.forEach { p ->
                    put(p.uid, p.photoUrl.take(500))
                }
            }
            val docRef = db.collection("chats").document()
            path = docRef.path
            val unread = members.associateWith { if (it == uid) 0L else 1L }
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "chatType" to "group",
                    "title" to cleanTitle,
                    "groupAbout" to groupAbout.trim().take(200),
                    "photoUrl" to "",
                    "createdBy" to uid,
                    "memberUids" to members,
                    "memberNames" to names,
                    "memberPhotos" to photos,
                    "lastMessageText" to "${currentUser.displayName.ifBlank { "You" }} created group \"$cleanTitle\"",
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to "system",
                    "lastMessageTime" to FieldValue.serverTimestamp(),
                    "unreadCounts" to unread,
                    "pinnedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "favoriteBy" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val sysMsgRef = docRef.collection("messages").document()
            batch.set(
                sysMsgRef,
                buildMessagePayload(
                    chatId = docRef.id,
                    senderId = uid,
                    senderName = currentUser.displayName.ifBlank { "You" }.take(50),
                    memberUids = members,
                    text = "${currentUser.displayName.ifBlank { "You" }} created group \"$cleanTitle\"",
                    messageType = "system"
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: ChatThread,
        senderName: String,
        text: String,
        messageType: String = "text",
        replyTo: ChatMessage? = null,
        pollQuestion: String = "",
        pollOptions: List<String> = emptyList(),
        sharedContactUid: String = "",
        sharedContactName: String = "",
        locationName: String = ""
    ): Result<Unit> {
        val chatId = chat.id
        var path = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            require(chatId.isNotBlank()) { "Chat ID required" }
            require(uid in chat.memberUids) { "Not a member of this chat" }
            val cleanText = text.trim().take(2000)
            if (messageType == "text") {
                require(cleanText.isNotEmpty()) { "Message text cannot be empty" }
            }

            val chatRef = db.collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path

            val previewText = when (messageType) {
                "poll" -> "📊 Poll: ${pollQuestion.trim().take(120)}"
                "contact" -> "👤 Contact: ${sharedContactName.trim().take(60)}"
                "location" -> "📍 Location: ${locationName.trim().take(100)}"
                else -> cleanText
            }.take(500)

            val updatedUnread = chat.memberUids.associateWith { memberUid ->
                if (memberUid == uid) 0L else chat.unreadCountFor(memberUid) + 1L
            }

            val batch = db.batch()
            batch.set(
                msgRef,
                buildMessagePayload(
                    chatId = chatId,
                    senderId = uid,
                    senderName = senderName.ifBlank { "User" }.take(50),
                    memberUids = chat.memberUids,
                    text = cleanText.ifBlank { previewText },
                    messageType = messageType,
                    replyToMessageId = replyTo?.id.orEmpty().take(128),
                    replyToSenderName = replyTo?.senderName.orEmpty().take(50),
                    replyToText = replyTo?.text.orEmpty().take(200),
                    pollQuestion = pollQuestion.trim().take(200),
                    pollOptions = pollOptions.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(6),
                    sharedContactUid = sharedContactUid.take(128),
                    sharedContactName = sharedContactName.trim().take(60),
                    locationName = locationName.trim().take(120)
                )
            )
            batch.update(
                chatRef,
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to messageType,
                    "lastMessageTime" to FieldValue.serverTimestamp(),
                    "unreadCounts" to updatedUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun buildMessagePayload(
        chatId: String,
        senderId: String,
        senderName: String,
        memberUids: List<String>,
        text: String,
        messageType: String,
        replyToMessageId: String = "",
        replyToSenderName: String = "",
        replyToText: String = "",
        pollQuestion: String = "",
        pollOptions: List<String> = emptyList(),
        sharedContactUid: String = "",
        sharedContactName: String = "",
        locationName: String = ""
    ): Map<String, Any> = mapOf(
        "chatId" to chatId,
        "senderId" to senderId,
        "senderName" to senderName,
        "memberUids" to memberUids,
        "text" to text,
        "messageType" to messageType,
        "replyToMessageId" to replyToMessageId,
        "replyToSenderName" to replyToSenderName,
        "replyToText" to replyToText,
        "reactions" to emptyMap<String, String>(),
        "readBy" to listOf(senderId),
        "starredBy" to emptyList<String>(),
        "deletedForEveryone" to false,
        "pollQuestion" to pollQuestion,
        "pollOptions" to pollOptions,
        "pollVotes" to emptyMap<String, Long>(),
        "sharedContactUid" to sharedContactUid,
        "sharedContactName" to sharedContactName,
        "locationName" to locationName,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    suspend fun markChatAsRead(
        chat: ChatThread,
        unreadMessages: List<ChatMessage>
    ): Result<Unit> {
        val chatId = chat.id
        return try {
            val uid = requireUserId()
            val hasUnreadCount = chat.unreadCountFor(uid) > 0L
            val messagesNeedingRead = unreadMessages.filter { uid !in it.readBy }
            if (!hasUnreadCount && messagesNeedingRead.isEmpty()) return Result.success(Unit)

            val batch = db.batch()
            if (hasUnreadCount) {
                val updatedUnread = chat.memberUids.associateWith { memberUid ->
                    if (memberUid == uid) 0L else chat.unreadCountFor(memberUid)
                }
                batch.update(
                    db.collection("chats").document(chatId),
                    mapOf(
                        "unreadCounts" to updatedUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            messagesNeedingRead.take(30).forEach { msg ->
                val msgRef = db.collection("chats").document(chatId)
                    .collection("messages").document(msg.id)
                batch.update(
                    msgRef,
                    mapOf(
                        "readBy" to (msg.readBy + uid).distinct().take(50),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        chatId: String,
        message: ChatMessage,
        emoji: String
    ): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == emoji) {
                updated.remove(uid)
            } else {
                updated[uid] = emoji
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = if (uid in message.starredBy) {
                message.starredBy - uid
            } else {
                (message.starredBy + uid).distinct().take(50)
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "starredBy" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun votePoll(
        chatId: String,
        message: ChatMessage,
        optionIndex: Int
    ): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updatedVotes = message.pollVotes.mapValues { (it.value as Number).toLong() }.toMutableMap()
            updatedVotes[uid] = optionIndex.toLong()
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "pollVotes" to updatedVotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to "This message was deleted",
                        "deletedForEveryone" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChatPreferenceFlag(
        chat: ChatThread,
        field: String
    ): Result<Unit> {
        val path = "chats/${chat.id}"
        return try {
            val uid = requireUserId()
            val currentList = when (field) {
                "pinnedBy" -> chat.pinnedBy
                "mutedBy" -> chat.mutedBy
                "favoriteBy" -> chat.favoriteBy
                else -> throw IllegalArgumentException("Unsupported flag $field")
            }
            val nextList = if (uid in currentList) currentList - uid else (currentList + uid).distinct().take(50)
            db.collection("chats").document(chat.id).update(
                mapOf(
                    field to nextList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.collection("chats").document(chatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- STATUS UPDATES ---

    suspend fun createStatus(
        author: UserProfile,
        contentText: String,
        backgroundHex: String,
        fontStyle: String = "sans"
    ): Result<Unit> {
        var path = "statuses"
        return try {
            val uid = requireUserId()
            val cleanText = contentText.trim().take(300)
            require(cleanText.isNotEmpty()) { "Status text cannot be empty" }
            require(fontStyle in listOf("sans", "serif", "mono", "bold")) { "Invalid font style" }
            val docRef = db.collection("statuses").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "authorName" to author.displayName.ifBlank { "ChatWave User" }.take(50),
                    "authorPhotoUrl" to author.photoUrl.take(500),
                    "contentText" to cleanText,
                    "backgroundHex" to backgroundHex.take(9),
                    "fontStyle" to fontStyle,
                    "viewedBy" to listOf(uid),
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate): Result<Unit> {
        val path = "statuses/${status.id}"
        return try {
            val uid = requireUserId()
            if (uid in status.viewedBy) return Result.success(Unit)
            db.collection("statuses").document(status.id).update(
                mapOf(
                    "viewedBy" to (status.viewedBy + uid).distinct().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- COMMUNITIES ---

    suspend fun createCommunity(
        creator: UserProfile,
        name: String,
        description: String
    ): Result<Unit> {
        var path = "communities"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.length >= 2) { "Community name must be at least 2 characters" }
            val announcementChatResult = createGroupChat(
                currentUser = creator,
                title = "$cleanName Announcements",
                groupAbout = "Official community announcements for $cleanName",
                selectedPeers = emptyList()
            )
            val announcementChatId = announcementChatResult.getOrDefault("")
            val docRef = db.collection("communities").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(240),
                    "createdBy" to uid,
                    "memberUids" to listOf(uid),
                    "announcementChatId" to announcementChatId.take(128),
                    "visibility" to "public",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleJoinCommunity(community: CommunityGroup): Result<Unit> {
        val path = "communities/${community.id}"
        return try {
            val uid = requireUserId()
            val nextMembers = if (uid in community.memberUids) {
                if (community.createdBy == uid && community.memberUids.size == 1) {
                    community.memberUids
                } else {
                    community.memberUids - uid
                }
            } else {
                (community.memberUids + uid).distinct().take(200)
            }
            db.collection("communities").document(community.id).update(
                mapOf(
                    "memberUids" to nextMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CALL LOGS ---

    suspend fun logCall(
        peerUid: String,
        peerName: String,
        peerPhotoUrl: String,
        callType: String,
        direction: String,
        durationSeconds: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uid/calls"
        return try {
            val verifiedUid = requireUserId()
            require(callType in listOf("voice", "video")) { "Invalid callType" }
            require(direction in listOf("outgoing", "incoming", "missed")) { "Invalid direction" }
            val docRef = db.collection("users").document(verifiedUid)
                .collection("calls").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to verifiedUid,
                    "peerUid" to peerUid.ifBlank { verifiedUid }.take(128),
                    "peerName" to peerName.ifBlank { "ChatWave User" }.take(60),
                    "peerPhotoUrl" to peerPhotoUrl.take(500),
                    "callType" to callType,
                    "direction" to direction,
                    "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
