package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.model.Currencies
import com.pes.travelexplorer.data.model.FrankfurterV2RateResponse
import com.pes.travelexplorer.data.remote.currency.FrankfurterApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CurrencyConversionTest {

    private class FakeFrankfurterApi : FrankfurterApi {
        var throwNetworkError: Boolean = false

        override suspend fun getCurrencies(): Map<String, String> {
            if (throwNetworkError) throw Exception("Network Error")
            return mapOf(
                "USD" to "United States Dollar",
                "EUR" to "Euro",
                "INR" to "Indian Rupee",
                "JPY" to "Japanese Yen",
                "GBP" to "British Pound"
            )
        }

        override suspend fun getRate(base: String, quote: String): FrankfurterV2RateResponse {
            if (throwNetworkError) throw Exception("Offline")
            val rate = when (base.uppercase() to quote.uppercase()) {
                "USD" to "INR" -> 83.50
                "INR" to "USD" -> 0.012
                "USD" to "EUR" -> 0.92
                "USD" to "JPY" -> 155.0
                "EUR" to "USD" -> 1.08
                else -> 1.0
            }
            return FrankfurterV2RateResponse(
                amount = 1.0,
                base = base.uppercase(),
                quote = quote.uppercase(),
                date = "2026-12-25",
                rate = rate,
                rates = mapOf(quote.uppercase() to rate)
            )
        }

        override suspend fun getHistoricalRate(base: String, quote: String, date: String): FrankfurterV2RateResponse {
            if (throwNetworkError) throw Exception("Offline")
            val rate = when (base.uppercase() to quote.uppercase()) {
                "USD" to "INR" -> 82.00
                "INR" to "USD" -> 0.0121
                else -> 1.0
            }
            return FrankfurterV2RateResponse(
                amount = 1.0,
                base = base.uppercase(),
                quote = quote.uppercase(),
                date = date,
                rate = rate,
                rates = mapOf(quote.uppercase() to rate)
            )
        }

        override suspend fun getRates(base: String, quotes: String?): FrankfurterV2RateResponse {
            if (throwNetworkError) throw Exception("Offline")
            return FrankfurterV2RateResponse(
                amount = 1.0,
                base = base.uppercase(),
                date = "2026-12-25",
                rates = mapOf("INR" to 83.50, "EUR" to 0.92)
            )
        }
    }

    private val fakeApi = FakeFrankfurterApi()
    private val repository = CurrencyRepository(fakeApi)

    @Test
    fun testGetAvailableCurrencies() = runBlocking {
        val result = repository.getAvailableCurrencies()
        assertTrue(result.isSuccess)
        val list = result.getOrNull()!!
        assertTrue(list.any { it.code == "INR" })
        assertTrue(list.any { it.code == "USD" })
    }

    @Test
    fun testBasicConversionUsdToInr() = runBlocking {
        fakeApi.throwNetworkError = false
        val usd = Currencies.find("USD")
        val inr = Currencies.find("INR")
        val amount = BigDecimal("100")

        val result = repository.convert(amount, usd, inr)
        assertTrue(result.isSuccess)

        val conversion = result.getOrNull()!!
        assertEquals(BigDecimal("8350.00"), conversion.convertedAmount)
        assertEquals(BigDecimal.valueOf(83.50), conversion.rate)
        assertFalse(conversion.isCached)
    }

    @Test
    fun testReverseConversionInrToUsd() = runBlocking {
        fakeApi.throwNetworkError = false
        val inr = Currencies.find("INR")
        val usd = Currencies.find("USD")
        val amount = BigDecimal("1000")

        val result = repository.convert(amount, inr, usd)
        assertTrue(result.isSuccess)

        val conversion = result.getOrNull()!!
        assertEquals(BigDecimal("12.00"), conversion.convertedAmount)
    }

    @Test
    fun testSameCurrencyConversion() = runBlocking {
        val usd = Currencies.find("USD")
        val amount = BigDecimal("100.50")

        val result = repository.convert(amount, usd, usd)
        assertTrue(result.isSuccess)

        val conversion = result.getOrNull()!!
        assertEquals(BigDecimal("100.50"), conversion.convertedAmount)
        assertEquals(BigDecimal.ONE, conversion.rate)
    }

    @Test
    fun testZeroAmount() = runBlocking {
        val usd = Currencies.find("USD")
        val inr = Currencies.find("INR")
        val amount = BigDecimal.ZERO

        val result = repository.convert(amount, usd, inr)
        assertTrue(result.isSuccess)

        val conversion = result.getOrNull()!!
        assertEquals(BigDecimal("0.00"), conversion.convertedAmount)
    }

    @Test
    fun testNegativeAmountReturnsFailure() = runBlocking {
        val usd = Currencies.find("USD")
        val inr = Currencies.find("INR")
        val amount = BigDecimal("-50")

        val result = repository.convert(amount, usd, inr)
        assertTrue(result.isFailure)
    }

    @Test
    fun testJpyZeroDecimalPlacesRounding() = runBlocking {
        fakeApi.throwNetworkError = false
        val usd = Currencies.find("USD")
        val jpy = Currencies.find("JPY") // 0 decimal places
        val amount = BigDecimal("10.50")

        val result = repository.convert(amount, usd, jpy)
        assertTrue(result.isSuccess)

        val conversion = result.getOrNull()!!
        // 10.50 * 155.0 = 1627.5 -> rounded HALF_UP to 0 decimals = 1628
        assertEquals(BigDecimal("1628"), conversion.convertedAmount)
    }

    @Test
    fun testHistoricalConversion() = runBlocking {
        fakeApi.throwNetworkError = false
        val usd = Currencies.find("USD")
        val inr = Currencies.find("INR")
        val amount = BigDecimal("100")
        val date = "2024-05-15"

        val result = repository.getHistoricalConversion(amount, usd, inr, date)
        assertTrue(result.isSuccess)

        val hConv = result.getOrNull()!!
        assertEquals(BigDecimal("8200.00"), hConv.convertedAmount)
        assertEquals(date, hConv.date)
    }

    @Test
    fun testOfflineCachingFallback() = runBlocking {
        fakeApi.throwNetworkError = false
        val usd = Currencies.find("USD")
        val inr = Currencies.find("INR")
        val amount = BigDecimal("100")

        // First successful call populates cache
        repository.convert(amount, usd, inr)

        // Now simulate network failure
        fakeApi.throwNetworkError = true
        val result = repository.convert(amount, usd, inr)

        assertTrue(result.isSuccess)
        val cachedConv = result.getOrNull()!!
        assertTrue(cachedConv.isCached)
        assertEquals(BigDecimal("8350.00"), cachedConv.convertedAmount)
    }
}
