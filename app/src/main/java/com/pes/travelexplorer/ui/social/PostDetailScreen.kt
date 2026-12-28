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
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.PostComment
import com.pes.travelexplorer.data.model.SocialPost
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploCard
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

    private val _comments = MutableStateFlow<List<PostComment>>(emptyList())
    val comments: StateFlow<List<PostComment>> = _comments.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    val currentUid: String? get() = repository.currentUid

    init {
        loadPostAndComments()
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

    fun loadPostAndComments() {
        viewModelScope.launch {
            _loading.value = true
            _loadFailed.value = false
            repository.getPost(postId)
                .onSuccess { _post.value = it }
                .onFailure { report(it) }
            repository.getPostComments(postId)
                .onSuccess { _comments.value = it }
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

    fun addComment(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.addComment(postId, text).onSuccess {
                loadPostAndComments()
            }
        }
    }

    fun likePost(liked: Boolean) {
        viewModelScope.launch {
            val res = if (liked) repository.unlikePost(postId) else repository.likePost(postId)
            res.onSuccess { loadPostAndComments() }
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
    val comments by viewModel.comments.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val loadFailed by viewModel.loadFailed.collectAsState()

    var commentText by remember { mutableStateOf("") }
    val message by viewModel.message.collectAsState()
    var choosingAudience by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { ExploTopBar(title = "Post Discussion", onBack = onBack) },
        bottomBar = {
            if (post != null) {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.SpaceMd),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
                    ) {
                        val send = {
                            if (commentText.isNotBlank()) {
                                viewModel.addComment(commentText)
                                commentText = ""
                            }
                        }
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            placeholder = { Text("Write a comment...") },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.extraLarge,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { send() })
                        )
                        FilledIconButton(onClick = { send() }, enabled = commentText.isNotBlank()) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                        }
                    }
                }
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
            PostsLoadError(onRetry = viewModel::loadPostAndComments, modifier = Modifier.padding(padding))
        } else if (post == null) {
            ExploEmptyState(
                icon = Icons.Default.SearchOff,
                title = "Post not found.",
                message = "It may have been removed, or you may not have access to it.",
                actionLabel = "Try again",
                onAction = { viewModel.loadPostAndComments() },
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

                if (loadFailed) item { PostsLoadError(onRetry = viewModel::loadPostAndComments) }

                item {
                    Text("Comments (${comments.size})", style = MaterialTheme.typography.titleMedium)
                }

                if (comments.isEmpty()) {
                    item {
                        Text("No comments yet. Start the conversation!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(comments, key = { it.commentId }) { comment ->
                        ExploCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .padding(Dimens.SpaceMd)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                            ) {
                                ExploAvatar(emoji = comment.authorAvatarEmoji, size = 32.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                                    Text(comment.authorName.ifBlank { "Traveler" }, style = MaterialTheme.typography.titleSmall)
                                    Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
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
