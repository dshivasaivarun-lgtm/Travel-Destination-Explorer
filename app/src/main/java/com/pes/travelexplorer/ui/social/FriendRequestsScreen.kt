package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.FriendRequest
import com.pes.travelexplorer.data.model.UserProfile
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FriendRequestsViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val _incoming = MutableStateFlow<List<FriendRequest>>(emptyList())
    val incoming: StateFlow<List<FriendRequest>> = _incoming.asStateFlow()

    private val _outgoing = MutableStateFlow<List<FriendRequest>>(emptyList())
    val outgoing: StateFlow<List<FriendRequest>> = _outgoing.asStateFlow()

    /** People the sent requests went to, by uid. */
    private val _recipients = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    val recipients: StateFlow<Map<String, UserProfile>> = _recipients.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        loadRequests()
    }

    fun loadRequests() {
        viewModelScope.launch {
            _loading.value = true
            val uid = repository.currentUid
            if (uid != null) {
                repository.getIncomingRequests(uid).onSuccess { _incoming.value = it }
                repository.getOutgoingRequests(uid).onSuccess { sent ->
                    _outgoing.value = sent
                    _recipients.value = sent.map { it.receiverUid }.distinct()
                        .mapNotNull { id -> repository.getProfile(id).getOrNull()?.let { id to it } }
                        .toMap()
                }.onFailure { _message.value = "Couldn't load sent requests. Please try again." }
            }
            _loading.value = false
        }
    }

    fun accept(request: FriendRequest) {
        viewModelScope.launch {
            repository.acceptFriendRequest(request).onSuccess {
                _message.value = "Friend request accepted!"
                loadRequests()
            }.onFailure { _message.value = it.localizedMessage }
        }
    }

    fun reject(request: FriendRequest) {
        viewModelScope.launch {
            repository.rejectFriendRequest(request).onSuccess {
                _message.value = "Request rejected."
                loadRequests()
            }.onFailure { _message.value = it.localizedMessage }
        }
    }

    fun cancel(request: FriendRequest) {
        viewModelScope.launch {
            repository.cancelFriendRequest(request.receiverUid, request.id).onSuccess {
                _message.value = "Request canceled."
                loadRequests()
            }.onFailure { _message.value = it.localizedMessage }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendRequestsScreen(
    viewModel: FriendRequestsViewModel = viewModel(),
    onBack: () -> Unit = {}
) {
    val incoming by viewModel.incoming.collectAsState()
    val outgoing by viewModel.outgoing.collectAsState()
    val recipients by viewModel.recipients.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val message by viewModel.message.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Received, 1: Sent

    Scaffold(
        topBar = { ExploTopBar(title = "Friend Requests", onBack = onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Received (${incoming.size})", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Sent (${outgoing.size})", fontWeight = FontWeight.Bold) }
                )
            }

            val list = if (selectedTab == 0) incoming else outgoing
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
            ) {
                message?.let {
                    item { SocialMessage(it) }
                }

                if (loading && list.isEmpty()) {
                    item { ExploSkeletonList(rows = 3, description = "Loading requests") }
                } else if (list.isEmpty()) {
                    item {
                        ExploEmptyState(
                            icon = Icons.Default.PersonAdd,
                            title = if (selectedTab == 0) "No pending incoming requests." else "No pending sent requests."
                        )
                    }
                } else {
                    items(list, key = { it.id }) { req ->
                        val recipient = recipients[req.receiverUid]
                        ExploCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .padding(Dimens.SpaceMd)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExploAvatar(emoji = if (selectedTab == 0) req.senderAvatarEmoji else recipient?.safeAvatarEmoji() ?: "✉️", size = 44.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (selectedTab == 0) req.senderName.ifBlank { "Traveler" } else recipient?.displayName.orEmpty().ifBlank { "Traveler" },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (selectedTab == 0) "@${req.senderUsername.ifBlank { "user" }}" else {
                                            listOfNotNull(
                                                recipient?.username?.takeIf { it.isNotBlank() }?.let { "@$it" },
                                                "Waiting for response"
                                            ).joinToString(" · ")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (selectedTab == 0) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                                        IconButton(
                                            onClick = { viewModel.accept(req) },
                                            colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                        ) {
                                            Icon(imageVector = Icons.Default.Check, contentDescription = "Accept", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                        IconButton(
                                            onClick = { viewModel.reject(req) },
                                            colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                                        ) {
                                            Icon(imageVector = Icons.Default.Close, contentDescription = "Reject", tint = MaterialTheme.colorScheme.onErrorContainer)
                                        }
                                    }
                                } else {
                                    OutlinedButton(onClick = { viewModel.cancel(req) }) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
