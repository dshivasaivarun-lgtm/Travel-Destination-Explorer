package com.pes.travelexplorer.ui.details

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.pes.travelexplorer.R
import com.pes.travelexplorer.data.model.Country
import com.pes.travelexplorer.data.model.Currencies
import com.pes.travelexplorer.data.repository.CurrencyRepository
import com.pes.travelexplorer.ui.components.DestinationPhoto
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploSectionHeader
import com.pes.travelexplorer.ui.social.DestinationReviewsSection
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryDetailScreen(
    countryCode: String,
    isSaved: Boolean = false,
    onToggleSaved: (Country) -> Unit = {},
    onPlanTrip: () -> Unit = {},
    onOpenCurrencyConverter: () -> Unit = {},
    viewModel: CountryDetailViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onBackClick: () -> Unit,
    onViewStatesClick: (String) -> Unit = {},
    initialOpenReview: Boolean = false
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(countryCode) {
        viewModel.loadCountryDetails(countryCode)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Country Details") },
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
        when (val state = uiState) {
            is CountryDetailUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is CountryDetailUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = state.message, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadCountryDetails(countryCode) }) {
                            Text("Retry")
                        }
                    }
                }
            }
            is CountryDetailUiState.Success -> {
                CountryDetailContent(
                    country = state.country,
                    fallbackCountryCode = countryCode,
                    isSaved = isSaved,
                    onToggleSaved = { onToggleSaved(state.country) },
                    onPlanTrip = onPlanTrip,
                    onOpenCurrencyConverter = onOpenCurrencyConverter,
                    onViewStatesClick = onViewStatesClick,
                    initialOpenReview = initialOpenReview,
                    modifier = Modifier.padding(paddingValues)
                )
            }
        }
    }
}

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun CountryDetailContent(
    country: Country,
    fallbackCountryCode: String,
    isSaved: Boolean,
    onToggleSaved: () -> Unit,
    onPlanTrip: () -> Unit,
    onOpenCurrencyConverter: () -> Unit,
    onViewStatesClick: (String) -> Unit,
    initialOpenReview: Boolean,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val countryName = country.names?.common ?: "Unknown Country"

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DestinationPhoto(country.codes?.alpha3, countryName = countryName, showCredits = true)

        // Country Flag Banner
        if (!country.flag?.urlPng.isNullOrBlank()) {
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    GlideImage(
                        model = country.flag?.urlPng,
                        contentDescription = "$countryName flag",
                        modifier = Modifier.size(70.dp, 48.dp),
                        contentScale = ContentScale.Fit
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = countryName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = country.region ?: "Global Destination",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPlanTrip,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.FlightTakeoff, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.plan_trip))
            }
            OutlinedButton(
                onClick = onToggleSaved,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(if (isSaved) R.string.remove_from_wishlist else R.string.add_to_wishlist))
            }
        }

        ExploCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExploSectionHeader(
                    title = countryName,
                    subtitle = country.names?.official ?: ""
                )

                DetailRow(
                    label = "Region",
                    value = "${country.region ?: "N/A"} (${country.subregion ?: "N/A"})"
                )

                DetailRow(
                    label = "Capital",
                    value = country.capitals?.joinToString(", ") ?: "N/A"
                )

                val formattedPopulation = country.population?.let {
                    val locale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
                    NumberFormat.getNumberInstance(locale).format(it)
                } ?: "N/A"

                DetailRow(
                    label = "Population",
                    value = formattedPopulation
                )

                val currenciesText = country.currencies?.joinToString(", ") {
                    buildString {
                        append(it.name ?: "Unknown")
                        if (!it.code.isNullOrBlank()) append(" (${it.code})")
                        if (!it.symbol.isNullOrBlank()) append(" [${it.symbol}]")
                    }
                } ?: "N/A"

                DetailRow(
                    label = "Currencies",
                    value = currenciesText
                )

                val languagesText = country.languages?.joinToString(", ") { it.name ?: "" } ?: "N/A"

                DetailRow(
                    label = "Languages",
                    value = languagesText
                )
            }
        }

        // Currency Converter Tool
        val currency = country.currencies?.firstOrNull()
        if (currency != null) {
            CurrencyConverterCard(
                currencyName = currency.name ?: "Currency",
                currencyCode = currency.code ?: "USD",
                symbol = currency.symbol ?: "$",
                onOpenFullConverter = onOpenCurrencyConverter
            )
        }

        // Destination Reviews Section
        DestinationReviewsSection(
            destinationId = country.codes?.alpha3 ?: fallbackCountryCode,
            destinationName = countryName,
            countryCode = country.codes?.alpha2 ?: "IN",
            initialOpenReview = initialOpenReview
        )

        // View States & Provinces
        Button(
            enabled = country.codes?.alpha2?.matches(Regex("[A-Za-z]{2}")) == true,
            onClick = {
                country.codes?.alpha2?.takeIf { it.matches(Regex("[A-Za-z]{2}")) }
                    ?.let { onViewStatesClick(it.uppercase(Locale.ROOT)) }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Explore States & Cities", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun CurrencyConverterCard(
    currencyName: String,
    currencyCode: String,
    symbol: String,
    onOpenFullConverter: () -> Unit = {}
) {
    var amountText by remember { mutableStateOf("100") }
    var convertedResultText by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    val repo = remember { CurrencyRepository() }
    val scope = rememberCoroutineScope()

    fun calculateConversion(inputStr: String) {
        val amountBd = inputStr.toBigDecimalOrNull() ?: BigDecimal.ZERO
        if (amountBd <= BigDecimal.ZERO) {
            convertedResultText = "$0.00 USD"
            return
        }
        val from = Currencies.find(currencyCode, currencyName)
        val to = Currencies.find("USD")

        loading = true
        scope.launch {
            repo.convert(amountBd, from, to).onSuccess { res ->
                convertedResultText = "${res.toCurrency.symbol} ${res.convertedAmount} ${res.toCurrency.code}"
                loading = false
            }.onFailure {
                loading = false
            }
        }
    }

    LaunchedEffect(currencyCode, amountText) {
        calculateConversion(amountText)
    }

    ExploCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenFullConverter
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExploSectionHeader(
                title = "Currency Converter ($currencyCode)",
                subtitle = currencyName
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount in $symbol") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        text = "Result: ${convertedResultText ?: "Fetching rate..."}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                TextButton(onClick = onOpenFullConverter) {
                    Text("Live API Converter →", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
