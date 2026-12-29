package com.pes.travelexplorer.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "state_travel_status",
    indices = [Index(value = ["countryCode", "stateId"], unique = true)]
)
data class StateTravelEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val countryCode: String,      // e.g. "IN", "US", "FR"
    val stateId: String,          // Unique administrative division ID or name
    val stateName: String,        // e.g. "Karnataka"
    val status: String,           // "VISITED", "PLANNED", "WANT_TO_VISIT"
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
