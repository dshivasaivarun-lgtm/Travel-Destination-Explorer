package com.pes.travelexplorer.ui.currency

import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploLoading
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pes.travelexplorer.data.model.Currencies
import com.pes.travelexplorer.data.model.CurrencyInfo
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploSectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencyConverterScreen(
    viewModel: CurrencyViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val historicalState by viewModel.historicalState.collectAsState()
    val availableCurrencies by viewModel.availableCurrencies.collectAsState()
    val recentlyUsed by viewModel.recentlyUsed.collectAsState()
    val amount by viewModel.amountInput.collectAsState()
    val fromCurr by viewModel.fromCurrency.collectAsState()
    val toCurr by viewModel.toCurrency.collectAsState()

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showFromPicker by remember { mutableStateOf(false) }
    var showToPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var historicalDateInput by rememberSaveable { mutableStateOf("2025-10-15") }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = "Currency Converter",
                subtitle = "Frankfurter API v2 & ECB reference rates",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { viewModel.performConversion() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceLg),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val cardWidth = Modifier.widthIn(max = Dimens.MaxContentWidth).fillMaxWidth()

            // Amount & Selection Input Card
            ExploCard(modifier = cardWidth) {
                Column(
                    modifier = Modifier.padding(Dimens.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                ) {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { viewModel.onAmountChanged(it) },
                        label = { Text("Amount (${fromCurr.symbol})") },
                        leadingIcon = { Icon(Icons.Default.CurrencyExchange, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        trailingIcon = {
                            if (amount.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onAmountChanged("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineSmall,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                            viewModel.performConversion()
                        }),
                        shape = MaterialTheme.shapes.medium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CurrencySelector("From", fromCurr, { showFromPicker = true }, Modifier.weight(1f))
                        IconButton(
                            onClick = { viewModel.swapCurrencies() },
                            colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Swap", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        CurrencySelector("To", toCurr, { showToPicker = true }, Modifier.weight(1f))
                    }
                }
            }

            // Conversion Result Card
            when (val state = uiState) {
                is CurrencyUiState.Loading -> ExploLoading(cardWidth.height(160.dp), "Fetching rates…")
                is CurrencyUiState.Error -> {
                    ExploCard(
                        modifier = cardWidth,
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Column(modifier = Modifier.padding(Dimens.CardPadding)) {
                            Text(text = state.message, color = MaterialTheme.colorScheme.onErrorContainer)
                            TextButton(onClick = { viewModel.performConversion() }) {
                                Text("Try again", color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                is CurrencyUiState.Success -> {
                    val res = state.result
                    val resultStr = "${res.toCurrency.symbol} ${res.convertedAmount} ${res.toCurrency.code}"
                    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer

                    ExploCard(
                        modifier = cardWidth,
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(Dimens.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
                        ) {
                            Text(
                                text = "Converted Result (${res.fromCurrency.code} → ${res.toCurrency.code})",
                                style = MaterialTheme.typography.titleSmall,
                                color = onContainer
                            )
                            if (res.isCached) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = Dimens.SpaceSm, vertical = Dimens.SpaceXs),
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurface)
                                        Text("Cached / offline rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }

                            Text(
                                text = resultStr,
                                style = MaterialTheme.typography.headlineLarge,
                                color = onContainer
                            )

                            HorizontalDivider(color = onContainer.copy(alpha = 0.2f))

                            Text(
                                text = "1 ${res.fromCurrency.code} = ${res.rate} ${res.toCurrency.code}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = onContainer
                            )
                            Text(
                                text = "Rate Date: ${res.date}",
                                style = MaterialTheme.typography.bodySmall,
                                color = onContainer
                            )
                            Text(
                                text = "Data © European Central Bank via Frankfurter API v2",
                                style = MaterialTheme.typography.labelSmall,
                                color = onContainer.copy(alpha = 0.8f)
                            )

                            Button(
                                onClick = {
                                    viewModel.copyResultToClipboard(context, resultStr)
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        snackbar.showSnackbar("Result copied")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(Dimens.IconSm))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Result")
                            }
                        }
                    }
                }
                else -> {}
            }

            // Historical Rates Section
            ExploCard(modifier = cardWidth) {
                Column(
                    modifier = Modifier.padding(Dimens.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                ) {
                    ExploSectionHeader(
                        title = "Historical Exchange Rate",
                        subtitle = "Retrieve reference rate for a specific past date"
                    )

                    OutlinedTextField(
                        value = historicalDateInput,
                        onValueChange = { historicalDateInput = it },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(Icons.Default.DateRange, contentDescription = "Pick date")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.fetchHistoricalRate(historicalDateInput.trim())
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Get Rate")
                    }

                    when (val hState = historicalState) {
                        is HistoricalRateUiState.Loading -> {
                            Box(modifier = Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }
                        is HistoricalRateUiState.Error -> {
                            Text(text = hState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        is HistoricalRateUiState.Success -> {
                            val hRes = hState.result
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(Dimens.SpaceMd)) {
                                    Text(
                                        text = "Historical Rate on ${hRes.date}:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "1 ${hRes.fromCurrency.code} = ${hRes.rate} ${hRes.toCurrency.code}",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${hRes.fromCurrency.symbol} ${hRes.inputAmount} → ${hRes.toCurrency.symbol} ${hRes.convertedAmount} ${hRes.toCurrency.code}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { millis ->
                        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        format.timeZone = TimeZone.getTimeZone("UTC")
                        historicalDateInput = format.format(Date(millis))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showFromPicker) {
        CurrencyPickerDialog(
            title = "Select Source Currency",
            currencies = availableCurrencies,
            recentlyUsed = recentlyUsed,
            onDismiss = { showFromPicker = false },
            onSelect = {
                viewModel.onFromCurrencyChanged(it)
                showFromPicker = false
            }
        )
    }

    if (showToPicker) {
        CurrencyPickerDialog(
            title = "Select Target Currency",
            currencies = availableCurrencies,
            recentlyUsed = recentlyUsed,
            onDismiss = { showToPicker = false },
            onSelect = {
                viewModel.onToCurrencyChanged(it)
                showToPicker = false
            }
        )
    }
}

@Composable
private fun CurrencySelector(label: String, currency: CurrencyInfo, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(Dimens.SpaceSm)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${currency.flagEmoji} ${currency.code}", style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(currency.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun CurrencyPickerDialog(
    title: String,
    currencies: List<CurrencyInfo>,
    recentlyUsed: List<CurrencyInfo> = emptyList(),
    onDismiss: () -> Unit,
    onSelect: (CurrencyInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, currencies) {
        currencies.filter {
            it.code.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true)
        }
    }

    val popularList = remember(currencies) {
        Currencies.popularCodes.mapNotNull { code ->
            currencies.firstOrNull { it.code.equals(code, ignoreCase = true) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search by code or name...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
                ) {
                    if (query.isBlank()) {
                        if (recentlyUsed.isNotEmpty()) {
                            item { PickerHeading("Recently Used") }
                            items(recentlyUsed) { curr -> CurrencyRowItem(curr = curr, onSelect = onSelect) }
                            item { HorizontalDivider() }
                        }
                        item { PickerHeading("Popular Currencies") }
                        items(popularList) { curr -> CurrencyRowItem(curr = curr, onSelect = onSelect) }
                        item { HorizontalDivider() }
                        item { PickerHeading("All Currencies") }
                    } else if (filtered.isEmpty()) {
                        item { Text("No currency matches '$query'.", style = MaterialTheme.typography.bodyMedium) }
                    }

                    items(filtered) { curr -> CurrencyRowItem(curr = curr, onSelect = onSelect) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun PickerHeading(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
}

@Composable
fun CurrencyRowItem(curr: CurrencyInfo, onSelect: (CurrencyInfo) -> Unit) {
    Surface(
        onClick = { onSelect(curr) },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = Dimens.TouchTarget)
                .padding(horizontal = Dimens.SpaceMd, vertical = Dimens.SpaceSm),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (curr.flagEmoji.isNotBlank()) {
                Text(curr.flagEmoji, fontSize = 18.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(curr.code, style = MaterialTheme.typography.titleSmall)
                Text(curr.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(curr.symbol, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
        }
    }
}
