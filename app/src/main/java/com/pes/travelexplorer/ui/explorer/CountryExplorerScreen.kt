package com.pes.travelexplorer.ui.explorer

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryExplorerScreen(
    countryCode: String, // Alpha-2 e.g. "IN", "US", "FR"
    countryName: String,
    viewModel: CountryExplorerViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var editingState by remember { mutableStateOf<AdministrativeDivision?>(null) }

    LaunchedEffect(countryCode) {
        viewModel.loadCountry(countryCode)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Country Explorer: $countryName", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Track states, provinces & regions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search states/provinces...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            when (val state = uiState) {
                is CountryExplorerUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is CountryExplorerUiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = state.message, color = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { viewModel.loadCountry(countryCode) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
                is CountryExplorerUiState.Success -> {
                    val divisions = state.divisions
                    val statuses = state.statuses

                    val visitedCount = divisions.count { statuses[it.id ?: it.code ?: it.name]?.status == "VISITED" }
                    val plannedCount = divisions.count { statuses[it.id ?: it.code ?: it.name]?.status == "PLANNED" }
                    val wantCount = divisions.count { statuses[it.id ?: it.code ?: it.name]?.status == "WANT_TO_VISIT" }
                    val total = divisions.size

                    // Progress Overview Card
                    ExploCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Exploration Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("$visitedCount / $total Visited", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            val progress = if (total > 0) (visitedCount.toFloat() / total) else 0f
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("✅ Visited: $visitedCount", style = MaterialTheme.typography.bodySmall, color = Color(0xFF388E3C))
                                Text("✈️ Planned: $plannedCount", style = MaterialTheme.typography.bodySmall, color = Color(0xFFF47721))
                                Text("⭐ Want: $wantCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    val filtered = divisions.filter {
                        it.name?.contains(searchQuery, ignoreCase = true) == true
                    }

                    if (filtered.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("No matching administrative divisions found.")
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.id ?: it.code ?: it.name ?: "" }) { division ->
                                val divId = division.id ?: division.code ?: division.name ?: ""
                                val divName = division.name ?: "Unknown"
                                val travelStatus = statuses[divId]

                                StateTravelCard(
                                    divisionName = divName,
                                    divisionType = division.type,
                                    statusEntity = travelStatus,
                                    onClick = { editingState = division }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingState?.let { div ->
        val divId = div.id ?: div.code ?: div.name ?: ""
        val divName = div.name ?: "State"
        StateStatusDialog(
            stateName = divName,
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
    onClick: () -> Unit
) {
    val status = statusEntity?.status

    val (badgeColor, badgeText) = when (status) {
        "VISITED" -> Color(0xFF388E3C) to "VISITED"
        "PLANNED" -> Color(0xFFF47721) to "PLANNED"
        "WANT_TO_VISIT" -> Color(0xFF64748B) to "WANT TO VISIT"
        else -> MaterialTheme.colorScheme.surfaceVariant to "NOT TRACKED"
    }

    ExploCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = divisionName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!divisionType.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = divisionType,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = badgeColor.copy(alpha = 0.15f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun StateStatusDialog(
    stateName: String,
    onDismiss: () -> Unit,
    onSelectStatus: (String) -> Unit,
    onRemoveStatus: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Track: $stateName", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select your travel status for this region:", style = MaterialTheme.typography.bodyMedium)

                Button(
                    onClick = { onSelectStatus("VISITED") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C))
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Visited")
                }

                Button(
                    onClick = { onSelectStatus("PLANNED") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF47721))
                ) {
                    Icon(Icons.Default.FlightTakeoff, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Planned")
                }

                OutlinedButton(
                    onClick = { onSelectStatus("WANT_TO_VISIT") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Want to Visit")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onRemoveStatus) {
                Text("Remove Status", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
