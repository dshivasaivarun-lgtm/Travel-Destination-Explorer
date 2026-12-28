package com.pes.travelexplorer.ui.auth

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun WelcomeScreen(
    onNavigateLogin: () -> Unit,
    onNavigateRegister: () -> Unit,
    onContinueAsGuest: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Surface(modifier = Modifier.safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
            AuthLayout(PaddingValues()) {
                AuthHeader(
                    icon = Icons.Default.FlightTakeoff,
                    title = "Travel Destination Explorer",
                    subtitle = "Discover world destinations, plan trips, and track your global adventures."
                )
                AuthCard {
                    AuthPrimaryButton(text = "Sign In", onClick = onNavigateLogin)
                    OutlinedButton(
                        onClick = onNavigateRegister,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Text("Create Account")
                    }
                    TextButton(onClick = onContinueAsGuest, modifier = Modifier.fillMaxWidth()) {
                        Text("Continue as Guest", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
