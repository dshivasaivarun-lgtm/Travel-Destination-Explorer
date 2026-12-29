package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.local.JournalDao
import com.pes.travelexplorer.data.local.JournalEntity
import kotlinx.coroutines.flow.Flow

class JournalRepository(
    private val journalDao: JournalDao
) {
    fun getAllJournalEntries(): Flow<List<JournalEntity>> {
        return journalDao.getAllJournalEntries()
    }

    fun getJournalEntriesByCountry(cca3: String): Flow<List<JournalEntity>> {
        return journalDao.getJournalEntriesByCountry(cca3)
    }

    suspend fun addJournalEntry(entry: JournalEntity): Long {
        return journalDao.insertJournalEntry(entry)
    }

    suspend fun deleteJournalEntry(entry: JournalEntity) {
        journalDao.deleteJournalEntry(entry)
    }

    suspend fun clearAllJournalEntries() {
        journalDao.deleteAllJournalEntries()
    }
}
