package com.pes.travelexplorer.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.local.JournalEntity
import com.pes.travelexplorer.data.repository.JournalRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JournalViewModel(
    private val repository: JournalRepository
) : ViewModel() {

    val entries: StateFlow<List<JournalEntity>> =
        repository.getAllJournalEntries().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addJournalEntry(cca3: String, countryName: String, visitDate: String, notes: String, rating: Int) {
        viewModelScope.launch {
            val entry = JournalEntity(
                cca3 = cca3.uppercase(),
                countryName = countryName,
                visitDate = visitDate,
                notes = notes,
                rating = rating
            )
            repository.addJournalEntry(entry)
        }
    }

    fun deleteJournalEntry(entry: JournalEntity) {
        viewModelScope.launch {
            repository.deleteJournalEntry(entry)
        }
    }

    fun clearAllEntries() {
        viewModelScope.launch {
            repository.clearAllJournalEntries()
        }
    }
}
