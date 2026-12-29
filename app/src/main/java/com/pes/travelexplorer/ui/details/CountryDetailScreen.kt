package com.pes.travelexplorer.ui.details

import com.pes.travelexplorer.ui.components.CountryFlagImage
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import kotlin.math.roundToInt
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
    initialOpenReview: Boolean = false,
    onOpenReview: (reviewId: String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(countryCode) {
        viewModel.loadCountryDetails(countryCode)
    }

    Scaffold(
        topBar = { ExploTopBar(title = "Country Details", onBack = onBackClick) }
    ) { paddingValues ->
        when (val state = uiState) {
            is CountryDetailUiState.Loading -> {
                ExploSkeletonList(
                    modifier = Modifier.padding(paddingValues).padding(Dimens.ScreenPadding),
                    rows = 4,
                    rowHeight = 120.dp,
                    description = "Loading country details"
                )
            }
            is CountryDetailUiState.Error -> {
                ExploErrorState(
                    message = state.message,
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    onRetry = { viewModel.loadCountryDetails(countryCode) }
                )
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
                    onOpenReview = onOpenReview,
                    modifier = Modifier.padding(paddingValues)
                )
            }
        }
    }
}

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
    onOpenReview: (reviewId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val countryName = country.names?.common ?: "Unknown Country"
    val currency = country.currencies?.firstOrNull()

    // Scroll offsets of each section, used by the section chips.
    val sectionOffsets = remember { mutableStateMapOf<String, Int>() }
    fun Modifier.section(name: String) = onGloballyPositioned {
        sectionOffsets[name] = it.positionInParent().y.roundToInt()
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenPadding),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
        ) {
            listOfNotNull("Overview", if (currency != null) "Currency" else null, "Reviews").forEach { name ->
                AssistChip(
                    onClick = { scope.launch { scrollState.animateScrollTo(sectionOffsets[name] ?: 0) } },
                    label = { Text(name) }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(Dimens.ScreenPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = Dimens.MaxContentWidth).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
            ) {
                Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)) {
                    DestinationPhoto(country.codes?.alpha3, countryName = countryName, showCredits = true)
                }

                // Name and flag
                ExploCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(Dimens.CardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceLg)
                    ) {
                        CountryFlagImage(
                            url = country.flag?.urlPng,
                            emoji = country.flag?.emoji,
                            description = "$countryName flag",
                            modifier = Modifier.size(70.dp, 48.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = countryName, style = MaterialTheme.typography.headlineSmall)
                            val official = country.names?.official.orEmpty()
                            if (official.isNotBlank() && official != countryName) {
                                Text(
                                    text = official,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = country.region ?: "Global Destination",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                Button(
                    onClick = onPlanTrip,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget)
                ) {
                    Icon(Icons.Default.FlightTakeoff, contentDescription = null, modifier = Modifier.size(Dimens.IconSm))
                    Spacer(Modifier.width(Dimens.SpaceSm))
                    Text(stringResource(R.string.plan_trip))
                }
                OutlinedButton(
                    onClick = onToggleSaved,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget)
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(Dimens.IconSm)
                    )
                    Spacer(Modifier.width(Dimens.SpaceSm))
                    Text(stringResource(if (isSaved) R.string.remove_from_wishlist else R.string.add_to_wishlist))
                }

                // View States & Provinces
                FilledTonalButton(
                    enabled = country.codes?.alpha2?.matches(Regex("[A-Za-z]{2}")) == true,
                    onClick = {
                        country.codes?.alpha2?.takeIf { it.matches(Regex("[A-Za-z]{2}")) }
                            ?.let { onViewStatesClick(it.uppercase(Locale.ROOT)) }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget)
                ) {
                    Text("Explore States & Cities")
                    Spacer(Modifier.width(Dimens.SpaceXs))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }

            Spacer(Modifier.height(Dimens.SpaceMd))

            ExploCard(modifier = Modifier.widthIn(max = Dimens.MaxContentWidth).fillMaxWidth().section("Overview")) {
                Column(
                    modifier = Modifier.padding(Dimens.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                ) {
                    ExploSectionHeader(title = "Overview")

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

                    Text(
                        text = "Country data: mledoze/countries (ODbL 1.0)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Currency Converter Tool
            if (currency != null) {
                Spacer(Modifier.height(Dimens.SpaceMd))
                Box(Modifier.widthIn(max = Dimens.MaxContentWidth).fillMaxWidth().section("Currency")) {
                    CurrencyConverterCard(
                        currencyName = currency.name ?: "Currency",
                        currencyCode = currency.code ?: "USD",
                        symbol = currency.symbol ?: "$",
                        onOpenFullConverter = onOpenCurrencyConverter
                    )
                }
            }

            Spacer(Modifier.height(Dimens.SpaceMd))

            // Destination Reviews Section
            Column(Modifier.widthIn(max = Dimens.MaxContentWidth).fillMaxWidth().section("Reviews")) {
                DestinationReviewsSection(
                    destinationId = country.codes?.alpha3 ?: fallbackCountryCode,
                    destinationName = countryName,
                    countryCode = country.codes?.alpha2 ?: "IN",
                    initialOpenReview = initialOpenReview,
                    onOpenReview = onOpenReview
                )
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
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
    var amountText by rememberSaveable { mutableStateOf("100") }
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
                convertedResultText = "Rate unavailable"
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
            modifier = Modifier.padding(Dimens.CardPadding),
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
                shape = MaterialTheme.shapes.medium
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
                        modifier = Modifier.weight(1f),
                        text = "Result: ${convertedResultText ?: "Fetching rate..."}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                TextButton(onClick = onOpenFullConverter) {
                    Text("Open converter")
                }
            }
        }
    }
}
