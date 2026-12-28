package com.pes.travelexplorer.ui.social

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

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        loadData()
    }

    fun loadData() {
        viewModelScope.launch {
            _loading.value = true
            repository.getProfile(targetUid).onSuccess { _profile.value = it }
            repository.getUserPosts(targetUid).onSuccess { _posts.value = it }
            val statusRes = repository.getFriendshipStatus(targetUid)
            _friendshipStatus.value = statusRes.status
            _loading.value = false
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
    val friendshipStatus by viewModel.friendshipStatus.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val message by viewModel.message.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(profile?.displayName.orEmpty().ifBlank { "Traveler Profile" }, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        if (loading && profile == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (profile == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Profile not found or inaccessible.", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            val user = profile!!
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    message?.let {
                        Text(text = it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                }

                item {
                    ExploCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(80.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(imageVector = Icons.Default.Person, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Text(user.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("@${user.username} • ${user.homeCity.ifBlank { "Global Explorer" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (user.bio.isNotBlank()) {
                                Text(user.bio, style = MaterialTheme.typography.bodyMedium)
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
                                            onClick = { viewModel.sendFriendRequest() },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Accept Request")
                                        }
                                    }
                                    FriendshipStatus.FRIENDS -> {
                                        OutlinedButton(
                                            onClick = { viewModel.removeFriend() },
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
                                        onClick = { viewModel.blockUser() },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Icon(imageVector = Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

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

                item {
                    Text("Travel Posts & Stories", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                if (posts.isEmpty()) {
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
}
