package com.pes.travelexplorer.ui.trips

import androidx.compose.material.icons.filled.Search
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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

    // The destination list loads after the form opens; fill in a preselected country's name then.
    LaunchedEffect(destinations) {
        if (destinationName == null) destinationName = destinations.firstOrNull { it.first == code }?.second
    }

    BackHandler(onBack = onCancel)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (existingTrip == null) R.string.plan_trip else R.string.edit_trip),
                        style = MaterialTheme.typography.titleLarge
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
                .consumeWindowInsets(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceLg)
        ) {
            // Section 1: Trip Title & Destination
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExploSectionHeader(
                        title = "Trip",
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
                        isError = invalid && title.isBlank(),
                        supportingText = if (invalid && title.isBlank()) {
                            { Text("Give your trip a title") }
                        } else null,
                        shape = MaterialTheme.shapes.medium
                    )

                    Text(
                        "Destination",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (invalid && destinationName.isNullOrBlank()) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { selectingDestination = true },
                        enabled = !saving && destinations.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget),
                        shape = MaterialTheme.shapes.medium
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
                            Text(
                                stringResource(R.string.no_destinations),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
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
                        title = "Travel dates",
                        subtitle = "Choose start and end dates for your trip"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { selectingDate = "start" },
                            enabled = !saving,
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                            contentPadding = PaddingValues(horizontal = Dimens.SpaceMd),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(start.ifBlank { "Start date" }, style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = { selectingDate = "end" },
                            enabled = !saving,
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                            contentPadding = PaddingValues(horizontal = Dimens.SpaceMd),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(end.ifBlank { "End date" }, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (start.isNotBlank() && end.isNotBlank() && !validTripDates(start, end)) {
                        Text(
                            "End date must be on or after the start date",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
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
                        title = "Notes & itinerary",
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
                        shape = MaterialTheme.shapes.medium
                    )
                }
            }

            // Section 4: Travel Budget & Currency Conversion Estimator
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                var budgetText by rememberSaveable { mutableStateOf("50000") }
                var targetCurrencyCode by rememberSaveable { mutableStateOf("USD") }
                var estimatedText by remember { mutableStateOf<String?>(null) }
                val repo = remember { com.pes.travelexplorer.data.repository.CurrencyRepository() }
                val scope = rememberCoroutineScope()

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExploSectionHeader(
                        title = "Budget estimator",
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
                            shape = MaterialTheme.shapes.medium
                        )

                        OutlinedTextField(
                            value = targetCurrencyCode,
                            onValueChange = { targetCurrencyCode = it.uppercase() },
                            label = { Text("Target Code") },
                            singleLine = true,
                            modifier = Modifier.width(110.dp),
                            shape = MaterialTheme.shapes.medium
                        )
                    }

                    OutlinedButton(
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
                        shape = MaterialTheme.shapes.medium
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
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget),
                    shape = MaterialTheme.shapes.medium,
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
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }

    if (selectingDestination) {
        var destinationQuery by remember { mutableStateOf("") }
        val matches = remember(destinations, destinationQuery) {
            destinations.filter {
                it.second.contains(destinationQuery, ignoreCase = true) ||
                    it.first.contains(destinationQuery, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { selectingDestination = false },
            title = { Text(stringResource(R.string.country_selection)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                    OutlinedTextField(
                        value = destinationQuery,
                        onValueChange = { destinationQuery = it },
                        placeholder = { Text("Search destinations") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(280.dp)) {
                        if (matches.isEmpty()) {
                            item {
                                Text("No matching destinations", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(matches) { (cCode, cName) ->
                            TextButton(
                                onClick = {
                                    code = cCode
                                    destinationName = cName
                                    selectingDestination = false
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget)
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
        // Open the picker on the date already chosen (or the start date when picking the end).
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = parseDateMillis(if (selectingDate == "start") start else end.ifBlank { start })
        )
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

private fun parseDateMillis(value: String): Long? = try {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(value)?.time
} catch (_: java.text.ParseException) {
    null
}

private fun formatDateFromMillis(millis: Long): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date(millis))
}
