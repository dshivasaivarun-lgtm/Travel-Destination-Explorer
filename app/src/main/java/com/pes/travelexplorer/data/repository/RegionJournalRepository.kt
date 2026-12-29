package com.pes.travelexplorer.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.pes.travelexplorer.data.local.RegionDao
import com.pes.travelexplorer.data.local.RegionPlaceEntity
import com.pes.travelexplorer.data.local.RegionReviewEntity
import com.pes.travelexplorer.data.model.RegionValidation

/** Personal region reviews and visited places of one account ([ownerUid], "" for a guest). */
class RegionJournalRepository(
    private val dao: RegionDao,
    val ownerUid: String
) {
    fun observeReview(countryCode: String, regionId: String) = dao.observeReview(ownerUid, countryCode, regionId)

    fun observePlaces(countryCode: String, regionId: String) = dao.observePlaces(ownerUid, countryCode, regionId)

    /** One review per account and region: saving again replaces it and keeps its creation time. */
    suspend fun saveReview(
        countryCode: String,
        countryName: String,
        regionId: String,
        regionName: String,
        rating: Int,
        text: String,
        tips: String,
        existing: RegionReviewEntity?
    ) {
        RegionValidation.reviewError(rating, text, tips)?.let { throw IllegalArgumentException(it) }
        val now = System.currentTimeMillis()
        dao.upsertReview(
            RegionReviewEntity(
                ownerUid, countryCode, regionId, countryName, regionName, rating,
                text.trim(), tips.trim(), existing?.createdAt ?: now, now
            )
        )
    }

    suspend fun deleteReview(countryCode: String, regionId: String) = dao.deleteReview(ownerUid, countryCode, regionId)

    /** Returns false when this region already has a place with that name and category. */
    suspend fun savePlace(place: RegionPlaceEntity): Boolean {
        val clean = place.copy(
            ownerUid = ownerUid,
            name = place.name.trim(),
            nameKey = RegionValidation.nameKey(place.name),
            description = place.description.trim(),
            notes = place.notes.trim()
        )
        return try {
            if (clean.id == 0) dao.insertPlace(clean) else dao.updatePlace(clean)
            true
        } catch (_: SQLiteConstraintException) {
            false
        }
    }

    suspend fun deletePlace(id: Int) = dao.deletePlace(id, ownerUid)
}
