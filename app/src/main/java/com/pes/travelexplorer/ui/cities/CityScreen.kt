package com.pes.travelexplorer.ui.cities

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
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
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(countryCode, admin1Id) {
        viewModel.loadCities(countryCode, admin1Id)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cities in $stateName", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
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
                placeholder = { Text("Search cities...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (val state = uiState) {
                is CityUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is CityUiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = state.message, color = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.loadCities(countryCode, admin1Id) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                is CityUiState.Empty -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "No cities found for this administrative division.")
                            Spacer(modifier = Modifier.height(16.dp))
                            DestinationReviewsSection(
                                destinationId = "city_overview_${countryCode}_$admin1Id",
                                destinationName = "Cities in $stateName",
                                countryCode = countryCode,
                                destinationType = "CITY"
                            )
                        }
                    }
                }
                is CityUiState.Success -> {
                    val filteredCities = state.cities.filter {
                        it.name?.contains(searchQuery, ignoreCase = true) == true
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredCities) { city ->
                            CityItemCard(city = city, onTouristPlacesClick = onTouristPlacesClick)
                        }
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            DestinationReviewsSection(
                                destinationId = "city_overview_${countryCode}_$admin1Id",
                                destinationName = "Cities in $stateName",
                                countryCode = countryCode,
                                destinationType = "CITY"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CityItemCard(city: City, onTouristPlacesClick: (String, Double, Double) -> Unit) {
    ExploCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = city.latitude != null && city.longitude != null &&
                com.pes.travelexplorer.utils.validCoordinates(city.latitude, city.longitude)) {
                val lat = city.latitude ?: return@clickable
                val lon = city.longitude ?: return@clickable
                onTouristPlacesClick(city.name ?: "City", lat, lon)
            }
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = city.name ?: "Unknown City",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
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
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
