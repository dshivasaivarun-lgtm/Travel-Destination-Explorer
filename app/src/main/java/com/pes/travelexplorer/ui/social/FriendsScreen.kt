package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.People
import androidx.compose.ui.text.style.TextOverflow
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
        topBar = { ExploTopBar(title = "My Friends (${friends.size})", onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search friends...") },
                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large
                )
            }

            message?.let {
                item { SocialMessage(it) }
            }

            if (loading && friends.isEmpty()) {
                item { ExploSkeletonList(rows = 4, description = "Loading friends") }
            } else if (filteredFriends.isEmpty()) {
                item {
                    ExploEmptyState(
                        icon = Icons.Default.People,
                        title = "No friends found.",
                        message = if (friends.isEmpty()) "Connect with fellow travelers to share journeys." else "No friend matches '$searchQuery'."
                    )
                }
            } else {
                items(filteredFriends, key = { it.uid }) { friend ->
                    ExploCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenProfile(friend.uid) }
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(start = Dimens.SpaceMd, top = Dimens.SpaceMd, bottom = Dimens.SpaceMd, end = Dimens.SpaceXs)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExploAvatar(emoji = friend.safeAvatarEmoji(), size = 44.dp)
                            Spacer(Modifier.width(Dimens.SpaceMd))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = friend.displayName.ifBlank { "Traveler" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(text = "@${friend.username.ifBlank { "user" }} • ${friend.homeCity.ifBlank { "Global Explorer" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            IconButton(onClick = { friendToRemove = friend }) {
                                Icon(imageVector = Icons.Default.PersonRemove, contentDescription = "Remove Friend", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

    friendToRemove?.let { friend ->
        ExploConfirmDialog(
            title = "Remove Friend",
            message = "Are you sure you want to remove ${friend.displayName} from your friends list?",
            confirmLabel = "Remove",
            onConfirm = {
                viewModel.removeFriend(friend.uid)
                friendToRemove = null
            },
            onDismiss = { friendToRemove = null }
        )
    }

    friendToBlock?.let { user ->
        ExploConfirmDialog(
            title = "Block User",
            message = "Are you sure you want to block ${user.displayName}? They will no longer be able to view your profile, posts, or send requests.",
            confirmLabel = "Block",
            onConfirm = {
                viewModel.blockUser(user.uid)
                friendToBlock = null
            },
            onDismiss = { friendToBlock = null }
        )
    }
}
