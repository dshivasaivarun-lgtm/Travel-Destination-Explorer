package com.pes.travelexplorer.ui.auth

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploTopBar
import kotlinx.coroutines.launch

@Composable
fun CreateProfileScreen(
    onProfileCreated: () -> Unit
) {
    val repository = remember { SocialRepository() }
    val scope = rememberCoroutineScope()
    val currentUser = repository.currentUid?.let { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }

    var displayName by rememberSaveable { mutableStateOf(currentUser?.displayName.orEmpty().ifBlank { "Traveler" }) }
    var username by rememberSaveable { mutableStateOf(currentUser?.email?.substringBefore("@").orEmpty().ifBlank { "traveler" }) }
    var homeCity by rememberSaveable { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val submit = submit@{
        if (displayName.isBlank() || username.isBlank()) {
            errorMessage = "Display name and username are required."
            return@submit
        }
        loading = true
        errorMessage = null
        scope.launch {
            val res = repository.reserveUsernameAndCreateProfile(
                displayName = displayName.trim(),
                username = username.trim(),
                bio = bio.trim(),
                homeCity = homeCity.trim()
            )
            res.fold(
                onSuccess = {
                    loading = false
                    onProfileCreated()
                },
                onFailure = { err ->
                    loading = false
                    errorMessage = err.localizedMessage ?: "Failed to create profile. Username may be taken."
                }
            )
        }
    }
    val canSubmit = !loading && displayName.isNotBlank() && username.isNotBlank()

    Scaffold(
        topBar = { ExploTopBar(title = "Complete Your Account") }
    ) { padding ->
        AuthLayout(padding) {
            AuthHeader(
                icon = Icons.Default.AccountCircle,
                title = "Set Up Your Travel Profile",
                subtitle = "Email verified! Choose a unique username and display name for the community."
            )
            AuthCard {
                AuthTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = "Display Name",
                    icon = Icons.Default.Person,
                    enabled = !loading,
                    capitalization = KeyboardCapitalization.Words
                )
                AuthTextField(
                    value = username,
                    onValueChange = { username = it.lowercase().trim().removePrefix("@") },
                    label = "Unique Username",
                    icon = Icons.Default.AlternateEmail,
                    enabled = !loading,
                    supportingText = "Others find you by this name"
                )
                AuthTextField(
                    value = homeCity,
                    onValueChange = { homeCity = it },
                    label = "Home City (Optional)",
                    icon = Icons.Default.LocationOn,
                    enabled = !loading,
                    capitalization = KeyboardCapitalization.Words,
                    onDone = { if (canSubmit) submit() }
                )
                errorMessage?.let { AuthMessage(it, isError = true) }
                AuthPrimaryButton(
                    text = "Create Account & Start Exploring",
                    onClick = { submit() },
                    enabled = canSubmit,
                    loading = loading
                )
            }
        }
    }
}
