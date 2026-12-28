package com.pes.travelexplorer.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseUser
import com.pes.travelexplorer.data.remote.auth.FirebaseAuthService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AuthUiState {
    object Idle : AuthUiState
    object Loading : AuthUiState
    data class Success(val user: FirebaseUser?) : AuthUiState
    data class Error(val message: String) : AuthUiState
    object PasswordResetSent : AuthUiState
}

class AuthViewModel(
    private val authService: FirebaseAuthService = FirebaseAuthService()
) : ViewModel() {

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val currentUser: FirebaseUser?
        get() = authService.currentUser

    val isEmailVerified: Boolean
        get() = try { authService.currentUser?.isEmailVerified == true } catch (_: Exception) { false }

    fun clearState() {
        _uiState.value = AuthUiState.Idle
    }

    fun login(email: String, pass: String) {
        if (email.isBlank() || pass.isBlank()) {
            _uiState.value = AuthUiState.Error("Please enter email and password.")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authService.login(email, pass)
            result.fold(
                onSuccess = { user ->
                    _uiState.value = AuthUiState.Success(user)
                },
                onFailure = { err ->
                    _uiState.value = AuthUiState.Error(err.localizedMessage ?: "Login failed. Please check credentials.")
                }
            )
        }
    }

    fun signUp(name: String, email: String, pass: String, confirmPass: String) {
        if (name.isBlank() || email.isBlank() || pass.isBlank()) {
            _uiState.value = AuthUiState.Error("All fields are required.")
            return
        }
        if (pass != confirmPass) {
            _uiState.value = AuthUiState.Error("Passwords do not match.")
            return
        }
        if (pass.length < 6) {
            _uiState.value = AuthUiState.Error("Password must be at least 6 characters.")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authService.signUp(name, email, pass)
            result.fold(
                onSuccess = { user ->
                    _uiState.value = AuthUiState.Success(user)
                },
                onFailure = { err ->
                    _uiState.value = AuthUiState.Error(err.localizedMessage ?: "Registration failed.")
                }
            )
        }
    }

    fun initiateRegistration(name: String, email: String) {
        if (name.isBlank() || email.isBlank()) {
            _uiState.value = AuthUiState.Error("Full Name and Email Address are required.")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authService.initiateEmailVerification(name, email)
            result.fold(
                onSuccess = { user ->
                    _uiState.value = AuthUiState.Success(user)
                },
                onFailure = { err ->
                    _uiState.value = AuthUiState.Error(err.localizedMessage ?: "Failed to send verification email.")
                }
            )
        }
    }

    fun finalizePassword(password: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val res = authService.finalizePassword(password)
            res.fold(
                onSuccess = { onSuccess() },
                onFailure = { err -> onError(err.localizedMessage ?: "Failed to set password.") }
            )
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _uiState.value = AuthUiState.Error("Please enter your registered email.")
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authService.sendPasswordReset(email)
            result.fold(
                onSuccess = {
                    _uiState.value = AuthUiState.PasswordResetSent
                },
                onFailure = { err ->
                    _uiState.value = AuthUiState.Error(err.localizedMessage ?: "Failed to send reset email.")
                }
            )
        }
    }

    fun checkVerification(onVerified: () -> Unit, onNotVerified: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authService.reloadUser()
            result.fold(
                onSuccess = { user ->
                    _uiState.value = AuthUiState.Idle
                    if (user?.isEmailVerified == true) {
                        onVerified()
                    } else {
                        onNotVerified("Email is not verified yet. Please check your inbox or tap resend.")
                    }
                },
                onFailure = { err ->
                    _uiState.value = AuthUiState.Idle
                    onNotVerified(err.localizedMessage ?: "Unable to check verification status.")
                }
            )
        }
    }

    fun resendVerification(onSent: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            val result = authService.resendVerificationEmail()
            result.fold(
                onSuccess = {
                    _uiState.value = AuthUiState.Idle
                    onSent()
                },
                onFailure = { err ->
                    _uiState.value = AuthUiState.Idle
                    onError(err.localizedMessage ?: "Failed to send verification email.")
                }
            )
        }
    }

    fun logout() {
        authService.logout()
        _uiState.value = AuthUiState.Idle
    }
}
