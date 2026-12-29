package com.pes.travelexplorer.ui.auth

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.ui.components.ExploTopBar

@Composable
fun SetPasswordScreen(
    viewModel: AuthViewModel = viewModel(),
    onPasswordSetSuccess: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val submit = submit@{
        if (password.isBlank() || confirmPassword.isBlank()) {
            errorMessage = "Please enter and confirm your password."
            return@submit
        }
        if (password != confirmPassword) {
            errorMessage = "Passwords do not match."
            return@submit
        }
        if (password.length < 6) {
            errorMessage = "Password must be at least 6 characters."
            return@submit
        }
        loading = true
        errorMessage = null
        viewModel.finalizePassword(
            password = password,
            onSuccess = {
                loading = false
                onPasswordSetSuccess()
            },
            onError = { err: String ->
                loading = false
                errorMessage = err
            }
        )
    }
    val tooShort = password.isNotEmpty() && password.length < 6
    val mismatch = confirmPassword.isNotEmpty() && confirmPassword != password
    val canSubmit = !loading && password.isNotBlank() && confirmPassword.isNotBlank()

    Scaffold(
        topBar = { ExploTopBar(title = "Set Your Password") }
    ) { padding ->
        AuthLayout(padding) {
            AuthHeader(
                icon = Icons.Default.Lock,
                title = "Create Your Password",
                subtitle = "Email successfully verified! Now set a secure password to finalize your account."
            )
            AuthCard {
                AuthPasswordField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Password (min 6 chars)",
                    enabled = !loading,
                    supportingText = if (tooShort) "At least 6 characters" else null,
                    isError = tooShort
                )
                AuthPasswordField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = "Confirm Password",
                    enabled = !loading,
                    supportingText = if (mismatch) "Passwords do not match yet" else null,
                    isError = mismatch,
                    onDone = { if (canSubmit) submit() }
                )
                errorMessage?.let { AuthMessage(it, isError = true) }
                AuthPrimaryButton(text = "Create Account", onClick = { submit() }, enabled = canSubmit, loading = loading)
            }
        }
    }
}
