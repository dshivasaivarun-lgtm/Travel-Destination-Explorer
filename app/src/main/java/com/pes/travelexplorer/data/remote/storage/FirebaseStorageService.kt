package com.pes.travelexplorer.data.remote.storage

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseStorageService(
    private val storage: FirebaseStorage? = try { FirebaseStorage.getInstance() } catch (_: Exception) { null },
    private val auth: FirebaseAuth? = try { FirebaseAuth.getInstance() } catch (_: Exception) { null }
) {
    private val maxProfileImageBytes = 2 * 1024 * 1024 // 2 MB limit

    suspend fun uploadJournalPhoto(imageUri: Uri): Result<String> {
        val st = storage ?: return Result.failure(Exception("Firebase Storage not initialized"))
        val uid = auth?.currentUser?.uid ?: return Result.failure(Exception("User not authenticated"))
        return try {
            val fileName = UUID.randomUUID().toString() + ".jpg"
            val ref = st.reference.child("users/$uid/journal_photos/$fileName")
            ref.putFile(imageUri).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Uploads a profile picture for the authenticated user to:
     * users/{uid}/profile_picture/profile.jpg
     * Requires Firebase Storage to be configured (may require billing on some plans).
     */
    suspend fun uploadProfilePicture(context: Context, imageUri: Uri): Result<String> {
        val st = storage ?: return Result.failure(Exception("Firebase Storage is not available. Enable Firebase Storage in the console."))
        val uid = auth?.currentUser?.uid ?: return Result.failure(Exception("User not authenticated"))

        // Basic size validation using ContentResolver
        val sizeBytes = try {
            context.contentResolver.openAssetFileDescriptor(imageUri, "r")?.use { it.length }
        } catch (_: Exception) { null }
        if (sizeBytes != null && sizeBytes > maxProfileImageBytes) {
            return Result.failure(Exception("Selected image is too large. Please choose an image under 2 MB."))
        }

        return try {
            val ref = st.reference.child("users/$uid/profile_picture/profile.jpg")
            ref.putFile(imageUri).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Profile picture upload failed. Ensure Firebase Storage is enabled."))
        }
    }

    suspend fun deleteProfilePicture(): Result<Unit> {
        val st = storage ?: return Result.failure(Exception("Firebase Storage is not initialized"))
        val uid = auth?.currentUser?.uid ?: return Result.failure(Exception("User not authenticated"))
        return try {
            st.reference.child("users/$uid/profile_picture/profile.jpg").delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
