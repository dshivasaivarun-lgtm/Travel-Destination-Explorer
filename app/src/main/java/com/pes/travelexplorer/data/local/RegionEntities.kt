package com.pes.travelexplorer.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A user's private review of one first-level administrative region. Stored on the device only,
 * separate from community (Firestore) country reviews. ownerUid is "" for a guest.
 */
@Entity(tableName = "region_reviews", primaryKeys = ["ownerUid", "countryCode", "regionId"])
data class RegionReviewEntity(
    val ownerUid: String,
    val countryCode: String,
    val regionId: String,
    val countryName: String,
    val regionName: String,
    val rating: Int,
    val reviewText: String,
    val travelTips: String,
    val createdAt: Long,
    val updatedAt: Long
)

/** A place the user visited inside a region. rating 0 means not rated. */
@Entity(
    tableName = "region_places",
    indices = [Index(value = ["ownerUid", "countryCode", "regionId", "nameKey", "category"], unique = true)]
)
data class RegionPlaceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val ownerUid: String,
    val countryCode: String,
    val regionId: String,
    val name: String,
    val nameKey: String,
    val category: String,
    val description: String,
    val visitDate: String,
    val rating: Int,
    val notes: String,
    val createdAt: Long
)
