package com.pes.travelexplorer.ui.trips

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextOverflow
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pes.travelexplorer.R
import com.pes.travelexplorer.data.local.TripEntity
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.utils.TravelIntents

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(
    viewModel: TripsViewModel,
    onAddTrip: () -> Unit,
    onEditTrip: (Int) -> Unit,
    onOpenProfile: () -> Unit = {}
) {
    val trips by viewModel.trips.collectAsState()
    val context = LocalContext.current
    var deleting by remember { mutableStateOf<TripEntity?>(null) }

    deleting?.let { trip ->
        ExploConfirmDialog(
            title = stringResource(R.string.delete_trip_confirm),
            message = stringResource(R.string.delete_trip_message),
            confirmLabel = stringResource(R.string.delete),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = { viewModel.deleteTrip(trip); deleting = null },
            onDismiss = { deleting = null }
        )
    }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = "My Trips & Itineraries",
                subtitle = "${trips.size} planned journeys",
                actions = {
                    IconButton(onClick = onAddTrip) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add trip")
                    }
                    IconButton(onClick = onOpenProfile) {
                        Icon(imageVector = Icons.Default.AccountCircle, contentDescription = "Profile", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        },
        floatingActionButton = {
            // The empty state has its own primary button.
            if (trips.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onAddTrip,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Plan a Trip") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { paddingValues ->
        if (trips.isEmpty()) {
            ExploEmptyState(
                icon = Icons.Default.FlightTakeoff,
                title = "No trips planned yet",
                message = "Start planning your next adventure!",
                actionLabel = "Plan Your First Trip",
                onAction = onAddTrip,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                contentPadding = PaddingValues(
                    start = Dimens.ScreenPadding, end = Dimens.ScreenPadding,
                    top = Dimens.SpaceMd, bottom = 96.dp
                )
            ) {
                items(
                    items = trips,
                    key = { it.id }
                ) { trip ->
                    ExploCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trip_${trip.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(start = Dimens.SpaceLg, end = Dimens.SpaceXs, top = Dimens.SpaceXs, bottom = Dimens.SpaceXs),
                            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = trip.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onEditTrip(trip.id) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit trip")
                                }
                                IconButton(onClick = { deleting = trip }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete trip",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm),
                                modifier = Modifier.padding(end = Dimens.SpaceMd)
                            ) {
                                Icon(
                                    Icons.Default.FlightTakeoff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(Dimens.IconSm)
                                )
                                Text(
                                    text = trip.destinationCountryName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "PLANNED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
                            ) {
                                Icon(
                                    Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(Dimens.IconSm)
                                )
                                Text(
                                    text = "${trip.startDate}  →  ${trip.endDate}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (trip.notes.isNotBlank()) {
                                Text(
                                    text = "Notes: ${trip.notes}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = Dimens.SpaceMd)
                                )
                            }

                            TextButton(
                                onClick = {
                                    TravelIntents.shareText(
                                        context,
                                        "${trip.title} — ${trip.destinationCountryName}\n${trip.startDate} – ${trip.endDate}\n${trip.notes}"
                                    )
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(Dimens.IconSm))
                                Spacer(Modifier.width(Dimens.SpaceXs))
                                Text(stringResource(R.string.share_trip))
                            }
                        }
                    }
                }
            }
        }
    }
}
