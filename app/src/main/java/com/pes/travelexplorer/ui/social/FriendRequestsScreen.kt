package com.pes.travelexplorer.ui.social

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
                repository.getOutgoingRequests(uid).onSuccess { _outgoing.value = it }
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
    val loading by viewModel.loading.collectAsState()
    val message by viewModel.message.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Received, 1: Sent

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Friend Requests", fontWeight = FontWeight.Bold) },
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

            message?.let {
                Text(text = it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }

            if (loading) {
                Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                val list = if (selectedTab == 0) incoming else outgoing
                if (list.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            if (selectedTab == 0) "No pending incoming requests." else "No pending sent requests.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(list, key = { it.id }) { req ->
                            ExploCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .padding(16.dp)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (selectedTab == 0) req.senderName.ifBlank { "Traveler" } else "Waiting for response",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (selectedTab == 0) "@${req.senderUsername.ifBlank { "user" }}" else "Sent to traveler",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (selectedTab == 0) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            IconButton(
                                                onClick = { viewModel.accept(req) },
                                                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                            ) {
                                                Icon(imageVector = Icons.Default.Check, contentDescription = "Accept", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(
                                                onClick = { viewModel.reject(req) },
                                                colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                                            ) {
                                                Icon(imageVector = Icons.Default.Close, contentDescription = "Reject", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { viewModel.cancel(req) },
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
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
}
