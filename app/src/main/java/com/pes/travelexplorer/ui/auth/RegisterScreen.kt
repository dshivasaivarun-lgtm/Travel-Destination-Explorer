package com.pes.travelexplorer.ui.auth

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.pes.travelexplorer.ui.components.ExploTopBar

@Composable
fun RegisterScreen(
    onSendVerification: (String, String) -> Unit,
    onBack: () -> Unit,
    loading: Boolean = false,
    errorMessage: String? = null
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    val canSubmit = !loading && name.isNotBlank() && email.isNotBlank()

    Scaffold(
        topBar = { ExploTopBar(title = "Create Account", onBack = { if (!loading) onBack() }) }
    ) { padding ->
        AuthLayout(padding) {
            AuthHeader(
                icon = Icons.Default.PersonAdd,
                title = "Verify your email",
                subtitle = "Step 1: Enter your details. We'll send a verification link to confirm your email."
            )
            AuthCard {
                AuthTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Full Name",
                    icon = Icons.Default.Person,
                    enabled = !loading,
                    capitalization = KeyboardCapitalization.Words
                )
                AuthTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Email Address",
                    icon = Icons.Default.Email,
                    enabled = !loading,
                    keyboardType = KeyboardType.Email,
                    onDone = { if (canSubmit) onSendVerification(name.trim(), email.trim()) }
                )
                if (!errorMessage.isNullOrBlank()) {
                    AuthMessage(errorMessage, isError = true)
                }
                AuthPrimaryButton(
                    text = "Send Verification Email",
                    onClick = { onSendVerification(name.trim(), email.trim()) },
                    enabled = canSubmit,
                    loading = loading
                )
            }
        }
    }
}
