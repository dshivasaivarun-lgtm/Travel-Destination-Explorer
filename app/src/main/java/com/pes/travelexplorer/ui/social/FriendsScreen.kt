package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.UserProfile
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FriendsListViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val _friends = MutableStateFlow<List<UserProfile>>(emptyList())
    val friends: StateFlow<List<UserProfile>> = _friends.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        loadFriends()
    }

    fun loadFriends() {
        viewModelScope.launch {
            _loading.value = true
            val uid = repository.currentUid
            if (uid != null) {
                val res = repository.getFriends(uid)
                res.fold(
                    onSuccess = { _friends.value = it },
                    onFailure = { _message.value = it.localizedMessage ?: "Failed to load friends." }
                )
            }
            _loading.value = false
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            val res = repository.removeFriend(friendUid)
            res.fold(
                onSuccess = {
                    _message.value = "Friend removed."
                    loadFriends()
                },
                onFailure = { _message.value = it.localizedMessage ?: "Failed to remove friend." }
            )
        }
    }

    fun blockUser(userUid: String) {
        viewModelScope.launch {
            val res = repository.blockUser(userUid)
            res.fold(
                onSuccess = {
                    _message.value = "User blocked."
                    loadFriends()
                },
                onFailure = { _message.value = it.localizedMessage ?: "Failed to block user." }
            )
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    viewModel: FriendsListViewModel = viewModel(),
    onBack: () -> Unit = {},
    onOpenProfile: (String) -> Unit = {}
) {
    val friends by viewModel.friends.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val message by viewModel.message.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var friendToRemove by remember { mutableStateOf<UserProfile?>(null) }
    var friendToBlock by remember { mutableStateOf<UserProfile?>(null) }

    val filteredFriends = friends.filter {
        it.displayName.lowercase().contains(searchQuery.lowercase()) ||
        it.username.lowercase().contains(searchQuery.lowercase())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Friends (${friends.size})", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search friends...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )

            message?.let {
                Text(text = it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }

            if (loading) {
                Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (filteredFriends.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No friends found.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("Connect with fellow travelers to share journeys.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filteredFriends, key = { it.uid }) { friend ->
                        ExploCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onOpenProfile(friend.uid) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = friend.displayName.ifBlank { "Traveler" }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text(text = "@${friend.username.ifBlank { "user" }} • ${friend.homeCity.ifBlank { "Global Explorer" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconButton(onClick = { friendToRemove = friend }) {
                                        Icon(imageVector = Icons.Default.PersonRemove, contentDescription = "Remove Friend", tint = MaterialTheme.colorScheme.error)
                                    }
                                    IconButton(onClick = { friendToBlock = friend }) {
                                        Icon(imageVector = Icons.Default.Block, contentDescription = "Block User", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    friendToRemove?.let { friend ->
        AlertDialog(
            onDismissRequest = { friendToRemove = null },
            title = { Text("Remove Friend", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to remove ${friend.displayName} from your friends list?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.removeFriend(friend.uid)
                        friendToRemove = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { friendToRemove = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    friendToBlock?.let { user ->
        AlertDialog(
            onDismissRequest = { friendToBlock = null },
            title = { Text("Block User", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to block ${user.displayName}? They will no longer be able to view your profile, posts, or send requests.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        viewModel.blockUser(user.uid)
                        friendToBlock = null
                    }
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { friendToBlock = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
