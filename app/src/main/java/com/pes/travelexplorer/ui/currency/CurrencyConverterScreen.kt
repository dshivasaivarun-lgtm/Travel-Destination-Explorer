package com.pes.travelexplorer.ui.currency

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
    var showFromPicker by remember { mutableStateOf(false) }
    var showToPicker by remember { mutableStateOf(false) }
    var historicalDateInput by remember { mutableStateOf("2025-10-15") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Live Currency Converter", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Frankfurter API v2 & ECB reference rates", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.performConversion() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = MaterialTheme.colorScheme.primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Amount & Selection Input Card
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ExploSectionHeader(
                        title = "Conversion Amount",
                        subtitle = "Enter monetary value to convert"
                    )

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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // From Currency
                        OutlinedButton(
                            onClick = { showFromPicker = true },
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("${fromCurr.flagEmoji} ${fromCurr.code} (${fromCurr.symbol})", fontWeight = FontWeight.Bold)
                        }

                        // Swap Button
                        IconButton(
                            onClick = { viewModel.swapCurrencies() },
                            colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Swap", tint = MaterialTheme.colorScheme.primary)
                        }

                        // To Currency
                        OutlinedButton(
                            onClick = { showToPicker = true },
                            modifier = Modifier.weight(1f).height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("${toCurr.flagEmoji} ${toCurr.code} (${toCurr.symbol})", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Conversion Result Card
            when (val state = uiState) {
                is CurrencyUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is CurrencyUiState.Error -> {
                    ExploCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = state.message, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                is CurrencyUiState.Success -> {
                    val res = state.result
                    val resultStr = "${res.toCurrency.symbol} ${res.convertedAmount} ${res.toCurrency.code}"

                    ExploCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Converted Result (${res.fromCurrency.code} → ${res.toCurrency.code})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (res.isCached) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiary,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "CACHED / OFFLINE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = resultStr,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "1 ${res.fromCurrency.code} = ${res.rate} ${res.toCurrency.code}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                                )
                                Text(
                                    text = "Rate Date: ${res.date}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }

                            Text(
                                text = "Data © European Central Bank via Frankfurter API v2",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f)
                            )

                            Button(
                                onClick = { viewModel.copyResultToClipboard(context, resultStr) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Result")
                            }
                        }
                    }
                }
                else -> {}
            }

            // Historical Rates Section
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExploSectionHeader(
                        title = "Historical Exchange Rate",
                        subtitle = "Retrieve reference rate for a specific past date"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = historicalDateInput,
                            onValueChange = { historicalDateInput = it },
                            label = { Text("Date (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Button(
                            onClick = { viewModel.fetchHistoricalRate(historicalDateInput.trim()) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Get Rate")
                        }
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
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Historical Rate on ${hRes.date}:",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "1 ${hRes.fromCurrency.code} = ${hRes.rate} ${hRes.toCurrency.code}",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${hRes.fromCurrency.symbol} ${hRes.inputAmount} → ${hRes.toCurrency.symbol} ${hRes.convertedAmount} ${hRes.toCurrency.code}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search by code or name...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (query.isBlank()) {
                        if (recentlyUsed.isNotEmpty()) {
                            Text("Recently Used", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            recentlyUsed.forEach { curr ->
                                CurrencyRowItem(curr = curr, onSelect = onSelect)
                            }
                            HorizontalDivider()
                        }

                        Text("Popular Currencies", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        popularList.forEach { curr ->
                            CurrencyRowItem(curr = curr, onSelect = onSelect)
                        }
                        HorizontalDivider()
                        Text("All Currencies", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    filtered.forEach { curr ->
                        CurrencyRowItem(curr = curr, onSelect = onSelect)
                    }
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
fun CurrencyRowItem(curr: CurrencyInfo, onSelect: (CurrencyInfo) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(curr) },
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (curr.flagEmoji.isNotBlank()) {
                    Text(curr.flagEmoji, fontSize = 18.sp)
                }
                Column {
                    Text("${curr.code} — ${curr.name}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Text("ISO 4217", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(curr.symbol, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}
