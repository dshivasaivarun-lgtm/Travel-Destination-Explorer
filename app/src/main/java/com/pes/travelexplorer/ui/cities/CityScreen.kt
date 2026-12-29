package com.pes.travelexplorer.ui.cities

import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.runtime.saveable.rememberSaveable
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.City
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.social.DestinationReviewsSection
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CityScreen(
    countryCode: String,
    admin1Id: String,
    stateName: String,
    viewModel: CityViewModel = viewModel(),
    onTouristPlacesClick: (String, Double, Double) -> Unit,
    onBackClick: () -> Unit,
    onOpenReview: (reviewId: String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(countryCode, admin1Id) {
        viewModel.loadCities(countryCode, admin1Id)
    }

    Scaffold(
        topBar = {
            ExploTopBar(title = "Cities in $stateName", onBack = onBackClick)
        }
    ) { paddingValues ->
        val reviews: @Composable () -> Unit = {
            DestinationReviewsSection(
                destinationId = "city_overview_${countryCode}_$admin1Id",
                destinationName = "Cities in $stateName",
                countryCode = countryCode,
                destinationType = "CITY",
                onOpenReview = onOpenReview
            )
        }
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .consumeWindowInsets(paddingValues)
            .imePadding()

        when (val state = uiState) {
            is CityUiState.Loading -> {
                ExploSkeletonList(
                    modifier = contentModifier.padding(Dimens.ScreenPadding),
                    description = "Loading cities"
                )
            }
            is CityUiState.Error -> {
                ExploErrorState(
                    message = state.message,
                    modifier = contentModifier,
                    onRetry = { viewModel.loadCities(countryCode, admin1Id) }
                )
            }
            is CityUiState.Empty -> {
                LazyColumn(modifier = contentModifier, contentPadding = PaddingValues(Dimens.ScreenPadding)) {
                    item {
                        ExploEmptyState(
                            icon = Icons.Default.LocationCity,
                            title = "No cities found for this administrative division."
                        )
                    }
                    item { reviews() }
                }
            }
            is CityUiState.Success -> {
                val filteredCities = remember(state.cities, searchQuery) {
                    state.cities.filter { it.name?.contains(searchQuery, ignoreCase = true) == true }
                }

                Column(modifier = contentModifier) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceSm),
                        placeholder = { Text("Search cities...") },
                        leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm),
                        contentPadding = PaddingValues(Dimens.ScreenPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (filteredCities.isEmpty()) {
                            item {
                                ExploEmptyState(
                                    icon = Icons.Default.SearchOff,
                                    title = "No matching cities",
                                    actionLabel = "Clear search",
                                    onAction = { searchQuery = "" }
                                )
                            }
                        } else {
                            item {
                                Text(
                                    "${filteredCities.size} of ${state.cities.size} cities",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(filteredCities) { city ->
                            CityItemCard(city = city, onTouristPlacesClick = onTouristPlacesClick)
                        }
                        item {
                            Spacer(modifier = Modifier.height(Dimens.SpaceLg))
                            reviews()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CityItemCard(city: City, onTouristPlacesClick: (String, Double, Double) -> Unit) {
    val hasLocation = city.latitude != null && city.longitude != null &&
        com.pes.travelexplorer.utils.validCoordinates(city.latitude, city.longitude)
    ExploCard(
        modifier = Modifier.fillMaxWidth(),
        enabled = hasLocation,
        onClick = onClick@{
            val lat = city.latitude ?: return@onClick
            val lon = city.longitude ?: return@onClick
            onTouristPlacesClick(city.name ?: "City", lat, lon)
        }
    ) {
        Row(
            modifier = Modifier
                .padding(Dimens.CardPadding)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)
            ) {
                Text(
                    text = city.name ?: "Unknown City",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (city.population != null) {
                    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
                    val formattedPop = NumberFormat.getNumberInstance(locale).format(city.population)
                    Text(
                        text = "Population: $formattedPop",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (city.latitude != null && city.longitude != null) {
                    Text(
                        text = "Coordinates: ${String.format(Locale.US, "%.2f", city.latitude)}, ${String.format(Locale.US, "%.2f", city.longitude)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!hasLocation) {
                    Text(
                        text = "Attractions unavailable: no location",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (hasLocation) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
