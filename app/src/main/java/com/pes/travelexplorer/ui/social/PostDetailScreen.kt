package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.ui.components.PostsLoadError
import com.google.firebase.firestore.FirebaseFirestoreException
import android.util.Log
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.CommentsOn
import com.pes.travelexplorer.data.model.SocialPost
import com.pes.travelexplorer.data.repository.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PostDetailViewModel(
    private val repository: SocialRepository = SocialRepository(),
    private val postId: String
) : ViewModel() {
    private val _post = MutableStateFlow<SocialPost?>(null)
    val post: StateFlow<SocialPost?> = _post.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    val currentUid: String? get() = repository.currentUid

    init {
        loadPost()
    }

    fun changeAudience(visibility: String) {
        viewModelScope.launch {
            repository.updatePostVisibility(postId, visibility).fold(
                onSuccess = {
                    _post.value = _post.value?.copy(visibility = visibility)
                    _message.value = null
                },
                onFailure = { _message.value = "Could not change the audience. Please try again." }
            )
        }
    }

    fun deletePost(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deletePost(postId).fold(
                onSuccess = { onDeleted() },
                onFailure = { _message.value = "Could not delete the post. Please try again." }
            )
        }
    }

    fun loadPost() {
        viewModelScope.launch {
            _loading.value = true
            _loadFailed.value = false
            repository.getPost(postId)
                .onSuccess { _post.value = it }
                .onFailure { report(it) }
            _loading.value = false
        }
    }

    /** A refused read means the post is gone or private, which is shown as "not found". */
    private fun report(error: Throwable) {
        Log.e("PostDetail", "Loading the post failed.", error)
        val refused = (error as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        if (!refused) _loadFailed.value = true
    }

    fun likePost(liked: Boolean) {
        viewModelScope.launch {
            val res = if (liked) repository.unlikePost(postId) else repository.likePost(postId)
            res.onSuccess { loadPost() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailScreen(
    postId: String,
    onBack: () -> Unit = {}
) {
    val viewModel: PostDetailViewModel = viewModel(key = postId, factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PostDetailViewModel(postId = postId) as T
        }
    })

    val post by viewModel.post.collectAsState()
    val comments: CommentsViewModel = viewModel(key = "comments_$postId") { CommentsViewModel(CommentsOn.Post, postId) }
    val discussion by comments.state.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val loadFailed by viewModel.loadFailed.collectAsState()

    LaunchedEffect(post?.postId) { if (post != null) comments.load() }
    // The post shows its number of comments.
    LaunchedEffect(discussion.changes) { if (discussion.changes > 0) viewModel.loadPost() }

    val message by viewModel.message.collectAsState()
    var choosingAudience by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { ExploTopBar(title = "Post Discussion", onBack = onBack) },
        bottomBar = {
            if (post != null) {
                CommentInput(
                    draft = comments.draft,
                    onDraftChange = { comments.draft = it },
                    replyingTo = comments.replyingTo,
                    onCancelReply = { comments.reply(null) },
                    sending = discussion.sending,
                    onSend = comments::send
                )
            }
        }
    ) { padding ->
        if (loading && post == null) {
            ExploSkeletonList(
                modifier = Modifier.padding(padding).padding(Dimens.ScreenPadding),
                rows = 3,
                rowHeight = 96.dp,
                description = "Loading post"
            )
        } else if (post == null && loadFailed) {
            PostsLoadError(onRetry = viewModel::loadPost, modifier = Modifier.padding(padding))
        } else if (post == null) {
            ExploEmptyState(
                icon = Icons.Default.SearchOff,
                title = "Post not found.",
                message = "It may have been removed, or you may not have access to it.",
                actionLabel = "Try again",
                onAction = { viewModel.loadPost() },
                modifier = Modifier.padding(padding)
            )
        } else {
            val p = post!!
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
            ) {
                item {
                    PostCard(post = p)
                }

                message?.let { text -> item { SocialMessage(text, isError = true) } }

                if (p.authorUid == viewModel.currentUid) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                            OutlinedButton(onClick = { choosingAudience = true }) { Text("Change audience") }
                            TextButton(onClick = { confirmDelete = true }) {
                                Text("Delete post", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (loadFailed) item { PostsLoadError(onRetry = viewModel::loadPost) }

                commentItems(
                    on = CommentsOn.Post,
                    itemId = postId,
                    state = discussion,
                    currentUid = comments.currentUid,
                    onReply = comments::reply,
                    onDelete = comments::delete,
                    onRetry = { comments.load() }
                )
            }
        }
    }

    if (confirmDelete) {
        ExploConfirmDialog(
            title = "Delete post?",
            message = "Your post will be permanently removed.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                viewModel.deletePost(onBack)
            },
            onDismiss = { confirmDelete = false }
        )
    }

    val shown = post
    if (choosingAudience && shown != null) {
        AlertDialog(
            onDismissRequest = { choosingAudience = false },
            title = { Text("Who can see this post") },
            text = {
                AudienceChips(selected = shown.visibility) {
                    choosingAudience = false
                    if (it != shown.visibility) viewModel.changeAudience(it)
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosingAudience = false }) { Text("Cancel") } }
        )
    }
}
