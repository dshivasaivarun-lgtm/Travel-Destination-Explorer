package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.data.model.normalizedProfileVisibility
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material.icons.filled.People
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
                        _profileVisibility.value = normalizedProfileVisibility(profile.visibility)
                    }
                }
                repository.getBlockedUsers().onSuccess { _blockedUsers.value = it }
            }
            _loading.value = false
        }
    }

    fun updateSettings(profileVisibility: String) {
        viewModelScope.launch {
            _loading.value = true
            repository.updatePrivacySettings(profileVisibility).fold(
                onSuccess = {
                    _profileVisibility.value = profileVisibility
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
    val blockedUsers by viewModel.blockedUsers.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val message by viewModel.message.collectAsState()

    var profileVisibility by remember(profVis) { mutableStateOf(profVis) }

    val dirty = profileVisibility != profVis

    Scaffold(
        topBar = { ExploTopBar(title = "Privacy & Security", onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            message?.let {
                item { SocialMessage(it) }
            }

            item {
                VisibilityCard(
                    title = "Profile Visibility",
                    subtitle = "Who can view your traveler profile",
                    options = listOf("PUBLIC" to "Public", "PRIVATE" to "Private"),
                    selected = profileVisibility,
                    onSelect = { profileVisibility = it },
                    explanation = profileVisibilityExplanation(profileVisibility)
                )
            }

            item {
                if (dirty) {
                    Text(
                        "You have unsaved changes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Button(
                    onClick = { viewModel.updateSettings(profileVisibility) },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (loading) "Please wait…" else "Save Privacy Settings")
                }
            }

            item {
                Spacer(Modifier.height(Dimens.SpaceSm))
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
                                .padding(Dimens.SpaceMd)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExploAvatar(emoji = blocked.safeAvatarEmoji(), size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(blocked.displayName.ifBlank { "Traveler" }, style = MaterialTheme.typography.titleMedium)
                                Text("@${blocked.username.ifBlank { "user" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(onClick = { viewModel.unblockUser(blocked.uid) }) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun profileVisibilityExplanation(visibility: String): String = when (visibility) {
    "PUBLIC" -> "Signed-in travelers can view your profile and find you by name. Each post has its own audience."
    else -> "Only accepted friends see your full profile. Others can find limited details by your exact username. " +
        "Each post has its own audience."
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisibilityCard(
    title: String,
    subtitle: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    explanation: String? = null
) {
    ExploCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Dimens.CardPadding), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                options.forEach { (key, label) ->
                    FilterChip(
                        selected = selected == key,
                        onClick = { onSelect(key) },
                        label = { Text(label) },
                        leadingIcon = {
                            Icon(
                                when (key) {
                                    "PUBLIC" -> Icons.Default.Public
                                    "FRIENDS" -> Icons.Default.People
                                    else -> Icons.Default.Lock
                                },
                                contentDescription = null,
                                modifier = Modifier.size(Dimens.IconSm)
                            )
                        }
                    )
                }
            }
            if (explanation != null) {
                Text(explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
