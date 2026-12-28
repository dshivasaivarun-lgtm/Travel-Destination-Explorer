package com.pes.travelexplorer.ui.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.local.StateTravelEntity
import com.pes.travelexplorer.data.model.AdministrativeDivision
import com.pes.travelexplorer.data.model.realRegions
import com.pes.travelexplorer.data.repository.StateRepository
import com.pes.travelexplorer.data.repository.StateTravelRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private var loadJob: Job? = null

    fun loadCountry(countryCode: String) {
        val upperCode = countryCode.uppercase()
        val loaded = (_uiState.value as? CountryExplorerUiState.Success)?.countryCode
        if (loaded == upperCode && loadJob?.isActive == true) return
        currentCountryCode = upperCode
        // Only one country is observed at a time, so a slow earlier load cannot overwrite this one.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = CountryExplorerUiState.Loading
            try {
                val divisions = stateRepository.getStatesForCountry(upperCode).getOrThrow().realRegions()

                stateTravelRepository.getStatesForCountry(upperCode).collect { savedList ->
                    _uiState.value = CountryExplorerUiState.Success(
                        countryCode = upperCode,
                        divisions = divisions,
                        statuses = savedList.associateBy { it.stateId }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.value = CountryExplorerUiState.Error(
                    "Could not load states and provinces. Check your connection and try again."
                )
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
