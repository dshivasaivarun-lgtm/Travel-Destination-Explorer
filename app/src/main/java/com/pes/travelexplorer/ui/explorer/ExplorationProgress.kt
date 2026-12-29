package com.pes.travelexplorer.ui.explorer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.model.TrackedRegion
import com.pes.travelexplorer.data.model.realRegions
import com.pes.travelexplorer.data.model.summarizeExploration
import com.pes.travelexplorer.data.repository.StateRepository
import com.pes.travelexplorer.data.repository.StateTravelRepository
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.PlannedOrange
import com.pes.travelexplorer.ui.theme.VisitedGreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

/** Tracked regions of every country, plus how many regions each tracked country has. */
class ExplorationProgressViewModel(
    stateTravelRepository: StateTravelRepository,
    private val stateRepository: StateRepository = StateRepository()
) : ViewModel() {

    private val _totals = MutableStateFlow<Map<String, Int>>(emptyMap())
    val totals = _totals.asStateFlow()

    val regions = stateTravelRepository.getAllStatuses()
        .map { list -> list.map { TrackedRegion(it.countryCode, it.stateId, it.status) } }
        .onEach { loadTotals(it.map { region -> region.countryCode }.toSet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun loadTotals(countryCodes: Set<String>) {
        viewModelScope.launch {
            countryCodes.filterNot { it in _totals.value }.forEach { code ->
                // Served from the region cache when possible.
                stateRepository.getStatesForCountry(code).onSuccess {
                    _totals.value = _totals.value + (code to it.realRegions().size)
                }
            }
        }
    }
}

// ISO 3166-1 data ships with Android, so codes and names need no network call.
private val alpha2ByAlpha3: Map<String, String> by lazy {
    Locale.getISOCountries().associateBy { code ->
        runCatching { Locale("", code).isO3Country }.getOrDefault(code)
    }
}

internal fun countryDisplayName(alpha2: String): String =
    Locale("", alpha2).getDisplayCountry(Locale.ENGLISH).ifBlank { alpha2 }

/** Country and region progress. Journal and trip codes are alpha-3. */
@Composable
fun ExplorationProgressCard(
    viewModel: ExplorationProgressViewModel,
    journalCodes: List<String>,
    tripCodes: List<String>,
    modifier: Modifier = Modifier,
    onOpenCountry: ((String) -> Unit)? = null
) {
    val regions by viewModel.regions.collectAsState()
    val totals by viewModel.totals.collectAsState()
    val summary = remember(regions, journalCodes, tripCodes) {
        fun toAlpha2(codes: List<String>) = codes.mapNotNull { alpha2ByAlpha3[it.uppercase(Locale.ROOT)] }.toSet()
        summarizeExploration(regions, toAlpha2(journalCodes), toAlpha2(tripCodes))
    }
    val allCountries = remember { Locale.getISOCountries().size }
    var expanded by rememberSaveable { mutableStateOf(false) }

    ExploCard(modifier = modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
        ) {
            Text("Your exploration", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)) {
                ProgressFigure("Countries visited", summary.countriesVisited.size, VisitedGreen, Modifier.weight(1f))
                ProgressFigure("Countries planned", summary.countriesPlanned.size, PlannedOrange, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)) {
                ProgressFigure("States/provinces visited", summary.regionsVisited, VisitedGreen, Modifier.weight(1f))
                ProgressFigure("States/provinces planned", summary.regionsPlanned, PlannedOrange, Modifier.weight(1f))
            }
            val overall = summary.countriesVisited.size.toFloat() / allCountries
            LinearProgressIndicator(progress = { overall }, modifier = Modifier.fillMaxWidth())
            Text(
                "${summary.countriesVisited.size} of $allCountries countries and territories visited",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (summary.perCountry.isNotEmpty()) {
                TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = Dimens.TouchTarget)) {
                    Text(if (expanded) "Hide progress by country" else "Show progress by country")
                }
            }
            if (expanded) {
                summary.perCountry.forEach { country ->
                    val total = totals[country.countryCode]
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                countryDisplayName(country.countryCode),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (onOpenCountry != null) {
                                TextButton(onClick = { onOpenCountry(country.countryCode) }) { Text("Open") }
                            }
                        }
                        if (total != null && total > 0) {
                            LinearProgressIndicator(
                                progress = { (country.visited.toFloat() / total).coerceAtMost(1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = VisitedGreen
                            )
                        }
                        Text(
                            "${country.visited}${total?.let { " of $it" }.orEmpty()} visited · " +
                                "${country.planned} planned · ${country.wanted} want to visit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressFigure(label: String, value: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier) {
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
