package com.pes.travelexplorer.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface JournalDao {
    @Insert
    suspend fun insertJournalEntry(entry: JournalEntity): Long

    @Query("SELECT * FROM visited_journal ORDER BY visitDate DESC, createdAt DESC")
    fun getAllJournalEntries(): Flow<List<JournalEntity>>

    @Query("SELECT * FROM visited_journal WHERE cca3 = :cca3 ORDER BY visitDate DESC")
    fun getJournalEntriesByCountry(cca3: String): Flow<List<JournalEntity>>

    @Delete
    suspend fun deleteJournalEntry(entry: JournalEntity)

    @Query("DELETE FROM visited_journal")
    suspend fun deleteAllJournalEntries()
}
