package com.pes.travelexplorer.data.repository

import com.google.firebase.firestore.AggregateSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.Flow
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import com.pes.travelexplorer.data.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Firestore operations for the social features.
 *
 * Privacy model (enforced by firestore.rules; the code only asks for data the rules allow):
 * - Full profiles: owner, accepted friends, or PUBLIC accounts.
 * - Strangers see a private account only through searchIndex (display name, username, emoji).
 * - Reviews: readable if PUBLIC (and the author's account is PUBLIC), or by the author and friends.
 * - Posts: PUBLIC, FRIENDS (friends only), or PRIVATE (author only), chosen per post and
 *   independent of the account's profile visibility.
 * - Queries are always shaped so each returned document is one the rules allow;
 *   no code filters a broader download on the client.
 * Blocked users are hidden on the client as a display filter. Blocking is enforced on writes by the rules.
 */
@Suppress("unused")
class SocialRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : NotificationSource, FeedSource, CommentSource {
    override val currentUid: String?
        get() = try { auth.currentUser?.uid } catch (_: Exception) { null }

    // ---- SEARCH INDEX ----

    /**
     * Writes the public search entry for [profile]. Never writes private fields.
     * Partial-match keys (publicNameKey / publicUsernameKey) exist only for PUBLIC accounts,
     * so a PRIVATE account can only be found by exact username.
     * Returns false if the entry could not be written.
     */
    private suspend fun syncSearchIndex(profile: UserProfile): Boolean {
        val uid = profile.uid
        if (uid.isBlank() || profile.username.isBlank()) return true
        return try {
            val name = profile.displayName.trim()
            val username = profile.username.trim()
            val data = mutableMapOf<String, Any>(
                "uid" to uid,
                "displayName" to name,
                "username" to username,
                "avatarEmoji" to profile.safeAvatarEmoji(),
                "updatedAt" to System.currentTimeMillis(),
                // Legacy keys that must not remain in the index.
                "visitedCount" to FieldValue.delete(),
                "displayNameLowercase" to FieldValue.delete(),
                "usernameLowercase" to FieldValue.delete()
            )
            if (profile.visibility == ProfileVisibility.PUBLIC) {
                data["publicNameKey"] = name.lowercase()
                data["publicUsernameKey"] = username.lowercase()
            } else {
                data["publicNameKey"] = FieldValue.delete()
                data["publicUsernameKey"] = FieldValue.delete()
            }
            firestore.collection("searchIndex").document(uid).set(data, SetOptions.merge()).await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logW("Search index update failed for $uid; search results may be stale.", e)
            false
        }
    }

    // ---- PROFILE ----

    suspend fun getProfile(uid: String): Result<UserProfile?> = withContext(Dispatchers.IO) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return@withContext Result.success(null)
        try {
            val doc = withTransientRetry { firestore.collection("users").document(cleanUid).get().await() }
            if (!doc.exists()) return@withContext Result.success(null)
            val base = doc.toObject(UserProfile::class.java) ?: UserProfile(uid = cleanUid)
            // A profile without an explicit visibility is treated as PRIVATE, matching the rules.
            Result.success(
                base.copy(
                    uid = cleanUid,
                    visibility = doc.getString("visibility") ?: ProfileVisibility.PRIVATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isPermissionDenied(e)) {
                // Private account seen by a non-friend: only the public index entry is readable.
                return@withContext try {
                    Result.success(searchEntry(cleanUid))
                } catch (inner: CancellationException) {
                    throw inner
                } catch (_: Exception) {
                    Result.failure(e)
                }
            }
            Result.failure(e)
        }
    }

    /**
     * Whether the signed-in account has a profile, or null when that cannot be checked (offline).
     * An account has none when registration was interrupted before the profile step.
     */
    suspend fun hasOwnProfile(): Boolean? = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext null
        try {
            firestore.collection("users").document(uid)
                .get(com.google.firebase.firestore.Source.SERVER).await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logW("Could not check for a profile.", e)
            null
        }
    }

    /** The rules refuse edits to a profile that was never created; say so instead of "permission denied". */
    private suspend fun profileSaveError(e: Exception): Exception =
        if (isPermissionDenied(e) && hasOwnProfile() == false) {
            Exception("Your profile isn't set up yet. Close and reopen the app to finish creating it.")
        } else e

    suspend fun reserveUsernameAndCreateProfile(
        displayName: String,
        username: String,
        bio: String = "",
        homeCity: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        val cleanUsername = username.trim().removePrefix("@")
        val usernameLower = cleanUsername.lowercase()
        if (!isValidUsername(cleanUsername)) {
            return@withContext Result.failure(Exception("Username must be 3-20 characters and contain only letters, numbers, and underscores."))
        }

        try {
            val profile = UserProfile(
                uid = uid,
                displayName = displayName.trim().ifBlank { "Traveler" },
                username = cleanUsername,
                usernameLowercase = usernameLower,
                bio = bio.trim(),
                homeCity = homeCity.trim(),
                visibility = ProfileVisibility.PUBLIC
            )
            firestore.runTransaction { transaction ->
                val usernameDocRef = firestore.collection("usernames").document(usernameLower)
                val snapshot = transaction.get(usernameDocRef)
                if (snapshot.exists() && snapshot.getString("uid") != uid) {
                    throw IllegalStateException("Username '$cleanUsername' is already taken.")
                }
                if (!snapshot.exists()) {
                    transaction.set(usernameDocRef, mapOf("uid" to uid, "createdAt" to System.currentTimeMillis()))
                }
                transaction.set(firestore.collection("users").document(uid), profile)
            }.await()

            syncSearchIndex(profile)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Updates profile fields. Username changes go through [changeUsername]; profile visibility
     * is changed only by [updatePrivacySettings].
     */
    suspend fun updateProfile(
        displayName: String,
        bio: String = "",
        homeCity: String = "",
        travelInterests: List<String> = emptyList(),
        travelStyle: String = "",
        profileImageUrl: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (displayName.isBlank()) return@withContext Result.failure(Exception("Display name cannot be empty."))
        if (bio.length > 150) return@withContext Result.failure(Exception("Bio must be 150 characters or fewer."))

        try {
            val updates = mapOf<String, Any>(
                "uid" to uid,
                "displayName" to displayName.trim(),
                "bio" to bio.trim(),
                "homeCity" to homeCity.trim(),
                "travelInterests" to travelInterests,
                "travelStyle" to travelStyle.trim(),
                "profileImageUrl" to profileImageUrl,
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection("users").document(uid).set(updates, SetOptions.merge()).await()
            refreshOwnPublicState(uid)

            auth.currentUser?.let { user ->
                try {
                    val req = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(displayName.trim())
                        .build()
                    user.updateProfile(req).await()
                } catch (_: Exception) {}
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(profileSaveError(e))
        }
    }

    suspend fun updateAvatarEmoji(avatarEmoji: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        val emoji = avatarEmoji.ifBlank { "🌍" }
        try {
            val updates = mapOf(
                "avatarEmoji" to emoji,
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection("users").document(uid).set(updates, SetOptions.merge()).await()
            refreshOwnPublicState(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(profileSaveError(e))
        }
    }

    /**
     * Moves the username to [newUsername]: reserve the new name, update the profile
     * (the rules allow this only onto a name the user has reserved), then release the old name.
     */
    suspend fun changeUsername(newUsername: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        val trimmed = newUsername.trim()
        if (!isValidUsername(trimmed)) {
            return@withContext Result.failure(
                Exception("Username must be 3-20 characters and contain only letters, numbers, and underscores.")
            )
        }
        val newLower = trimmed.lowercase()
        try {
            val userRef = firestore.collection("users").document(uid)
            val oldLower = userRef.get().await().getString("usernameLowercase").orEmpty()

            val newRef = firestore.collection("usernames").document(newLower)
            val newSnap = newRef.get().await()
            if (newSnap.exists() && newSnap.getString("uid") != uid) {
                throw IllegalStateException("Username '$trimmed' is already taken.")
            }
            val reservedNow = !newSnap.exists()
            if (reservedNow) {
                newRef.set(mapOf("uid" to uid, "createdAt" to System.currentTimeMillis())).await()
            }

            try {
                userRef.update(
                    mapOf(
                        "username" to trimmed,
                        "usernameLowercase" to newLower,
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
            } catch (e: Exception) {
                if (reservedNow) runCatching { newRef.delete().await() }
                throw e
            }

            if (oldLower.isNotBlank() && oldLower != newLower) {
                runCatching { firestore.collection("usernames").document(oldLower).delete().await() }
            }
            refreshOwnPublicState(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Find People search. Exact username matches any account; partial matches (username or
     * display name, case-insensitive prefix) return PUBLIC accounts only. Never downloads the index.
     */
    suspend fun searchUsers(queryStr: String): Result<List<UserProfile>> = withContext(Dispatchers.IO) {
        val cleanQuery = queryStr.lowercase().trim().removePrefix("@")
        if (cleanQuery.isBlank()) return@withContext Result.success(emptyList())

        try {
            val me = currentUid
            val found = LinkedHashMap<String, UserProfile>()

            // 1. Exact username (any visibility).
            readOrNull(firestore.collection("usernames").document(cleanQuery))
                ?.getString("uid")
                ?.takeIf { it != me }
                ?.let { exactUid -> searchEntry(exactUid)?.let { found[exactUid] = it } }

            // 2. Partial match, PUBLIC accounts only (PRIVATE accounts have no partial keys).
            val end = cleanQuery + "\uf8ff"
            val byUsername = firestore.collection("searchIndex")
                .whereGreaterThanOrEqualTo("publicUsernameKey", cleanQuery)
                .whereLessThan("publicUsernameKey", end)
                .limit(SEARCH_LIMIT)
                .get().await()
            val byName = firestore.collection("searchIndex")
                .whereGreaterThanOrEqualTo("publicNameKey", cleanQuery)
                .whereLessThan("publicNameKey", end)
                .limit(SEARCH_LIMIT)
                .get().await()
            (byUsername.documents + byName.documents).forEach { doc ->
                if (doc.id != me && !found.containsKey(doc.id)) found[doc.id] = doc.toIndexProfile()
            }

            // Hide people either side has blocked.
            val blocked = blockedIds(me)
            val visible = found.values.filter { profile ->
                profile.uid !in blocked && !isBlockedBy(profile.uid, me)
            }
            Result.success(visible.take(SEARCH_LIMIT.toInt() * 2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- USER CONTENT ----

    suspend fun getUserPosts(uid: String): Result<List<SocialPost>> = withContext(Dispatchers.IO) {
        val target = uid.trim()
        if (target.isBlank()) return@withContext Result.success(emptyList())
        try {
            val me = currentUid
            val base = firestore.collection("posts").whereEqualTo("authorUid", target)
            val query = when {
                target == me -> base
                else -> base.whereIn(
                    "visibility",
                    PostAudience.listable(isOwnPosts = false, isFriend = isFriendOf(target)).orEmpty()
                )
            }
            val posts = query
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
                .toPosts()
            if (posts.isEmpty()) requireServer()
            Result.success(posts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Reviews by [uid]. For the signed-in user this also backfills the visibility field on
     * their reviews (legacy reviews are private to others until then).
     */
    suspend fun getUserReviews(uid: String): Result<List<DestinationReview>> = withContext(Dispatchers.IO) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return@withContext Result.success(emptyList())
        try {
            if (cleanUid == currentUid) {
                val visibility = getProfile(cleanUid).getOrNull()?.visibility ?: ProfileVisibility.PRIVATE
                val reviews = syncOwnReviewVisibility(cleanUid, visibility)
                return@withContext Result.success(reviews.sortedByDescending { it.createdAt })
            }
            // Someone else's reviews: only what the rules allow this viewer to read.
            val base = firestore.collection("reviews").whereEqualTo("authorUid", cleanUid)
            val query = if (isFriendOf(cleanUid)) base
            else base.whereEqualTo("authorVisibility", ProfileVisibility.PUBLIC)
            Result.success(query.get().await().toReviews().sortedByDescending { it.createdAt })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Reviews of one destination that the viewer may read: public, own, and friends'. */
    suspend fun getDestinationReviews(entityId: String): Result<List<DestinationReview>> = withContext(Dispatchers.IO) {
        val cleanId = entityId.trim()
        if (cleanId.isBlank()) return@withContext Result.success(emptyList())
        try {
            val me = currentUid
            val byDestination = firestore.collection("reviews").whereEqualTo("destinationId", cleanId)
            val results = mutableListOf<List<DestinationReview>>()

            results += byDestination
                .whereEqualTo("authorVisibility", ProfileVisibility.PUBLIC)
                .get().await().toReviews()

            if (me != null) {
                results += byDestination.whereEqualTo("authorUid", me).get().await().toReviews()
                getFriendUids(me).chunked(WHERE_IN_LIMIT).forEach { chunk ->
                    results += byDestination.whereIn("authorUid", chunk).get().await().toReviews()
                }
            }

            val blocked = blockedIds(me)
            val merged = results.flatten()
                .filter { it.authorUid !in blocked }
                .distinctBy { it.reviewId }
                .sortedByDescending { it.createdAt }
            Result.success(merged)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCommunityReviewsFeed(): Result<List<DestinationReview>> = withContext(Dispatchers.IO) {
        try {
            val me = currentUid
            val results = mutableListOf<List<DestinationReview>>()

            results += firestore.collection("reviews")
                .whereEqualTo("authorVisibility", ProfileVisibility.PUBLIC)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(FEED_LIMIT)
                .get().await().toReviews()

            if (me != null) {
                getFriendUids(me).chunked(WHERE_IN_LIMIT).forEach { chunk ->
                    results += firestore.collection("reviews")
                        .whereIn("authorUid", chunk)
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(FEED_LIMIT)
                        .get().await().toReviews()
                }
            }

            val blocked = blockedIds(me)
            Result.success(
                results.flatten()
                    .filter { it.authorUid !in blocked }
                    .distinctBy { it.reviewId }
                    .sortedByDescending { it.createdAt }
                    .take(FEED_LIMIT.toInt())
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPost(postId: String): Result<SocialPost?> = withContext(Dispatchers.IO) {
        try {
            val doc = firestore.collection("posts").document(postId).get().await()
            Result.success(doc.toObject(SocialPost::class.java)?.copy(postId = doc.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun commented(on: CommentsOn, itemId: String) = firestore.collection(on.collection).document(itemId)

    override suspend fun getComments(on: CommentsOn, itemId: String, since: Long): Result<List<PostComment>> = withContext(Dispatchers.IO) {
        try {
            val snapshot = commented(on, itemId)
                .collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .startAt(since)
                .limit(COMMENT_LIMIT)
                .get()
                .await()
            if (snapshot.isEmpty) requireServer()
            val blocked = blockedIds(currentUid)
            Result.success(snapshot.toObjects(PostComment::class.java).filter { it.authorUid !in blocked })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Deletes the signed-in user's own comment or reply and lowers the item's count with it. */
    override suspend fun deleteComment(on: CommentsOn, itemId: String, commentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val itemRef = commented(on, itemId)
            val commentRef = itemRef.collection("comments").document(commentId)
            firestore.runTransaction { transaction ->
                val count = transaction.get(itemRef).getLong("commentCount") ?: 0
                transaction.delete(commentRef)
                transaction.update(itemRef, mapOf("commentCount" to maxOf(0, count - 1), "lastDeletedCommentId" to commentId))
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logW("Deleting a comment failed.", e)
            Result.failure(e)
        }
    }

    private fun commentLikes(on: CommentsOn, itemId: String, commentId: String) =
        commented(on, itemId).collection("comments").document(commentId).collection("likes")

    /** How many people like a comment, and whether the signed-in user is one of them. */
    suspend fun getCommentLikes(on: CommentsOn, itemId: String, commentId: String): Result<Pair<Int, Boolean>> = withContext(Dispatchers.IO) {
        try {
            val likes = commentLikes(on, itemId, commentId)
            val count = likes.count().get(AggregateSource.SERVER).await().count.toInt()
            val mine = currentUid?.let { likes.document(it).get().await().exists() } == true
            Result.success(count to mine)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setCommentLike(on: CommentsOn, itemId: String, commentId: String, like: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val ref = commentLikes(on, itemId, commentId).document(uid)
            if (like) ref.set(mapOf("uid" to uid, "createdAt" to System.currentTimeMillis())).await()
            else ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logW("Liking a comment failed.", e)
            Result.failure(e)
        }
    }

    override suspend fun addComment(on: CommentsOn, itemId: String, text: String, replyTo: PostComment?): Result<String> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        val trimmed = text.trim()
        if (trimmed.isBlank()) return@withContext Result.failure(Exception("Comment cannot be empty"))

        try {
            val itemRef = commented(on, itemId)
            val commentRef = itemRef.collection("comments").document()
            val authorProfile = getProfile(uid).getOrNull()

            val comment = buildMap<String, Any> {
                put("commentId", commentRef.id)
                put("authorUid", uid)
                put("authorName", authorProfile?.displayName ?: "Traveler")
                put("authorUsername", authorProfile?.username ?: "")
                put("authorAvatarEmoji", authorProfile?.safeAvatarEmoji() ?: "🌍")
                put("text", trimmed)
                put("createdAt", System.currentTimeMillis())
                // Only replies carry these; the rules refuse them empty.
                if (replyTo != null) {
                    put("parentId", replyTo.parentId.ifBlank { replyTo.commentId })
                    put("replyToId", replyTo.commentId)
                }
            }

            var itemAuthor = ""
            firestore.runTransaction { transaction ->
                // All reads before writes.
                val itemSnap = transaction.get(itemRef)
                itemAuthor = itemSnap.getString("authorUid").orEmpty()
                val currentCount = itemSnap.getLong("commentCount") ?: 0
                transaction.set(commentRef, comment)
                transaction.update(itemRef, "commentCount", currentCount + 1)
            }.await()

            // The person answered is told about the reply, and the item's author about any other comment.
            val onPost = on == CommentsOn.Post
            val answered = replyTo?.authorUid.orEmpty()
            if (answered.isNotBlank() && answered != uid) {
                val type = if (onPost) NotificationType.POST_REPLY else NotificationType.REVIEW_REPLY
                sendNotification(answered, type, itemId, NotificationIds.comment(type, commentRef.id))
            }
            if (itemAuthor.isNotBlank() && itemAuthor != uid && itemAuthor != answered) {
                val type = if (onPost) NotificationType.POST_COMMENT else NotificationType.REVIEW_COMMENT
                sendNotification(itemAuthor, type, itemId, NotificationIds.comment(type, commentRef.id))
            }
            Result.success(commentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun likePost(postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        setPostLike(postId, like = true)
    }

    suspend fun unlikePost(postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        setPostLike(postId, like = false)
    }

    /** Whether the signed-in user has liked the post. */
    suspend fun isPostLiked(postId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.success(false)
        try {
            val like = firestore.collection("posts").document(postId)
                .collection("likes").document(uid).get().await()
            Result.success(like.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun setPostLike(postId: String, like: Boolean): Result<Unit> {
        val uid = currentUid ?: return Result.failure(Exception("Not authenticated"))
        return try {
            val postRef = firestore.collection("posts").document(postId)
            val likeRef = postRef.collection("likes").document(uid)
            var postAuthor = ""
            var changed = false
            firestore.runTransaction { transaction ->
                val likeSnap = transaction.get(likeRef)
                val postSnap = transaction.get(postRef)
                postAuthor = postSnap.getString("authorUid").orEmpty()
                val currentLikes = postSnap.getLong("likeCount") ?: 0
                changed = false
                if (like && !likeSnap.exists()) {
                    transaction.set(likeRef, mapOf("uid" to uid, "createdAt" to System.currentTimeMillis()))
                    transaction.update(postRef, "likeCount", currentLikes + 1)
                    changed = true
                } else if (!like && likeSnap.exists()) {
                    transaction.delete(likeRef)
                    transaction.update(postRef, "likeCount", maxOf(0, currentLikes - 1))
                    changed = true
                }
            }.await()

            if (like && changed && postAuthor.isNotBlank() && postAuthor != uid) {
                sendNotification(postAuthor, NotificationType.POST_LIKE, postId, NotificationIds.postLike(uid, postId))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reportReview(reviewId: String, reason: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val reportRef = firestore.collection("reports").document()
            val report = UserReport(
                reportId = reportRef.id,
                reporterUid = uid,
                targetType = "REVIEW",
                targetId = reviewId,
                reason = reason.trim(),
                createdAt = System.currentTimeMillis()
            )
            reportRef.set(report).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getFriendsActivityFeed(): Result<List<SocialPost>> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val blocked = blockedIds(uid)
            val posts = friendActivityPosts(uid, includeSelf = false)
            if (posts.isEmpty()) requireServer()
            Result.success(
                posts.filter { it.authorUid !in blocked }
                    .sortedByDescending { it.createdAt }
                    .take(FEED_LIMIT.toInt())
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Saves the profile visibility (PUBLIC or PRIVATE), then refreshes the search index and the
     * author's reviews so it takes effect for existing content. Posts keep their own audience,
     * and the stored privacySettings map is left as it is.
     */
    suspend fun updatePrivacySettings(visibility: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (visibility !in ALLOWED_VISIBILITIES) return@withContext Result.failure(Exception("Unknown profile visibility."))
        try {
            // Going private removes the name-search keys first, so a failure cannot leave a
            // private account findable by partial name.
            if (visibility == ProfileVisibility.PRIVATE) {
                val profile = getProfile(uid).getOrThrow()
                if (profile != null && !syncSearchIndex(profile.copy(visibility = visibility))) {
                    return@withContext Result.failure(
                        Exception("Could not hide your account from name search, so nothing was changed. Please try again.")
                    )
                }
            }
            val updates = mapOf<String, Any>(
                "visibility" to visibility,
                "updatedAt" to System.currentTimeMillis()
            )
            writeAccountVisibility(uid, visibility) {
                firestore.collection("users").document(uid).update(updates).await()
            }
            refreshOwnPublicState(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(profileSaveError(e))
        }
    }

    // ---- FRIENDS & REQUESTS ----

    suspend fun getIncomingRequests(uid: String): Result<List<FriendRequest>> = withContext(Dispatchers.IO) {
        try {
            val snapshot = firestore.collection("users").document(uid)
                .collection("friendRequests")
                .whereEqualTo("status", "PENDING")
                .limit(50)
                .get()
                .await()
            val list = snapshot.toObjects(FriendRequest::class.java)
                .filter { it.receiverUid == uid }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** A request is stored under its recipient, so sent ones are found across all recipients. */
    suspend fun getOutgoingRequests(uid: String): Result<List<FriendRequest>> = withContext(Dispatchers.IO) {
        try {
            val snapshot = firestore.collectionGroup("friendRequests")
                .whereEqualTo("senderUid", uid)
                .whereEqualTo("status", "PENDING")
                .limit(50)
                .get()
                .await()
            Result.success(snapshot.toObjects(FriendRequest::class.java).sortedByDescending { it.createdAt })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getFriends(uid: String): Result<List<UserProfile>> = withContext(Dispatchers.IO) {
        try {
            val profiles = getFriendUids(uid).mapNotNull { getProfile(it).getOrNull() }
            Result.success(profiles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Relationship between the signed-in user and [otherUid]. Each read is handled on its own:
     * a document the rules deny is treated as absent, so one denied read cannot hide the others.
     */
    suspend fun getFriendshipStatus(otherUid: String): FriendshipStatusResult = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext FriendshipStatusResult(FriendshipStatus.NOT_FRIENDS, null)
        if (uid == otherUid) return@withContext FriendshipStatusResult(FriendshipStatus.FRIENDS, null)

        val blockedByMe = readOrNull(
            firestore.collection("users").document(uid).collection("blockedUsers").document(otherUid)
        )?.exists() == true
        val blockedMe = readOrNull(
            firestore.collection("users").document(otherUid).collection("blockedUsers").document(uid)
        )?.exists() == true
        if (blockedByMe || blockedMe) {
            return@withContext FriendshipStatusResult(FriendshipStatus.BLOCKED, null)
        }

        val isFriend = readOrNull(
            firestore.collection("users").document(uid).collection("friends").document(otherUid)
        )?.exists() == true
        if (isFriend) return@withContext FriendshipStatusResult(FriendshipStatus.FRIENDS, null)

        val outSnap = readOrNull(
            firestore.collection("users").document(otherUid)
                .collection("friendRequests").document("${uid}_$otherUid")
        )
        if (outSnap?.exists() == true && outSnap.getString("status") == "PENDING") {
            return@withContext FriendshipStatusResult(FriendshipStatus.REQUEST_SENT, null)
        }

        val inId = "${otherUid}_$uid"
        val inSnap = readOrNull(
            firestore.collection("users").document(uid).collection("friendRequests").document(inId)
        )
        if (inSnap?.exists() == true && inSnap.getString("status") == "PENDING") {
            val req = inSnap.toObject(FriendRequest::class.java)?.copy(id = inId)
            return@withContext FriendshipStatusResult(FriendshipStatus.REQUEST_RECEIVED, req)
        }

        FriendshipStatusResult(FriendshipStatus.NOT_FRIENDS, null)
    }

    suspend fun removeFriend(otherUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.runBatch { batch ->
                batch.delete(firestore.collection("users").document(uid).collection("friends").document(otherUid))
                batch.delete(firestore.collection("users").document(otherUid).collection("friends").document(uid))
            }.await()
            relationshipChanges.incrementAndGet()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Sends a request, unless the two users are already friends, blocked, or a request is
     * already pending in either direction. An old REJECTED or CANCELED request is removed first,
     * because the rules do not allow updating it back to PENDING.
     */
    suspend fun sendFriendRequest(receiverUid: String, receiverName: String = ""): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (uid == receiverUid) return@withContext Result.failure(Exception("Cannot send friend request to yourself"))

        try {
            when (getFriendshipStatus(receiverUid).status) {
                FriendshipStatus.FRIENDS -> return@withContext Result.failure(Exception("You are already friends."))
                FriendshipStatus.REQUEST_SENT -> return@withContext Result.failure(Exception("A friend request is already pending."))
                FriendshipStatus.REQUEST_RECEIVED -> return@withContext Result.failure(
                    Exception("This user already sent you a request. Accept it from Friend Requests.")
                )
                FriendshipStatus.BLOCKED -> return@withContext Result.failure(Exception("You cannot send a friend request to this user."))
            }

            val reqId = "${uid}_$receiverUid"
            val reqRef = firestore.collection("users").document(receiverUid)
                .collection("friendRequests").document(reqId)
            if (readOrNull(reqRef)?.exists() == true) {
                reqRef.delete().await()
            }

            val senderProfile = getProfile(uid).getOrNull()
            val request = FriendRequest(
                id = reqId,
                senderUid = uid,
                senderName = senderProfile?.displayName ?: receiverName.ifBlank { "Traveler" },
                senderUsername = senderProfile?.username ?: "",
                senderAvatarEmoji = senderProfile?.safeAvatarEmoji() ?: "🌍",
                receiverUid = receiverUid,
                status = "PENDING"
            )
            reqRef.set(request).await()

            sendNotification(
                recipientUid = receiverUid,
                type = NotificationType.FRIEND_REQUEST,
                relatedId = reqId,
                notificationId = NotificationIds.friendRequest(uid, request.createdAt)
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(request: FriendRequest): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))

        try {
            // Both friend documents and the status change commit together.
            firestore.runBatch { batch ->
                val friendRef1 = firestore.collection("users").document(uid).collection("friends").document(request.senderUid)
                val friendRef2 = firestore.collection("users").document(request.senderUid).collection("friends").document(uid)

                batch.set(friendRef1, mapOf("friendUid" to request.senderUid, "createdAt" to System.currentTimeMillis()))
                batch.set(friendRef2, mapOf("friendUid" to uid, "createdAt" to System.currentTimeMillis()))

                val reqRef = firestore.collection("users").document(uid).collection("friendRequests").document(request.id)
                batch.update(reqRef, "status", "ACCEPTED", "updatedAt", System.currentTimeMillis())
            }.await()

            sendNotification(
                recipientUid = request.senderUid,
                type = NotificationType.FRIEND_ACCEPT,
                relatedId = request.id,
                notificationId = NotificationIds.friendAccept(uid, request.createdAt)
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rejectFriendRequest(request: FriendRequest): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.collection("users").document(uid)
                .collection("friendRequests").document(request.id)
                .update("status", "REJECTED", "updatedAt", System.currentTimeMillis()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun cancelFriendRequest(receiverUid: String, requestId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.collection("users").document(receiverUid)
                .collection("friendRequests").document(requestId)
                .update("status", "CANCELED", "updatedAt", System.currentTimeMillis()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- BLOCKING ----

    suspend fun blockUser(otherUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (uid == otherUid) return@withContext Result.failure(Exception("You cannot block yourself."))
        try {
            firestore.collection("users").document(uid)
                .collection("blockedUsers").document(otherUid)
                .set(mapOf("blockedUid" to otherUid, "createdAt" to System.currentTimeMillis())).await()
            relationshipChanges.incrementAndGet()

            firestore.runBatch { batch ->
                batch.delete(firestore.collection("users").document(uid).collection("friends").document(otherUid))
                batch.delete(firestore.collection("users").document(otherUid).collection("friends").document(uid))
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unblockUser(otherUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.collection("users").document(uid)
                .collection("blockedUsers").document(otherUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getBlockedUsers(): Result<List<UserProfile>> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val docs = firestore.collection("users").document(uid)
                .collection("blockedUsers").limit(100).get().await()
            val profiles = docs.documents.mapNotNull { doc ->
                val bUid = doc.getString("blockedUid") ?: doc.id
                getProfile(bUid).getOrNull() ?: UserProfile(uid = bUid, displayName = "Traveler", username = "")
            }
            Result.success(profiles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- POSTS ----

    suspend fun createPost(post: SocialPost): Result<String> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        // The post's own choice is stored as is; profile visibility does not override it.
        if (post.visibility !in PostAudience.all) return@withContext Result.failure(Exception("Unknown post audience."))
        try {
            val ref = firestore.collection("posts").document()
            val authorProfile = getProfile(uid).getOrNull()
            val newPost = post.copy(
                postId = ref.id,
                authorUid = uid,
                authorName = authorProfile?.displayName ?: "Traveler",
                authorUsername = authorProfile?.username ?: "",
                authorAvatarEmoji = authorProfile?.safeAvatarEmoji() ?: "🌍"
            )
            ref.set(newPost).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** The audience the post composer starts on for the signed-in user. */
    suspend fun getPreselectedPostAudience(): Result<String> {
        val uid = currentUid ?: return Result.failure(Exception("Not authenticated"))
        return getProfile(uid).map { PostAudience.preselected(it?.privacySettings.orEmpty()) }
    }

    /** Changes who can read one of the signed-in user's posts. Nothing else on the post changes. */
    suspend fun updatePostVisibility(postId: String, visibility: String): Result<Unit> = withContext(Dispatchers.IO) {
        currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (visibility !in PostAudience.all) return@withContext Result.failure(Exception("Unknown post audience."))
        try {
            firestore.collection("posts").document(postId)
                .update(mapOf("visibility" to visibility, "updatedAt" to System.currentTimeMillis()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Deletes one of the signed-in user's posts; the rules refuse anyone else's. Its comments
     * and likes stay behind, but cannot be read once the post is gone.
     */
    suspend fun deletePost(postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.collection("posts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- FEED ----

    /** Everyone: public posts, friends' posts and own posts. Friends: posts shared with friends only. */
    override suspend fun openPosts(scope: FeedScope): Result<FeedPager<SocialPost>> = feedCall { me ->
        val posts = firestore.collection("posts")
        val own = posts.whereEqualTo("authorUid", me)
        val shared = { authors: List<String> ->
            posts.whereIn("authorUid", authors).whereEqualTo("visibility", POST_FRIENDS)
        }
        val streams = when (scope) {
            FeedScope.Everyone -> friendStreams(me, shared, { it.postId }, { it.createdAt }) { it.toPosts() } +
                feedStream(posts.whereEqualTo("visibility", POST_PUBLIC)) { it.toPosts() } +
                feedStream(own) { it.toPosts() }
            FeedScope.Friends -> friendStreams(me, shared, { it.postId }, { it.createdAt }) { it.toPosts() } +
                feedStream(own.whereEqualTo("visibility", POST_FRIENDS)) { it.toPosts() }
            FeedScope.Mine -> listOf(feedStream(own) { it.toPosts() })
        }
        FeedPager(streams, { it.postId }, { it.createdAt }, hidingBlocked(me) { it.authorUid })
    }

    /** Everyone: public reviews, friends' reviews and own reviews. */
    override suspend fun openReviews(scope: FeedScope): Result<FeedPager<DestinationReview>> = feedCall { me ->
        val reviews = firestore.collection("reviews")
        val own = feedStream(reviews.whereEqualTo("authorUid", me)) { it.toReviews() }
        val byFriends = { authors: List<String> -> reviews.whereIn("authorUid", authors) as Query }
        val streams = when (scope) {
            FeedScope.Everyone -> friendStreams(me, byFriends, { it.reviewId }, { it.createdAt }) { it.toReviews() } +
                feedStream(reviews.whereEqualTo("authorVisibility", ProfileVisibility.PUBLIC)) { it.toReviews() } +
                own
            FeedScope.Friends -> friendStreams(me, byFriends, { it.reviewId }, { it.createdAt }) { it.toReviews() }
            FeedScope.Mine -> listOf(own)
        }
        FeedPager(streams, { it.reviewId }, { it.createdAt }, hidingBlocked(me) { it.authorUid })
    }

    override val relationships: Int get() = relationshipChanges.get()

    override suspend fun currentPost(id: String): Result<SocialPost?> = getPost(id).orNullIfRefused()

    override suspend fun currentReview(id: String): Result<DestinationReview?> = getReview(id).orNullIfRefused()

    private fun <T> Result<T?>.orNullIfRefused(): Result<T?> =
        if (exceptionOrNull()?.let(::isPermissionDenied) == true) Result.success(null) else this

    private suspend fun <T> feedCall(open: suspend (me: String) -> T): Result<T> = withContext(Dispatchers.IO) {
        val me = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            Result.success(open(me))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** [query] newest first, continuing after the last document of the previous chunk. */
    private fun <T> feedStream(query: Query, read: (QuerySnapshot) -> List<T>): FeedStream<T> {
        val newestFirst = query.orderBy("createdAt", Query.Direction.DESCENDING)
        var last: DocumentSnapshot? = null
        return FeedStream { limit ->
            val page = newestFirst.limit(limit.toLong()).let { q -> last?.let { q.startAfter(it) } ?: q }
            val (snapshot, items) = withContext(Dispatchers.IO) {
                withTransientRetry { page.get().await() }.let { it to read(it) }
            }
            // Moved on only here, where nothing can be cancelled any more, so no document is skipped.
            snapshot.documents.lastOrNull()?.let { last = it }
            FeedChunk(items, end = snapshot.size() < limit, offline = snapshot.metadata.isFromCache)
        }
    }

    /**
     * Friends' content, several authors per query. The rules refuse a whole query when one author
     * no longer counts the user as a friend, so a refused group is then asked author by author.
     */
    private suspend fun <T> friendStreams(
        me: String,
        query: (List<String>) -> Query,
        id: (T) -> String,
        time: (T) -> Long,
        read: (QuerySnapshot) -> List<T>
    ): List<FeedStream<T>> = getFriendUids(me).chunked(WHERE_IN_LIMIT).map { group ->
        refusalTolerant(feedStream(query(group), read)) {
            FeedPager(
                group.map { author -> refusalTolerant(feedStream(query(listOf(author)), read)) { null } },
                id, time
            )
        }
    }

    /** [stream], replaced by [instead] (or by nothing) once the rules refuse it. */
    private fun <T> refusalTolerant(stream: FeedStream<T>, instead: () -> FeedPager<T>?): FeedStream<T> {
        var refused = false
        var fallback: FeedPager<T>? = null
        return FeedStream { limit ->
            if (!refused) {
                try {
                    return@FeedStream stream.next(limit)
                } catch (e: FirebaseFirestoreException) {
                    if (!isPermissionDenied(e)) throw e
                    logW("A feed query was refused.", e)
                    refused = true
                    fallback = instead()
                }
            }
            val page = fallback?.next(limit) ?: return@FeedStream FeedChunk(emptyList(), end = true)
            FeedChunk(page.items, end = !page.hasMore, offline = page.offline)
        }
    }

    /**
     * Hides people the user blocked and people who blocked the user. The rules cannot check
     * blocking inside a list query (see canReadReview), so this happens after reading.
     */
    private suspend fun <T> hidingBlocked(me: String, author: (T) -> String): suspend (List<T>) -> List<T> {
        // Not blockedIds(): if the list cannot be read, the feed must fail rather than show them.
        val blocked = firestore.collection("users").document(me).collection("blockedUsers")
            .limit(500).get().await().documents.map { it.getString("blockedUid") ?: it.id }.toSet()
        val blockedBy = mutableMapOf<String, Boolean>()
        return { items ->
            withContext(Dispatchers.IO) {
                coroutineScope {
                    items.map(author).distinct()
                        .filter { it.isNotBlank() && it != me && it !in blocked && it !in blockedBy }
                        .map { uid -> async { uid to isBlockedBy(uid, me) } }
                        .awaitAll()
                        .forEach { (uid, value) -> blockedBy[uid] = value }
                }
            }
            items.filter { author(it) !in blocked && blockedBy[author(it)] != true }
        }
    }

    // ---- REVIEWS ----

    /**
     * Creates the signed-in user's review for a destination. Fails if one already exists
     * (the user edits it instead). Stores the author's current visibility on the review.
     */
    suspend fun submitReview(review: DestinationReview): Result<String> = withContext(Dispatchers.IO) {
        val uid = currentUid
        if (uid.isNullOrBlank()) {
            Log.e(TAG, "submitReview failed: User not authenticated")
            return@withContext Result.failure(Exception("Not authenticated"))
        }
        if (review.rating !in 1..5) {
            return@withContext Result.failure(Exception("Rating must be between 1 and 5 stars."))
        }
        if (review.title.isBlank() || review.reviewText.isBlank()) {
            return@withContext Result.failure(Exception("Review title and text cannot be empty."))
        }
        val recs = review.recommendations.prepared()
        recs.validationError()?.let { return@withContext Result.failure(Exception(it)) }

        val destId = review.destinationId.ifBlank { review.entityId }.ifBlank { "general" }
        val typeStr = review.destinationType.ifBlank { review.entityType }.ifBlank { "COUNTRY" }
        val reviewId = "${uid}_$destId"

        try {
            val ref = firestore.collection("reviews").document(reviewId)
            if (readOrNull(ref)?.exists() == true) {
                return@withContext Result.failure(Exception("You have already reviewed this place. Edit your review instead."))
            }

            val userRef = firestore.collection("users").document(uid)
            val userReviewRef = userRef.collection("myReviews").document(reviewId)
            val authorProfile = getProfile(uid).getOrNull()
            val now = System.currentTimeMillis()

            val newReview = review.copy(
                reviewId = reviewId,
                destinationId = destId,
                entityId = destId,
                destinationType = typeStr,
                entityType = typeStr,
                destinationName = review.destinationName.ifBlank { destId },
                authorUid = uid,
                authorName = authorProfile?.displayName ?: "Traveler",
                authorUsername = authorProfile?.username ?: "",
                authorAvatarEmoji = authorProfile?.safeAvatarEmoji() ?: "🌍",
                authorVisibility = reviewVisibilityFor(authorProfile?.visibility ?: ProfileVisibility.PRIVATE),
                recommendations = recs,
                createdAt = now,
                updatedAt = now,
                likeCount = 0,
                commentCount = 0
            )

            firestore.runTransaction { transaction ->
                // All reads before writes.
                val existing = transaction.get(ref)
                val userSnap = transaction.get(userRef)
                if (existing.exists()) {
                    throw IllegalStateException("You have already reviewed this place. Edit your review instead.")
                }
                transaction.set(ref, newReview)
                transaction.set(userReviewRef, newReview)
                val currentReviews = userSnap.getLong("reviewCount") ?: 0
                transaction.update(userRef, "reviewCount", currentReviews + 1)
            }.await()

            Result.success(reviewId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save review: ${e.localizedMessage}", e)
            Result.failure(e)
        }
    }

    /**
     * Updates the review text and rating. [recommendations] replaces the stored set as a whole
     * (no duplicates); pass an empty value to clear them.
     */
    suspend fun editReview(
        reviewId: String,
        rating: Int,
        title: String,
        reviewText: String,
        recommendations: ReviewRecommendations = ReviewRecommendations()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (rating !in 1..5) return@withContext Result.failure(Exception("Rating must be between 1 and 5 stars."))
        if (title.isBlank() || reviewText.isBlank()) return@withContext Result.failure(Exception("Title and review cannot be empty."))
        val recs = recommendations.prepared()
        recs.validationError()?.let { return@withContext Result.failure(Exception(it)) }
        try {
            val ref = firestore.collection("reviews").document(reviewId)
            val userReviewRef = firestore.collection("users").document(uid).collection("myReviews").document(reviewId)
            val snap = ref.get().await()
            if (!snap.exists() || snap.getString("authorUid") != uid) {
                return@withContext Result.failure(Exception("You can only edit your own reviews."))
            }
            val visibility = reviewVisibilityFor(
                getProfile(uid).getOrNull()?.visibility ?: ProfileVisibility.PRIVATE
            )
            val updates = mapOf<String, Any>(
                "rating" to rating,
                "title" to title.trim(),
                "reviewText" to reviewText.trim(),
                "authorVisibility" to visibility,
                "recommendations" to recs,
                "updatedAt" to System.currentTimeMillis()
            )
            // Both copies change in one batch.
            firestore.runBatch { batch ->
                batch.update(ref, updates)
                batch.set(userReviewRef, updates, SetOptions.merge())
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val ref = firestore.collection("reviews").document(reviewId)
            val userRef = firestore.collection("users").document(uid)
            val userReviewRef = userRef.collection("myReviews").document(reviewId)

            firestore.runTransaction { transaction ->
                // All reads before writes.
                val reviewSnap = transaction.get(ref)
                val userSnap = transaction.get(userRef)
                if (reviewSnap.exists()) {
                    if (reviewSnap.getString("authorUid") != uid) {
                        throw IllegalStateException("You can only delete your own reviews.")
                    }
                    transaction.delete(ref)
                    val currentReviews = userSnap.getLong("reviewCount") ?: 1
                    transaction.update(userRef, "reviewCount", maxOf(0, currentReviews - 1))
                }
                transaction.delete(userReviewRef)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun likeReview(reviewId: String): Result<Unit> = withContext(Dispatchers.IO) {
        setReviewLike(reviewId, like = true)
    }

    suspend fun unlikeReview(reviewId: String): Result<Unit> = withContext(Dispatchers.IO) {
        setReviewLike(reviewId, like = false)
    }

    private suspend fun setReviewLike(reviewId: String, like: Boolean): Result<Unit> {
        val uid = currentUid ?: return Result.failure(Exception("Not authenticated"))
        return try {
            val ref = firestore.collection("reviews").document(reviewId)
            val likeRef = ref.collection("likes").document(uid)
            var authorUid = ""
            var changed = false
            firestore.runTransaction { transaction ->
                // All reads before writes. A like needs read access to the review (enforced by rules).
                val reviewSnap = transaction.get(ref)
                val likeSnap = transaction.get(likeRef)
                if (!reviewSnap.exists()) throw IllegalStateException("This review is no longer available.")
                authorUid = reviewSnap.getString("authorUid").orEmpty()
                val currentLikes = reviewSnap.getLong("likeCount") ?: 0
                changed = false
                if (like && !likeSnap.exists()) {
                    transaction.set(likeRef, mapOf("uid" to uid, "createdAt" to System.currentTimeMillis()))
                    transaction.update(ref, "likeCount", currentLikes + 1)
                    changed = true
                } else if (!like && likeSnap.exists()) {
                    transaction.delete(likeRef)
                    transaction.update(ref, "likeCount", maxOf(0, currentLikes - 1))
                    changed = true
                }
            }.await()

            if (like && changed && authorUid.isNotBlank() && authorUid != uid) {
                sendNotification(authorUid, NotificationType.REVIEW_LIKE, reviewId, NotificationIds.reviewLike(uid, reviewId))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isReviewLiked(reviewId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val like = firestore.collection("reviews").document(reviewId)
                .collection("likes").document(uid).get().await()
            Result.success(like.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** One review, or null if it was deleted. */
    suspend fun getReview(reviewId: String): Result<DestinationReview?> = withContext(Dispatchers.IO) {
        try {
            val doc = firestore.collection("reviews").document(reviewId).get().await()
            Result.success(doc.toObject(DestinationReview::class.java)?.copy(reviewId = doc.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- NOTIFICATIONS ----

    private fun notifications(uid: String) =
        firestore.collection("users").document(uid).collection("notifications")

    private fun QuerySnapshot.toNotifications(): List<SocialNotification> =
        documents.mapNotNull { doc ->
            try {
                doc.toObject(SocialNotification::class.java)?.copy(
                    notificationId = doc.id,
                    // The stored field is "isRead"; read it by name.
                    isRead = doc.getBoolean("isRead") ?: false
                )
            } catch (e: RuntimeException) {
                logW("Skipping unreadable notification ${doc.id}.", e)
                null
            }
        }

    private fun latest(uid: String) =
        notifications(uid).orderBy("createdAt", Query.Direction.DESCENDING).limit(NOTIFICATION_LIMIT)

    override fun observeNotifications(uid: String): Flow<NotificationSnapshot> = callbackFlow {
        val registration = latest(uid).addSnapshotListener(MetadataChanges.INCLUDE) { snap, error ->
            if (error != null) close(error)
            else if (snap != null) trySend(NotificationSnapshot(snap.toNotifications(), snap.metadata.isFromCache))
        }
        awaitClose { registration.remove() }
    }

    override fun observeUnreadNotifications(uid: String): Flow<List<SocialNotification>> = callbackFlow {
        val registration = notifications(uid).orderBy("createdAt", Query.Direction.DESCENDING).limit(UNREAD_LIMIT)
            .addSnapshotListener { snap, error ->
                if (error != null) close(error)
                else if (snap != null) trySend(snap.toNotifications().filter { !it.isRead })
            }
        awaitClose { registration.remove() }
    }

    override suspend fun refreshNotifications(uid: String): Result<NotificationSnapshot> = notificationCall {
        NotificationSnapshot(latest(uid).get(Source.SERVER).await().toNotifications())
    }

    override suspend fun markNotificationsRead(uid: String, ids: List<String>): Result<Unit> = notificationCall {
        firestore.runBatch { batch ->
            ids.forEach { batch.update(notifications(uid).document(it), "isRead", true) }
        }.await()
        Unit
    }

    override suspend fun markAllNotificationsRead(uid: String): Result<Unit> = notificationCall {
        // A batch holds at most 500 writes.
        notifications(uid).get().await().documents.filter { it.getBoolean("isRead") != true }.chunked(400).forEach { chunk ->
            firestore.runBatch { batch -> chunk.forEach { batch.update(it.reference, "isRead", true) } }.await()
        }
    }

    override suspend fun deleteNotifications(uid: String, ids: List<String>): Result<Unit> = notificationCall {
        firestore.runBatch { batch ->
            ids.forEach { batch.delete(notifications(uid).document(it)) }
        }.await()
        Unit
    }

    private suspend fun <T> notificationCall(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logW("Notification request failed.", e)
            Result.failure(e)
        }
    }

    /**
     * Tells [recipientUid] about an action that has already been saved. A failure is retried
     * if temporary and always logged; it never fails the action itself. [notificationId] comes
     * from [NotificationIds], so a repeat is refused by the rules.
     */
    private suspend fun sendNotification(recipientUid: String, type: String, relatedId: String, notificationId: String) {
        val actorUid = currentUid ?: return
        try {
            withTransientRetry {
                // The rules require the name stored on the actor's own profile.
                val name = firestore.collection("users").document(actorUid).get().await()
                    .getString("displayName").orEmpty().ifEmpty { "A traveler" }
                val notif = SocialNotification(
                    notificationId = notificationId,
                    recipientUid = recipientUid,
                    actorUid = actorUid,
                    actorName = name,
                    type = type,
                    relatedId = relatedId
                )
                notifications(recipientUid).document(notificationId).set(notif).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isPermissionDenied(e)) {
                logW("Notification '$type' to $recipientUid was refused (already sent, blocked, or not allowed).", e)
            } else {
                logE("Notification '$type' to $recipientUid could not be saved.", e)
            }
        }
    }

    // ---- INTERNAL HELPERS ----

    /** Mirrors the account visibility onto the author's own reviews (PUBLIC or PRIVATE). */
    private fun reviewVisibilityFor(accountVisibility: String): String =
        ReviewVisibility.expectedFor(accountVisibility)

    /**
     * Repairs review visibility left inconsistent by an interrupted privacy change.
     * Idempotent: it only writes reviews whose stored value differs from the account's.
     * Throttled per user (unless [force]) so app open and profile open do not repeat it.
     * A failed run is not recorded, so the next open retries it. Temporary network errors
     * are retried in place.
     * Note: until a repair runs, a review that is still PUBLIC while its account is PRIVATE
     * can be read by others (rules cannot join the account inside list queries).
     */
    suspend fun repairOwnReviewVisibility(force: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.success(Unit)
        val last = lastRepairAt[uid]
        if (!force && last != null && System.currentTimeMillis() - last < REPAIR_MIN_INTERVAL_MS) {
            return@withContext Result.success(Unit)
        }
        try {
            withTransientRetry {
                // A missing profile is treated as PRIVATE: the safe direction.
                val visibility = firestore.collection("users").document(uid).get().await()
                    .getString("visibility") ?: ProfileVisibility.PRIVATE
                syncOwnReviewVisibility(uid, visibility)
            }
            lastRepairAt[uid] = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastRepairAt.remove(uid)
            logW("Review visibility repair failed; will retry on next open.", e)
            Result.failure(e)
        }
    }

    /**
     * Brings every review of [uid] (global copy and myReviews copy) in line with the account
     * visibility, in batches. Returns the author's reviews with the synced visibility.
     */
    private suspend fun syncOwnReviewVisibility(uid: String, accountVisibility: String): List<DestinationReview> {
        val expected = reviewVisibilityFor(accountVisibility)
        val globalDocs = firestore.collection("reviews").whereEqualTo("authorUid", uid).get().await().documents
        val myDocs = firestore.collection("users").document(uid).collection("myReviews").get().await().documents

        val writes = mutableListOf<(WriteBatch) -> Unit>()
        globalDocs.filter { it.getString("authorVisibility") != expected }.forEach { doc ->
            writes += { batch -> batch.update(doc.reference, "authorVisibility", expected) }
        }
        myDocs.filter { it.getString("authorVisibility") != expected }.forEach { doc ->
            writes += { batch -> batch.set(doc.reference, mapOf("authorVisibility" to expected), SetOptions.merge()) }
        }
        writes.chunked(MAX_BATCH_OPS).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { write -> write(batch) }
            batch.commit().await()
        }

        val fromGlobal = globalDocs.mapNotNull { doc ->
            doc.toObject(DestinationReview::class.java)?.copy(reviewId = doc.id, authorVisibility = expected)
        }
        val globalIds = fromGlobal.map { it.reviewId }.toSet()
        val copiesOnly = myDocs.filter { it.id !in globalIds }.mapNotNull { doc ->
            doc.toObject(DestinationReview::class.java)?.copy(reviewId = doc.id, authorVisibility = expected)
        }
        return (fromGlobal + copiesOnly).distinctBy { it.reviewId }
    }

    /**
     * Applies an account visibility change without a window where a private account has
     * PUBLIC reviews: going PRIVATE mirrors the reviews first, going PUBLIC writes the account
     * first (the rules only accept PUBLIC reviews while the account is PUBLIC).
     * A failure part-way leaves reviews PRIVATE, never publicly visible.
     */
    private suspend fun writeAccountVisibility(uid: String, visibility: String, write: suspend () -> Unit) {
        if (visibility == ProfileVisibility.PUBLIC) {
            write()
            syncOwnReviewVisibility(uid, visibility)
        } else {
            syncOwnReviewVisibility(uid, visibility)
            write()
        }
    }

    /** Refreshes the search index entry and the author's review visibility after an own-profile write. */
    private suspend fun refreshOwnPublicState(uid: String) {
        val profile = getProfile(uid).getOrNull() ?: return
        syncSearchIndex(profile)
        // The profile is already saved, so this must not report the save as failed.
        // repairOwnReviewVisibility retries it on a later open.
        try {
            syncOwnReviewVisibility(uid, profile.visibility)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logW("Review visibility refresh failed; will retry on a later open.", e)
        }
    }

    /** True when [uid]'s friends list contains the signed-in user (rules allow this read only for friends). */
    private suspend fun isFriendOf(uid: String): Boolean {
        val me = currentUid ?: return false
        return readOrNull(firestore.collection("users").document(uid).collection("friends").document(me))
            ?.exists() == true
    }

    private suspend fun isBlockedBy(otherUid: String, me: String?): Boolean {
        if (me == null) return false
        return readOrNull(
            firestore.collection("users").document(otherUid).collection("blockedUsers").document(me)
        )?.exists() == true
    }

    /** UIDs the signed-in user has blocked. Empty if the read fails. */
    private suspend fun blockedIds(me: String?): Set<String> {
        if (me == null) return emptySet()
        return try {
            firestore.collection("users").document(me).collection("blockedUsers")
                .limit(500).get().await()
                .documents.map { it.getString("blockedUid") ?: it.id }.toSet()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logW("Could not read blocked users.", e)
            emptySet()
        }
    }

    private suspend fun getFriendUids(uid: String): List<String> =
        firestore.collection("users").document(uid).collection("friends")
            .limit(MAX_FRIENDS.toLong())
            .get().await()
            .documents.mapNotNull { it.getString("friendUid") ?: it.id }

    /**
     * Recent posts by friends (and optionally the signed-in user), one query per author so each
     * query matches the rules. A failing author is logged and skipped, not fatal for the feed.
     */
    private suspend fun friendActivityPosts(me: String, includeSelf: Boolean): List<SocialPost> = coroutineScope {
        val friends = getFriendUids(me).take(MAX_FEED_AUTHORS)
        val authors = if (includeSelf) friends + me else friends
        val results = authors.map { author ->
            async {
                try {
                    val base = firestore.collection("posts").whereEqualTo("authorUid", author)
                    val query = if (author == me) base
                    else base.whereIn("visibility", PostAudience.listable(isOwnPosts = false, isFriend = true).orEmpty())
                    query.orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(FEED_PER_AUTHOR)
                        .get().await().toPosts().let { Result.success(it) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logW("Feed query failed for author $author.", e)
                    Result.failure<List<SocialPost>>(e)
                }
            }
        }.awaitAll()
        if (results.isNotEmpty() && results.all { it.isFailure }) throw results.first().exceptionOrNull()!!
        results.flatMap { it.getOrDefault(emptyList()) }
    }

    /**
     * Firestore answers from its cache when offline, so an empty result may only mean there is
     * no connection. Throws unless the server can be reached.
     */
    private suspend fun requireServer() {
        val uid = currentUid ?: return
        firestore.collection("users").document(uid).get(Source.SERVER).await()
    }

    /** Document read that treats denied or failed reads as "no document". Cancellation still propagates. */
    private suspend fun readOrNull(ref: DocumentReference): DocumentSnapshot? = try {
        ref.get().await()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** Public search entry for a user, or null if there is none. */
    private suspend fun searchEntry(uid: String): UserProfile? =
        readOrNull(firestore.collection("searchIndex").document(uid))
            ?.takeIf { it.exists() }
            ?.toIndexProfile()

    private fun DocumentSnapshot.toIndexProfile(): UserProfile = UserProfile(
        uid = id,
        displayName = getString("displayName").orEmpty(),
        username = getString("username").orEmpty(),
        avatarEmoji = getString("avatarEmoji").orEmpty().ifBlank { "🌍" },
        // The index does not carry visibility. Do not use this value for privacy decisions.
        visibility = ProfileVisibility.PRIVATE
    )

    // One malformed document is skipped and logged instead of failing the whole list.
    // Legacy reviews without recommendations deserialize to the empty default.
    private fun QuerySnapshot.toReviews(): List<DestinationReview> =
        documents.mapNotNull { doc ->
            try {
                doc.toObject(DestinationReview::class.java)?.copy(reviewId = doc.id)
            } catch (e: RuntimeException) {
                logW("Skipping unreadable review ${doc.id}.", e)
                null
            }
        }

    private fun QuerySnapshot.toPosts(): List<SocialPost> =
        documents.mapNotNull { doc ->
            try {
                doc.toObject(SocialPost::class.java)?.copy(postId = doc.id)
            } catch (e: RuntimeException) {
                logW("Skipping unreadable post ${doc.id}.", e)
                null
            }
        }

    companion object {
        private const val TAG = "SocialRepository"
        private const val NOTIFICATION_LIMIT = 50L
        private const val UNREAD_LIMIT = 100L
        private const val REPAIR_MIN_INTERVAL_MS = 5 * 60_000L
        private val lastRepairAt = java.util.concurrent.ConcurrentHashMap<String, Long>()
        private val relationshipChanges = java.util.concurrent.atomic.AtomicInteger()
        private const val MAX_TRANSIENT_ATTEMPTS = 3
        private const val RETRY_BASE_DELAY_MS = 500L
        private const val MAX_BATCH_OPS = 400
        private const val MAX_FRIENDS = 200
        private const val MAX_FEED_AUTHORS = 50
        private const val FEED_PER_AUTHOR = 10L
        private const val FEED_LIMIT = 50L
        private const val SEARCH_LIMIT = 20L
        private const val COMMENT_LIMIT = 200L
        private const val WHERE_IN_LIMIT = 10
        private const val POST_PUBLIC = "PUBLIC"
        private const val POST_FRIENDS = "FRIENDS"
        private val ALLOWED_VISIBILITIES = setOf(ProfileVisibility.PUBLIC, ProfileVisibility.PRIVATE)
        private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,20}$")

        fun isValidUsername(username: String): Boolean = USERNAME_REGEX.matches(username.trim())

        /** Decided by code name so unit tests need no Android-backed enum. */
        internal fun isTransientCode(codeName: String): Boolean =
            codeName == "UNAVAILABLE" || codeName == "DEADLINE_EXCEEDED" || codeName == "ABORTED"

        internal fun isTransient(e: Throwable): Boolean = when (e) {
            is FirebaseFirestoreException -> isTransientCode(e.code.name)
            is IOException -> true
            else -> false
        }

        private fun isPermissionDenied(e: Throwable): Boolean =
            e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    }

    private suspend fun <T> withTransientRetry(block: suspend () -> T): T {
        var attempt = 1
        while (true) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt >= MAX_TRANSIENT_ATTEMPTS || !isTransient(e)) throw e
                delay(RETRY_BASE_DELAY_MS * attempt)
                attempt++
            }
        }
    }

    private fun logE(msg: String, e: Throwable) {
        try { Log.e(TAG, msg, e) } catch (_: Throwable) { println("[$TAG] E: $msg") }
    }

    private fun logW(msg: String, e: Throwable) {
        try { Log.w(TAG, msg, e) } catch (_: Throwable) { println("[$TAG] W: $msg") }
    }
}

data class FriendshipStatusResult(
    val status: String,
    val pendingRequest: FriendRequest?
)
