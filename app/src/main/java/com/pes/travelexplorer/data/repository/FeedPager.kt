package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.model.SocialPost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Whose content a feed shows. */
enum class FeedScope { Everyone, Friends, Mine }

/**
 * @param end nothing is left in the stream
 * @param offline the items came from the device because the server did not answer
 */
data class FeedChunk<T>(val items: List<T>, val end: Boolean, val offline: Boolean = false)

data class FeedPage<T>(val items: List<T>, val hasMore: Boolean, val offline: Boolean = false)

/** One Firestore query read piece by piece, newest first. */
fun interface FeedStream<T> {
    suspend fun next(limit: Int): FeedChunk<T>
}

/** Opens the feed's paged queries and re-reads single items. */
interface FeedSource {
    suspend fun openPosts(scope: FeedScope): Result<FeedPager<SocialPost>>
    suspend fun openReviews(scope: FeedScope): Result<FeedPager<DestinationReview>>

    /** Changes whenever the user unfriends or blocks someone, whose content must then disappear. */
    val relationships: Int

    /** The current version, or null when it is gone or no longer visible to this user. */
    suspend fun currentPost(id: String): Result<SocialPost?>
    suspend fun currentReview(id: String): Result<DestinationReview?>
}

/**
 * Merges several streams into one newest-first list without repeats. Several are needed because
 * the security rules only accept queries limited to public, own or friends' content.
 *
 * A failed page loses nothing: calling [next] again continues where it stopped.
 * Not safe for concurrent [next] calls.
 */
class FeedPager<T>(
    streams: List<FeedStream<T>>,
    private val id: (T) -> String,
    private val time: (T) -> Long,
    /** Removes items the user should not see, such as those of blocked people. */
    private val visible: suspend (List<T>) -> List<T> = { it }
) {
    private class Source<T>(val stream: FeedStream<T>) {
        val waiting = ArrayDeque<T>()
        var end = false
    }

    private val sources = streams.map { Source(it) }
    private val seen = HashSet<String>()
    private val merged = mutableListOf<T>()
    private val checked = mutableListOf<T>()
    private var offline = false

    suspend fun next(size: Int): FeedPage<T> {
        // If hiding people empties a page, look a little further, but not through everything.
        var rounds = 0
        while (checked.size < size && rounds++ < MAX_ROUNDS) {
            merge(size)
            if (merged.isEmpty()) break
            checked += visible(merged.toList())
            merged.clear()
        }
        val items = checked.toList()
        checked.clear()
        return FeedPage(items, hasMore = sources.any { !it.end || it.waiting.isNotEmpty() }, offline = offline)
    }

    private suspend fun merge(size: Int) {
        while (merged.size < size) {
            // The newest item is only known once every unfinished stream has shown its next one.
            fill(size)
            val newest = sources.filter { it.waiting.isNotEmpty() }.maxByOrNull { time(it.waiting.first()) } ?: return
            val item = newest.waiting.removeFirst()
            if (seen.add(id(item))) merged += item
        }
    }

    private suspend fun fill(size: Int) = coroutineScope {
        val results = sources.filter { it.waiting.isEmpty() && !it.end }.map { source ->
            async {
                try {
                    // A chunk can be empty without being the end when its documents are unreadable.
                    while (source.waiting.isEmpty() && !source.end) {
                        val chunk = source.stream.next(size)
                        source.waiting += chunk.items
                        source.end = chunk.end
                        if (chunk.offline) offline = true
                    }
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e
                }
            }
        }.awaitAll()
        // Reported after all have finished, so what the others loaded is kept for a retry.
        results.firstOrNull { it != null }?.let { throw it }
    }

    private companion object {
        const val MAX_ROUNDS = 3
    }
}
