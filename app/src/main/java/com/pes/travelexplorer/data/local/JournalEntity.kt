package com.pes.travelexplorer.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "visited_journal")
data class JournalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val cca3: String,
    val countryName: String,
    val visitDate: String,
    val notes: String = "",
    val rating: Int = 5,
    val photoUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
