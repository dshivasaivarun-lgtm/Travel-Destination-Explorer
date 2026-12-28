package com.pes.travelexplorer.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.pes.travelexplorer.R
import com.pes.travelexplorer.data.local.PreferencesManager
import com.pes.travelexplorer.data.model.Country
import com.pes.travelexplorer.data.photos.DestinationPhotos
import com.pes.travelexplorer.ui.components.*

enum class TravelInterest(val label: String, val icon: ImageVector, val keywords: List<String>) {
    ALL("All Interests", Icons.Default.Public, emptyList()),
    NATURE("Nature & Parks", Icons.Default.Forest, listOf("Switzerland", "New Zealand", "Canada", "Norway", "Costa Rica", "Nepal")),
    HISTORY("History & Heritage", Icons.Default.AccountBalance, listOf("India", "Italy", "Egypt", "Greece", "Peru", "China", "Mexico", "Spain")),
    BEACHES("Beaches & Coastal", Icons.Default.BeachAccess, listOf("Maldives", "Thailand", "Indonesia", "Australia", "Greece", "Fiji", "Brazil")),
    ADVENTURE("Adventure & Hiking", Icons.Default.Hiking, listOf("Switzerland", "Nepal", "United States", "New Zealand", "Iceland", "Argentina"))
}

@Composable
fun HomeScreen(
    onCountryClick: (String) -> Unit,
    onOpenMap: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(),
    savedCodes: Set<String> = emptySet(),
    onToggleSaved: ((Country) -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val preferences = remember { PreferencesManager(context.applicationContext) }
    val initialRegion = remember { CountryRegion.entries.firstOrNull { it.name == preferences.getRegion() } ?: CountryRegion.All }

    HomeContent(
        state = state,
        onCountryClick = { code ->
            preferences.addRecentlyViewed(code)
            onCountryClick(code)
        },
        onOpenMap = onOpenMap,
        onOpenProfile = onOpenProfile,
        onRetry = viewModel::retry,
        savedCodes = savedCodes,
        onToggleSaved = onToggleSaved,
        initialRegion = initialRegion,
        onRegionChanged = { preferences.saveRegion(it.name) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeUiState,
    onCountryClick: (String) -> Unit,
    onOpenMap: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onRetry: () -> Unit,
    savedCodes: Set<String> = emptySet(),
    onToggleSaved: ((Country) -> Unit)? = null,
    initialRegion: CountryRegion = CountryRegion.All,
    onRegionChanged: (CountryRegion) -> Unit = {}
) {
    var query by rememberSaveable { mutableStateOf("") }
    var region by rememberSaveable { mutableStateOf(initialRegion) }
    var selectedInterest by remember { mutableStateOf(TravelInterest.ALL) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Explo Explorer",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Discover world destinations & travel places",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenMap) {
                        Icon(imageVector = Icons.Default.Map, contentDescription = "Map")
                    }
                    IconButton(onClick = onOpenProfile) {
                        Icon(imageVector = Icons.Default.AccountCircle, contentDescription = "Profile", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CountrySearchBar(query, onQueryChange = { query = it })

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state) {
                    HomeUiState.Loading -> Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.explore_loading), style = MaterialTheme.typography.bodyMedium)
                    }
                    HomeUiState.Error -> HomeMessage(
                        message = stringResource(R.string.explore_error),
                        action = stringResource(R.string.explore_retry),
                        onAction = onRetry
                    )
                    is HomeUiState.Content -> {
                        val filtered = remember(state.countries, query, region, selectedInterest) {
                            var list = filterCountries(state.countries, query, region)
                            if (selectedInterest != TravelInterest.ALL) {
                                list = list.filter { country ->
                                    val name = country.names?.common.orEmpty()
                                    selectedInterest.keywords.any { kw -> name.contains(kw, ignoreCase = true) }
                                }
                            }
                            list
                        }

                        if (state.countries.isEmpty()) {
                            HomeMessage(
                                stringResource(R.string.explore_empty_data),
                                stringResource(R.string.explore_retry),
                                onRetry
                            )
                        } else if (filtered.isEmpty()) {
                            HomeMessage(
                                stringResource(R.string.explore_no_matches),
                                stringResource(R.string.explore_reset_filters),
                                {
                                    query = ""
                                    region = CountryRegion.All
                                    selectedInterest = TravelInterest.ALL
                                    onRegionChanged(region)
                                }
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Featured Carousel Section (Visible when no query)
                                if (query.isBlank()) {
                                    item {
                                        ExploSectionHeader(
                                            title = "Featured Destinations",
                                            subtitle = "Handpicked world landmarks & experiences"
                                        )
                                        FeaturedDestinationCarousel(
                                            countries = state.countries,
                                            onCountryClick = onCountryClick
                                        )
                                    }

                                    item {
                                        ExploSectionHeader(
                                            title = "Travel Interests",
                                            subtitle = "Explore countries by your favorite travel style"
                                        )
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            contentPadding = PaddingValues(vertical = 4.dp)
                                        ) {
                                            items(TravelInterest.entries.toTypedArray()) { interest ->
                                                ExploFilterPill(
                                                    selected = selectedInterest == interest,
                                                    onClick = { selectedInterest = interest },
                                                    label = interest.label,
                                                    icon = interest.icon
                                                )
                                            }
                                        }
                                    }
                                }

                                // Region Filter Section
                                item {
                                    RegionFilter(region, onSelect = {
                                        region = it
                                        onRegionChanged(it)
                                    })
                                }

                                item {
                                    ExploSectionHeader(
                                        title = if (region == CountryRegion.All) "All Countries" else "${region.name} Destinations",
                                        subtitle = "${filtered.size} countries available"
                                    )
                                }

                                items(filtered, key = { it.codes?.alpha3 ?: it.names?.common ?: "" }) { country ->
                                    CountryCard(
                                        country = country,
                                        onCountryClick = onCountryClick,
                                        onWriteReviewClick = {
                                            val code = country.detailsCode()
                                            if (code != null) {
                                                onCountryClick("$code?openReview=true")
                                            }
                                        },
                                        isSaved = country.detailsCode() in savedCodes,
                                        onToggleSaved = onToggleSaved
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun FeaturedDestinationCarousel(
    countries: List<Country>,
    onCountryClick: (String) -> Unit
) {
    val curated = remember(countries) {
        DestinationPhotos.all.mapNotNull { photoInfo ->
            val match = countries.firstOrNull { it.codes?.alpha3.equals(photoInfo.code, ignoreCase = true) }
            if (match != null) match to photoInfo else null
        }.take(6)
    }

    if (curated.isEmpty()) return

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(curated) { (country, photoInfo) ->
            val code = country.detailsCode() ?: return@items
            Card(
                modifier = Modifier
                    .width(260.dp)
                    .height(160.dp)
                    .clickable { onCountryClick(code) },
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    GlideImage(
                        model = photoInfo.imageUrl,
                        contentDescription = photoInfo.caption,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                                    startY = 100f
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = country.region ?: "Featured",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = country.names?.common ?: "Country",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = photoInfo.caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMessage(message: String, action: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onAction) { Text(action) }
    }
}
