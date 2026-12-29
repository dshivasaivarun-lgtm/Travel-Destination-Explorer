package com.pes.travelexplorer.ui.home

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.pes.travelexplorer.ui.explorer.ExploreModeSwitcher
import com.pes.travelexplorer.ui.explorer.ExploreMode
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.pes.travelexplorer.ui.theme.Dimens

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
    onToggleSaved: ((Country) -> Unit)? = null,
    countryExplorer: @Composable (HomeUiState, onRetry: () -> Unit, modeSwitcher: @Composable () -> Unit) -> Unit =
        { _, _, _ -> }
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val preferences = remember { PreferencesManager(context.applicationContext) }
    val initialRegion = remember { CountryRegion.entries.firstOrNull { it.name == preferences.getRegion() } ?: CountryRegion.All }

    var mode by rememberSaveable {
        mutableStateOf(ExploreMode.entries.firstOrNull { it.name == preferences.getExploreMode() } ?: ExploreMode.World)
    }
    val switcher: @Composable () -> Unit = {
        ExploreModeSwitcher(mode, onSelect = {
            mode = it
            preferences.saveExploreMode(it.name)
        })
    }
    // Each mode keeps its own search, filters and scroll position while the other is shown.
    val modeStates = rememberSaveableStateHolder()
    modeStates.SaveableStateProvider(mode.name) {
        if (mode == ExploreMode.Country) {
            countryExplorer(state, viewModel::retry, switcher)
        } else {
            HomeContent(
                modeSwitcher = switcher,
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
    }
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
    onRegionChanged: (CountryRegion) -> Unit = {},
    modeSwitcher: @Composable () -> Unit = {}
) {
    var query by rememberSaveable { mutableStateOf("") }
    var region by rememberSaveable { mutableStateOf(initialRegion) }
    var selectedInterest by rememberSaveable { mutableStateOf(TravelInterest.ALL) }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = ExploreMode.World.label,
                subtitle = "Discover world destinations & travel places",
                actions = {
                    IconButton(onClick = onOpenMap) {
                        Icon(imageVector = Icons.Default.Map, contentDescription = "Map")
                    }
                    IconButton(onClick = onOpenProfile) {
                        Icon(imageVector = Icons.Default.AccountCircle, contentDescription = "Profile", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)
        ) {
            modeSwitcher()
            CountrySearchBar(query, onQueryChange = { query = it })

            // Stays visible (also with no matches) so the region can always be changed.
            if (state is HomeUiState.Content && state.countries.isNotEmpty()) {
                RegionFilter(region, onSelect = {
                    region = it
                    onRegionChanged(it)
                })
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state) {
                    HomeUiState.Loading -> Column(
                        modifier = Modifier.fillMaxSize().padding(top = Dimens.SpaceMd),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                    ) {
                        Text(
                            stringResource(R.string.explore_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ExploSkeletonList(rows = 5, rowHeight = 104.dp)
                    }
                    HomeUiState.Error -> ExploErrorState(
                        message = stringResource(R.string.explore_error),
                        title = "Can't load countries",
                        retryLabel = stringResource(R.string.explore_retry),
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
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
                            ExploEmptyState(
                                icon = Icons.Default.Public,
                                title = "Nothing to show yet",
                                message = stringResource(R.string.explore_empty_data),
                                actionLabel = stringResource(R.string.explore_retry),
                                onAction = onRetry,
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = Dimens.SpaceXl),
                                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                            ) {
                                // Featured Carousel Section (Visible when no query)
                                if (query.isBlank() && filtered.isNotEmpty()) {
                                    item(key = "featured") {
                                        ExploSectionHeader(
                                            title = "Featured Destinations",
                                            subtitle = "Handpicked world landmarks & experiences"
                                        )
                                        FeaturedDestinationCarousel(
                                            countries = state.countries,
                                            onCountryClick = onCountryClick
                                        )
                                    }
                                }

                                // Also shown while searching if an interest is active, so it can be cleared.
                                if (query.isBlank() || selectedInterest != TravelInterest.ALL) {
                                    item(key = "interests") {
                                        ExploSectionHeader(
                                            title = "Travel Interests",
                                            subtitle = "Explore countries by your favorite travel style"
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                                            items(TravelInterest.entries) { interest ->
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

                                if (filtered.isEmpty()) {
                                    item(key = "no-matches") {
                                        ExploEmptyState(
                                            icon = Icons.Default.SearchOff,
                                            title = "No matches",
                                            message = stringResource(R.string.explore_no_matches),
                                            actionLabel = stringResource(R.string.explore_reset_filters),
                                            onAction = {
                                                query = ""
                                                region = CountryRegion.All
                                                selectedInterest = TravelInterest.ALL
                                                onRegionChanged(region)
                                            }
                                        )
                                    }
                                } else {
                                    item(key = "header") {
                                        ExploSectionHeader(
                                            title = if (region == CountryRegion.All) "All Countries" else "${region.name} Destinations",
                                            subtitle = "${filtered.size} ${if (filtered.size == 1) "country" else "countries"} available"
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
                onClick = { onCountryClick(code) },
                modifier = Modifier
                    .width(260.dp)
                    .height(160.dp),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = Dimens.CardElevation)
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
