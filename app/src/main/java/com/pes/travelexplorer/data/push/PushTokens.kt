package com.pes.travelexplorer.data.push

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps this phone's push token under the signed-in account, at
 * users/{uid}/deviceTokens/{this install}, so a sender can find the phones to notify.
 * Only the owner can read or write it (firestore.rules). The token only lets its holder
 * address this install; sending still needs the project's server credentials, which the
 * app never has.
 */
object PushTokens {
    private const val TAG = "PushTokens"
    private const val PREFS = "push"
    private const val INSTALL_ID = "installId"
    private const val SAVED_UID = "savedUid"
    private const val SAVED_TOKEN = "savedToken"
    private const val REPLACE_TOKEN = "replaceToken"
    private const val SHOWN = "shown"
    private const val PERMISSION_ASKED = "permissionAsked"
    private const val SIGN_OUT_WAIT_MS = 3_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    internal fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The account that may receive pushes: signed in with a verified email, not a guest. */
    private fun account(): FirebaseUser? = try {
        FirebaseAuth.getInstance().currentUser?.takeIf { !it.isAnonymous && it.isEmailVerified }
    } catch (_: Exception) {
        null
    }

    /** The signed-in account, or null for a guest or nobody. */
    fun signedInUid(): String? = try {
        FirebaseAuth.getInstance().currentUser?.takeUnless { it.isAnonymous }?.uid
    } catch (_: Exception) {
        null
    }

    private fun tokenDocument(context: Context, uid: String): DocumentReference {
        val prefs = prefs(context)
        val installId = prefs.getString(INSTALL_ID, null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString(INSTALL_ID, it).apply() }
        return FirebaseFirestore.getInstance().collection("users").document(uid)
            .collection("deviceTokens").document(installId)
    }

    /** Saves this phone's token under the signed-in account. Safe to call at any time. */
    fun register(context: Context) {
        val app = context.applicationContext
        scope.launch {
            try {
                lock.withLock { registerNow(app, null) }
            } catch (e: Exception) {
                // No connection or no Firebase configuration; the next launch tries again.
                Log.w(TAG, "Push token not saved", e)
            }
        }
    }

    /** Firebase replaced this phone's token. */
    fun onNewToken(context: Context, token: String) {
        val app = context.applicationContext
        scope.launch {
            try {
                lock.withLock { registerNow(app, token) }
            } catch (e: Exception) {
                Log.w(TAG, "New push token not saved", e)
            }
        }
    }

    private suspend fun registerNow(context: Context, newToken: String?) {
        val uid = account()?.uid ?: return
        val prefs = prefs(context)
        var token = newToken
        val previousUid = prefs.getString(SAVED_UID, null)
        // The token may still be saved under an account that left this phone without a
        // connection. A fresh token makes the old one useless to whoever holds it.
        if (prefs.getBoolean(REPLACE_TOKEN, false) || (previousUid != null && previousUid != uid)) {
            FirebaseMessaging.getInstance().deleteToken().await()
            prefs.edit().remove(REPLACE_TOKEN).remove(SAVED_UID).remove(SAVED_TOKEN).apply()
            token = null
        }
        val current = token ?: FirebaseMessaging.getInstance().token.await()
        if (current.isNullOrBlank()) return
        if (prefs.getString(SAVED_UID, null) == uid && prefs.getString(SAVED_TOKEN, null) == current) return
        // Not awaited: Firestore keeps the write and sends it when there is a connection.
        tokenDocument(context, uid).set(
            mapOf("token" to current, "platform" to "android", "updatedAt" to System.currentTimeMillis())
        ).addOnFailureListener { error ->
            Log.w(TAG, "Push token refused", error)
            prefs.edit().remove(SAVED_TOKEN).apply()
        }
        prefs.edit().putString(SAVED_UID, uid).putString(SAVED_TOKEN, current).apply()
    }

    /**
     * Signs out. First this phone's token is removed from the account, so the account's pushes
     * stop coming here; its notifications also leave the phone's tray. Without a connection the
     * token is replaced before the next account uses this phone.
     */
    suspend fun signOut(context: Context) {
        val app = context.applicationContext
        try {
            lock.withLock {
                val prefs = prefs(app)
                val uid = signedInUid()
                if (uid != null && prefs.getString(SAVED_UID, null) == uid) {
                    val removed = withTimeoutOrNull(SIGN_OUT_WAIT_MS) {
                        try {
                            tokenDocument(app, uid).delete().await()
                            true
                        } catch (_: Exception) {
                            false
                        }
                    } == true
                    val edit = prefs.edit().remove(SAVED_UID).remove(SAVED_TOKEN)
                    if (!removed) edit.putBoolean(REPLACE_TOKEN, true)
                    edit.apply()
                }
                prefs.edit().remove(SHOWN).apply()
            }
            NotificationManagerCompat.from(app).cancelAll()
        } catch (e: Exception) {
            Log.w(TAG, "Push token not removed", e)
        } finally {
            try {
                FirebaseAuth.getInstance().signOut()
            } catch (_: Exception) {
            }
        }
    }

    /** @return false if a push with this key was already shown on this phone */
    internal fun markShown(context: Context, key: String): Boolean = synchronized(this) {
        val prefs = prefs(context)
        val shown = prefs.getString(SHOWN, null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
        val updated = rememberShown(shown, key.replace('\n', ' ')) ?: return false
        prefs.edit().putString(SHOWN, updated.joinToString("\n")).apply()
        true
    }

    /** Whether the app has already asked to show notifications on this phone. */
    fun askedForPermission(context: Context): Boolean = prefs(context).getBoolean(PERMISSION_ASKED, false)

    fun rememberAskedForPermission(context: Context) {
        prefs(context).edit().putBoolean(PERMISSION_ASKED, true).apply()
    }
}
