package com.pes.travelexplorer.ui.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.local.StateTravelEntity
import com.pes.travelexplorer.data.model.AdministrativeDivision
import com.pes.travelexplorer.data.repository.StateRepository
import com.pes.travelexplorer.data.repository.StateTravelRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface CountryExplorerUiState {
    object Loading : CountryExplorerUiState
    data class Success(
        val countryCode: String,
        val divisions: List<AdministrativeDivision>,
        val statuses: Map<String, StateTravelEntity>
    ) : CountryExplorerUiState
    data class Error(val message: String) : CountryExplorerUiState
}

class CountryExplorerViewModel(
    private val stateRepository: StateRepository = StateRepository(),
    private val stateTravelRepository: StateTravelRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<CountryExplorerUiState>(CountryExplorerUiState.Loading)
    val uiState: StateFlow<CountryExplorerUiState> = _uiState.asStateFlow()

    private var currentCountryCode: String = ""

    fun loadCountry(countryCode: String) {
        val upperCode = countryCode.uppercase()
        currentCountryCode = upperCode
        viewModelScope.launch {
            _uiState.value = CountryExplorerUiState.Loading
            try {
                val divisionsResult = stateRepository.getStatesForCountry(upperCode)
                val divisions = divisionsResult.getOrNull() ?: emptyList<AdministrativeDivision>()

                stateTravelRepository.getStatesForCountry(upperCode).collect { savedList ->
                    val statusMap = savedList.associateBy { it.stateId }
                    _uiState.value = CountryExplorerUiState.Success(
                        countryCode = upperCode,
                        divisions = divisions,
                        statuses = statusMap
                    )
                }
            } catch (e: Exception) {
                _uiState.value = CountryExplorerUiState.Error(e.localizedMessage ?: "Failed to load administrative divisions")
            }
        }
    }

    fun updateStatus(stateId: String, stateName: String, status: String) {
        viewModelScope.launch {
            stateTravelRepository.upsertStateStatus(
                countryCode = currentCountryCode,
                stateId = stateId,
                stateName = stateName,
                status = status
            )
        }
    }

    fun removeStatus(stateId: String) {
        viewModelScope.launch {
            stateTravelRepository.deleteStateStatus(currentCountryCode, stateId)
        }
    }
}
