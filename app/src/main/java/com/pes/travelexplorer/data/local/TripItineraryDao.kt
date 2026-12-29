package com.pes.travelexplorer.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TripItineraryDao {
    @Insert
    suspend fun insertItineraryItem(item: TripItineraryEntity): Long

    @Query("SELECT * FROM trip_itinerary WHERE tripId = :tripId ORDER BY dayNumber ASC, id ASC")
    fun getItineraryForTrip(tripId: Int): Flow<List<TripItineraryEntity>>

    @Delete
    suspend fun deleteItineraryItem(item: TripItineraryEntity)

    @Query("DELETE FROM trip_itinerary WHERE tripId = :tripId")
    suspend fun deleteItineraryForTrip(tripId: Int)
}
