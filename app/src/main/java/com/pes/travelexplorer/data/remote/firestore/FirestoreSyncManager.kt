package com.pes.travelexplorer.data.remote.firestore

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class FirestoreSyncManager(
    private val firestore: FirebaseFirestore? = try { FirebaseFirestore.getInstance() } catch (_: Exception) { null },
    private val auth: FirebaseAuth? = try { FirebaseAuth.getInstance() } catch (_: Exception) { null }
) {
    private val uid: String?
        get() = try { auth?.currentUser?.uid } catch (_: Exception) { null }

    suspend fun syncWishlist(items: List<Map<String, Any>>) {
        val db = firestore ?: return
        val currentUid = uid ?: return
        val batch = db.batch()
        val ref = db.collection("users").document(currentUid).collection("wishlist")

        for (item in items) {
            val id = item["cca3"] as? String ?: continue
            val docRef = ref.document(id)
            batch.set(docRef, item)
        }
        try {
            batch.commit().await()
        } catch (_: Exception) {}
    }

    suspend fun syncTrips(items: List<Map<String, Any>>) {
        val db = firestore ?: return
        val currentUid = uid ?: return
        val batch = db.batch()
        val ref = db.collection("users").document(currentUid).collection("trips")

        for (item in items) {
            val id = (item["id"] as? Number)?.toString() ?: continue
            val docRef = ref.document(id)
            batch.set(docRef, item)
        }
        try {
            batch.commit().await()
        } catch (_: Exception) {}
    }

    suspend fun syncJournal(items: List<Map<String, Any>>) {
        val db = firestore ?: return
        val currentUid = uid ?: return
        val batch = db.batch()
        val ref = db.collection("users").document(currentUid).collection("travelJournal")

        for (item in items) {
            val id = (item["id"] as? Number)?.toString() ?: continue
            val docRef = ref.document(id)
            batch.set(docRef, item)
        }
        try {
            batch.commit().await()
        } catch (_: Exception) {}
    }

    suspend fun syncStateTravel(items: List<Map<String, Any>>) {
        val db = firestore ?: return
        val currentUid = uid ?: return
        val batch = db.batch()
        val ref = db.collection("users").document(currentUid).collection("stateTravel")

        for (item in items) {
            val stateId = item["stateId"] as? String ?: continue
            val docRef = ref.document(stateId)
            batch.set(docRef, item)
        }
        try {
            batch.commit().await()
        } catch (_: Exception) {}
    }
}
