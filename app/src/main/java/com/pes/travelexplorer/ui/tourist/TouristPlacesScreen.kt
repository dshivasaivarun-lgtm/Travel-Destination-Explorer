package com.pes.travelexplorer.ui.tourist

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploFilterPill
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.TouristPlace
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.social.DestinationReviewsSection
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouristPlacesScreen(
    cityName: String,
    latitude: Double,
    longitude: Double,
    viewModel: TouristPlacesViewModel = viewModel(),
    onViewOnMapClick: (String, Double, Double, Int, String) -> Unit = { _, _, _, _, _ -> },
    onBackClick: () -> Unit,
    onOpenReview: (reviewId: String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var radiusMeters by rememberSaveable { mutableStateOf(5000) }

    LaunchedEffect(latitude, longitude, radiusMeters) {
        viewModel.loadTouristPlaces(latitude, longitude, radiusMeters)
    }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = "Attractions",
                subtitle = cityName,
                onBack = onBackClick,
                actions = {
                    TextButton(onClick = { onViewOnMapClick(cityName, latitude, longitude, radiusMeters, searchQuery) }) {
                        Icon(imageVector = Icons.Default.Map, contentDescription = "Places on Map", modifier = Modifier.size(Dimens.IconSm))
                        Spacer(Modifier.width(Dimens.SpaceXs))
                        Text("Map")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Data © OpenStreetMap contributors (ODbL)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Dimens.SpaceSm),
                    textAlign = TextAlign.Center
                )
            }
        }
    ) { paddingValues ->
        val reviews: @Composable () -> Unit = {
            DestinationReviewsSection(
                destinationId = "tourist_overview_$cityName",
                destinationName = "Attractions in $cityName",
                countryCode = "IN",
                destinationType = "ATTRACTION",
                onOpenReview = onOpenReview
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .imePadding()
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceSm),
                placeholder = { Text("Search tourist attractions...") },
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.ScreenPadding),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Radius", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(3000 to "3 km", 5000 to "5 km", 10000 to "10 km").forEach { (rad, label) ->
                    ExploFilterPill(
                        selected = radiusMeters == rad,
                        onClick = { radiusMeters = rad },
                        label = label
                    )
                }
            }

            when (val state = uiState) {
                is TouristPlacesUiState.Loading -> {
                    ExploSkeletonList(
                        modifier = Modifier.padding(Dimens.ScreenPadding),
                        rows = 4,
                        rowHeight = 112.dp,
                        description = "Loading attractions"
                    )
                }
                is TouristPlacesUiState.Error -> {
                    ExploErrorState(
                        message = state.message,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        onRetry = { viewModel.loadTouristPlaces(latitude, longitude, radiusMeters) }
                    )
                }
                is TouristPlacesUiState.Empty -> {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(Dimens.ScreenPadding)) {
                        item {
                            ExploEmptyState(
                                icon = Icons.Default.Place,
                                title = "No tourist attractions found within this radius.",
                                actionLabel = if (radiusMeters < 10000) "Search within 10 km" else null,
                                onAction = { radiusMeters = 10000 }
                            )
                        }
                        item { reviews() }
                    }
                }
                is TouristPlacesUiState.Success -> {
                    val filtered = remember(state.places, searchQuery) { filterNearbyPlaces(state.places, searchQuery) }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                        contentPadding = PaddingValues(Dimens.ScreenPadding),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (filtered.isEmpty()) {
                            item {
                                ExploEmptyState(
                                    icon = Icons.Default.SearchOff,
                                    title = "No matching attractions",
                                    actionLabel = "Clear search",
                                    onAction = { searchQuery = "" }
                                )
                            }
                        }
                        items(filtered) { place ->
                            TouristPlaceCard(place = place)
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
fun TouristPlaceCard(place: TouristPlace) {
    ExploCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(Dimens.CardPadding)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = place.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!place.address.isNullOrBlank()) {
                PlaceInfoRow(Icons.Default.Place, "Address", place.address)
            }
            if (!place.openingHours.isNullOrBlank()) {
                PlaceInfoRow(Icons.Default.Schedule, "Opening hours", place.openingHours)
            }
            if (!place.website.isNullOrBlank()) {
                PlaceInfoRow(Icons.Default.Language, "Website", place.website)
            }

            Text(
                text = "Coordinates: ${String.format(Locale.US, "%.4f", place.latitude)}, ${String.format(Locale.US, "%.4f", place.longitude)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Icon and text line shared by the attraction card and the map bottom sheet. */
@Composable
fun PlaceInfoRow(icon: ImageVector, description: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
        Icon(
            icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(Dimens.IconSm)
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
