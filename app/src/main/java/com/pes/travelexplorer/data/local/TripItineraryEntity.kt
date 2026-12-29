package com.pes.travelexplorer.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "trip_itinerary",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class TripItineraryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val tripId: Int,
    val dayNumber: Int = 1,
    val placeName: String,
    val placeCategory: String = "Attraction",
    val notes: String = "",
    val estimatedCost: Double = 0.0,
    val lat: Double? = null,
    val lon: Double? = null
)
