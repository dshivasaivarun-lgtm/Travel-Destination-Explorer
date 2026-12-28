package com.pes.travelexplorer.ui.explorer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.pes.travelexplorer.data.local.RegionDao
import com.pes.travelexplorer.data.local.RegionPlaceEntity
import com.pes.travelexplorer.data.local.RegionReviewEntity
import com.pes.travelexplorer.data.model.AdministrativeDivision
import com.pes.travelexplorer.data.model.realRegions
import com.pes.travelexplorer.data.model.regionKey
import com.pes.travelexplorer.data.repository.CityRepository
import com.pes.travelexplorer.data.repository.RegionJournalRepository
import com.pes.travelexplorer.data.repository.StateRepository
import com.pes.travelexplorer.data.repository.StateTravelRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SAVE_FAILED = "Could not save your changes. Please try again."

data class RegionDetailState(
    val loading: Boolean = true,
    val region: AdministrativeDivision? = null,
    val loadError: String? = null,
    val status: String? = null,
    val review: RegionReviewEntity? = null,
    val places: List<RegionPlaceEntity> = emptyList(),
    val citySuggestions: List<String> = emptyList(),
    val isGuest: Boolean = true,
    val message: String? = null
)

class RegionDetailViewModel(
    private val dao: RegionDao,
    private val travel: StateTravelRepository,
    private val states: StateRepository = StateRepository(),
    private val cities: CityRepository = CityRepository(),
    private val currentUid: () -> String = {
        runCatching { FirebaseAuth.getInstance().currentUser?.takeUnless { it.isAnonymous }?.uid }
            .getOrNull().orEmpty()
    }
) : ViewModel() {

    private val _state = MutableStateFlow(RegionDetailState())
    val state = _state.asStateFlow()

    private var countryCode = ""
    private var regionId = ""
    private var journal: RegionJournalRepository? = null
    private var loadJob: Job? = null
    private var citiesRequested = false

    fun load(country: String, region: String) {
        val code = country.uppercase()
        val uid = currentUid()
        if (code == countryCode && region == regionId && journal?.ownerUid == uid && loadJob?.isActive == true) return
        countryCode = code
        regionId = region
        val repository = RegionJournalRepository(dao, uid)
        journal = repository
        citiesRequested = false
        loadJob?.cancel()
        _state.value = RegionDetailState(isGuest = uid.isBlank())
        loadJob = viewModelScope.launch {
            launch {
                repository.observeReview(code, region).collect { review -> _state.update { it.copy(review = review) } }
            }
            launch {
                repository.observePlaces(code, region).collect { places -> _state.update { it.copy(places = places) } }
            }
            launch {
                travel.getStatesForCountry(code).collect { list ->
                    _state.update { s -> s.copy(status = list.firstOrNull { it.stateId == region }?.status) }
                }
            }
            loadRegion()
        }
    }

    fun retry() {
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch { loadRegion() }
    }

    private suspend fun loadRegion() {
        states.getStatesForCountry(countryCode).fold(
            onSuccess = { list ->
                val region = list.realRegions().firstOrNull { it.regionKey() == regionId }
                _state.update {
                    it.copy(
                        loading = false,
                        region = region,
                        loadError = if (region == null) "This region is no longer listed." else null
                    )
                }
            },
            onFailure = {
                _state.update {
                    it.copy(loading = false, loadError = "Could not load this region. Check your connection.")
                }
            }
        )
    }

    /** City names from PlaceDB, offered while adding a city. Suggestions only, so failures are silent. */
    fun loadCitySuggestions() {
        if (citiesRequested) return
        citiesRequested = true
        viewModelScope.launch {
            cities.getCitiesForDivision(countryCode, regionId)
                .onSuccess { list ->
                    _state.update { s -> s.copy(citySuggestions = list.mapNotNull { it.name }.distinct()) }
                }
                .onFailure { citiesRequested = false }
        }
    }

    fun setStatus(status: String?) = change {
        val name = _state.value.region?.name ?: return@change
        if (status == null) travel.deleteStateStatus(countryCode, regionId)
        else travel.upsertStateStatus(countryCode, regionId, name, status)
    }

    /** [onResult] gets null when saved, otherwise why it was not, so the form can stay open. */
    fun saveReview(countryName: String, rating: Int, text: String, tips: String, onResult: (String?) -> Unit) =
        save(onResult) {
            val name = _state.value.region?.name ?: _state.value.review?.regionName
            val repository = journal
            if (name == null || repository == null) {
                SAVE_FAILED
            } else {
                repository.saveReview(countryCode, countryName, regionId, name, rating, text, tips, _state.value.review)
                null
            }
        }

    fun deleteReview() = change { journal?.deleteReview(countryCode, regionId) }

    /** [place] with id 0 is new. */
    fun savePlace(place: RegionPlaceEntity, onResult: (String?) -> Unit) = save(onResult) {
        val saved = journal?.savePlace(place.copy(countryCode = countryCode, regionId = regionId))
        when (saved) {
            null -> SAVE_FAILED
            false -> "\"${place.name.trim()}\" is already in this region's ${place.category} places."
            else -> null
        }
    }

    private fun save(onResult: (String?) -> Unit, block: suspend () -> String?) {
        viewModelScope.launch {
            val error = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SAVE_FAILED
            }
            onResult(error)
        }
    }

    fun deletePlace(id: Int) = change { journal?.deletePlace(id) }

    fun clearMessage() = _state.update { it.copy(message = null) }

    private fun change(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(message = SAVE_FAILED) }
            }
        }
    }
}
