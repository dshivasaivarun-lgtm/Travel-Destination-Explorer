package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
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
import com.pes.travelexplorer.ui.components.ExploSectionHeader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PrivacySettingsViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val _profileVisibility = MutableStateFlow("PUBLIC")
    val profileVisibility: StateFlow<String> = _profileVisibility.asStateFlow()

    private val _postVisibility = MutableStateFlow("PUBLIC")
    val postVisibility: StateFlow<String> = _postVisibility.asStateFlow()

    private val _activityVisibility = MutableStateFlow("PUBLIC")
    val activityVisibility: StateFlow<String> = _activityVisibility.asStateFlow()

    private val _blockedUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val blockedUsers: StateFlow<List<UserProfile>> = _blockedUsers.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        loadSettingsAndBlocked()
    }

    fun loadSettingsAndBlocked() {
        viewModelScope.launch {
            _loading.value = true
            val uid = repository.currentUid
            if (uid != null) {
                repository.getProfile(uid).onSuccess { profile ->
                    if (profile != null) {
                        _profileVisibility.value = profile.visibility.ifBlank { "PUBLIC" }
                        val priv = profile.privacySettings
                        _postVisibility.value = if (priv["postVisibility"] == false) "FRIENDS" else "PUBLIC"
                        _activityVisibility.value = if (priv["activityVisibility"] == false) "FRIENDS" else "PUBLIC"
                    }
                }
                repository.getBlockedUsers().onSuccess { _blockedUsers.value = it }
            }
            _loading.value = false
        }
    }

    fun updateSettings(profVis: String, postVis: String, actVis: String) {
        viewModelScope.launch {
            _loading.value = true
            val res = repository.updatePrivacySettings(
                visibility = profVis,
                postVisibility = postVis,
                activityVisibility = actVis,
                privacyMap = mapOf(
                    "isPublicProfile" to (profVis == "PUBLIC"),
                    "postVisibility" to (postVis == "PUBLIC"),
                    "activityVisibility" to (actVis == "PUBLIC")
                )
            )
            res.fold(
                onSuccess = {
                    _profileVisibility.value = profVis
                    _postVisibility.value = postVis
                    _activityVisibility.value = actVis
                    _message.value = "Privacy settings updated successfully."
                },
                onFailure = { _message.value = it.localizedMessage ?: "Failed to update settings." }
            )
            _loading.value = false
        }
    }

    fun unblockUser(blockedUid: String) {
        viewModelScope.launch {
            repository.unblockUser(blockedUid).onSuccess {
                _message.value = "User unblocked."
                loadSettingsAndBlocked()
            }.onFailure { _message.value = it.localizedMessage }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsScreen(
    viewModel: PrivacySettingsViewModel = viewModel(),
    onBack: () -> Unit = {}
) {
    val profVis by viewModel.profileVisibility.collectAsState()
    val postVis by viewModel.postVisibility.collectAsState()
    val actVis by viewModel.activityVisibility.collectAsState()
    val blockedUsers by viewModel.blockedUsers.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val message by viewModel.message.collectAsState()

    var profileVisibility by remember(profVis) { mutableStateOf(profVis) }
    var postVisibility by remember(postVis) { mutableStateOf(postVis) }
    var activityVisibility by remember(actVis) { mutableStateOf(actVis) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Security", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                message?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }

            item {
                ExploSectionHeader(title = "Profile Visibility", subtitle = "Who can view your traveler profile")
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PUBLIC" to "Public", "FRIENDS" to "Friends Only", "PRIVATE" to "Private").forEach { (key, label) ->
                        FilterChip(
                            selected = profileVisibility == key,
                            onClick = { profileVisibility = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            item {
                ExploSectionHeader(title = "Default Post Visibility", subtitle = "Who can view your travel posts by default")
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PUBLIC" to "Public", "FRIENDS" to "Friends Only").forEach { (key, label) ->
                        FilterChip(
                            selected = postVisibility == key,
                            onClick = { postVisibility = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            item {
                ExploSectionHeader(title = "Travel Activity Visibility", subtitle = "Share your visited countries & trips with community")
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PUBLIC" to "Public", "FRIENDS" to "Friends Only").forEach { (key, label) ->
                        FilterChip(
                            selected = activityVisibility == key,
                            onClick = { activityVisibility = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { viewModel.updateSettings(profileVisibility, postVisibility, activityVisibility) },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Privacy Settings", fontWeight = FontWeight.Bold)
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                ExploSectionHeader(title = "Blocked Users", subtitle = "Users you have restricted from interaction")
            }

            if (blockedUsers.isEmpty()) {
                item {
                    Text("No blocked users.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(blockedUsers, key = { it.uid }) { blocked ->
                    ExploCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .padding(14.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(blocked.displayName.ifBlank { "Traveler" }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("@${blocked.username.ifBlank { "user" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(
                                onClick = { viewModel.unblockUser(blocked.uid) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        }
    }
}
