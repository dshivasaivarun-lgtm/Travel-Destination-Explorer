package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.model.SocialPost
import com.pes.travelexplorer.data.repository.FeedChunk
import com.pes.travelexplorer.data.repository.FeedPager
import com.pes.travelexplorer.data.repository.FeedScope
import com.pes.travelexplorer.data.repository.FeedSource
import com.pes.travelexplorer.data.repository.FeedStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val uids = MutableStateFlow<String?>("ann")

    private inner class Source : FeedSource {
        var posts = (100 downTo 1).map { SocialPost(postId = "p$it", createdAt = it.toLong(), visibility = "FRIENDS", likeCount = it % 7) }
        var reviews = listOf(DestinationReview(reviewId = "r1", createdAt = 1))
        val opened = mutableListOf<String>()
        var fail = false
        var offline = false
        override var relationships = 0
        var gate: CompletableDeferred<Unit>? = null

        private fun <T> pager(items: List<T>, id: (T) -> String, time: (T) -> Long): FeedPager<T> {
            var at = 0
            return FeedPager(listOf(FeedStream { limit ->
                gate?.await()
                if (fail) error("unavailable")
                val chunk = items.drop(at).take(limit)
                at += chunk.size
                FeedChunk(chunk, chunk.size < limit, offline)
            }), id, time)
        }

        override suspend fun openPosts(scope: FeedScope): Result<FeedPager<SocialPost>> {
            opened += "posts $scope ${uids.value}"
            return Result.success(pager(posts, { it.postId }, { it.createdAt }))
        }

        override suspend fun openReviews(scope: FeedScope): Result<FeedPager<DestinationReview>> {
            opened += "reviews $scope ${uids.value}"
            return Result.success(pager(reviews, { it.reviewId }, { it.createdAt }))
        }

        override suspend fun currentPost(id: String) = Result.success(posts.firstOrNull { it.postId == id })
        override suspend fun currentReview(id: String) = Result.success(reviews.firstOrNull { it.reviewId == id })
    }

    private val source = Source()
    private val posts = FeedSelection(FeedTab.Posts)
    private val reviews = FeedSelection(FeedTab.Reviews)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun test(body: suspend TestScope.(FeedViewModel) -> Unit) = runTest(dispatcher) {
        val model = FeedViewModel(source, uids)
        runCurrent()
        body(model)
    }

    @Test
    fun loadsTheFirstPageAndThenMoreOnRequest() = test { model ->
        assertTrue(model.posts.value.loading)
        model.select(posts)
        runCurrent()
        assertEquals(20, model.posts.value.items.size)
        assertTrue(model.posts.value.hasMore)
        repeat(4) { model.loadMore(); runCurrent() }
        assertEquals(100, model.posts.value.items.map { it.postId }.toSet().size)
        assertEquals("p100", model.posts.value.items.first().postId)
    }

    @Test
    fun switchingTabsKeepsBothListsWithoutReadingAgain() = test { model ->
        model.select(posts); runCurrent()
        model.loadMore(); runCurrent()
        model.select(reviews); runCurrent()
        assertEquals(listOf("r1"), model.reviews.value.items.map { it.reviewId })
        model.select(posts); runCurrent()
        assertEquals(40, model.posts.value.items.size)
        assertEquals(listOf("posts Everyone ann", "reviews Everyone ann"), source.opened)
    }

    @Test
    fun switchingTabsWhileLoadingStillLoadsBoth() = test { model ->
        source.gate = CompletableDeferred()
        model.select(posts); runCurrent()
        model.select(reviews); runCurrent()
        source.gate!!.complete(Unit); runCurrent()
        assertEquals(20, model.posts.value.items.size)
        assertEquals(1, model.reviews.value.items.size)
    }

    @Test
    fun aLateAnswerForAnotherScopeIsIgnored() = test { model ->
        source.gate = CompletableDeferred()
        model.select(posts); runCurrent()
        source.posts = listOf(SocialPost(postId = "mine"))
        model.select(posts.copy(scope = FeedScope.Mine)); runCurrent()
        source.gate!!.complete(Unit); runCurrent()
        assertEquals(listOf("mine"), model.posts.value.items.map { it.postId })
    }

    @Test
    fun popularRanksTheLatestFiftyByLikes() = test { model ->
        model.select(posts.copy(sort = FeedSort.Popular)); runCurrent()
        val likes = model.posts.value.items.map { it.likeCount }
        assertEquals(50, likes.size)
        assertEquals(likes.sortedDescending(), likes)
        assertFalse(model.posts.value.hasMore)
    }

    @Test
    fun emptyFeedIsNotAFailure() = test { model ->
        source.reviews = emptyList()
        model.select(reviews); runCurrent()
        assertEquals(FeedListState<DestinationReview>(), model.reviews.value)
    }

    @Test
    fun failureIsReportedAndRetryRecovers() = test { model ->
        source.fail = true
        model.select(posts); runCurrent()
        assertTrue(model.posts.value.failed)
        assertFalse(model.posts.value.loading)
        source.fail = false
        model.refresh(); runCurrent()
        assertFalse(model.posts.value.failed)
        assertEquals(20, model.posts.value.items.size)
    }

    @Test
    fun failedRefreshKeepsWhatIsOnScreen() = test { model ->
        model.select(posts); runCurrent()
        source.fail = true
        model.refresh()
        assertTrue(model.posts.value.refreshing)
        runCurrent()
        assertTrue(model.posts.value.failed)
        assertFalse(model.posts.value.refreshing)
        assertEquals(20, model.posts.value.items.size)
    }

    @Test
    fun failedNextPageCanBeRetried() = test { model ->
        model.select(posts); runCurrent()
        source.fail = true
        model.loadMore(); runCurrent()
        assertTrue(model.posts.value.moreFailed)
        source.fail = false
        model.loadMore(); runCurrent()
        assertEquals((100 downTo 61).map { "p$it" }, model.posts.value.items.map { it.postId })
        assertFalse(model.posts.value.moreFailed)
    }

    @Test
    fun offlineShowsSavedItemsButNeverAnEmptyFeed() = test { model ->
        source.offline = true
        model.select(posts); runCurrent()
        assertTrue(model.posts.value.offline)
        assertEquals(20, model.posts.value.items.size)
        source.reviews = emptyList()
        model.select(reviews); runCurrent()
        assertTrue(model.reviews.value.failed)
    }

    @Test
    fun comingBackFromADeletedPostRemovesOnlyIt() = test { model ->
        model.select(posts); runCurrent()
        model.loadMore(); runCurrent()
        model.opening(FeedTab.Posts, "p99")
        source.posts = source.posts.filter { it.postId != "p99" }
        model.returned(); runCurrent()
        assertEquals(39, model.posts.value.items.size)
        assertEquals(1, source.opened.size)
    }

    @Test
    fun comingBackShowsNewLikesAndLeavesTheFriendsViewWhenMadePublic() = test { model ->
        model.select(posts); runCurrent()
        model.select(posts.copy(scope = FeedScope.Friends)); runCurrent()
        model.opening(FeedTab.Posts, "p100")
        source.posts = source.posts.map { if (it.postId == "p100") it.copy(likeCount = 50, visibility = "PUBLIC") else it }
        model.returned(); runCurrent()
        assertTrue(model.posts.value.items.none { it.postId == "p100" })
        model.select(posts); runCurrent()
        assertEquals(50, model.posts.value.items.first().likeCount)
    }

    @Test
    fun comingBackFromElsewhereRefreshes() = test { model ->
        model.select(posts); runCurrent()
        source.posts = listOf(SocialPost(postId = "new")) + source.posts
        model.returned()
        assertFalse(model.posts.value.refreshing)
        runCurrent()
        assertEquals("new", model.posts.value.items.first().postId)
    }

    @Test
    fun comingBackFromElsewhereAlsoRenewsTheOtherTab() = test { model ->
        model.select(reviews); runCurrent()
        model.select(posts); runCurrent()
        source.reviews = listOf(DestinationReview(reviewId = "r2"))
        model.returned(); runCurrent()
        model.select(reviews); runCurrent()
        assertEquals(listOf("r2"), model.reviews.value.items.map { it.reviewId })
    }

    @Test
    fun blockingSomeoneEmptiesBothTabsAtOnceEvenAfterOpeningAnItem() = test { model ->
        model.select(reviews); runCurrent()
        model.select(posts); runCurrent()
        model.opening(FeedTab.Posts, "p100")
        source.relationships++
        source.fail = true
        model.returned(); runCurrent()
        assertTrue(model.posts.value.items.isEmpty())
        assertTrue(model.posts.value.failed)
        assertTrue(model.reviews.value.items.isEmpty())
    }

    @Test
    fun changingAccountEmptiesEverythingBeforeLoading() = test { model ->
        model.select(reviews); runCurrent()
        model.select(posts); runCurrent()
        source.gate = CompletableDeferred()
        uids.value = "bob"; runCurrent()
        assertTrue(model.posts.value.items.isEmpty())
        assertTrue(model.reviews.value.items.isEmpty())
        assertEquals("posts Everyone bob", source.opened.last())
    }

    @Test
    fun signingOutDropsAnAnswerThatIsStillOnItsWay() = test { model ->
        source.gate = CompletableDeferred()
        model.select(posts); runCurrent()
        uids.value = null; runCurrent()
        source.gate!!.complete(Unit); runCurrent()
        assertTrue(model.posts.value.items.isEmpty())
        assertEquals(null, model.uid.value)
        model.refresh(); model.loadMore(); runCurrent()
        assertEquals(1, source.opened.size)
    }

    @Test
    fun theAccountListenerEndsWithTheScreen() = runTest(dispatcher) {
        var ended = false
        val store = androidx.lifecycle.ViewModelStore()
        store.put("feed", FeedViewModel(source, uids.onCompletion { ended = true }))
        runCurrent()
        store.clear()
        runCurrent()
        assertTrue(ended)
    }
}
