package com.pes.travelexplorer.ui.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.pes.travelexplorer.data.model.NotificationItem
import com.pes.travelexplorer.data.model.groupNotifications
import com.pes.travelexplorer.data.repository.NotificationSnapshot
import com.pes.travelexplorer.data.repository.NotificationSource
import com.pes.travelexplorer.data.repository.SocialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationsState(
    /** The account everything below belongs to; null when signed out. */
    val uid: String? = null,
    val items: List<NotificationItem> = emptyList(),
    val unread: Int = 0,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    /** Showing the saved copy because the server has not answered. */
    val offline: Boolean = false,
    val loadFailed: Boolean = false,
    val message: String? = null
)

/** The signed-in account's uid, following sign-in and sign-out. Guests count as signed out. */
internal fun authUids(): Flow<String?> = callbackFlow {
    val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.takeUnless { u -> u.isAnonymous }?.uid) }
    if (auth == null) trySend(null) else auth.addAuthStateListener(listener)
    awaitClose { auth?.removeAuthStateListener(listener) }
}

/**
 * One instance for the whole app, shared by the bell and the list. Changing account cancels the
 * previous listeners and empties the state before anything of the new account is read.
 */
class NotificationsViewModel(
    private val source: NotificationSource = SocialRepository(),
    uids: Flow<String?> = authUids()
) : ViewModel() {
    private val _state = MutableStateFlow(NotificationsState())
    val state = _state.asStateFlow()

    private var listening: Job? = null

    init {
        viewModelScope.launch {
            uids.distinctUntilChanged().collect { listen(it) }
        }
    }

    private fun listen(uid: String?) {
        listening?.cancel()
        _state.value = NotificationsState(uid = uid, loading = uid != null)
        if (uid == null) return
        listening = viewModelScope.launch {
            launch {
                var offlineNotice: Job? = null
                source.observeNotifications(uid)
                    .catch { change(uid) { it.copy(loading = false, loadFailed = true) } }
                    .collect { snapshot ->
                        offlineNotice?.cancel()
                        show(uid, snapshot)
                        // The saved copy normally arrives just before the server's answer.
                        if (snapshot.fromCache) offlineNotice = launch {
                            delay(OFFLINE_NOTICE_MS)
                            change(uid) { it.copy(offline = true) }
                        }
                    }
            }
            launch {
                source.observeUnreadNotifications(uid)
                    .catch { /* The list listener reports the problem. */ }
                    .collect { unread ->
                        change(uid) { it.copy(unread = groupNotifications(unread).count { item -> !item.isRead }) }
                    }
            }
        }
    }

    private fun show(uid: String, snapshot: NotificationSnapshot) = change(uid) {
        it.copy(
            items = groupNotifications(snapshot.items),
            loading = false,
            loadFailed = false,
            offline = it.offline && snapshot.fromCache
        )
    }

    /** Applies a result only if it is still for the signed-in account. */
    private fun change(uid: String, transform: (NotificationsState) -> NotificationsState) {
        _state.update { if (it.uid == uid) transform(it) else it }
    }

    fun retry() = listen(_state.value.uid)

    fun refresh() {
        val uid = _state.value.uid ?: return
        if (_state.value.refreshing) return
        change(uid) { it.copy(refreshing = true, message = null) }
        viewModelScope.launch {
            source.refreshNotifications(uid).fold(
                onSuccess = { show(uid, it) },
                onFailure = {
                    change(uid) {
                        it.copy(message = "Couldn't refresh. Please check your internet connection and try again.")
                    }
                }
            )
            change(uid) { it.copy(refreshing = false) }
        }
    }

    fun markRead(item: NotificationItem) =
        act("Couldn't mark it as read.") { source.markNotificationsRead(it, item.ids) }

    /**
     * The phone notification for [notificationId] was tapped, so the same event in the list
     * counts as read. A failure is not reported: the list still shows it as unread.
     */
    fun markOpened(uid: String, notificationId: String) {
        if (notificationId.isBlank()) return
        viewModelScope.launch { source.markNotificationsRead(uid, listOf(notificationId)) }
    }

    fun markAllRead() = act("Couldn't mark all as read.") { source.markAllNotificationsRead(it) }

    fun delete(item: NotificationItem) = act("Couldn't delete the notification.") { source.deleteNotifications(it, item.ids) }

    /** The listeners show the change at once, also offline; only a refusal is reported. */
    private fun act(failure: String, block: suspend (String) -> Result<Unit>) {
        val uid = _state.value.uid ?: return
        change(uid) { it.copy(message = null) }
        viewModelScope.launch {
            val result = block(uid)
            val error = result.exceptionOrNull()
            if (error is CancellationException) throw error
            if (error != null) change(uid) { it.copy(message = "$failure Please try again.") }
        }
    }

    private companion object {
        const val OFFLINE_NOTICE_MS = 3_000L
    }
}
