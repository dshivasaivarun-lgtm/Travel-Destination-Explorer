package com.pes.travelexplorer.data.repository

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeedPagerTest {
    /** An item is its time; [stream] serves them the way a query does. */
    private class Items(val all: List<Int>, val offline: Boolean = false) : FeedStream<Int> {
        var at = 0
        var reads = 0
        var failNext = false
        override suspend fun next(limit: Int): FeedChunk<Int> {
            reads++
            if (failNext) {
                failNext = false
                error("offline")
            }
            val chunk = all.drop(at).take(limit)
            at += chunk.size
            return FeedChunk(chunk, end = chunk.size < limit, offline = offline)
        }
    }

    private fun pager(vararg streams: FeedStream<Int>, visible: suspend (List<Int>) -> List<Int> = { it }) =
        FeedPager(streams.toList(), { "$it" }, { it.toLong() }, visible)

    @Test
    fun mergesStreamsNewestFirstAcrossPagesWithoutRepeats() = runTest {
        // 8 and 5 are in both, like a friend's public review.
        val pager = pager(Items(listOf(9, 8, 5, 2)), Items(listOf(8, 7, 5, 4, 3, 1)))
        val pages = List(4) { pager.next(3) }
        assertEquals(listOf(listOf(9, 8, 7), listOf(5, 4, 3), listOf(2, 1), emptyList<Int>()), pages.map { it.items })
        assertTrue(pages[0].hasMore)
        assertFalse(pages[2].hasMore)
    }

    @Test
    fun readsOnlyWhatThePageNeeds() = runTest {
        val items = Items((100 downTo 1).toList())
        pager(items).next(20)
        assertEquals(20, items.at)
        assertEquals(1, items.reads)
    }

    @Test
    fun failedPageLosesNothingWhenRetried() = runTest {
        val first = Items(listOf(9, 6, 3))
        val second = Items(listOf(8, 7, 5, 4))
        val pager = pager(first, second)
        assertEquals(listOf(9, 8), pager.next(2).items)
        second.failNext = true
        assertTrue(runCatching { pager.next(4) }.isFailure)
        assertEquals(listOf(7, 6, 5, 4), pager.next(4).items)
    }

    @Test
    fun cancelledPageLosesNothing() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slow = Items(listOf(8, 6))
        val pager = pager(Items(listOf(9, 7)), { limit -> gate.await(); slow.next(limit) })
        val job = launch { pager.next(4) }
        runCurrent()
        job.cancelAndJoin()
        gate.complete(Unit)
        assertEquals(listOf(9, 8, 7, 6), pager.next(4).items)
    }

    @Test
    fun hiddenPeopleAreLeftOutAndThePageIsStillFilled() = runTest {
        val pager = pager(Items((10 downTo 1).toList())) { items -> items.filter { it % 2 == 0 } }
        assertEquals(listOf(10, 8, 6), pager.next(3).items)
        assertEquals(listOf(4, 2), pager.next(3).items)
    }

    @Test
    fun hidingEverythingDoesNotReadTheWholeCollection() = runTest {
        val items = Items((1000 downTo 1).toList())
        val page = pager(items) { emptyList() }.next(20)
        assertTrue(page.items.isEmpty())
        assertTrue(page.hasMore)
        assertTrue(items.at <= 80)
    }

    @Test
    fun failureToCheckBlockedPeopleFailsThePage() = runTest {
        assertTrue(runCatching { pager(Items(listOf(1))) { error("no block list") }.next(3) }.isFailure)
    }

    @Test
    fun savedCopyIsReportedAsOffline() = runTest {
        assertTrue(pager(Items(listOf(1), offline = true)).next(3).offline)
        assertFalse(pager(Items(listOf(1))).next(3).offline)
    }

    @Test
    fun noStreamsIsAnEmptyFeed() = runTest {
        assertEquals(FeedPage(emptyList<Int>(), hasMore = false), pager().next(3))
    }
}
