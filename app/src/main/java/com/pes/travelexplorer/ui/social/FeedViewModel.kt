package com.pes.travelexplorer.ui.social

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.model.PostAudience
import com.pes.travelexplorer.data.model.SocialPost
import com.pes.travelexplorer.data.repository.FeedPage
import com.pes.travelexplorer.data.repository.FeedPager
import com.pes.travelexplorer.data.repository.FeedScope
import com.pes.travelexplorer.data.repository.FeedSource
import com.pes.travelexplorer.data.repository.SocialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FeedTab { Posts, Reviews }

/** Popular ranks the most recent items by likes; Firestore has no index to rank everything. */
enum class FeedSort { Latest, Popular }

data class FeedSelection(
    val tab: FeedTab = FeedTab.Posts,
    val scope: FeedScope = FeedScope.Everyone,
    val sort: FeedSort = FeedSort.Latest
)

data class FeedListState<T>(
    val items: List<T> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = false,
    /** The first page could not be loaded; [items] may still show an earlier result. */
    val failed: Boolean = false,
    val moreFailed: Boolean = false,
    /** Showing saved items because the server did not answer. */
    val offline: Boolean = false
)

/**
 * The Posts and Reviews lists of the Feed. Each list is loaded page by page when it is first shown
 * and kept while the user switches tabs or filters. Changing account empties everything first.
 */
class FeedViewModel(
    private val source: FeedSource = SocialRepository(),
    uids: Flow<String?> = authUids()
) : ViewModel() {

    /** The signed-in account; null when signed out or browsing as a guest. */
    private val _uid = MutableStateFlow<String?>(null)
    val uid: StateFlow<String?> = _uid.asStateFlow()

    /** False until the sign-in state is known, so the sign-in message does not flash. */
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val postList = PagedList(
        viewModelScope, source::openPosts, source::currentPost, { it.postId }, { it.likeCount },
        fits = { post, scope -> scope != FeedScope.Friends || post.visibility == PostAudience.FRIENDS }
    )
    private val reviewList = PagedList(
        viewModelScope, source::openReviews, source::currentReview, { it.reviewId }, { it.likeCount }
    )
    val posts: StateFlow<FeedListState<SocialPost>> = postList.state
    val reviews: StateFlow<FeedListState<DestinationReview>> = reviewList.state

    private var shown: FeedSelection? = null
    private var opened: Pair<FeedTab, String>? = null
    private var relationships = source.relationships

    init {
        viewModelScope.launch {
            uids.distinctUntilChanged().collect { uid ->
                postList.clear()
                reviewList.clear()
                opened = null
                _uid.value = uid
                _ready.value = true
                shown?.let(::open)
            }
        }
    }

    /** The user picked another tab, scope or sort. */
    fun select(selection: FeedSelection) {
        if (selection == shown) return
        shown = selection
        open(selection)
    }

    /**
     * The Feed came back on screen. Coming back from an item re-reads only that item, which keeps
     * the scroll position; otherwise the feed is refreshed as before.
     */
    fun returned() {
        val item = opened
        opened = null
        val selection = shown ?: return
        if (relationships != source.relationships) {
            // Someone was unfriended or blocked: nothing of theirs may stay on screen.
            relationships = source.relationships
            postList.clear()
            reviewList.clear()
            open(selection)
            return
        }
        when (item?.first) {
            FeedTab.Posts -> postList.recheck(item.second)
            FeedTab.Reviews -> reviewList.recheck(item.second)
            null -> {
                // The tab that is not on screen is read again when it is next shown.
                if (selection.tab == FeedTab.Posts) reviewList.clear() else postList.clear()
                refresh(quiet = true)
            }
        }
    }

    fun opening(tab: FeedTab, id: String) {
        opened = tab to id
    }

    /** @param quiet no pull indicator, for refreshes the user did not ask for */
    fun refresh(quiet: Boolean = false) {
        if (_uid.value == null) return
        when (shown?.tab) {
            FeedTab.Posts -> postList.refresh(quiet)
            FeedTab.Reviews -> reviewList.refresh(quiet)
            null -> Unit
        }
    }

    fun loadMore() {
        when (shown?.tab) {
            FeedTab.Posts -> postList.loadMore()
            FeedTab.Reviews -> reviewList.loadMore()
            null -> Unit
        }
    }

    private fun open(selection: FeedSelection) {
        if (_uid.value == null) return
        when (selection.tab) {
            FeedTab.Posts -> postList.show(selection.scope, selection.sort)
            FeedTab.Reviews -> reviewList.show(selection.scope, selection.sort)
        }
    }
}

/** One tab's list. Only the newest request may change the state; starting one cancels the last. */
private class PagedList<T>(
    private val coroutines: CoroutineScope,
    private val open: suspend (FeedScope) -> Result<FeedPager<T>>,
    private val read: suspend (String) -> Result<T?>,
    private val id: (T) -> String,
    private val likes: (T) -> Int,
    private val fits: (T, FeedScope) -> Boolean = { _, _ -> true }
) {
    private data class Key(val scope: FeedScope, val sort: FeedSort)
    private class Loaded<T>(var items: FeedListState<T>, val pager: FeedPager<T>)

    val state: StateFlow<FeedListState<T>> get() = _state
    // Loading until the account is known, so "nothing here" does not flash.
    private val _state = MutableStateFlow(FeedListState<T>(loading = true))
    private val loaded = mutableMapOf<Key, Loaded<T>>()
    private var key: Key? = null
    private var job: Job? = null

    fun clear() {
        job?.cancel()
        loaded.clear()
        key = null
        _state.value = FeedListState(loading = true)
    }

    fun show(scope: FeedScope, sort: FeedSort) {
        val next = Key(scope, sort)
        val kept = loaded[next]
        if (next == key && (kept != null || job?.isActive == true)) return
        key = next
        job?.cancel()
        if (kept != null) _state.value = kept.items
        else {
            _state.value = FeedListState(loading = true)
            load(next)
        }
    }

    fun refresh(quiet: Boolean) {
        val current = key ?: return
        if (_state.value.loading || _state.value.refreshing) return
        job?.cancel()
        // The other scopes and sorts are now out of date too.
        loaded.keys.retainAll { it == current }
        _state.update {
            it.copy(loading = it.items.isEmpty(), refreshing = !quiet && it.items.isNotEmpty(), loadingMore = false, failed = false, moreFailed = false)
        }
        load(current)
    }

    private fun load(current: Key) {
        val popular = current.sort == FeedSort.Popular
        job = coroutines.launch {
            attempt {
                val pager = open(current.scope).getOrThrow()
                pager to pager.next(if (popular) POPULAR_SIZE else PAGE_SIZE)
            }.fold(
                onSuccess = { (pager, page) ->
                    val items = if (popular) page.items.sortedByDescending(likes) else page.items
                    // Nothing saved and no server: that is a failure, not an empty feed.
                    if (items.isEmpty() && page.offline) failed()
                    else keep(current, pager, FeedListState(items, hasMore = page.hasMore && !popular, offline = page.offline))
                },
                onFailure = {
                    logFailure("Loading the feed failed.", it)
                    failed()
                }
            )
        }
    }

    private fun failed() = _state.update { it.copy(loading = false, refreshing = false, failed = true) }

    private fun keep(current: Key, pager: FeedPager<T>, value: FeedListState<T>) {
        loaded[current] = Loaded(value, pager)
        _state.value = value
    }

    fun loadMore() {
        val current = key ?: return
        val pager = loaded[current]?.pager ?: return
        val before = _state.value
        if (!before.hasMore || job?.isActive == true) return
        _state.value = before.copy(loadingMore = true, moreFailed = false)
        job = coroutines.launch {
            attempt { pager.next(PAGE_SIZE) }.fold(
                onSuccess = { page: FeedPage<T> ->
                    val now = _state.value
                    keep(current, pager, now.copy(
                        items = now.items + page.items, hasMore = page.hasMore, loadingMore = false, offline = page.offline
                    ))
                },
                onFailure = {
                    logFailure("Loading more of the feed failed.", it)
                    _state.update { s -> s.copy(loadingMore = false, moreFailed = true) }
                }
            )
        }
    }

    /** Re-reads one item after its detail screen, where it may have been changed or deleted. */
    fun recheck(itemId: String) {
        if (_state.value.items.none { id(it) == itemId }) return
        coroutines.launch {
            val current = attempt { read(itemId).getOrThrow() }.getOrElse { return@launch }
            fun FeedListState<T>.updated(scope: FeedScope) = copy(items = items.mapNotNull {
                if (id(it) != itemId) it else current?.takeIf { item -> fits(item, scope) }
            })
            loaded.forEach { (key, value) -> value.items = value.items.updated(key.scope) }
            key?.let { shown -> _state.update { it.updated(shown.scope) } }
        }
    }

    private suspend fun <R> attempt(block: suspend () -> R): Result<R> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun logFailure(message: String, error: Throwable) {
        // Log is not available in unit tests.
        try { Log.e("Feed", message, error) } catch (_: RuntimeException) {}
    }

    private companion object {
        const val PAGE_SIZE = 20
        const val POPULAR_SIZE = 50
    }
}
