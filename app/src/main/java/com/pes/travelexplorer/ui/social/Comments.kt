package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pes.travelexplorer.data.model.CommentsOn
import com.pes.travelexplorer.data.model.PostComment
import com.pes.travelexplorer.data.model.commentThreads
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.theme.Dimens
import kotlinx.coroutines.launch

/** The comments of a post or review, each followed by its replies. */
fun LazyListScope.commentItems(
    on: CommentsOn,
    itemId: String,
    state: CommentsState,
    currentUid: String?,
    onReply: (PostComment) -> Unit,
    onDelete: (commentId: String) -> Unit,
    onRetry: () -> Unit
) {
    item(key = "comments_title") {
        Text("Comments (${state.comments.size})", style = MaterialTheme.typography.titleMedium)
    }
    state.message?.let { text -> item(key = "comments_message") { SocialMessage(text, isError = true) } }
    if (state.failed) {
        item(key = "comments_failed") {
            ExploErrorState(
                title = "Couldn't load comments.",
                message = "Please check your internet connection and try again.",
                onRetry = onRetry
            )
        }
    }
    if (state.comments.isEmpty()) {
        when {
            state.failed -> Unit
            state.loading -> item(key = "comments_loading") { ExploSkeletonList(rows = 2, description = "Loading comments") }
            else -> item(key = "comments_empty") {
                Text(
                    "No comments yet. Start the conversation!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val byId = state.comments.associateBy { it.commentId }
    commentThreads(state.comments).forEach { thread ->
        item(key = thread.id) {
            val first = thread.first
            if (first != null) {
                CommentCard(on, itemId, first, currentUid, onReply = { onReply(first) }, onDelete = { onDelete(first.commentId) })
            } else {
                Text(
                    "This comment is no longer available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        thread.replies.forEach { reply ->
            item(key = reply.commentId) {
                CommentCard(
                    on, itemId, reply, currentUid,
                    modifier = Modifier.padding(start = 32.dp),
                    // Below the comment it answers, a reply needs no name.
                    answers = byId[reply.replyToId]?.takeIf { reply.replyToId != thread.id }?.shownName(),
                    onReply = { onReply(reply) },
                    onDelete = { onDelete(reply.commentId) }
                )
            }
        }
    }
}

private fun PostComment.shownName() = authorName.ifBlank { "Traveler" }

/** @param answers name of the person a reply is addressed to, if it has to be shown */
@Composable
private fun CommentCard(
    on: CommentsOn,
    itemId: String,
    comment: PostComment,
    currentUid: String?,
    modifier: Modifier = Modifier,
    answers: String? = null,
    onReply: () -> Unit,
    onDelete: () -> Unit
) {
    var confirming by rememberSaveable(comment.commentId) { mutableStateOf(false) }
    ExploCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(Dimens.SpaceMd).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            ExploAvatar(emoji = comment.authorAvatarEmoji, size = 32.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Text(comment.shownName(), style = MaterialTheme.typography.titleSmall)
                if (answers != null) {
                    Text(
                        "Replying to $answers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CommentLikeButton(on, itemId, comment.commentId, Modifier.weight(1f, fill = false))
                    TextButton(onClick = onReply) { Text("Reply") }
                }
            }
            if (comment.authorUid == currentUid) {
                IconButton(onClick = { confirming = true }) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = if (comment.parentId.isBlank()) "Delete comment" else "Delete reply",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (confirming) {
        val what = if (comment.parentId.isBlank()) "comment" else "reply"
        ExploConfirmDialog(
            title = "Delete $what?",
            message = "Your $what will be permanently removed.",
            confirmLabel = "Delete",
            onConfirm = {
                confirming = false
                onDelete()
            },
            onDismiss = { confirming = false }
        )
    }
}

/** Where comments and replies are written. Stays above the keyboard. */
@Composable
fun CommentInput(
    draft: String,
    onDraftChange: (String) -> Unit,
    replyingTo: PostComment?,
    onCancelReply: () -> Unit,
    sending: Boolean,
    onSend: () -> Unit
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(replyingTo?.commentId) { if (replyingTo != null) focus.requestFocus() }

    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Dimens.SpaceMd)) {
            if (replyingTo != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Replying to ${replyingTo.shownName()}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = onCancelReply) { Icon(Icons.Default.Close, contentDescription = "Cancel reply") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    placeholder = { Text(if (replyingTo == null) "Write a comment..." else "Write a reply...") },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    shape = MaterialTheme.shapes.extraLarge,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() })
                )
                FilledIconButton(onClick = onSend, enabled = draft.isNotBlank() && !sending) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
private fun CommentLikeButton(on: CommentsOn, itemId: String, commentId: String, modifier: Modifier = Modifier) {
    val repository = remember { SocialRepository() }
    val scope = rememberCoroutineScope()
    // Null until read.
    var likes by remember(commentId) { mutableStateOf<Pair<Int, Boolean>?>(null) }
    var busy by remember(commentId) { mutableStateOf(false) }
    var failed by remember(commentId) { mutableStateOf(false) }

    LaunchedEffect(commentId) { likes = repository.getCommentLikes(on, itemId, commentId).getOrNull() }

    val count = likes?.first ?: 0
    val liked = likes?.second == true
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            enabled = !busy,
            onClick = {
                busy = true
                failed = false
                scope.launch {
                    val result = repository.setCommentLike(on, itemId, commentId, !liked)
                    // Read back, so the count includes other people's likes too.
                    val latest = repository.getCommentLikes(on, itemId, commentId).getOrNull()
                    if (latest != null) likes = latest
                    failed = result.isFailure
                    busy = false
                }
            }
        ) {
            Icon(
                imageVector = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (liked) "Unlike comment" else "Like comment",
                tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (count > 0) {
            Text("$count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (failed) {
            Text("  Couldn't update the like", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
