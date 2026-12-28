package com.pes.travelexplorer.ui.currency

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.travelexplorer.data.model.ConversionResult
import com.pes.travelexplorer.data.model.Currencies
import com.pes.travelexplorer.data.model.CurrencyInfo
import com.pes.travelexplorer.data.model.HistoricalConversionResult
import com.pes.travelexplorer.data.repository.CurrencyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.math.BigDecimal

sealed interface CurrencyUiState {
    object Idle : CurrencyUiState
    object Loading : CurrencyUiState
    data class Success(val result: ConversionResult) : CurrencyUiState
    data class Error(val message: String) : CurrencyUiState
}

sealed interface HistoricalRateUiState {
    object Idle : HistoricalRateUiState
    object Loading : HistoricalRateUiState
    data class Success(val result: HistoricalConversionResult) : HistoricalRateUiState
    data class Error(val message: String) : HistoricalRateUiState
}

class CurrencyViewModel(
    private val repository: CurrencyRepository = CurrencyRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow<CurrencyUiState>(CurrencyUiState.Idle)
    val uiState: StateFlow<CurrencyUiState> = _uiState.asStateFlow()

    private val _historicalState = MutableStateFlow<HistoricalRateUiState>(HistoricalRateUiState.Idle)
    val historicalState: StateFlow<HistoricalRateUiState> = _historicalState.asStateFlow()

    private val _availableCurrencies = MutableStateFlow<List<CurrencyInfo>>(Currencies.list)
    val availableCurrencies: StateFlow<List<CurrencyInfo>> = _availableCurrencies.asStateFlow()

    private val _recentlyUsed = MutableStateFlow<List<CurrencyInfo>>(emptyList())
    val recentlyUsed: StateFlow<List<CurrencyInfo>> = _recentlyUsed.asStateFlow()

    val amountInput = MutableStateFlow("100")
    val fromCurrency = MutableStateFlow(Currencies.find("INR"))
    val toCurrency = MutableStateFlow(Currencies.find("USD"))
    val selectedDate = MutableStateFlow("2026-01-15")

    private var debounceJob: Job? = null
    private var conversionJob: Job? = null

    init {
        loadCurrencies()
        performConversion()
    }

    fun loadCurrencies() {
        viewModelScope.launch {
            repository.getAvailableCurrencies().onSuccess { list ->
                if (list.isNotEmpty()) {
                    _availableCurrencies.value = list
                }
            }
        }
    }

    fun onAmountChanged(newAmount: String) {
        amountInput.value = newAmount
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(400) // Debounce delay of 400ms while typing
            performConversion()
        }
    }

    fun onFromCurrencyChanged(currency: CurrencyInfo) {
        addRecent(currency)
        fromCurrency.value = currency
        performConversion()
    }

    fun onToCurrencyChanged(currency: CurrencyInfo) {
        addRecent(currency)
        toCurrency.value = currency
        performConversion()
    }

    fun swapCurrencies() {
        val temp = fromCurrency.value
        fromCurrency.value = toCurrency.value
        toCurrency.value = temp
        performConversion()
    }

    fun performConversion() {
        val inputStr = amountInput.value.trim()
        val amountBd = inputStr.toBigDecimalOrNull()
        if (amountBd == null || amountBd < BigDecimal.ZERO) {
            _uiState.value = CurrencyUiState.Error("Please enter a valid non-negative amount.")
            return
        }

        conversionJob?.cancel()
        conversionJob = viewModelScope.launch {
            _uiState.value = CurrencyUiState.Loading
            val res = repository.convert(amountBd, fromCurrency.value, toCurrency.value)
            res.fold(
                onSuccess = { result ->
                    _uiState.value = CurrencyUiState.Success(result)
                },
                onFailure = { err ->
                    _uiState.value = CurrencyUiState.Error(err.localizedMessage ?: "Conversion failed.")
                }
            )
        }
    }

    fun fetchHistoricalRate(date: String) {
        selectedDate.value = date
        val inputStr = amountInput.value.trim()
        val amountBd = inputStr.toBigDecimalOrNull() ?: BigDecimal.TEN

        viewModelScope.launch {
            _historicalState.value = HistoricalRateUiState.Loading
            val res = repository.getHistoricalConversion(amountBd, fromCurrency.value, toCurrency.value, date)
            res.fold(
                onSuccess = { result ->
                    _historicalState.value = HistoricalRateUiState.Success(result)
                },
                onFailure = { err ->
                    _historicalState.value = HistoricalRateUiState.Error(err.localizedMessage ?: "Historical rate unavailable.")
                }
            )
        }
    }

    private fun addRecent(currency: CurrencyInfo) {
        val current = _recentlyUsed.value.toMutableList()
        current.removeAll { it.code == currency.code }
        current.add(0, currency)
        if (current.size > 5) current.removeAt(current.lastIndex)
        _recentlyUsed.value = current
    }

    fun copyResultToClipboard(context: Context, textToCopy: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = ClipData.newPlainText("Conversion Result", textToCopy)
        clipboard?.setPrimaryClip(clip)
    }
}
