package com.pes.travelexplorer.ui.auth

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.pes.travelexplorer.ui.components.ExploTopBar

@Composable
fun ForgotPasswordScreen(
    onSendReset: (String) -> Unit,
    onBack: () -> Unit,
    loading: Boolean = false,
    errorMessage: String? = null,
    successSent: Boolean = false
) {
    var email by rememberSaveable { mutableStateOf("") }
    val canSubmit = !loading && email.isNotBlank()

    Scaffold(
        topBar = { ExploTopBar(title = "Reset Password", onBack = { if (!loading) onBack() }) }
    ) { padding ->
        AuthLayout(padding) {
            if (successSent) {
                AuthHeader(icon = Icons.Default.MarkEmailRead, title = "Check your inbox")
                AuthCard {
                    AuthMessage("Password reset email sent! Check your inbox.", isError = false)
                    AuthPrimaryButton(text = "Back to Sign In", onClick = onBack)
                }
            } else {
                AuthHeader(
                    icon = Icons.Default.LockReset,
                    title = "Forgot your password?",
                    subtitle = "Enter your email address and we'll send you a link to reset your password."
                )
                AuthCard {
                    AuthTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = "Email Address",
                        icon = Icons.Default.Email,
                        enabled = !loading,
                        keyboardType = KeyboardType.Email,
                        onDone = { if (canSubmit) onSendReset(email.trim()) }
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        AuthMessage(errorMessage, isError = true)
                    }
                    AuthPrimaryButton(
                        text = "Send Reset Link",
                        onClick = { onSendReset(email.trim()) },
                        enabled = canSubmit,
                        loading = loading
                    )
                }
            }
        }
    }
}
