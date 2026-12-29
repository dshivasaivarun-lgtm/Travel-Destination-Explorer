package com.pes.travelexplorer.ui.states

import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Map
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.AdministrativeDivision
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.social.DestinationReviewsSection

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StateScreen(
    countryCode: String,
    viewModel: StateViewModel = viewModel(),
    onStateClick: (String, String) -> Unit,
    onBackClick: () -> Unit,
    onOpenReview: (reviewId: String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(countryCode) {
        viewModel.loadStates(countryCode)
    }

    Scaffold(
        topBar = {
            ExploTopBar(title = "States & Provinces", subtitle = countryCode, onBack = onBackClick)
        }
    ) { paddingValues ->
        val reviews: @Composable () -> Unit = {
            DestinationReviewsSection(
                destinationId = "state_overview_$countryCode",
                destinationName = "Regions of $countryCode",
                countryCode = countryCode,
                destinationType = "STATE",
                onOpenReview = onOpenReview
            )
        }
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .consumeWindowInsets(paddingValues)
            .imePadding()

        when (val state = uiState) {
            is StateUiState.Loading -> {
                ExploSkeletonList(
                    modifier = contentModifier.padding(Dimens.ScreenPadding),
                    description = "Loading states and provinces"
                )
            }
            is StateUiState.Error -> {
                ExploErrorState(
                    message = state.message,
                    modifier = contentModifier,
                    onRetry = { viewModel.loadStates(countryCode) }
                )
            }
            is StateUiState.Empty -> {
                LazyColumn(modifier = contentModifier, contentPadding = PaddingValues(Dimens.ScreenPadding)) {
                    item {
                        ExploEmptyState(
                            icon = Icons.Default.Map,
                            title = "No administrative divisions found for this country."
                        )
                    }
                    item { reviews() }
                }
            }
            is StateUiState.Success -> {
                val filteredStates = remember(state.states, searchQuery) {
                    state.states.filter { it.name?.contains(searchQuery, ignoreCase = true) == true }
                }

                Column(modifier = contentModifier) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceSm),
                        placeholder = { Text("Search states/provinces...") },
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
                        if (filteredStates.isEmpty()) {
                            item {
                                ExploEmptyState(
                                    icon = Icons.Default.SearchOff,
                                    title = "No matching states or provinces",
                                    actionLabel = "Clear search",
                                    onAction = { searchQuery = "" }
                                )
                            }
                        } else {
                            item {
                                Text(
                                    "${filteredStates.size} of ${state.states.size} regions",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(filteredStates) { div ->
                            StateItemCard(division = div) {
                                val adminId = div.id ?: div.code ?: div.name ?: ""
                                onStateClick(adminId, div.name ?: "State")
                            }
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
fun StateItemCard(division: AdministrativeDivision, onClick: () -> Unit) {
    ExploCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier
                .padding(Dimens.CardPadding)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = division.name ?: "Unknown Division",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!division.type.isNullOrBlank()) {
                    Text(
                        text = "Type: ${division.type}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
