package com.pes.travelexplorer.ui.social

import android.util.Log
import com.pes.travelexplorer.data.model.PostAudience
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.model.SocialPost
import com.pes.travelexplorer.data.repository.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Publishing posts. The lists are in [FeedViewModel]. */
class CommunityViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Audience the composer starts on; null until read. */
    private val _preselectedAudience = MutableStateFlow<String?>(null)
    val preselectedAudience: StateFlow<String?> = _preselectedAudience.asStateFlow()

    fun loadPreselectedAudience() {
        viewModelScope.launch {
            // If it cannot be read, start on the narrower shared audience.
            _preselectedAudience.value =
                repository.getPreselectedPostAudience().getOrDefault(PostAudience.FRIENDS)
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun createPost(content: String, destinationName: String, country: String, visibility: String, onPublished: () -> Unit) {
        if (content.isBlank() || destinationName.isBlank()) return
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            val post = SocialPost(
                content = content.trim(),
                destinationName = destinationName.trim(),
                country = country.trim(),
                visibility = visibility
            )
            repository.createPost(post).fold(
                onSuccess = { onPublished() },
                onFailure = { err ->
                    Log.e("CommunityViewModel", "Creating a post failed.", err)
                    _error.value = "Couldn't publish your post. Please check your internet connection and try again."
                }
            )
            _loading.value = false
        }
    }
}
