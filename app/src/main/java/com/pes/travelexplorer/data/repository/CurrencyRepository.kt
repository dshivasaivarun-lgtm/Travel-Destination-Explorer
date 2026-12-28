package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.model.ConversionResult
import com.pes.travelexplorer.data.model.Currencies
import com.pes.travelexplorer.data.model.CurrencyInfo
import com.pes.travelexplorer.data.model.HistoricalConversionResult
import com.pes.travelexplorer.data.remote.currency.FrankfurterApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode

class CurrencyRepository(
    private val api: FrankfurterApi = FrankfurterApi.instance
) {
    private var cachedRatesMap: MutableMap<String, MutableMap<String, Double>> = mutableMapOf()
    private var cachedDatesMap: MutableMap<String, String> = mutableMapOf()
    private var cachedCurrenciesList: List<CurrencyInfo> = emptyList()

    suspend fun getAvailableCurrencies(): Result<List<CurrencyInfo>> = withContext(Dispatchers.IO) {
        try {
            val map = api.getCurrencies()
            val list = map.map { (code, name) ->
                Currencies.find(code, name)
            }.sortedBy { it.code }

            if (list.isNotEmpty()) {
                cachedCurrenciesList = list
                Result.success(list)
            } else if (cachedCurrenciesList.isNotEmpty()) {
                Result.success(cachedCurrenciesList)
            } else {
                Result.success(Currencies.list)
            }
        } catch (e: Exception) {
            if (cachedCurrenciesList.isNotEmpty()) {
                Result.success(cachedCurrenciesList)
            } else {
                Result.success(Currencies.list)
            }
        }
    }

    suspend fun convert(
        amount: BigDecimal,
        from: CurrencyInfo,
        to: CurrencyInfo
    ): Result<ConversionResult> = withContext(Dispatchers.IO) {
        if (amount < BigDecimal.ZERO) {
            return@withContext Result.failure(IllegalArgumentException("Amount cannot be negative."))
        }

        if (from.code.equals(to.code, ignoreCase = true)) {
            val sameVal = amount.setScale(to.decimals, RoundingMode.HALF_UP)
            return@withContext Result.success(
                ConversionResult(
                    fromCurrency = from,
                    toCurrency = to,
                    inputAmount = amount,
                    convertedAmount = sameVal,
                    rate = BigDecimal.ONE,
                    date = "Today",
                    isCached = false
                )
            )
        }

        val fromCode = from.code.uppercase()
        val toCode = to.code.uppercase()
        val cacheKey = "${fromCode}_$toCode"

        try {
            // Attempt to fetch from v2 pair rate endpoint
            val resp = api.getRate(fromCode, toCode)
            val rateValue = resp.rate ?: resp.rates?.get(toCode)
            val dateStr = resp.date ?: "Live"

            if (rateValue != null && rateValue > 0.0) {
                val rateBd = BigDecimal.valueOf(rateValue)
                val converted = amount.multiply(rateBd).setScale(to.decimals, RoundingMode.HALF_UP)

                // Cache the rate
                cachedRatesMap.getOrPut(fromCode) { mutableMapOf() }[toCode] = rateValue
                cachedDatesMap[cacheKey] = dateStr

                return@withContext Result.success(
                    ConversionResult(
                        fromCurrency = from,
                        toCurrency = to,
                        inputAmount = amount,
                        convertedAmount = converted,
                        rate = rateBd,
                        date = dateStr,
                        isCached = false
                    )
                )
            } else {
                throw Exception("Rate for $fromCode → $toCode unavailable.")
            }
        } catch (e: Exception) {
            // Use cached rate if available
            val cachedDouble = cachedRatesMap[fromCode]?.get(toCode)
            val cachedDate = cachedDatesMap[cacheKey] ?: "Cached"

            if (cachedDouble != null && cachedDouble > 0.0) {
                val rateBd = BigDecimal.valueOf(cachedDouble)
                val converted = amount.multiply(rateBd).setScale(to.decimals, RoundingMode.HALF_UP)
                return@withContext Result.success(
                    ConversionResult(
                        fromCurrency = from,
                        toCurrency = to,
                        inputAmount = amount,
                        convertedAmount = converted,
                        rate = rateBd,
                        date = cachedDate,
                        isCached = true
                    )
                )
            } else {
                return@withContext Result.failure(
                    Exception("Failed to fetch live exchange rate for ${from.code} → ${to.code}. ${e.localizedMessage}")
                )
            }
        }
    }

    suspend fun getHistoricalConversion(
        amount: BigDecimal,
        from: CurrencyInfo,
        to: CurrencyInfo,
        date: String
    ): Result<HistoricalConversionResult> = withContext(Dispatchers.IO) {
        if (amount < BigDecimal.ZERO) {
            return@withContext Result.failure(IllegalArgumentException("Amount cannot be negative."))
        }

        val fromCode = from.code.uppercase()
        val toCode = to.code.uppercase()

        if (fromCode == toCode) {
            val sameVal = amount.setScale(to.decimals, RoundingMode.HALF_UP)
            return@withContext Result.success(
                HistoricalConversionResult(from, to, amount, sameVal, BigDecimal.ONE, date)
            )
        }

        try {
            val resp = api.getHistoricalRate(fromCode, toCode, date)
            val rateValue = resp.rate ?: resp.rates?.get(toCode)

            if (rateValue != null && rateValue > 0.0) {
                val rateBd = BigDecimal.valueOf(rateValue)
                val converted = amount.multiply(rateBd).setScale(to.decimals, RoundingMode.HALF_UP)
                val obsDate = resp.date ?: date
                return@withContext Result.success(
                    HistoricalConversionResult(from, to, amount, converted, rateBd, obsDate)
                )
            } else {
                return@withContext Result.failure(Exception("Historical rate unavailable for $date"))
            }
        } catch (e: Exception) {
            Result.failure(Exception("Failed to fetch historical rate for $date. ${e.localizedMessage}"))
        }
    }
}
