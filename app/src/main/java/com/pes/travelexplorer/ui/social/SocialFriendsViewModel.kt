package com.pes.travelexplorer.ui.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.model.FriendshipStatus
import com.pes.travelexplorer.data.model.UserProfile
import com.pes.travelexplorer.data.repository.FriendshipStatusResult
import com.pes.travelexplorer.data.repository.SocialRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SocialFriendsViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {

    private val _searchResults = MutableStateFlow<List<UserProfile>>(emptyList())
    val searchResults: StateFlow<List<UserProfile>> = _searchResults.asStateFlow()

    /** Relationship per result uid (FriendshipStatus constants), plus any pending incoming request. */
    private val _statuses = MutableStateFlow<Map<String, FriendshipStatusResult>>(emptyMap())
    val statuses: StateFlow<Map<String, FriendshipStatusResult>> = _statuses.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var searchJob: Job? = null

    /** Debounced: waits for typing to pause before querying. */
    fun search(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            _statuses.value = emptyMap()
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            _loading.value = true
            val res = repository.searchUsers(query)
            res.fold(
                onSuccess = { list ->
                    _searchResults.value = list
                    _statuses.value = list.associate { user ->
                        user.uid to repository.getFriendshipStatus(user.uid)
                    }
                },
                onFailure = { err ->
                    _message.value = err.localizedMessage ?: "Search failed."
                }
            )
            _loading.value = false
        }
    }

    fun sendRequest(user: UserProfile) {
        viewModelScope.launch {
            val res = repository.sendFriendRequest(user.uid, user.displayName)
            res.fold(
                onSuccess = {
                    setStatus(user.uid, FriendshipStatus.REQUEST_SENT)
                    _message.value = "Friend request sent to ${user.displayName}!"
                },
                onFailure = { err ->
                    _message.value = err.localizedMessage ?: "Failed to send request."
                }
            )
        }
    }

    fun acceptRequest(uid: String) {
        val pending = _statuses.value[uid]?.pendingRequest ?: return
        viewModelScope.launch {
            repository.acceptFriendRequest(pending).fold(
                onSuccess = {
                    setStatus(uid, FriendshipStatus.FRIENDS)
                    _message.value = "You are now friends!"
                },
                onFailure = { err ->
                    _message.value = err.localizedMessage ?: "Failed to accept request."
                }
            )
        }
    }

    private fun setStatus(uid: String, status: String) {
        _statuses.value = _statuses.value + (uid to FriendshipStatusResult(status, null))
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 350L
    }

    fun clearMessage() {
        _message.value = null
    }
}
