package com.pes.travelexplorer.ui.explorer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.integration.compose.placeholder
import com.pes.travelexplorer.R
import com.pes.travelexplorer.data.local.PreferencesManager
import com.pes.travelexplorer.data.model.Country
import com.pes.travelexplorer.ui.components.CountrySearchBar
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.home.HomeUiState
import com.pes.travelexplorer.ui.home.detailsCode
import com.pes.travelexplorer.ui.theme.Dimens
import java.util.Locale

enum class ExploreMode(val label: String) {
    World("World Explorer"),
    Country("Country Explorer")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreModeSwitcher(selected: ExploreMode, onSelect: (ExploreMode) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        ExploreMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ExploreMode.entries.size),
                modifier = Modifier.heightIn(min = Dimens.TouchTarget),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    activeBorderColor = MaterialTheme.colorScheme.primary
                ),
                icon = {
                    Icon(
                        if (mode == ExploreMode.World) Icons.Default.Public else Icons.Default.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSm)
                    )
                }
            ) { Text(mode.label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

private val Country.alpha2: String?
    get() = codes?.alpha2?.trim()?.takeIf { it.matches(Regex("[A-Za-z]{2}")) }?.uppercase(Locale.ROOT)

/** Country Explorer: pick a country, then track its states and provinces. */
@Composable
fun CountryExplorerHome(
    countriesState: HomeUiState,
    onRetryCountries: () -> Unit,
    modeSwitcher: @Composable () -> Unit,
    explorerViewModel: CountryExplorerViewModel,
    progressViewModel: ExplorationProgressViewModel,
    journalCodes: List<String>,
    tripCodes: List<String>,
    onOpenRegion: (countryCode: String, regionId: String) -> Unit,
    onOpenMap: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember { PreferencesManager(context.applicationContext) }
    var selected by rememberSaveable { mutableStateOf(preferences.getExplorerCountry()) }
    var query by rememberSaveable { mutableStateOf("") }

    fun select(code: String) {
        selected = code
        preferences.saveExplorerCountry(code)
    }

    // System back returns to the country list before leaving Explore.
    // Added only while a country is open, so it registers after the app's exit handler and wins.
    if (selected.isNotBlank()) {
        BackHandler { select("") }
    }

    val countries = remember(countriesState) {
        (countriesState as? HomeUiState.Content)?.countries.orEmpty().filter { it.alpha2 != null }
    }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = ExploreMode.Country.label,
                subtitle = "Track states, provinces & regions",
                actions = {
                    IconButton(onClick = onOpenMap) { Icon(Icons.Default.Map, contentDescription = "Map") }
                    IconButton(onClick = onOpenProfile) {
                        Icon(Icons.Default.AccountCircle, contentDescription = "Profile", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
        ) {
            modeSwitcher()
            if (selected.isNotBlank()) {
                val country = countries.firstOrNull { it.alpha2 == selected }
                RegionTrackingContent(
                    countryCode = selected,
                    viewModel = explorerViewModel,
                    onOpenRegion = { onOpenRegion(selected, it) },
                    modifier = Modifier.fillMaxSize(),
                    header = {
                        SelectedCountryHeader(
                            name = country?.names?.common ?: countryDisplayName(selected),
                            code = selected,
                            flagUrl = country?.flag?.urlPng,
                            onChange = { select("") }
                        )
                    }
                )
            } else {
                CountrySearchBar(query, onQueryChange = { query = it })
                val filtered = remember(countries, query) {
                    val text = query.trim()
                    countries.filter { country ->
                        text.isEmpty() ||
                            country.names?.common?.contains(text, ignoreCase = true) == true ||
                            country.alpha2.equals(text, ignoreCase = true) ||
                            country.detailsCode().equals(text, ignoreCase = true)
                    }
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = Dimens.SpaceXl),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
                ) {
                    if (query.isBlank()) {
                        item(key = "progress") {
                            ExplorationProgressCard(progressViewModel, journalCodes, tripCodes, onOpenCountry = ::select)
                        }
                    }
                    item(key = "heading") {
                        Text("Choose a country", style = MaterialTheme.typography.titleMedium)
                    }
                    when (countriesState) {
                        HomeUiState.Loading -> item(key = "loading") {
                            ExploSkeletonList(rows = 5, description = stringResource(R.string.explore_loading))
                        }
                        HomeUiState.Error -> item(key = "error") {
                            ExploErrorState(
                                title = "Can't load countries",
                                message = stringResource(R.string.explore_error),
                                onRetry = onRetryCountries
                            )
                        }
                        is HomeUiState.Content -> if (filtered.isEmpty()) {
                            item(key = "empty") {
                                ExploEmptyState(
                                    icon = Icons.Default.Search,
                                    title = if (countries.isEmpty()) "No countries available" else "No matching country",
                                    message = if (countries.isEmpty()) null else "Try a name or country code.",
                                    actionLabel = if (countries.isEmpty()) "Retry" else null,
                                    onAction = if (countries.isEmpty()) onRetryCountries else null
                                )
                            }
                        } else {
                            items(filtered, key = { it.alpha2!! }) { country ->
                                CountryPickerRow(country) { select(country.alpha2!!) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountryPickerRow(country: Country, onClick: () -> Unit) {
    ExploCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(Dimens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            Flag(country.flag?.urlPng)
            Column(Modifier.weight(1f)) {
                Text(country.names?.common.orEmpty(), style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(country.alpha2, country.detailsCode()).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SelectedCountryHeader(name: String, code: String, flagUrl: String?, onChange: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
    ) {
        Flag(flagUrl)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleLarge)
            Text(code, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onChange) { Text("Change country") }
    }
}

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun Flag(url: String?) {
    GlideImage(
        model = url?.takeIf { it.isNotBlank() },
        contentDescription = null,
        modifier = Modifier.size(44.dp, 30.dp),
        contentScale = ContentScale.Fit,
        loading = placeholder(android.R.drawable.ic_menu_gallery),
        failure = placeholder(android.R.drawable.ic_menu_gallery)
    )
}
