package com.pes.travelexplorer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommentThreadsTest {
    private fun c(id: String, at: Long, parent: String = "", replyTo: String = parent) =
        PostComment(commentId = id, createdAt = at, parentId = parent, replyToId = replyTo)

    @Test
    fun repliesFollowTheirCommentOldestFirst() {
        val threads = commentThreads(
            listOf(c("a", 1), c("b", 2), c("a2", 5, "a", "a1"), c("a1", 3, "a"), c("b1", 4, "b"))
        )
        assertEquals(listOf("a", "b"), threads.map { it.first?.commentId })
        assertEquals(listOf(listOf("a1", "a2"), listOf("b1")), threads.map { t -> t.replies.map { it.commentId } })
    }

    @Test
    fun repliesStayWhenTheirCommentIsGone() {
        val thread = commentThreads(listOf(c("a1", 3, "a"), c("a2", 4, "a", "a1"))).single()
        assertNull(thread.first)
        assertEquals("a", thread.id)
        assertEquals(listOf("a1", "a2"), thread.replies.map { it.commentId })
    }

    @Test
    fun commentsFromBeforeRepliesExistedAreEachTheirOwnThread() {
        assertEquals(listOf(0, 0), commentThreads(listOf(c("a", 1), c("b", 2))).map { it.replies.size })
    }
}
