package com.pes.travelexplorer.ui.trips

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pes.travelexplorer.R
import com.pes.travelexplorer.data.local.TripEntity
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploSectionHeader
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripFormScreen(
    existingTrip: TripEntity? = null,
    onSave: (TripEntity) -> Unit,
    onCancel: () -> Unit,
    destinations: List<Pair<String, String>> = emptyList(),
    initialCountryCode: String = "",
    saving: Boolean = false,
    saveFailed: Boolean = false,
    loadingDestinations: Boolean = false,
    destinationLoadFailed: Boolean = false,
    onRetryDestinations: () -> Unit = {}
) {
    var title by rememberSaveable { mutableStateOf(existingTrip?.title.orEmpty()) }
    var code by rememberSaveable { mutableStateOf(existingTrip?.destinationCountryCode ?: initialCountryCode) }
    var destinationName by rememberSaveable {
        mutableStateOf(
            existingTrip?.destinationCountryName
                ?: destinations.firstOrNull { it.first == initialCountryCode }?.second
        )
    }

    var start by rememberSaveable { mutableStateOf(existingTrip?.startDate.orEmpty()) }
    var end by rememberSaveable { mutableStateOf(existingTrip?.endDate.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(existingTrip?.notes.orEmpty()) }

    var invalid by remember { mutableStateOf(false) }
    var selectingDestination by remember { mutableStateOf(false) }
    var selectingDate by remember { mutableStateOf<String?>(null) } // "start" or "end"

    BackHandler(onBack = onCancel)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (existingTrip == null) R.string.plan_trip else R.string.edit_trip),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel, enabled = !saving) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cancel))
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Trip Title & Destination
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExploSectionHeader(
                        title = "Section 1: Basic Info",
                        subtitle = "Name your trip and pick a destination"
                    )

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.trip_title)) },
                        placeholder = { Text("e.g. Summer in Tokyo") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !saving,
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedButton(
                        onClick = { selectingDestination = true },
                        enabled = !saving && destinations.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.FlightTakeoff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = destinationName ?: stringResource(R.string.country_selection),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (loadingDestinations) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (destinationLoadFailed) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.no_destinations), color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = onRetryDestinations, enabled = !loadingDestinations) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }
            }

            // Section 2: Travel Dates
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExploSectionHeader(
                        title = "Section 2: Travel Dates",
                        subtitle = "Choose start and end dates for your trip"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { selectingDate = "start" },
                            enabled = !saving,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(start.ifBlank { "Start Date" }, style = MaterialTheme.typography.bodySmall)
                        }

                        OutlinedButton(
                            onClick = { selectingDate = "end" },
                            enabled = !saving,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(end.ifBlank { "End Date" }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Section 3: Additional Notes
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExploSectionHeader(
                        title = "Section 3: Additional Notes",
                        subtitle = "Itinerary ideas, places to visit, or reminders"
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(stringResource(R.string.notes)) },
                        placeholder = { Text("e.g. Visit museums, try local cuisine...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        enabled = !saving,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Section 4: Travel Budget & Currency Conversion Estimator
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                var budgetText by remember { mutableStateOf("50000") }
                var targetCurrencyCode by remember { mutableStateOf("USD") }
                var estimatedText by remember { mutableStateOf<String?>(null) }
                val repo = remember { com.pes.travelexplorer.data.repository.CurrencyRepository() }
                val scope = rememberCoroutineScope()

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExploSectionHeader(
                        title = "Section 4: Budget Estimator",
                        subtitle = "Convert your trip budget from INR to destination currency"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = budgetText,
                            onValueChange = { budgetText = it },
                            label = { Text("Budget (INR ₹)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = targetCurrencyCode,
                            onValueChange = { targetCurrencyCode = it.uppercase() },
                            label = { Text("Target Code") },
                            singleLine = true,
                            modifier = Modifier.width(110.dp),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Button(
                        onClick = {
                            val amount = budgetText.toBigDecimalOrNull() ?: BigDecimal.ZERO
                            val from = com.pes.travelexplorer.data.model.Currencies.find("INR")
                            val to = com.pes.travelexplorer.data.model.Currencies.find(targetCurrencyCode)
                            scope.launch {
                                repo.convert(amount, from, to).onSuccess { res ->
                                    estimatedText = "Estimated: ${res.toCurrency.symbol} ${res.convertedAmount} ${res.toCurrency.code} (Rate: 1 INR = ${res.rate} ${res.toCurrency.code})"
                                }.onFailure {
                                    estimatedText = "Conversion estimate unavailable"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Calculate Estimated Budget")
                    }

                    estimatedText?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Reference estimate based on ECB exchange rates via Frankfurter API v2.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (invalid) {
                Text(
                    text = stringResource(R.string.trip_form_error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (saveFailed) {
                Text(
                    text = stringResource(R.string.storage_error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            // Action Buttons
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        invalid = title.isBlank() || destinationName.isNullOrBlank() ||
                            !code.matches(Regex("[A-Z]{3}")) || !validTripDates(start, end)
                        if (!invalid) {
                            onSave(
                                TripEntity(
                                    id = existingTrip?.id ?: 0,
                                    title = title.trim(),
                                    destinationCountryCode = code,
                                    destinationCountryName = destinationName.orEmpty(),
                                    startDate = start,
                                    endDate = end,
                                    notes = notes.trim()
                                )
                            )
                        }
                    }
                ) {
                    if (saving) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            stringResource(if (existingTrip == null) R.string.save_trip else R.string.update_trip),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = onCancel,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }

    if (selectingDestination) {
        AlertDialog(
            onDismissRequest = { selectingDestination = false },
            title = { Text(stringResource(R.string.country_selection), fontWeight = FontWeight.Bold) },
            text = {
                Box(modifier = Modifier.height(300.dp)) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(destinations) { (cCode, cName) ->
                            TextButton(
                                onClick = {
                                    code = cCode
                                    destinationName = cName
                                    selectingDestination = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("$cName ($cCode)", modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectingDestination = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (selectingDate != null) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { selectingDate = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val formatted = formatDateFromMillis(millis)
                            if (selectingDate == "start") start = formatted
                            else if (selectingDate == "end") end = formatted
                        }
                        selectingDate = null
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectingDate = null }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun formatDateFromMillis(millis: Long): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date(millis))
}
