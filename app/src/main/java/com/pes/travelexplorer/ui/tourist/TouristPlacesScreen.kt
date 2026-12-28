package com.pes.travelexplorer.ui.tourist

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var radiusMeters by remember { mutableStateOf(5000) }

    LaunchedEffect(latitude, longitude, radiusMeters) {
        viewModel.loadTouristPlaces(latitude, longitude, radiusMeters)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tourist Attractions in $cityName", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onViewOnMapClick(cityName, latitude, longitude, radiusMeters, searchQuery) }) {
                        Icon(imageVector = Icons.Default.Map, contentDescription = "Places on Map", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Data © OpenStreetMap contributors (ODbL)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search tourist attractions...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Radius:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                listOf(3000 to "3 km", 5000 to "5 km", 10000 to "10 km").forEach { (rad, label) ->
                    val isSelected = radiusMeters == rad
                    FilterChip(
                        selected = isSelected,
                        onClick = { radiusMeters = rad },
                        label = { Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (val state = uiState) {
                is TouristPlacesUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is TouristPlacesUiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = state.message, color = MaterialTheme.colorScheme.error, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.loadTouristPlaces(latitude, longitude, radiusMeters) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                is TouristPlacesUiState.Empty -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "No tourist attractions found within this radius.")
                            Spacer(modifier = Modifier.height(16.dp))
                            DestinationReviewsSection(
                                destinationId = "tourist_overview_$cityName",
                                destinationName = "Attractions in $cityName",
                                countryCode = "IN",
                                destinationType = "ATTRACTION"
                            )
                        }
                    }
                }
                is TouristPlacesUiState.Success -> {
                    val filtered = filterNearbyPlaces(state.places, searchQuery)

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered) { place ->
                            TouristPlaceCard(place = place)
                        }
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            DestinationReviewsSection(
                                destinationId = "tourist_overview_$cityName",
                                destinationName = "Attractions in $cityName",
                                countryCode = "IN",
                                destinationType = "ATTRACTION"
                            )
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
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = place.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!place.address.isNullOrBlank()) {
                Text(
                    text = "📍 ${place.address}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!place.openingHours.isNullOrBlank()) {
                Text(
                    text = "🕒 Hours: ${place.openingHours}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!place.website.isNullOrBlank()) {
                Text(
                    text = "🌐 ${place.website}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Coordinates: ${String.format(Locale.US, "%.4f", place.latitude)}, ${String.format(Locale.US, "%.4f", place.longitude)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
