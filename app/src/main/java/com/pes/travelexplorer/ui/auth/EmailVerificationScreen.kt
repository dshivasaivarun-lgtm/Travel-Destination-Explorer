package com.pes.travelexplorer.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.ui.components.ExploTopBar
import kotlinx.coroutines.delay

@Composable
fun EmailVerificationScreen(
    viewModel: AuthViewModel = viewModel(),
    onVerifiedSuccess: () -> Unit,
    onLogout: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val user = viewModel.currentUser
    val userEmail = user?.email.orEmpty().ifBlank { "your registered email" }

    var infoMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var cooldownSeconds by remember { mutableIntStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current

    // Auto check verification status when app resumes
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkVerification(
                    onVerified = onVerifiedSuccess,
                    onNotVerified = { /* silent on auto resume */ }
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Cooldown timer
    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000)
            cooldownSeconds--
        }
    }

    Scaffold(
        topBar = {
            ExploTopBar(title = "Email Verification", actions = {
                TextButton(onClick = {
                    viewModel.logout()
                    onLogout()
                }) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sign Out")
                }
            })
        }
    ) { padding ->
        AuthLayout(padding) {
            AuthHeader(
                icon = Icons.Default.Email,
                title = "Verify Your Email Address",
                subtitle = "We sent a verification link to:\n$userEmail"
            )
            AuthCard {
                Text(
                    text = "Please verify your email address to unlock social and community features like reviews, posts, and friend requests.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                infoMessage?.let { AuthMessage(it, isError = false) }
                errorMessage?.let { AuthMessage(it, isError = true) }

                AuthPrimaryButton(
                    text = "I've Verified My Email",
                    icon = Icons.Default.CheckCircle,
                    loading = uiState is AuthUiState.Loading,
                    onClick = {
                        errorMessage = null
                        infoMessage = null
                        viewModel.checkVerification(
                            onVerified = onVerifiedSuccess,
                            onNotVerified = { msg -> errorMessage = msg }
                        )
                    }
                )

                OutlinedButton(
                    enabled = cooldownSeconds == 0 && uiState !is AuthUiState.Loading,
                    onClick = {
                        errorMessage = null
                        infoMessage = null
                        viewModel.resendVerification(
                            onSent = {
                                infoMessage = "A new verification email has been sent to $userEmail."
                                cooldownSeconds = 30
                            },
                            onError = { err -> errorMessage = err }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (cooldownSeconds > 0) "Resend in ${cooldownSeconds}s" else "Resend Verification Email")
                }
            }
        }
    }
}
