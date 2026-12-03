package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.ChatThread
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.repository.ChatRepository
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.signOut
import com.example.ui.components.ActiveCallOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsTabScreen
import com.example.ui.screens.CommunitiesTabScreen
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.PhoneGateContent
import com.example.ui.screens.NewGroupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdatesTabScreen
import com.example.ui.theme.ChatWaveTheme
import com.example.ui.theme.LocalChatWaveColors
import com.example.ui.viewmodel.ChatWaveViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class HomeTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHATS(R.string.tab_chats, Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    UPDATES(R.string.tab_updates, Icons.Filled.RadioButtonChecked, Icons.Outlined.RadioButtonChecked),
    COMMUNITIES(R.string.tab_communities, Icons.Filled.Groups, Icons.Outlined.Groups),
    CALLS(R.string.tab_calls, Icons.Filled.Call, Icons.Outlined.Call)
}

private sealed interface AppRoute {
    data object Home : AppRoute
    data class ChatDetail(val chatId: String) : AppRoute
    data object NewChat : AppRoute
    data object NewGroup : AppRoute
    data object Settings : AppRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppContent()
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        ChatWaveTheme {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        key(user.uid) {
            AuthenticatedChatWaveApp(
                firebaseUser = user,
                onSignOutRequested = { vm ->
                    scope.launch {
                        vm.markOfflineBeforeSignOut()
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = { currentUser = null }
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedChatWaveApp(
    firebaseUser: FirebaseUser,
    onSignOutRequested: (ChatWaveViewModel) -> Unit
) {
    val uid = firebaseUser.uid
    val viewModel: ChatWaveViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ChatWaveViewModel(
                    repository = ChatRepository(db),
                    currentUserId = uid,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val settingsState by viewModel.userSettingsState.collectAsStateWithLifecycle()
    val settings = (settingsState as? UiState.Success)?.data ?: UserSettings(userId = uid)

    val phoneGate by viewModel.phoneGate.collectAsStateWithLifecycle()

    ChatWaveTheme(darkThemePreference = settings.darkMode) {
        PhoneGateContent(
            gate = phoneGate,
            onRetry = { viewModel.loadPhone() },
            onSubmitPhone = { raw, done -> viewModel.savePhone(raw, done) },
            onSignOut = { onSignOutRequested(viewModel) }
        ) {
            ChatWaveRootScaffold(
                viewModel = viewModel,
                settings = settings,
                onSignOut = { onSignOutRequested(viewModel) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatWaveRootScaffold(
    viewModel: ChatWaveViewModel,
    settings: UserSettings,
    onSignOut: () -> Unit
) {
    val chatColors = LocalChatWaveColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val publicUsersState by viewModel.publicUsersState.collectAsStateWithLifecycle()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val communitiesState by viewModel.communitiesState.collectAsStateWithLifecycle()
    val callLogsState by viewModel.callLogsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCallSession.collectAsStateWithLifecycle()

    val publicUsers = (publicUsersState as? UiState.Success)?.data.orEmpty()
    val currentUserProfile = remember(publicUsers, viewModel.currentUserId) {
        publicUsers.firstOrNull { it.uid == viewModel.currentUserId }
            ?: UserProfile(uid = viewModel.currentUserId, displayName = "Me")
    }
    val chats = (chatsState as? UiState.Success)?.data.orEmpty()
    val totalUnreadCount = remember(chats, viewModel.currentUserId) {
        chats.count { it.unreadCountFor(viewModel.currentUserId) > 0L }
    }

    var currentTab by rememberSaveable { mutableStateOf(HomeTab.CHATS) }
    var currentRoute by remember { mutableStateOf<AppRoute>(AppRoute.Home) }
    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp

            when (val route = currentRoute) {
                AppRoute.NewChat -> {
                    NewChatScreen(
                        contacts = publicUsers,
                        currentUser = currentUserProfile,
                        onBack = { currentRoute = AppRoute.Home },
                        onSelectContact = { peer ->
                            viewModel.openOrCreateDirectChat(peer) { chatId ->
                                currentRoute = if (isExpanded) AppRoute.Home else AppRoute.ChatDetail(chatId)
                            }
                        },
                        onNavigateToNewGroup = { currentRoute = AppRoute.NewGroup },
                        onAddByPhone = { phone, onError ->
                            viewModel.addFriendByPhone(phone, onError) { chatId ->
                                currentRoute = if (isExpanded) AppRoute.Home else AppRoute.ChatDetail(chatId)
                            }
                        }
                    )
                }

                AppRoute.NewGroup -> {
                    NewGroupScreen(
                        contacts = publicUsers,
                        currentUserId = viewModel.currentUserId,
                        onBack = { currentRoute = AppRoute.NewChat },
                        onCreateGroup = { title, about, members ->
                            viewModel.createGroupChat(title, about, members) { chatId ->
                                currentRoute = if (isExpanded) AppRoute.Home else AppRoute.ChatDetail(chatId)
                            }
                        }
                    )
                }

                AppRoute.Settings -> {
                    SettingsScreen(
                        userProfile = currentUserProfile,
                        settings = settings,
                        onBack = { currentRoute = AppRoute.Home },
                        onUpdateProfile = { name, about -> viewModel.updateProfile(name, about) },
                        onUpdateSettings = { dark, wall, read, notif ->
                            viewModel.updateSettings(dark, wall, read, notif)
                        },
                        onSignOut = onSignOut
                    )
                }

                is AppRoute.ChatDetail -> {
                    val activeChat = chats.firstOrNull { it.id == route.chatId }
                    if (activeChat == null) {
                        LaunchedEffect(Unit) { currentRoute = AppRoute.Home }
                    } else {
                        ChatDetailScreen(
                            chat = activeChat,
                            messagesState = messagesState,
                            publicUsers = publicUsers,
                            currentUserId = viewModel.currentUserId,
                            wallpaperKey = settings.wallpaperKey,
                            readReceiptsEnabled = settings.readReceipts,
                            showBackButton = true,
                            onBack = {
                                viewModel.selectChat(null)
                                currentRoute = AppRoute.Home
                            },
                            onSendMessage = { text, reply -> viewModel.sendTextMessage(activeChat, text, reply) },
                            onSendPoll = { q, opts -> viewModel.sendPollMessage(activeChat, q, opts) },
                            onSendContact = { c -> viewModel.sendContactMessage(activeChat, c) },
                            onSendLocation = { loc -> viewModel.sendLocationMessage(activeChat, loc) },
                            onMarkRead = { msgs -> viewModel.markChatRead(activeChat, msgs) },
                            onReact = { msg, emoji -> viewModel.toggleReaction(activeChat.id, msg, emoji) },
                            onToggleStar = { msg -> viewModel.toggleStarMessage(activeChat.id, msg) },
                            onVotePoll = { msg, idx -> viewModel.votePoll(activeChat.id, msg, idx) },
                            onDeleteForEveryone = { msg -> viewModel.deleteMessageForEveryone(activeChat.id, msg.id) },
                            onStartCall = { type ->
                                val peerUid = activeChat.peerUidFor(viewModel.currentUserId)
                                viewModel.startCall(
                                    peerUid = peerUid,
                                    peerName = activeChat.displayTitleFor(viewModel.currentUserId),
                                    peerPhotoUrl = activeChat.displayPhotoFor(viewModel.currentUserId),
                                    callType = type
                                )
                            },
                            onTogglePin = { viewModel.toggleChatFlag(activeChat, "pinnedBy") },
                            onToggleMute = { viewModel.toggleChatFlag(activeChat, "mutedBy") },
                            onOpenSharedContact = { peer ->
                                viewModel.openOrCreateDirectChat(peer) { nextId ->
                                    currentRoute = AppRoute.ChatDetail(nextId)
                                }
                            }
                        )
                    }
                }

                AppRoute.Home -> {
                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            Column {
                                TopAppBar(
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ),
                                    title = {
                                        if (isSearching) {
                                            OutlinedTextField(
                                                value = searchQuery,
                                                onValueChange = { searchQuery = it },
                                                placeholder = { Text(stringResource(R.string.search_hint)) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(24.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("home_search_input")
                                            )
                                        } else {
                                            Text(
                                                text = if (currentTab == HomeTab.CHATS) {
                                                    stringResource(R.string.app_name)
                                                } else {
                                                    stringResource(currentTab.titleRes)
                                                },
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (currentTab == HomeTab.CHATS) {
                                                    chatColors.topBarBrandText
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    },
                                    actions = {
                                        IconButton(
                                            onClick = {
                                                isSearching = !isSearching
                                                if (!isSearching) searchQuery = ""
                                            },
                                            modifier = Modifier.testTag("home_search_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isSearching) Icons.Filled.Close else Icons.Filled.Search,
                                                contentDescription = "Search"
                                            )
                                        }
                                        Box {
                                            IconButton(
                                                onClick = { showOverflowMenu = true },
                                                modifier = Modifier.testTag("home_more_button")
                                            ) {
                                                Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                                            }
                                            DropdownMenu(
                                                expanded = showOverflowMenu,
                                                onDismissRequest = { showOverflowMenu = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("New group") },
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        currentRoute = AppRoute.NewGroup
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Settings") },
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        currentRoute = AppRoute.Settings
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Sign out") },
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        onSignOut()
                                                    }
                                                )
                                            }
                                        }
                                    }
                                )
                                HorizontalDivider(color = chatColors.divider.copy(alpha = 0.6f), thickness = 0.5.dp)
                            }
                        },
                        floatingActionButton = {
                            if (currentTab == HomeTab.CHATS) {
                                FloatingActionButton(
                                    onClick = { currentRoute = AppRoute.NewChat },
                                    containerColor = chatColors.brandAccent,
                                    contentColor = Color.White,
                                    modifier = Modifier.testTag("new_chat_fab")
                                ) {
                                    Icon(Icons.Filled.AddComment, contentDescription = "New Chat")
                                }
                            }
                        },
                        bottomBar = {
                            if (!isExpanded) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp
                                ) {
                                    HomeTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = chatColors.navIndicator,
                                                selectedIconColor = chatColors.chipSelectedText,
                                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            icon = {
                                                BadgedBox(
                                                    badge = {
                                                        if (tab == HomeTab.CHATS && totalUnreadCount > 0) {
                                                            Badge(containerColor = chatColors.unreadBadge) {
                                                                Text(
                                                                    text = totalUnreadCount.toString(),
                                                                    color = Color.White
                                                                )
                                                            }
                                                        }
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = stringResource(tab.titleRes)
                                                    )
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(tab.titleRes),
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (isExpanded) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    Spacer(Modifier.padding(top = 8.dp))
                                    HomeTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            colors = NavigationRailItemDefaults.colors(
                                                indicatorColor = chatColors.navIndicator
                                            ),
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.titleRes)
                                                )
                                            },
                                            label = { Text(stringResource(tab.titleRes)) }
                                        )
                                    }
                                }
                                VerticalDivider(color = chatColors.divider)
                            }

                            val listPaneModifier = if (isExpanded && currentTab == HomeTab.CHATS) {
                                Modifier.weight(0.42f).fillMaxHeight()
                            } else {
                                Modifier.fillMaxSize()
                            }

                            Box(modifier = listPaneModifier) {
                                when (currentTab) {
                                    HomeTab.CHATS -> ChatsTabScreen(
                                        chatsState = chatsState,
                                        publicUsers = publicUsers,
                                        currentUserId = viewModel.currentUserId,
                                        searchQuery = searchQuery,
                                        selectedChatId = selectedChatId,
                                        onChatClick = { chat ->
                                            viewModel.selectChat(chat.id)
                                            if (!isExpanded) {
                                                currentRoute = AppRoute.ChatDetail(chat.id)
                                            }
                                        },
                                        onTogglePin = { viewModel.toggleChatFlag(it, "pinnedBy") },
                                        onToggleMute = { viewModel.toggleChatFlag(it, "mutedBy") },
                                        onToggleFavorite = { viewModel.toggleChatFlag(it, "favoriteBy") },
                                        onDeleteChat = { viewModel.deleteChat(it.id) }
                                    )
                                    HomeTab.UPDATES -> UpdatesTabScreen(
                                        statusesState = statusesState,
                                        currentUser = currentUserProfile,
                                        searchQuery = searchQuery,
                                        onCreateStatus = { text, hex, style ->
                                            viewModel.createStatus(text, hex, style)
                                        },
                                        onMarkViewed = { viewModel.markStatusViewed(it) },
                                        onDeleteStatus = { viewModel.deleteStatus(it) }
                                    )
                                    HomeTab.COMMUNITIES -> CommunitiesTabScreen(
                                        communitiesState = communitiesState,
                                        currentUserId = viewModel.currentUserId,
                                        searchQuery = searchQuery,
                                        onCreateCommunity = { name, desc -> viewModel.createCommunity(name, desc) },
                                        onToggleJoin = { viewModel.toggleJoinCommunity(it) },
                                        onOpenAnnouncementChat = { chatId ->
                                            viewModel.selectChat(chatId)
                                            if (!isExpanded) currentRoute = AppRoute.ChatDetail(chatId)
                                            else currentTab = HomeTab.CHATS
                                        }
                                    )
                                    HomeTab.CALLS -> CallsTabScreen(
                                        callLogsState = callLogsState,
                                        contacts = publicUsers,
                                        searchQuery = searchQuery,
                                        onStartCall = { pUid, pName, pPhoto, type ->
                                            viewModel.startCall(pUid, pName, pPhoto, type)
                                        }
                                    )
                                }
                            }

                            // Tablet / Foldable Side-by-Side Detail Pane
                            if (isExpanded && currentTab == HomeTab.CHATS) {
                                VerticalDivider(color = chatColors.divider)
                                val activeChat: ChatThread? = chats.firstOrNull { it.id == selectedChatId }
                                Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                                    if (activeChat == null) {
                                        Box(
                                            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Select a chat to start messaging",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = chatColors.secondaryText
                                            )
                                        }
                                    } else {
                                        ChatDetailScreen(
                                            chat = activeChat,
                                            messagesState = messagesState,
                                            publicUsers = publicUsers,
                                            currentUserId = viewModel.currentUserId,
                                            wallpaperKey = settings.wallpaperKey,
                                            readReceiptsEnabled = settings.readReceipts,
                                            showBackButton = false,
                                            onBack = {},
                                            onSendMessage = { text, reply -> viewModel.sendTextMessage(activeChat, text, reply) },
                                            onSendPoll = { q, opts -> viewModel.sendPollMessage(activeChat, q, opts) },
                                            onSendContact = { c -> viewModel.sendContactMessage(activeChat, c) },
                                            onSendLocation = { loc -> viewModel.sendLocationMessage(activeChat, loc) },
                                            onMarkRead = { msgs -> viewModel.markChatRead(activeChat, msgs) },
                                            onReact = { msg, emoji -> viewModel.toggleReaction(activeChat.id, msg, emoji) },
                                            onToggleStar = { msg -> viewModel.toggleStarMessage(activeChat.id, msg) },
                                            onVotePoll = { msg, idx -> viewModel.votePoll(activeChat.id, msg, idx) },
                                            onDeleteForEveryone = { msg -> viewModel.deleteMessageForEveryone(activeChat.id, msg.id) },
                                            onStartCall = { type ->
                                                viewModel.startCall(
                                                    peerUid = activeChat.peerUidFor(viewModel.currentUserId),
                                                    peerName = activeChat.displayTitleFor(viewModel.currentUserId),
                                                    peerPhotoUrl = activeChat.displayPhotoFor(viewModel.currentUserId),
                                                    callType = type
                                                )
                                            },
                                            onTogglePin = { viewModel.toggleChatFlag(activeChat, "pinnedBy") },
                                            onToggleMute = { viewModel.toggleChatFlag(activeChat, "mutedBy") },
                                            onOpenSharedContact = { peer ->
                                                viewModel.openOrCreateDirectChat(peer) { }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        activeCall?.let { session ->
            ActiveCallOverlay(
                session = session,
                onEndCall = { viewModel.endActiveCall() }
            )
        }
    }
}
