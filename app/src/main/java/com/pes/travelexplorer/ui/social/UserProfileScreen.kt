package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.data.model.FriendRequest
import com.pes.travelexplorer.ui.components.PostsLoadError
import android.util.Log
import com.pes.travelexplorer.data.model.isLimitedProfile
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.FriendshipStatus
import com.pes.travelexplorer.data.model.SocialPost
import com.pes.travelexplorer.data.model.UserProfile
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploStatCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class UserProfileViewModel(
    private val repository: SocialRepository = SocialRepository(),
    private val targetUid: String
) : ViewModel() {
    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _posts = MutableStateFlow<List<SocialPost>>(emptyList())
    val posts: StateFlow<List<SocialPost>> = _posts.asStateFlow()

    private val _friendshipStatus = MutableStateFlow(FriendshipStatus.NOT_FRIENDS)
    val friendshipStatus: StateFlow<String> = _friendshipStatus.asStateFlow()

    /** The request this person sent to the signed-in user, while it is waiting. */
    private var incomingRequest: FriendRequest? = null
    private var accepting = false

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _postsFailed = MutableStateFlow(false)
    val postsFailed: StateFlow<Boolean> = _postsFailed.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            _loading.value = true
            // Status first: it decides whether the profile is shown as private.
            val relation = repository.getFriendshipStatus(targetUid)
            incomingRequest = relation.pendingRequest
            _friendshipStatus.value = relation.status
            repository.getProfile(targetUid).onSuccess { _profile.value = it }
            loadPosts()
            _loading.value = false
        }
    }

    fun retryPosts() {
        viewModelScope.launch { loadPosts() }
    }

    private suspend fun loadPosts() {
        _postsFailed.value = false
        repository.getUserPosts(targetUid)
            .onSuccess { _posts.value = it }
            .onFailure {
                Log.e("UserProfile", "Loading posts failed.", it)
                _postsFailed.value = true
            }
    }

    fun sendFriendRequest() {
        viewModelScope.launch {
            repository.sendFriendRequest(targetUid).onSuccess {
                _message.value = "Friend request sent."
                loadData()
            }.onFailure { _message.value = it.localizedMessage }
        }
    }

    fun acceptFriendRequest() {
        val request = incomingRequest ?: return
        if (accepting) return
        accepting = true
        viewModelScope.launch {
            repository.acceptFriendRequest(request).onSuccess {
                _message.value = "You are now friends!"
                loadData()
            }.onFailure {
                Log.e("UserProfile", "Accepting the request failed.", it)
                _message.value = "Couldn't accept the request. Please try again."
            }
            accepting = false
        }
    }

    fun removeFriend() {
        viewModelScope.launch {
            repository.removeFriend(targetUid).onSuccess {
                _message.value = "Friend removed."
                loadData()
            }.onFailure { _message.value = it.localizedMessage }
        }
    }

    fun blockUser() {
        viewModelScope.launch {
            repository.blockUser(targetUid).onSuccess {
                _message.value = "User blocked."
                loadData()
            }.onFailure { _message.value = it.localizedMessage }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    userId: String,
    onBack: () -> Unit = {}
) {
    val viewModel: UserProfileViewModel = viewModel(key = userId, factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UserProfileViewModel(targetUid = userId) as T
        }
    })

    val profile by viewModel.profile.collectAsState()
    val posts by viewModel.posts.collectAsState()
    val postsFailed by viewModel.postsFailed.collectAsState()
    val friendshipStatus by viewModel.friendshipStatus.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val message by viewModel.message.collectAsState()

    var confirmRemove by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { ExploTopBar(title = profile?.displayName.orEmpty().ifBlank { "Traveler Profile" }, onBack = onBack) }
    ) { padding ->
        if (loading && profile == null) {
            ExploSkeletonList(
                modifier = Modifier.padding(padding).padding(Dimens.ScreenPadding),
                rows = 3,
                rowHeight = 120.dp,
                description = "Loading profile"
            )
        } else if (profile == null) {
            ExploEmptyState(
                icon = Icons.Default.Lock,
                title = "Profile not found or inaccessible.",
                message = "It may be private or no longer exist.",
                modifier = Modifier.padding(padding)
            )
        } else {
            val user = profile!!
            // Private accounts give strangers only the search details, so there are no stats to show.
            val limited = isLimitedProfile(
                user.visibility,
                isFriend = friendshipStatus == FriendshipStatus.FRIENDS,
                isSelf = user.uid == com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                message?.let {
                    item { SocialMessage(it) }
                }

                item {
                    ExploCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExploAvatar(emoji = user.safeAvatarEmoji(), size = 80.dp)
                            Text(user.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(if (limited) "@${user.username}" else "@${user.username} • ${user.homeCity.ifBlank { "Global Explorer" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (user.bio.isNotBlank()) {
                                Text(user.bio, style = MaterialTheme.typography.bodyMedium)
                            }

                            if (limited) {
                                Text(
                                    "This account is private. Only public posts are shown.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(4.dp))

                            // Friendship / Action buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                when (friendshipStatus) {
                                    FriendshipStatus.NOT_FRIENDS -> {
                                        Button(
                                            onClick = { viewModel.sendFriendRequest() },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Add Friend")
                                        }
                                    }
                                    FriendshipStatus.REQUEST_SENT -> {
                                        OutlinedButton(
                                            onClick = {},
                                            enabled = false,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Request Sent")
                                        }
                                    }
                                    FriendshipStatus.REQUEST_RECEIVED -> {
                                        Button(
                                            onClick = { viewModel.acceptFriendRequest() },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Accept Request")
                                        }
                                    }
                                    FriendshipStatus.FRIENDS -> {
                                        OutlinedButton(
                                            onClick = { confirmRemove = true },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.PersonRemove, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Friends (Remove)")
                                        }
                                    }
                                    FriendshipStatus.BLOCKED -> {
                                        Text("User Blocked", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (friendshipStatus != FriendshipStatus.BLOCKED) {
                                    OutlinedButton(
                                        onClick = { confirmBlock = true },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Icon(imageVector = Icons.Default.Block, contentDescription = "Block user", modifier = Modifier.size(Dimens.IconSm))
                                    }
                                }
                            }
                        }
                    }
                }

                if (!limited) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ExploStatCard(
                                title = "Countries",
                                value = "${user.visitedCount}",
                                icon = Icons.Default.Public,
                                modifier = Modifier.weight(1f)
                            )
                            ExploStatCard(
                                title = "Friends",
                                value = "${user.friendCount}",
                                icon = Icons.Default.People,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item {
                    Text("Travel Posts & Stories", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                if (postsFailed) {
                    item { PostsLoadError(onRetry = viewModel::retryPosts) }
                } else if (posts.isEmpty()) {
                    item {
                        Text("No posts shared yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(posts, key = { it.postId }) { post ->
                        PostCard(post = post)
                    }
                }
            }
        }
    }

    val name = profile?.displayName.orEmpty().ifBlank { "this traveler" }
    if (confirmRemove) {
        ExploConfirmDialog(
            title = "Remove Friend",
            message = "Are you sure you want to remove $name from your friends list?",
            confirmLabel = "Remove",
            onConfirm = {
                confirmRemove = false
                viewModel.removeFriend()
            },
            onDismiss = { confirmRemove = false }
        )
    }
    if (confirmBlock) {
        ExploConfirmDialog(
            title = "Block User",
            message = "Are you sure you want to block $name? They will no longer be able to view your profile, posts, or send requests.",
            confirmLabel = "Block",
            onConfirm = {
                confirmBlock = false
                viewModel.blockUser()
            },
            onDismiss = { confirmBlock = false }
        )
    }
}
