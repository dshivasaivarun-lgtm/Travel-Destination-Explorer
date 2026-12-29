package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.model.CommentsOn
import com.pes.travelexplorer.data.model.PostComment

/** Comments and replies on a post or a review. */
interface CommentSource {
    val currentUid: String?

    /** Oldest first, without people the user blocked. @param since leaves out anything older */
    suspend fun getComments(on: CommentsOn, itemId: String, since: Long = 0): Result<List<PostComment>>

    /** @param replyTo the comment or reply being answered */
    suspend fun addComment(on: CommentsOn, itemId: String, text: String, replyTo: PostComment? = null): Result<String>

    suspend fun deleteComment(on: CommentsOn, itemId: String, commentId: String): Result<Unit>
}
