package com.pes.travelexplorer.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StateTravelDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStateStatus(status: StateTravelEntity): Long

    @Query("SELECT * FROM state_travel_status WHERE countryCode = :countryCode ORDER BY stateName ASC")
    fun getStatesForCountry(countryCode: String): Flow<List<StateTravelEntity>>

    @Query("SELECT * FROM state_travel_status WHERE countryCode = :countryCode AND stateId = :stateId LIMIT 1")
    suspend fun getStateStatus(countryCode: String, stateId: String): StateTravelEntity?

    @Query("SELECT * FROM state_travel_status")
    fun getAllStatuses(): Flow<List<StateTravelEntity>>

    @Delete
    suspend fun deleteStateStatus(status: StateTravelEntity)

    @Query("DELETE FROM state_travel_status WHERE countryCode = :countryCode AND stateId = :stateId")
    suspend fun deleteStateStatusById(countryCode: String, stateId: String)

    @Query("DELETE FROM state_travel_status")
    suspend fun clearAllStateStatuses()
}
