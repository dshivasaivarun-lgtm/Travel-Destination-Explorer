package com.pes.travelexplorer.ui.social

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import com.pes.travelexplorer.data.model.normalizedProfileVisibility
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploSectionHeader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EditProfileViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val _displayName = MutableStateFlow("")
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _bio = MutableStateFlow("")
    val bio: StateFlow<String> = _bio.asStateFlow()

    private val _homeCity = MutableStateFlow("")
    val homeCity: StateFlow<String> = _homeCity.asStateFlow()

    private val _travelStyle = MutableStateFlow("Adventure")
    val travelStyle: StateFlow<String> = _travelStyle.asStateFlow()

    private val _visibility = MutableStateFlow("PUBLIC")
    val visibility: StateFlow<String> = _visibility.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        viewModelScope.launch {
            _loading.value = true
            val uid = repository.currentUid
            if (uid != null) {
                repository.getProfile(uid).onSuccess { profile ->
                    if (profile != null) {
                        _displayName.value = profile.displayName
                        _bio.value = profile.bio
                        _homeCity.value = profile.homeCity
                        _travelStyle.value = profile.travelStyle.ifBlank { "Adventure" }
                        _visibility.value = normalizedProfileVisibility(profile.visibility)
                    }
                }
            }
            _loading.value = false
        }
    }

    /** Re-read after returning from Privacy Settings, without touching unsaved edits. */
    fun refreshVisibility() {
        val uid = repository.currentUid ?: return
        viewModelScope.launch {
            repository.getProfile(uid).onSuccess { profile ->
                if (profile != null) _visibility.value = normalizedProfileVisibility(profile.visibility)
            }
        }
    }

    fun saveProfile(
        newName: String,
        newBio: String,
        newCity: String,
        newStyle: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _loading.value = true
            val res = repository.updateProfile(
                displayName = newName,
                bio = newBio,
                homeCity = newCity,
                travelInterests = emptyList(),
                travelStyle = newStyle,
                profileImageUrl = ""
            )

            res.fold(
                onSuccess = {
                    _message.value = "Profile updated successfully!"
                    onSuccess()
                },
                onFailure = { _message.value = it.localizedMessage ?: "Failed to update profile." }
            )
            _loading.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileScreen(
    viewModel: EditProfileViewModel = viewModel(),
    onBack: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {}
) {
    val dName by viewModel.displayName.collectAsState()
    val bioVal by viewModel.bio.collectAsState()
    val cityVal by viewModel.homeCity.collectAsState()
    val styleVal by viewModel.travelStyle.collectAsState()
    val visVal by viewModel.visibility.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val message by viewModel.message.collectAsState()

    var displayName by rememberSaveable(dName) { mutableStateOf(dName) }
    var bio by rememberSaveable(bioVal) { mutableStateOf(bioVal) }
    var homeCity by rememberSaveable(cityVal) { mutableStateOf(cityVal) }
    var travelStyle by rememberSaveable(styleVal) { mutableStateOf(styleVal) }
    LaunchedEffect(Unit) { viewModel.refreshVisibility() }

    Scaffold(
        topBar = { ExploTopBar(title = "Edit Profile", onBack = onBack) }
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
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            }

            item {
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 150) bio = it },
                    label = { Text("Bio (max 150 chars)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = { Text("${bio.length}/150") }
                )
            }

            item {
                OutlinedTextField(
                    value = homeCity,
                    onValueChange = { homeCity = it },
                    label = { Text("Home City") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            }

            item {
                OutlinedTextField(
                    value = travelStyle,
                    onValueChange = { travelStyle = it },
                    label = { Text("Travel Style (e.g. Explorer, Budget, Luxury)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            }

            item {
                ExploSectionHeader(
                    title = "Profile visibility: " + if (visVal == "PUBLIC") "Public" else "Private",
                    subtitle = profileVisibilityExplanation(visVal)
                )
                TextButton(onClick = onOpenPrivacy) { Text("Change in Privacy Settings") }
            }

            item {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.saveProfile(displayName, bio, homeCity, travelStyle) {
                            onBack()
                        }
                    },
                    enabled = !loading && displayName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (loading) "Please wait…" else "Save Changes")
                }
            }
        }
    }
}
