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

class CommunityViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {

    private val _posts = MutableStateFlow<List<SocialPost>>(emptyList())
    val posts: StateFlow<List<SocialPost>> = _posts.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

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

    fun loadPosts() {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null
            _loadFailed.value = false
            val res = repository.getPostsFeed()
            res.fold(
                onSuccess = { list ->
                    _posts.value = list
                },
                onFailure = { err ->
                    Log.e("CommunityViewModel", "Loading the feed failed.", err)
                    _loadFailed.value = true
                }
            )
            _loading.value = false
        }
    }

    fun createPost(content: String, destinationName: String, country: String, visibility: String) {
        if (content.isBlank() || destinationName.isBlank()) return
        viewModelScope.launch {
            _loading.value = true
            val post = SocialPost(
                content = content.trim(),
                destinationName = destinationName.trim(),
                country = country.trim(),
                visibility = visibility
            )
            val res = repository.createPost(post)
            res.fold(
                onSuccess = { loadPosts() },
                onFailure = { err ->
                    Log.e("CommunityViewModel", "Creating a post failed.", err)
                    _error.value = "Couldn't publish your post. Please check your internet connection and try again."
                    _loading.value = false
                }
            )
        }
    }

    fun likePost(postId: String, liked: Boolean) {
        viewModelScope.launch {
            val res = if (liked) repository.unlikePost(postId) else repository.likePost(postId)
            res.fold(
                onSuccess = { loadPosts() },
                onFailure = {}
            )
        }
    }
}
