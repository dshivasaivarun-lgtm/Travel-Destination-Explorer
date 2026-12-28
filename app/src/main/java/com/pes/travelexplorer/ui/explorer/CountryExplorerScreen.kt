package com.pes.travelexplorer.ui.explorer

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.Public
import androidx.compose.runtime.saveable.rememberSaveable
import com.pes.travelexplorer.data.model.regionTypeLabel
import com.pes.travelexplorer.data.model.regionKey
import com.pes.travelexplorer.data.model.TravelStatus
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.VisitedGreen
import com.pes.travelexplorer.ui.theme.PlannedOrange
import com.pes.travelexplorer.ui.theme.WantedBlue
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pes.travelexplorer.data.local.StateTravelEntity
import com.pes.travelexplorer.data.model.AdministrativeDivision
import com.pes.travelexplorer.ui.components.ExploCard

@Composable
fun CountryExplorerScreen(
    countryCode: String, // Alpha-2 e.g. "IN", "US", "FR"
    countryName: String,
    viewModel: CountryExplorerViewModel,
    onBackClick: () -> Unit,
    onOpenRegion: (regionId: String) -> Unit = {}
) {
    Scaffold(
        topBar = {
            ExploTopBar(title = countryName, subtitle = "Country Explorer", onBack = onBackClick)
        }
    ) { paddingValues ->
        RegionTrackingContent(
            countryCode = countryCode,
            viewModel = viewModel,
            onOpenRegion = onOpenRegion,
            modifier = Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = Dimens.ScreenPadding)
        )
    }
}

/**
 * Progress, search and the states/provinces of one country. A card opens the region; its
 * button changes the travel status without leaving the list. [header] scrolls with the list.
 */
@Composable
fun RegionTrackingContent(
    countryCode: String,
    viewModel: CountryExplorerViewModel,
    onOpenRegion: (regionId: String) -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by rememberSaveable(countryCode) { mutableStateOf("") }
    var editingState by remember(countryCode) { mutableStateOf<AdministrativeDivision?>(null) }

    LaunchedEffect(countryCode) {
        viewModel.loadCountry(countryCode)
    }

    // The shared ViewModel may still hold the previous country for a frame.
    val state = uiState.takeUnless {
        it is CountryExplorerUiState.Success && !it.countryCode.equals(countryCode, ignoreCase = true)
    } ?: CountryExplorerUiState.Loading

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = Dimens.SpaceMd, bottom = Dimens.SpaceXl)
    ) {
        item(key = "header") { header() }
        when (state) {
            is CountryExplorerUiState.Loading -> item(key = "loading") {
                ExploSkeletonList(description = "Loading states and provinces")
            }
            is CountryExplorerUiState.Error -> item(key = "error") {
                ExploErrorState(message = state.message, onRetry = { viewModel.loadCountry(countryCode) })
            }
            is CountryExplorerUiState.Success -> {
                val divisions = state.divisions
                val statuses = state.statuses

                if (divisions.isEmpty()) {
                    item(key = "none") {
                        ExploEmptyState(
                            icon = Icons.Default.Public,
                            title = "No states or provinces listed",
                            message = "PlaceDB has no administrative divisions for this country."
                        )
                    }
                } else {
                    val visitedCount = divisions.count { statuses[it.regionKey()]?.status == TravelStatus.VISITED }
                    val plannedCount = divisions.count { statuses[it.regionKey()]?.status == TravelStatus.PLANNED }
                    val wantCount = divisions.count { statuses[it.regionKey()]?.status == TravelStatus.WANT_TO_VISIT }
                    val total = divisions.size

                    item(key = "progress") {
                        ExploCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Exploration Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("$visitedCount / $total Visited", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    listOf(
                                        visitedCount to VisitedGreen,
                                        plannedCount to PlannedOrange,
                                        wantCount to WantedBlue
                                    ).forEach { (count, color) ->
                                        if (count > 0) Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(color))
                                    }
                                    val untracked = total - visitedCount - plannedCount - wantCount
                                    if (untracked > 0) Spacer(Modifier.weight(untracked.toFloat()))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    StatusLegend("Visited", visitedCount, VisitedGreen, Icons.Default.CheckCircle)
                                    StatusLegend("Planned", plannedCount, PlannedOrange, Icons.Default.FlightTakeoff)
                                    StatusLegend("Want", wantCount, WantedBlue, Icons.Default.Favorite)
                                }
                            }
                        }
                    }

                    item(key = "search") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Search states/provinces...") },
                            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large
                        )
                    }

                    val filtered = divisions.filter {
                        it.name?.contains(searchQuery.trim(), ignoreCase = true) == true
                    }

                    if (filtered.isEmpty()) {
                        item(key = "nomatch") {
                            ExploEmptyState(
                                icon = Icons.Default.Search,
                                title = "No matching administrative divisions found.",
                                message = "Try a different search."
                            )
                        }
                    } else {
                        items(filtered, key = { it.regionKey().orEmpty() }) { division ->
                            StateTravelCard(
                                divisionName = division.name.orEmpty(),
                                divisionType = regionTypeLabel(countryCode, division),
                                statusEntity = statuses[division.regionKey()],
                                onClick = { division.regionKey()?.let(onOpenRegion) },
                                onTrack = { editingState = division }
                            )
                        }
                    }
                }
            }
        }
    }

    editingState?.let { div ->
        val divId = div.regionKey() ?: return@let
        val divName = div.name ?: "State"
        StateStatusDialog(
            stateName = divName,
            currentStatus = (uiState as? CountryExplorerUiState.Success)?.statuses?.get(divId)?.status,
            onDismiss = { editingState = null },
            onSelectStatus = { status ->
                viewModel.updateStatus(divId, divName, status)
                editingState = null
            },
            onRemoveStatus = {
                viewModel.removeStatus(divId)
                editingState = null
            }
        )
    }
}

@Composable
fun StateTravelCard(
    divisionName: String,
    divisionType: String?,
    statusEntity: StateTravelEntity?,
    onClick: () -> Unit,
    onTrack: (() -> Unit)? = null
) {
    val status = statusEntity?.status

    val badgeColor = when (status) {
        "VISITED" -> VisitedGreen
        "PLANNED" -> PlannedOrange
        "WANT_TO_VISIT" -> WantedBlue
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val badgeText = when (status) {
        "VISITED" -> "VISITED"
        "PLANNED" -> "PLANNED"
        "WANT_TO_VISIT" -> "WANT TO VISIT"
        else -> "NOT TRACKED"
    }
    val badgeIcon = when (status) {
        "VISITED" -> Icons.Default.CheckCircle
        "PLANNED" -> Icons.Default.FlightTakeoff
        "WANT_TO_VISIT" -> Icons.Default.Favorite
        else -> Icons.Default.AddCircleOutline
    }

    ExploCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(Dimens.CardPadding)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = divisionName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!divisionType.isNullOrBlank()) {
                    Text(
                        text = divisionType,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (onTrack == null) {
                StatusPill(badgeText, badgeColor, badgeIcon)
            } else {
                TextButton(
                    onClick = onTrack,
                    contentPadding = PaddingValues(Dimens.SpaceXs),
                    modifier = Modifier
                        .heightIn(min = Dimens.TouchTarget)
                        .semantics { contentDescription = "Change travel status of $divisionName" }
                ) { StatusPill(badgeText, badgeColor, badgeIcon) }
            }
        }
    }
}

/** Tinted status marker. Text stays in the surface content colour so it is readable in both themes. */
@Composable
private fun StatusPill(text: String, color: Color, icon: ImageVector) {
    Surface(color = color.copy(alpha = 0.16f), shape = MaterialTheme.shapes.extraSmall) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun StatusLegend(label: String, count: Int, color: Color, icon: ImageVector) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text("$label: $count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun StateStatusDialog(
    stateName: String,
    onDismiss: () -> Unit,
    onSelectStatus: (String) -> Unit,
    onRemoveStatus: () -> Unit,
    currentStatus: String? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Track: $stateName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                Text("Select your travel status for this region:", style = MaterialTheme.typography.bodyMedium)
                listOf(
                    Triple("VISITED", "Visited", Icons.Default.CheckCircle to VisitedGreen),
                    Triple("PLANNED", "Planned", Icons.Default.FlightTakeoff to PlannedOrange),
                    Triple("WANT_TO_VISIT", "Want to Visit", Icons.Default.Favorite to WantedBlue)
                ).forEach { (status, label, style) ->
                    val (icon, color) = style
                    val selected = status == currentStatus
                    OutlinedButton(
                        onClick = { onSelectStatus(status) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget),
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) color else MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) color.copy(alpha = 0.14f) else Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(icon, contentDescription = null, tint = color)
                        Spacer(Modifier.width(Dimens.SpaceSm))
                        Text(if (selected) "$label (current)" else label)
                    }
                }
            }
        },
        confirmButton = {
            if (currentStatus != null) {
                TextButton(onClick = onRemoveStatus) {
                    Text("Remove Status", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
