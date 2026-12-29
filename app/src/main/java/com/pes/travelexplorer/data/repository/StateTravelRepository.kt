package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.local.StateTravelDao
import com.pes.travelexplorer.data.local.StateTravelEntity
import kotlinx.coroutines.flow.Flow

class StateTravelRepository(
    private val stateTravelDao: StateTravelDao
) {
    fun getStatesForCountry(countryCode: String): Flow<List<StateTravelEntity>> {
        return stateTravelDao.getStatesForCountry(countryCode)
    }

    fun getAllStatuses(): Flow<List<StateTravelEntity>> = stateTravelDao.getAllStatuses()

    suspend fun upsertStateStatus(
        countryCode: String,
        stateId: String,
        stateName: String,
        status: String,
        notes: String = ""
    ): Long {
        val entity = StateTravelEntity(
            countryCode = countryCode.uppercase(),
            stateId = stateId,
            stateName = stateName,
            status = status.uppercase(),
            notes = notes
        )
        return stateTravelDao.upsertStateStatus(entity)
    }

    suspend fun deleteStateStatus(countryCode: String, stateId: String) {
        stateTravelDao.deleteStateStatusById(countryCode.uppercase(), stateId)
    }

    suspend fun clearAll() {
        stateTravelDao.clearAllStateStatuses()
    }
}
