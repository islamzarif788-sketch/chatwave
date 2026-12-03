package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActiveCallSession
import com.example.data.model.CallLog
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.CommunityGroup
import com.example.data.model.StatusUpdate
import com.example.data.formatPhone
import com.example.data.normalizePhone
import com.example.data.model.PhoneGate
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.repository.ChatRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChatWaveViewModel(
    private val repository: ChatRepository,
    val currentUserId: String,
    firebaseUser: FirebaseUser?
) : ViewModel() {

    private companion object {
        const val TAG = "ChatWaveVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    init {
        if (firebaseUser != null) {
            viewModelScope.launch {
                repository.ensureUserInitialized(firebaseUser)
            }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(errorLabel: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, errorLabel, rootError)
                emit(UiState.Error(rootError.message ?: errorLabel))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val publicUsersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observePublicUsers().toUiStateFlow("Failed to load contacts")

    val userSettingsState: StateFlow<UiState<UserSettings>> =
        repository.observeUserSettings(currentUserId).toUiStateFlow("Failed to load settings")

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        repository.observeChats(currentUserId).toUiStateFlow("Failed to load chats")

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        repository.observeStatuses().toUiStateFlow("Failed to load status updates")

    val communitiesState: StateFlow<UiState<List<CommunityGroup>>> =
        repository.observeCommunities().toUiStateFlow("Failed to load communities")

    val callLogsState: StateFlow<UiState<List<CallLog>>> =
        repository.observeCallLogs(currentUserId).toUiStateFlow("Failed to load call logs")

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        _selectedChatId
            .flatMapLatest { chatId ->
                if (chatId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    repository.observeMessages(chatId, currentUserId)
                        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Failed to load messages", rootError)
                            emit(UiState.Error(rootError.message ?: "Failed to load messages"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _phoneGate = MutableStateFlow<PhoneGate>(PhoneGate.Loading)
    val phoneGate: StateFlow<PhoneGate> = _phoneGate.asStateFlow()

    init {
        loadPhone()
    }

    fun loadPhone() {
        _phoneGate.value = PhoneGate.Loading
        viewModelScope.launch {
            repository.getMyPhone().onSuccess { phone ->
                _phoneGate.value =
                    if (phone.isNullOrBlank()) PhoneGate.Missing else PhoneGate.Ready(phone)
            }.onFailure { err ->
                _phoneGate.value = PhoneGate.Error(err.localizedMessage ?: "Could not load your account")
            }
        }
    }

    fun savePhone(raw: String, onDone: (String?) -> Unit) {
        val phone = normalizePhone(raw)
        if (phone == null) {
            onDone("Enter a valid phone number, e.g. 01XXXXXXXXX or +8801XXXXXXXXX")
            return
        }
        viewModelScope.launch {
            repository.savePhone(phone).onSuccess {
                _phoneGate.value = PhoneGate.Ready(phone)
                onDone(null)
            }.onFailure { err ->
                onDone(err.localizedMessage ?: "Could not save the number")
            }
        }
    }

    fun addFriendByPhone(raw: String, onError: (String) -> Unit, onOpened: (String) -> Unit) {
        val phone = normalizePhone(raw)
        if (phone == null) {
            onError("Enter a valid phone number, e.g. 01XXXXXXXXX or +8801XXXXXXXXX")
            return
        }
        val mine = (_phoneGate.value as? PhoneGate.Ready)?.phone
        if (phone == mine) {
            onError("This is your own number.")
            return
        }
        viewModelScope.launch {
            repository.findUserByPhone(phone).onSuccess { peer ->
                if (peer == null) {
                    onError("No ChatWave user found with ${formatPhone(phone)}")
                } else {
                    openOrCreateDirectChat(peer, onOpened)
                }
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Search failed")
            }
        }
    }

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _activeCallSession = MutableStateFlow<ActiveCallSession?>(null)
    val activeCallSession: StateFlow<ActiveCallSession?> = _activeCallSession.asStateFlow()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun selectChat(chatId: String?) {
        _selectedChatId.value = chatId
    }

    fun currentUserProfile(): UserProfile {
        val users = (publicUsersState.value as? UiState.Success)?.data.orEmpty()
        return users.firstOrNull { it.uid == currentUserId }
            ?: UserProfile(uid = currentUserId, displayName = "Me")
    }

    fun openOrCreateDirectChat(peer: UserProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.getOrCreateDirectChat(currentUserProfile(), peer)
            result.onSuccess { chatId ->
                _selectedChatId.value = chatId
                onOpened(chatId)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Unable to start chat"
            }
        }
    }

    fun createGroupChat(
        title: String,
        groupAbout: String,
        selectedPeers: List<UserProfile>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createGroupChat(
                currentUser = currentUserProfile(),
                title = title,
                groupAbout = groupAbout,
                selectedPeers = selectedPeers
            )
            result.onSuccess { chatId ->
                _selectedChatId.value = chatId
                onCreated(chatId)
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Unable to create group"
            }
        }
    }

    fun sendTextMessage(chat: ChatThread, text: String, replyTo: ChatMessage? = null) {
        viewModelScope.launch {
            val res = repository.sendMessage(
                chat = chat,
                senderName = currentUserProfile().displayName,
                text = text,
                messageType = "text",
                replyTo = replyTo
            )
            res.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to send message" }
        }
    }

    fun sendPollMessage(chat: ChatThread, question: String, options: List<String>) {
        viewModelScope.launch {
            val res = repository.sendMessage(
                chat = chat,
                senderName = currentUserProfile().displayName,
                text = question,
                messageType = "poll",
                pollQuestion = question,
                pollOptions = options
            )
            res.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to create poll" }
        }
    }

    fun sendContactMessage(chat: ChatThread, contact: UserProfile) {
        viewModelScope.launch {
            val res = repository.sendMessage(
                chat = chat,
                senderName = currentUserProfile().displayName,
                text = "Shared contact: ${contact.displayName}",
                messageType = "contact",
                sharedContactUid = contact.uid,
                sharedContactName = contact.displayName
            )
            res.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to share contact" }
        }
    }

    fun sendLocationMessage(chat: ChatThread, locationName: String) {
        viewModelScope.launch {
            val res = repository.sendMessage(
                chat = chat,
                senderName = currentUserProfile().displayName,
                text = locationName,
                messageType = "location",
                locationName = locationName
            )
            res.onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to share location" }
        }
    }

    fun markChatRead(chat: ChatThread, messages: List<ChatMessage>) {
        viewModelScope.launch {
            repository.markChatAsRead(chat, messages)
        }
    }

    fun toggleReaction(chatId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(chatId, message, emoji)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Reaction failed" }
        }
    }

    fun toggleStarMessage(chatId: String, message: ChatMessage) {
        viewModelScope.launch {
            repository.toggleStarMessage(chatId, message)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Action failed" }
        }
    }

    fun votePoll(chatId: String, message: ChatMessage, optionIndex: Int) {
        viewModelScope.launch {
            repository.votePoll(chatId, message, optionIndex)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Vote failed" }
        }
    }

    fun deleteMessageForEveryone(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(chatId, messageId)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun toggleChatFlag(chat: ChatThread, field: String) {
        viewModelScope.launch {
            repository.toggleChatPreferenceFlag(chat, field)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun deleteChat(chatId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteChat(chatId)
                .onSuccess {
                    if (_selectedChatId.value == chatId) _selectedChatId.value = null
                    onDeleted()
                }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not delete chat" }
        }
    }

    fun createStatus(text: String, backgroundHex: String, fontStyle: String = "sans") {
        viewModelScope.launch {
            repository.createStatus(currentUserProfile(), text, backgroundHex, fontStyle)
                .onSuccess { _snackbarMessage.value = "Status update posted" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to post status" }
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        viewModelScope.launch {
            repository.markStatusViewed(status)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onSuccess { _snackbarMessage.value = "Status deleted" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to delete status" }
        }
    }

    fun createCommunity(name: String, description: String) {
        viewModelScope.launch {
            repository.createCommunity(currentUserProfile(), name, description)
                .onSuccess { _snackbarMessage.value = "Community created" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to create community" }
        }
    }

    fun toggleJoinCommunity(community: CommunityGroup) {
        viewModelScope.launch {
            repository.toggleJoinCommunity(community)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update community" }
        }
    }

    fun startCall(peerUid: String, peerName: String, peerPhotoUrl: String, callType: String) {
        _activeCallSession.value = ActiveCallSession(
            peerUid = peerUid,
            peerName = peerName,
            peerPhotoUrl = peerPhotoUrl,
            callType = callType
        )
    }

    fun endActiveCall() {
        val session = _activeCallSession.value ?: return
        _activeCallSession.value = null
        val durationSec = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L).coerceAtLeast(1L)
        viewModelScope.launch {
            repository.logCall(
                peerUid = session.peerUid,
                peerName = session.peerName,
                peerPhotoUrl = session.peerPhotoUrl,
                callType = session.callType,
                direction = "outgoing",
                durationSeconds = durationSec
            )
        }
    }

    fun updateProfile(displayName: String, about: String) {
        viewModelScope.launch {
            repository.updateProfile(displayName, about)
                .onSuccess { _snackbarMessage.value = "Profile updated" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun updateSettings(
        darkMode: String,
        wallpaperKey: String,
        readReceipts: Boolean,
        notificationsEnabled: Boolean
    ) {
        viewModelScope.launch {
            repository.updateSettings(darkMode, wallpaperKey, readReceipts, notificationsEnabled)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save settings" }
        }
    }

    suspend fun markOfflineBeforeSignOut() {
        repository.setOnlineStatus(false)
    }
}
