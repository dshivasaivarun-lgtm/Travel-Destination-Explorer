package com.pes.travelexplorer.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType

@Composable
fun LoginScreen(
    onLogin: (String, String) -> Unit,
    onNavigateRegister: () -> Unit,
    onNavigateForgot: () -> Unit,
    onContinueAsGuest: () -> Unit = {},
    loading: Boolean = false,
    errorMessage: String? = null
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val canSubmit = !loading && email.isNotBlank() && password.isNotBlank()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Surface(modifier = Modifier.safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
            AuthLayout(PaddingValues()) {
                AuthHeader(
                    icon = Icons.Default.FlightTakeoff,
                    title = "Welcome to Explo",
                    subtitle = "Sign in to sync your travel adventures"
                )
                AuthCard {
                    AuthTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = "Email Address",
                        icon = Icons.Default.Email,
                        enabled = !loading,
                        keyboardType = KeyboardType.Email
                    )
                    AuthPasswordField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password",
                        enabled = !loading,
                        onDone = { if (canSubmit) onLogin(email.trim(), password) }
                    )
                    if (!errorMessage.isNullOrBlank()) {
                        AuthMessage(errorMessage, isError = true)
                    }
                    AuthPrimaryButton(
                        text = "Sign In",
                        onClick = { onLogin(email.trim(), password) },
                        enabled = canSubmit,
                        loading = loading
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = onNavigateForgot) {
                            Text("Forgot Password?")
                        }
                        TextButton(onClick = onNavigateRegister) {
                            Text("Create Account")
                        }
                    }
                    HorizontalDivider()
                    TextButton(onClick = onContinueAsGuest, modifier = Modifier.fillMaxWidth()) {
                        Text("Continue as Guest", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
