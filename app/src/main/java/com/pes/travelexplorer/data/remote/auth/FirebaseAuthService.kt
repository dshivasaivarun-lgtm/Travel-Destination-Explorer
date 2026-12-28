package com.pes.travelexplorer.data.remote.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.tasks.await

class FirebaseAuthService(
    private val auth: FirebaseAuth? = try { FirebaseAuth.getInstance() } catch (_: Exception) { null }
) {
    val currentUser: FirebaseUser?
        get() = try { auth?.currentUser } catch (_: Exception) { null }

    suspend fun signUp(name: String, email: String, pass: String): Result<FirebaseUser?> {
        val firebaseAuth = auth ?: return Result.failure(Exception("Firebase Auth not initialized. Please add google-services.json."))
        return try {
            val result = firebaseAuth.createUserWithEmailAndPassword(email, pass).await()
            val user = result.user
            if (user != null && name.isNotBlank()) {
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()
                user.updateProfile(profileUpdates).await()
            }
            try {
                user?.sendEmailVerification()?.await()
            } catch (_: Exception) {}
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun initiateEmailVerification(name: String, email: String): Result<FirebaseUser?> {
        val firebaseAuth = auth ?: return Result.failure(Exception("Firebase Auth not initialized."))
        return try {
            val tempPassword = java.util.UUID.randomUUID().toString() + "!A19"
            val result = firebaseAuth.createUserWithEmailAndPassword(email, tempPassword).await()
            val user = result.user
            if (user != null && name.isNotBlank()) {
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()
                user.updateProfile(profileUpdates).await()
            }
            try {
                user?.sendEmailVerification()?.await()
            } catch (_: Exception) {}
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun finalizePassword(pass: String): Result<Unit> {
        val user = currentUser ?: return Result.failure(Exception("Not authenticated."))
        return try {
            user.updatePassword(pass).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun login(email: String, pass: String): Result<FirebaseUser?> {
        val firebaseAuth = auth ?: return Result.failure(Exception("Firebase Auth not initialized. Please add google-services.json."))
        return try {
            val result = firebaseAuth.signInWithEmailAndPassword(email, pass).await()
            Result.success(result.user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        val firebaseAuth = auth ?: return Result.failure(Exception("Firebase Auth not initialized. Please add google-services.json."))
        return try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reloadUser(): Result<FirebaseUser?> {
        val user = currentUser ?: return Result.failure(Exception("Not authenticated."))
        return try {
            user.reload().await()
            val refreshed = auth?.currentUser
            refreshed?.getIdToken(true)?.await()
            Result.success(refreshed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resendVerificationEmail(): Result<Unit> {
        val user = currentUser ?: return Result.failure(Exception("Not authenticated."))
        return try {
            user.sendEmailVerification().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun logout() {
        try { auth?.signOut() } catch (_: Exception) {}
    }

    suspend fun deleteAccount(): Result<Unit> {
        val firebaseAuth = auth ?: return Result.failure(Exception("Firebase Auth not initialized."))
        return try {
            firebaseAuth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
