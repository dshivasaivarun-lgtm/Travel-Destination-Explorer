package com.pes.travelexplorer.ui.social

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.model.CommentsOn
import com.pes.travelexplorer.data.model.PostComment
import com.pes.travelexplorer.data.repository.CommentSource
import com.pes.travelexplorer.data.repository.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CommentsState(
    val comments: List<PostComment> = emptyList(),
    val loading: Boolean = true,
    val failed: Boolean = false,
    val sending: Boolean = false,
    val message: String? = null,
    /** Goes up with every comment added or deleted, so the screen can renew the item's count. */
    val changes: Int = 0
)

/** The comments and replies of one post or review. */
class CommentsViewModel(
    val on: CommentsOn,
    val itemId: String,
    private val source: CommentSource = SocialRepository()
) : ViewModel() {
    private val _state = MutableStateFlow(CommentsState())
    val state: StateFlow<CommentsState> = _state.asStateFlow()

    val currentUid: String? get() = source.currentUid

    /** The text being written, kept until it has been sent. */
    var draft by mutableStateOf("")

    /** The comment the draft answers; null for a new comment. */
    var replyingTo by mutableStateOf<PostComment?>(null)
        private set

    private var since = 0L

    /** @param since comments older than this are from an earlier item with the same id */
    fun load(since: Long = this.since) {
        this.since = since
        viewModelScope.launch { read() }
    }

    fun reply(comment: PostComment?) {
        replyingTo = comment
    }

    fun send() {
        val text = draft
        val answered = replyingTo
        if (text.isBlank() || _state.value.sending) return
        _state.update { it.copy(sending = true, message = null) }
        viewModelScope.launch {
            source.addComment(on, itemId, text, answered).fold(
                onSuccess = {
                    // Anything typed while it was being sent is kept.
                    if (draft == text) draft = ""
                    if (replyingTo == answered) replyingTo = null
                    _state.update { it.copy(sending = false, changes = it.changes + 1) }
                    read()
                },
                onFailure = { error ->
                    logFailure("Sending a comment failed.", error)
                    val what = if (answered == null) "comment" else "reply"
                    _state.update { it.copy(sending = false, message = "Couldn't send your $what. Please try again.") }
                }
            )
        }
    }

    fun delete(commentId: String) {
        _state.update { it.copy(message = null) }
        viewModelScope.launch {
            source.deleteComment(on, itemId, commentId).fold(
                onSuccess = {
                    if (replyingTo?.commentId == commentId) replyingTo = null
                    _state.update { it.copy(changes = it.changes + 1) }
                    read()
                },
                onFailure = { error ->
                    logFailure("Deleting a comment failed.", error)
                    _state.update { it.copy(message = "Couldn't delete the comment. Please try again.") }
                }
            )
        }
    }

    private suspend fun read() {
        _state.update { it.copy(loading = true, failed = false) }
        source.getComments(on, itemId, since).fold(
            onSuccess = { list -> _state.update { it.copy(comments = list, loading = false) } },
            onFailure = { error ->
                logFailure("Loading comments failed.", error)
                _state.update { it.copy(loading = false, failed = true) }
            }
        )
    }

    private fun logFailure(message: String, error: Throwable) {
        // Log is not available in unit tests.
        try { Log.e("Comments", message, error) } catch (_: RuntimeException) {}
    }
}
