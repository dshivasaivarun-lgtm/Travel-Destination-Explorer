package com.pes.travelexplorer.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RegionDao {

    @Query("SELECT * FROM region_reviews WHERE ownerUid = :ownerUid AND countryCode = :countryCode AND regionId = :regionId")
    fun observeReview(ownerUid: String, countryCode: String, regionId: String): Flow<RegionReviewEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReview(review: RegionReviewEntity)

    @Query("DELETE FROM region_reviews WHERE ownerUid = :ownerUid AND countryCode = :countryCode AND regionId = :regionId")
    suspend fun deleteReview(ownerUid: String, countryCode: String, regionId: String)

    @Query("SELECT * FROM region_places WHERE ownerUid = :ownerUid AND countryCode = :countryCode AND regionId = :regionId ORDER BY createdAt DESC")
    fun observePlaces(ownerUid: String, countryCode: String, regionId: String): Flow<List<RegionPlaceEntity>>

    /** Aborts on a duplicate name and category within the region. */
    @Insert
    suspend fun insertPlace(place: RegionPlaceEntity): Long

    @Update
    suspend fun updatePlace(place: RegionPlaceEntity)

    @Query("DELETE FROM region_places WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun deletePlace(id: Int, ownerUid: String)
}
