package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalChatWaveColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(
    contacts: List<UserProfile>,
    currentUser: UserProfile,
    onBack: () -> Unit,
    onSelectContact: (UserProfile) -> Unit,
    onNavigateToNewGroup: () -> Unit,
    onAddByPhone: (String, (String) -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)
    val chatColors = LocalChatWaveColors.current
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var showAddByPhone by remember { mutableStateOf(false) }
    var addPhone by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<String?>(null) }
    var addLoading by remember { mutableStateOf(false) }

    val otherUsers = remember(contacts, currentUser.uid, query) {
        contacts.filter {
            it.uid != currentUser.uid &&
                (query.isBlank() || it.displayName.contains(query, ignoreCase = true))
        }
    }

    if (showAddByPhone) {
        AlertDialog(
            onDismissRequest = { if (!addLoading) showAddByPhone = false },
            title = { Text("Add by phone number") },
            text = {
                Column {
                    OutlinedTextField(
                        value = addPhone,
                        onValueChange = { addPhone = it; addError = null },
                        label = { Text("Phone number") },
                        placeholder = { Text("01XXXXXXXXX or +8801XXXXXXXXX") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = addError != null,
                        modifier = Modifier.fillMaxWidth().testTag("add_phone_input")
                    )
                    if (addError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(addError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !addLoading && addPhone.isNotBlank(),
                    onClick = {
                        addLoading = true
                        addError = null
                        onAddByPhone(addPhone) { msg ->
                            addLoading = false
                            addError = msg
                        }
                    }
                ) { Text(if (addLoading) "Searching…" else "Add") }
            },
            dismissButton = {
                TextButton(enabled = !addLoading, onClick = { showAddByPhone = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("new_chat_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    if (searching) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Search name…") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Column {
                            Text("Select contact", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${otherUsers.size + 1} contact(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = chatColors.secondaryText
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search contacts")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateToNewGroup)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("new_group_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(chatColors.brandAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = "New Group", tint = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Text("New group", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { addPhone = ""; addError = null; showAddByPhone = true }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("add_by_phone_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(chatColors.brandAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Add by phone number", tint = Color.White)
                    }
                    Spacer(Modifier.width(14.dp))
                    Text("Add by phone number", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = chatColors.divider.copy(alpha = 0.6f), thickness = 0.5.dp)
            }

            item {
                Text(
                    text = "Contacts on ChatWave",
                    style = MaterialTheme.typography.labelLarge,
                    color = chatColors.secondaryText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            // Message Yourself (WhatsApp signature feature!)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectContact(currentUser) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("message_yourself_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = currentUser.displayName.ifBlank { "Me" },
                        photoUrl = currentUser.photoUrl,
                        size = 48.dp,
                        showOnlineDot = true
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${currentUser.displayName.ifBlank { "Me" }} (You)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Message yourself",
                            style = MaterialTheme.typography.bodyMedium,
                            color = chatColors.secondaryText
                        )
                    }
                }
            }

            items(otherUsers, key = { it.uid }) { user ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectContact(user) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("contact_row_${user.uid}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = user.displayName,
                        photoUrl = user.photoUrl,
                        size = 48.dp,
                        showOnlineDot = user.online
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = user.about,
                            style = MaterialTheme.typography.bodyMedium,
                            color = chatColors.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(
    contacts: List<UserProfile>,
    currentUserId: String,
    onBack: () -> Unit,
    onCreateGroup: (title: String, about: String, selectedMembers: List<UserProfile>) -> Unit
) {
    BackHandler(onBack = onBack)
    val chatColors = LocalChatWaveColors.current
    var title by remember { mutableStateOf("") }
    var groupAbout by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    val selectableUsers = remember(contacts, currentUserId) {
        contacts.filter { it.uid != currentUserId }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text("New group", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${selectedUids.size} member(s) selected",
                            style = MaterialTheme.typography.labelMedium,
                            color = chatColors.secondaryText
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (title.trim().isNotEmpty()) {
                        val selectedPeers = selectableUsers.filter { it.uid in selectedUids }
                        onCreateGroup(title.trim(), groupAbout.trim(), selectedPeers)
                    }
                },
                containerColor = chatColors.brandAccent,
                contentColor = Color.White,
                modifier = Modifier.testTag("confirm_create_group_fab")
            ) {
                Icon(Icons.Filled.Check, contentDescription = "Create Group")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("Group name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("group_name_input")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = groupAbout,
                onValueChange = { if (it.length <= 200) groupAbout = it },
                label = { Text("Group description (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Add participants",
                style = MaterialTheme.typography.labelLarge,
                color = chatColors.secondaryText
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(selectableUsers, key = { it.uid }) { user ->
                    val checked = user.uid in selectedUids
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedUids.remove(user.uid) else selectedUids.add(user.uid)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(name = user.displayName, photoUrl = user.photoUrl, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, fontWeight = FontWeight.SemiBold)
                            Text(
                                user.about,
                                style = MaterialTheme.typography.labelMedium,
                                color = chatColors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked) {
                                    if (user.uid !in selectedUids) selectedUids.add(user.uid)
                                } else {
                                    selectedUids.remove(user.uid)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
