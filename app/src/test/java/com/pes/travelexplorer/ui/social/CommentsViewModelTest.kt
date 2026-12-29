package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.data.model.CommentsOn
import com.pes.travelexplorer.data.model.PostComment
import com.pes.travelexplorer.data.repository.CommentSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommentsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private class Source : CommentSource {
        override val currentUid = "ann"
        val stored = mutableListOf(PostComment(commentId = "c1", authorUid = "bob", createdAt = 100))
        val sinces = mutableListOf<Long>()
        var fail = false
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun getComments(on: CommentsOn, itemId: String, since: Long): Result<List<PostComment>> {
            assertEquals(CommentsOn.Review to "r1", on to itemId)
            sinces += since
            return if (fail) Result.failure(Exception("offline")) else Result.success(stored.toList())
        }

        override suspend fun addComment(on: CommentsOn, itemId: String, text: String, replyTo: PostComment?): Result<String> {
            gate?.await()
            if (fail) return Result.failure(Exception("offline"))
            stored += PostComment(
                commentId = "c${stored.size + 1}", authorUid = currentUid, text = text,
                parentId = replyTo?.commentId.orEmpty(), replyToId = replyTo?.commentId.orEmpty()
            )
            return Result.success(stored.last().commentId)
        }

        override suspend fun deleteComment(on: CommentsOn, itemId: String, commentId: String): Result<Unit> {
            if (fail) return Result.failure(Exception("offline"))
            stored.removeAll { it.commentId == commentId }
            return Result.success(Unit)
        }
    }

    private val source = Source()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun test(body: suspend TestScope.(CommentsViewModel) -> Unit) = runTest(dispatcher) {
        val model = CommentsViewModel(CommentsOn.Review, "r1", source)
        model.load(since = 50)
        runCurrent()
        body(model)
    }

    @Test
    fun aCommentIsSentAndShown() = test { model ->
        model.draft = "Lovely"
        model.send(); runCurrent()
        assertEquals("Lovely", model.state.value.comments.last().text)
        assertEquals("", model.state.value.comments.last().parentId)
        assertEquals("", model.draft)
        assertEquals(1, model.state.value.changes)
        assertEquals(listOf(50L, 50L), source.sinces)
    }

    @Test
    fun aReplyAnswersTheChosenComment() = test { model ->
        model.reply(model.state.value.comments.first())
        model.draft = "Thanks"
        model.send(); runCurrent()
        assertEquals("c1", model.state.value.comments.last().replyToId)
        assertNull(model.replyingTo)
    }

    @Test
    fun aFailedReplyKeepsTheTextAndCanBeSentAgain() = test { model ->
        model.reply(model.state.value.comments.first())
        model.draft = "Thanks"
        source.fail = true
        model.send(); runCurrent()
        assertEquals("Thanks", model.draft)
        assertNotNull(model.replyingTo)
        assertEquals("Couldn't send your reply. Please try again.", model.state.value.message)
        assertFalse(model.state.value.sending)
        source.fail = false
        model.send(); runCurrent()
        assertNull(model.state.value.message)
        assertEquals(2, model.state.value.comments.size)
    }

    @Test
    fun tappingSendTwiceSendsOnce() = test { model ->
        source.gate = CompletableDeferred()
        model.draft = "Hi"
        model.send(); runCurrent()
        model.send(); runCurrent()
        source.gate!!.complete(Unit); runCurrent()
        assertEquals(2, source.stored.size)
    }

    @Test
    fun blankTextIsNotSent() = test { model ->
        model.draft = "  "
        model.send(); runCurrent()
        assertEquals(1, source.stored.size)
    }

    @Test
    fun deletingTheCommentBeingAnsweredEndsTheReply() = test { model ->
        model.reply(model.state.value.comments.first())
        model.delete("c1"); runCurrent()
        assertTrue(model.state.value.comments.isEmpty())
        assertNull(model.replyingTo)
        assertEquals(1, model.state.value.changes)
    }

    @Test
    fun aFailedLoadIsReportedAndKeepsWhatIsShown() = test { model ->
        source.fail = true
        model.load(); runCurrent()
        assertTrue(model.state.value.failed)
        assertFalse(model.state.value.loading)
        assertEquals(1, model.state.value.comments.size)
        source.fail = false
        model.load(); runCurrent()
        assertFalse(model.state.value.failed)
    }
}
