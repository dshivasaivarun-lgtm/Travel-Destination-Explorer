package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.ui.components.PostsLoadError
import android.util.Log
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Feed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.SocialPost
import com.pes.travelexplorer.data.repository.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FriendsActivityViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val _feed = MutableStateFlow<List<SocialPost>>(emptyList())
    val feed: StateFlow<List<SocialPost>> = _feed.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    init {
        loadFeed()
    }

    fun loadFeed() {
        viewModelScope.launch {
            _loading.value = true
            _loadFailed.value = false
            repository.getFriendsActivityFeed()
                .onSuccess { _feed.value = it }
                .onFailure {
                    Log.e("FriendsActivity", "Loading activity failed.", it)
                    _loadFailed.value = true
                }
            _loading.value = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsActivityScreen(
    viewModel: FriendsActivityViewModel = viewModel(),
    onBack: () -> Unit = {},
    onPostClick: (String) -> Unit = {}
) {
    val feed by viewModel.feed.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val loadFailed by viewModel.loadFailed.collectAsState()

    Scaffold(
        topBar = { ExploTopBar(title = "Friends' Activity", onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            if (loadFailed) item { PostsLoadError(onRetry = viewModel::loadFeed) }

            if (loadFailed && feed.isEmpty()) {
                // The error above says it all.
            } else if (loading && feed.isEmpty()) {
                item { ExploSkeletonList(rows = 3, rowHeight = 128.dp, description = "Loading activity") }
            } else if (feed.isEmpty()) {
                item {
                    ExploEmptyState(
                        icon = Icons.Default.Feed,
                        title = "No recent activity from friends.",
                        message = "Posts your friends share will appear here."
                    )
                }
            } else {
                items(feed, key = { it.postId }) { post ->
                    PostCard(post = post, onClick = { onPostClick(post.postId) })
                }
            }
        }
    }
}
