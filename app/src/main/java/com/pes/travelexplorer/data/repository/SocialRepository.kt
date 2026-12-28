package com.pes.travelexplorer.data.repository

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.pes.travelexplorer.data.model.*
import com.pes.travelexplorer.data.remote.storage.FirebaseStorageService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Suppress("unused")
class SocialRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val storageService: FirebaseStorageService = FirebaseStorageService()
) {
    val currentUid: String?
        get() = try { auth.currentUser?.uid } catch (_: Exception) { null }

    private suspend fun upsertSearchIndex(
        uid: String,
        displayName: String,
        username: String,
        avatarEmoji: String = "🌍",
        visitedCount: Int = 0
    ) {
        try {
            val lowerName = displayName.lowercase().trim()
            val lowerUsername = username.lowercase().trim()
            if (uid.isBlank() || lowerUsername.isBlank()) return
            val indexData = mapOf(
                "uid" to uid,
                "displayName" to displayName.trim(),
                "displayNameLowercase" to lowerName,
                "username" to username.trim(),
                "usernameLowercase" to lowerUsername,
                "avatarEmoji" to avatarEmoji.ifBlank { "🌍" },
                "visitedCount" to visitedCount,
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection("searchIndex").document(uid).set(indexData, com.google.firebase.firestore.SetOptions.merge()).await()
        } catch (_: Exception) {}
    }

    // ---- PROFILE ----

    suspend fun getProfile(uid: String): Result<UserProfile?> = withContext(Dispatchers.IO) {
        try {
            val doc = firestore.collection("users").document(uid).get().await()
            val profile = doc.toObject(UserProfile::class.java)?.takeIf { it.uid.isNotBlank() }
                ?: if (doc.exists()) UserProfile(uid = uid) else null
            if (profile != null) {
                upsertSearchIndex(uid, profile.displayName, profile.username, profile.avatarEmoji, profile.visitedCount)
            }
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reserveUsernameAndCreateProfile(
        displayName: String,
        username: String,
        bio: String = "",
        homeCity: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        val usernameLower = username.lowercase().trim()
        if (usernameLower.isBlank()) return@withContext Result.failure(Exception("Username cannot be blank"))

        try {
            firestore.runTransaction { transaction ->
                val usernameDocRef = firestore.collection("usernames").document(usernameLower)
                val snapshot = transaction.get(usernameDocRef)
                if (snapshot.exists() && snapshot.getString("uid") != uid) {
                    throw IllegalStateException("Username '$username' is already taken.")
                }

                val profile = UserProfile(
                    uid = uid,
                    displayName = displayName.ifBlank { "Traveler" },
                    username = username,
                    usernameLowercase = usernameLower,
                    bio = bio,
                    homeCity = homeCity
                )

                transaction.set(usernameDocRef, mapOf("uid" to uid, "createdAt" to System.currentTimeMillis()))
                transaction.set(firestore.collection("users").document(uid), profile)
            }.await()

            upsertSearchIndex(uid, displayName, username)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        username: String = "",
        bio: String = "",
        homeCity: String = "",
        travelInterests: List<String> = emptyList(),
        travelStyle: String = "",
        visibility: String = "PUBLIC",
        profileImageUrl: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (displayName.isBlank()) return@withContext Result.failure(Exception("Display name cannot be empty."))
        if (bio.length > 150) return@withContext Result.failure(Exception("Bio must be 150 characters or fewer."))

        val cleanUsername = username.trim().removePrefix("@")
        val usernameLower = cleanUsername.lowercase()

        try {
            val updates = mutableMapOf<String, Any>(
                "uid" to uid,
                "displayName" to displayName.trim(),
                "bio" to bio.trim(),
                "homeCity" to homeCity.trim(),
                "travelInterests" to travelInterests,
                "travelStyle" to travelStyle.trim(),
                "visibility" to visibility,
                "profileImageUrl" to profileImageUrl,
                "updatedAt" to System.currentTimeMillis()
            )

            if (cleanUsername.isNotBlank()) {
                updates["username"] = cleanUsername
                updates["usernameLowercase"] = usernameLower
            }

            firestore.collection("users").document(uid).set(updates, com.google.firebase.firestore.SetOptions.merge()).await()

            val currentProf = getProfile(uid).getOrNull()
            upsertSearchIndex(uid, displayName, currentProf?.username ?: cleanUsername, currentProf?.avatarEmoji ?: "🌍", currentProf?.visitedCount ?: 0)

            auth.currentUser?.let { user ->
                try {
                    val req = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(displayName.trim())
                        .build()
                    user.updateProfile(req).await()
                } catch (_: Exception) {}
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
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
            firestore.collection("users").document(uid).set(updates, com.google.firebase.firestore.SetOptions.merge()).await()

            val currentProf = getProfile(uid).getOrNull()
            if (currentProf != null) {
                upsertSearchIndex(uid, currentProf.displayName, currentProf.username, emoji, currentProf.visitedCount)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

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
            val profileDoc = firestore.collection("users").document(uid).get().await()
            val oldLower = profileDoc.getString("usernameLowercase").orEmpty()

            if (oldLower == newLower) {
                firestore.collection("users").document(uid).update(
                    mapOf(
                        "username" to trimmed,
                        "usernameLowercase" to newLower,
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
                return@withContext Result.success(Unit)
            }

            firestore.runTransaction { transaction ->
                val newRef = firestore.collection("usernames").document(newLower)
                val snap = transaction.get(newRef)
                if (snap.exists() && snap.getString("uid") != uid) {
                    throw IllegalStateException("Username '$trimmed' is already taken.")
                }
                transaction.set(newRef, mapOf("uid" to uid, "createdAt" to System.currentTimeMillis()))
                transaction.update(
                    firestore.collection("users").document(uid),
                    mapOf(
                        "username" to trimmed,
                        "usernameLowercase" to newLower,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                if (oldLower.isNotBlank() && oldLower != newLower) {
                    transaction.delete(firestore.collection("usernames").document(oldLower))
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadProfilePicture(context: Context, uri: Uri): Result<String> {
        val result = storageService.uploadProfilePicture(context, uri)
        result.onSuccess { url ->
            currentUid?.let { uid ->
                try {
                    firestore.collection("users").document(uid).update(
                        mapOf("profileImageUrl" to url, "updatedAt" to System.currentTimeMillis())
                    ).await()
                } catch (_: Exception) {}
            }
        }
        return result
    }

    suspend fun removeProfilePicture(): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.collection("users").document(uid).update(
                mapOf("profileImageUrl" to "", "updatedAt" to System.currentTimeMillis())
            ).await()
            storageService.deleteProfilePicture()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchUsers(queryStr: String): Result<List<UserProfile>> = withContext(Dispatchers.IO) {
        val cleanQuery = queryStr.lowercase().trim().removePrefix("@")
        if (cleanQuery.isBlank()) return@withContext Result.success(emptyList())

        try {
            val targetUids = mutableSetOf<String>()

            try {
                val directDoc = firestore.collection("usernames").document(cleanQuery).get().await()
                if (directDoc.exists()) {
                    directDoc.getString("uid")?.let { targetUids.add(it) }
                }
            } catch (_: Exception) {}

            try {
                val prefixSnap = firestore.collection("searchIndex")
                    .limit(100)
                    .get()
                    .await()

                prefixSnap.documents.forEach { doc ->
                    val uid = doc.getString("uid") ?: doc.id
                    val dName = doc.getString("displayNameLowercase").orEmpty()
                    val uName = doc.getString("usernameLowercase").orEmpty()
                    if (dName.contains(cleanQuery) || uName.contains(cleanQuery) || cleanQuery.contains(uName)) {
                        targetUids.add(uid)
                    }
                }
            } catch (_: Exception) {}

            targetUids.remove(currentUid)

            val profiles = mutableListOf<UserProfile>()
            for (uid in targetUids) {
                try {
                    val prof = getProfile(uid).getOrNull()
                    if (prof != null && prof.uid.isNotBlank() && canViewUserContent(prof.uid, currentUid)) {
                        profiles.add(prof)
                    }
                } catch (_: Exception) {}
            }

            Result.success(profiles)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- USER CONTENT ----

    suspend fun getUserPosts(uid: String): Result<List<SocialPost>> = withContext(Dispatchers.IO) {
        try {
            val snapshot = firestore.collection("posts")
                .whereEqualTo("authorUid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            Result.success(snapshot.toObjects(SocialPost::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUserReviews(uid: String): Result<List<DestinationReview>> = withContext(Dispatchers.IO) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return@withContext Result.success(emptyList())
        try {
            val myReviewsList = try {
                val mySnap = firestore.collection("users").document(cleanUid)
                    .collection("myReviews")
                    .get()
                    .await()
                mySnap.toObjects(DestinationReview::class.java)
            } catch (_: Exception) {
                emptyList()
            }

            val globalList = try {
                val globalSnap = firestore.collection("reviews")
                    .whereEqualTo("authorUid", cleanUid)
                    .get()
                    .await()
                globalSnap.toObjects(DestinationReview::class.java)
            } catch (_: Exception) {
                emptyList()
            }

            val combined = (myReviewsList + globalList)
                .distinctBy { it.reviewId }
                .sortedByDescending { it.createdAt }

            Result.success(combined)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun canViewUserContent(authorUid: String, viewerUid: String?): Boolean = withContext(Dispatchers.IO) {
        if (authorUid.isBlank()) return@withContext false
        if (viewerUid != null && authorUid == viewerUid) return@withContext true

        try {
            if (viewerUid != null) {
                val blockedByMe = firestore.collection("users").document(viewerUid)
                    .collection("blockedUsers").document(authorUid).get().await().exists()
                val blockedMe = firestore.collection("users").document(authorUid)
                    .collection("blockedUsers").document(viewerUid).get().await().exists()
                if (blockedByMe || blockedMe) return@withContext false
            }

            val authorProfile = getProfile(authorUid).getOrNull() ?: return@withContext false
            val visibility = authorProfile.visibility.ifBlank {
                if (authorProfile.privacySettings["isPublicProfile"] == false) ProfileVisibility.PRIVATE else ProfileVisibility.PUBLIC
            }

            if (visibility == ProfileVisibility.PUBLIC) {
                return@withContext true
            }

            if (viewerUid == null) return@withContext false

            val isFriend = firestore.collection("users").document(authorUid)
                .collection("friends").document(viewerUid).get().await().exists()

            return@withContext isFriend
        } catch (_: Exception) {
            return@withContext false
        }
    }

    suspend fun getDestinationReviews(entityId: String): Result<List<DestinationReview>> = withContext(Dispatchers.IO) {
        val cleanId = entityId.trim()
        if (cleanId.isBlank()) return@withContext Result.success(emptyList())
        val viewerUid = currentUid
        try {
            val snapshot = firestore.collection("reviews")
                .whereEqualTo("destinationId", cleanId)
                .get()
                .await()

            var list = snapshot.toObjects(DestinationReview::class.java)

            if (list.isEmpty()) {
                val fallbackSnapshot = firestore.collection("reviews")
                    .whereEqualTo("entityId", cleanId)
                    .get()
                    .await()
                list = fallbackSnapshot.toObjects(DestinationReview::class.java)
            }

            val authorizedList = list.filter { review ->
                canViewUserContent(review.authorUid, viewerUid)
            }.sortedByDescending { it.createdAt }

            Result.success(authorizedList)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getCommunityReviewsFeed(): Result<List<DestinationReview>> = withContext(Dispatchers.IO) {
        val viewerUid = currentUid
        try {
            val snapshot = firestore.collection("reviews")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()

            val list = snapshot.toObjects(DestinationReview::class.java)
            val authorizedList = list.filter { review ->
                canViewUserContent(review.authorUid, viewerUid)
            }
            Result.success(authorizedList)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPost(postId: String): Result<SocialPost?> = withContext(Dispatchers.IO) {
        try {
            val doc = firestore.collection("posts").document(postId).get().await()
            Result.success(doc.toObject(SocialPost::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPostComments(postId: String): Result<List<PostComment>> = withContext(Dispatchers.IO) {
        try {
            val snapshot = firestore.collection("posts").document(postId)
                .collection("comments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(100)
                .get()
                .await()
            Result.success(snapshot.toObjects(PostComment::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addComment(postId: String, text: String): Result<String> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        val trimmed = text.trim()
        if (trimmed.isBlank()) return@withContext Result.failure(Exception("Comment cannot be empty"))

        try {
            val commentRef = firestore.collection("posts").document(postId).collection("comments").document()
            val postRef = firestore.collection("posts").document(postId)
            val authorProfile = getProfile(uid).getOrNull()

            val comment = PostComment(
                commentId = commentRef.id,
                authorUid = uid,
                authorName = authorProfile?.displayName ?: "Traveler",
                authorUsername = authorProfile?.username ?: "",
                authorAvatarEmoji = authorProfile?.safeAvatarEmoji() ?: "🌍",
                text = trimmed,
                createdAt = System.currentTimeMillis()
            )

            firestore.runTransaction { transaction ->
                transaction.set(commentRef, comment)
                val postSnap = transaction.get(postRef)
                val currentCount = postSnap.getLong("commentCount") ?: 0
                transaction.update(postRef, "commentCount", currentCount + 1)
            }.await()

            Result.success(commentRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun likePost(postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val ref = firestore.collection("posts").document(postId)
            val likeRef = ref.collection("likes").document(uid)
            firestore.runTransaction { transaction ->
                val likeSnap = transaction.get(likeRef)
                val postSnap = transaction.get(ref)
                val currentLikes = postSnap.getLong("likeCount") ?: 0
                if (!likeSnap.exists()) {
                    transaction.set(likeRef, mapOf("uid" to uid, "createdAt" to System.currentTimeMillis()))
                    transaction.update(ref, "likeCount", currentLikes + 1)
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unlikePost(postId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val ref = firestore.collection("posts").document(postId)
            val likeRef = ref.collection("likes").document(uid)
            firestore.runTransaction { transaction ->
                val likeSnap = transaction.get(likeRef)
                val postSnap = transaction.get(ref)
                val currentLikes = postSnap.getLong("likeCount") ?: 0
                if (likeSnap.exists()) {
                    transaction.delete(likeRef)
                    transaction.update(ref, "likeCount", maxOf(0, currentLikes - 1))
                }
            }.await()
            Result.success(Unit)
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
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getFriendsActivityFeed(): Result<List<SocialPost>> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val friendsRes = getFriends(uid)
            val friends = friendsRes.getOrNull().orEmpty()
            val friendUids = friends.map { it.uid } + uid

            if (friendUids.isEmpty()) return@withContext Result.success(emptyList())

            val snapshot = firestore.collection("posts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()

            val posts = snapshot.toObjects(SocialPost::class.java).filter { it.authorUid in friendUids }
            val authorizedPosts = posts.filter { canViewUserContent(it.authorUid, uid) }
            Result.success(authorizedPosts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsAsRead(): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val snap = firestore.collection("users").document(uid).collection("notifications").get().await()
            firestore.runBatch { batch ->
                snap.documents.forEach { doc ->
                    batch.update(doc.reference, "isRead", true)
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.collection("users").document(uid).collection("notifications").document(notificationId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(
        visibility: String,
        postVisibility: String,
        activityVisibility: String,
        privacyMap: Map<String, Boolean>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val updates = mapOf(
                "visibility" to visibility,
                "privacySettings" to privacyMap.plus(
                    mapOf(
                        "postVisibility" to (postVisibility == "PUBLIC"),
                        "activityVisibility" to (activityVisibility == "PUBLIC")
                    )
                ),
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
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
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getOutgoingRequests(uid: String): Result<List<FriendRequest>> = withContext(Dispatchers.IO) {
        try {
            val snapshot = firestore.collection("users").document(uid)
                .collection("friendRequests")
                .whereEqualTo("status", "PENDING")
                .limit(50)
                .get()
                .await()
            val list = snapshot.toObjects(FriendRequest::class.java)
                .filter { it.senderUid == uid }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getFriends(uid: String): Result<List<UserProfile>> = withContext(Dispatchers.IO) {
        try {
            val friendDocs = firestore.collection("users").document(uid)
                .collection("friends")
                .limit(100)
                .get()
                .await()
            val friendUids = friendDocs.documents.mapNotNull { it.getString("friendUid") ?: it.id }
            val profiles = mutableListOf<UserProfile>()
            for (fUid in friendUids) {
                getProfile(fUid).getOrNull()?.let { profiles.add(it) }
            }
            Result.success(profiles)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getFriendshipStatus(otherUid: String): FriendshipStatusResult = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext FriendshipStatusResult(FriendshipStatus.NOT_FRIENDS, null)
        if (uid == otherUid) return@withContext FriendshipStatusResult(FriendshipStatus.FRIENDS, null)
        try {
            val blockedByMe = firestore.collection("users").document(uid)
                .collection("blockedUsers").document(otherUid).get().await().exists()
            val blockedMe = firestore.collection("users").document(otherUid)
                .collection("blockedUsers").document(uid).get().await().exists()
            if (blockedByMe || blockedMe) {
                return@withContext FriendshipStatusResult(FriendshipStatus.BLOCKED, null)
            }

            val isFriend = firestore.collection("users").document(uid)
                .collection("friends").document(otherUid).get().await().exists()
            if (isFriend) return@withContext FriendshipStatusResult(FriendshipStatus.FRIENDS, null)

            val outReqId = "${uid}_$otherUid"
            val outSnap = firestore.collection("users").document(otherUid)
                .collection("friendRequests").document(outReqId).get().await()
            if (outSnap.exists() && outSnap.getString("status") == "PENDING") {
                return@withContext FriendshipStatusResult(FriendshipStatus.REQUEST_SENT, null)
            }

            val inReqId = "${otherUid}_$uid"
            val inSnap = firestore.collection("users").document(uid)
                .collection("friendRequests").document(inReqId).get().await()
            if (inSnap.exists() && inSnap.getString("status") == "PENDING") {
                val req = inSnap.toObject(FriendRequest::class.java)?.copy(id = inReqId)
                return@withContext FriendshipStatusResult(FriendshipStatus.REQUEST_RECEIVED, req)
            }

            FriendshipStatusResult(FriendshipStatus.NOT_FRIENDS, null)
        } catch (_: Exception) {
            FriendshipStatusResult(FriendshipStatus.NOT_FRIENDS, null)
        }
    }

    suspend fun removeFriend(otherUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.runBatch { batch ->
                batch.delete(firestore.collection("users").document(uid).collection("friends").document(otherUid))
                batch.delete(firestore.collection("users").document(otherUid).collection("friends").document(uid))
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendFriendRequest(receiverUid: String, receiverName: String = ""): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (uid == receiverUid) return@withContext Result.failure(Exception("Cannot send friend request to yourself"))

        try {
            val reqId = "${uid}_$receiverUid"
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

            firestore.collection("users").document(receiverUid)
                .collection("friendRequests").document(reqId).set(request).await()

            sendNotification(
                recipientUid = receiverUid,
                type = "FRIEND_REQUEST",
                actorName = senderProfile?.displayName ?: "A traveler",
                relatedId = reqId
            )

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(request: FriendRequest): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))

        try {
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
                type = "FRIEND_ACCEPT",
                actorName = auth.currentUser?.displayName ?: "Your friend",
                relatedId = request.id
            )

            Result.success(Unit)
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
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- BLOCKING ----

    suspend fun blockUser(otherUid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.collection("users").document(uid)
                .collection("blockedUsers").document(otherUid)
                .set(mapOf("blockedUid" to otherUid, "createdAt" to System.currentTimeMillis())).await()

            firestore.runBatch { batch ->
                batch.delete(firestore.collection("users").document(uid).collection("friends").document(otherUid))
                batch.delete(firestore.collection("users").document(otherUid).collection("friends").document(uid))
            }.await()
            Result.success(Unit)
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
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- POSTS ----

    suspend fun createPost(post: SocialPost): Result<String> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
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
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPostsFeed(): Result<List<SocialPost>> = withContext(Dispatchers.IO) {
        try {
            val snapshot = firestore.collection("posts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .await()

            val posts = snapshot.toObjects(SocialPost::class.java)
            val viewerUid = currentUid
            val authorizedPosts = posts.filter { post ->
                canViewUserContent(post.authorUid, viewerUid)
            }
            Result.success(authorizedPosts)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- REVIEWS ----

    suspend fun submitReview(review: DestinationReview): Result<String> = withContext(Dispatchers.IO) {
        val uid = currentUid
        if (uid.isNullOrBlank()) {
            android.util.Log.e("SocialRepository", "submitReview failed: User not authenticated")
            return@withContext Result.failure(Exception("Not authenticated"))
        }
        if (review.rating !in 1..5) {
            return@withContext Result.failure(Exception("Rating must be between 1 and 5 stars."))
        }
        if (review.title.isBlank() || review.reviewText.isBlank()) {
            return@withContext Result.failure(Exception("Review title and text cannot be empty."))
        }

        val destId = review.destinationId.ifBlank { review.entityId }.ifBlank { "general" }
        val typeStr = review.destinationType.ifBlank { review.entityType }.ifBlank { "COUNTRY" }
        val reviewId = "${uid}_$destId"

        android.util.Log.d("SocialRepository", "Submitting review: reviewId=$reviewId, uid=$uid, destId=$destId, type=$typeStr")

        try {
            val ref = firestore.collection("reviews").document(reviewId)
            val userReviewRef = firestore.collection("users").document(uid).collection("myReviews").document(reviewId)
            val userRef = firestore.collection("users").document(uid)
            val authorProfile = getProfile(uid).getOrNull()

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
                updatedAt = System.currentTimeMillis()
            )

            firestore.runTransaction { transaction ->
                val reviewSnap = transaction.get(ref)
                val isExisting = reviewSnap.exists()
                transaction.set(ref, newReview)
                transaction.set(userReviewRef, newReview)

                if (!isExisting) {
                    val userSnap = transaction.get(userRef)
                    val currentReviews = userSnap.getLong("reviewCount") ?: 0
                    transaction.update(userRef, "reviewCount", currentReviews + 1)
                }
            }.await()

            android.util.Log.d("SocialRepository", "Successfully committed review to Firestore: $reviewId")
            Result.success(reviewId)
        } catch (e: Exception) {
            android.util.Log.e("SocialRepository", "Failed to save review to Firestore: ${e.localizedMessage}", e)
            Result.failure(e)
        }
    }

    suspend fun editReview(reviewId: String, rating: Int, title: String, reviewText: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        if (rating !in 1..5) return@withContext Result.failure(Exception("Rating must be between 1 and 5 stars."))
        if (title.isBlank() || reviewText.isBlank()) return@withContext Result.failure(Exception("Title and review cannot be empty."))
        try {
            val ref = firestore.collection("reviews").document(reviewId)
            val userReviewRef = firestore.collection("users").document(uid).collection("myReviews").document(reviewId)
            val snap = ref.get().await()
            if (snap.getString("authorUid") != uid) {
                return@withContext Result.failure(Exception("You can only edit your own reviews."))
            }
            val updates = mapOf(
                "rating" to rating,
                "title" to title.trim(),
                "reviewText" to reviewText.trim(),
                "updatedAt" to System.currentTimeMillis()
            )
            ref.update(updates).await()
            try { userReviewRef.update(updates).await() } catch (_: Exception) {}
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val ref = firestore.collection("reviews").document(reviewId)
            val userReviewRef = firestore.collection("users").document(uid).collection("myReviews").document(reviewId)
            val userRef = firestore.collection("users").document(uid)
            val snap = ref.get().await()
            if (snap.getString("authorUid") != uid) {
                return@withContext Result.failure(Exception("You can only delete your own reviews."))
            }

            firestore.runTransaction { transaction ->
                transaction.delete(ref)
                transaction.delete(userReviewRef)
                val userSnap = transaction.get(userRef)
                val currentReviews = userSnap.getLong("reviewCount") ?: 1
                transaction.update(userRef, "reviewCount", maxOf(0, currentReviews - 1))
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun likeReview(reviewId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            val ref = firestore.collection("reviews").document(reviewId)
            val snap = ref.get().await()
            val authorUid = snap.getString("authorUid").orEmpty()

            if (authorUid.isNotBlank() && !canViewUserContent(authorUid, uid)) {
                return@withContext Result.failure(Exception("You do not have permission to view or interact with this review."))
            }

            val likeRef = ref.collection("likes").document(uid)
            firestore.runTransaction { transaction ->
                val likeSnap = transaction.get(likeRef)
                val reviewSnap = transaction.get(ref)
                val currentLikes = reviewSnap.getLong("likeCount") ?: 0
                if (!likeSnap.exists()) {
                    transaction.set(likeRef, mapOf("uid" to uid, "createdAt" to System.currentTimeMillis()))
                    transaction.update(ref, "likeCount", currentLikes + 1)
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ---- NOTIFICATIONS ----

    suspend fun getNotifications(uid: String): Result<List<SocialNotification>> = withContext(Dispatchers.IO) {
        try {
            val snap = firestore.collection("users").document(uid)
                .collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            Result.success(snap.toObjects(SocialNotification::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markNotificationAsRead(notificationId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = currentUid ?: return@withContext Result.failure(Exception("Not authenticated"))
        try {
            firestore.collection("users").document(uid)
                .collection("notifications").document(notificationId)
                .update("isRead", true).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun sendNotification(recipientUid: String, type: String, actorName: String, relatedId: String) {
        val actorUid = currentUid ?: return
        try {
            val notifRef = firestore.collection("users").document(recipientUid).collection("notifications").document()
            val notif = SocialNotification(
                notificationId = notifRef.id,
                recipientUid = recipientUid,
                actorUid = actorUid,
                actorName = actorName,
                type = type,
                relatedId = relatedId
            )
            notifRef.set(notif).await()
        } catch (_: Exception) {}
    }

    companion object {
        private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,20}$")

        fun isValidUsername(username: String): Boolean = USERNAME_REGEX.matches(username.trim())
    }
}

data class FriendshipStatusResult(
    val status: String,
    val pendingRequest: FriendRequest?
)
