package com.pes.travelexplorer.ui.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.model.UserProfile
import com.pes.travelexplorer.data.repository.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SocialFriendsViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {

    private val _searchResults = MutableStateFlow<List<UserProfile>>(emptyList())
    val searchResults: StateFlow<List<UserProfile>> = _searchResults.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun search(query: String) {
        if (query.isBlank()) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _loading.value = true
            val res = repository.searchUsers(query)
            res.fold(
                onSuccess = { list ->
                    _searchResults.value = list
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
                    _message.value = "Friend request sent to ${user.displayName}!"
                },
                onFailure = { err ->
                    _message.value = err.localizedMessage ?: "Failed to send request."
                }
            )
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
