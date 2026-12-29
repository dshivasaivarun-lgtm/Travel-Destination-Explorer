package com.pes.travelexplorer.data.model

import java.math.BigDecimal

data class CurrencyInfo(
    val code: String,
    val name: String,
    val symbol: String,
    val flagEmoji: String = "",
    val decimals: Int = 2
)

data class FrankfurterV2RateResponse(
    val amount: Double? = 1.0,
    val base: String? = "",
    val quote: String? = "",
    val date: String? = "",
    val rate: Double? = null,
    val rates: Map<String, Double>? = emptyMap()
)

// Legacy response for backwards compatibility
data class FrankfurterResponse(
    val amount: Double? = 1.0,
    val base: String? = "USD",
    val date: String? = "",
    val rates: Map<String, Double>? = emptyMap()
)

data class ConversionResult(
    val fromCurrency: CurrencyInfo,
    val toCurrency: CurrencyInfo,
    val inputAmount: BigDecimal,
    val convertedAmount: BigDecimal,
    val rate: BigDecimal,
    val date: String,
    val isCached: Boolean = false,
    val fetchTimestamp: Long = System.currentTimeMillis()
)

data class HistoricalConversionResult(
    val fromCurrency: CurrencyInfo,
    val toCurrency: CurrencyInfo,
    val inputAmount: BigDecimal,
    val convertedAmount: BigDecimal,
    val rate: BigDecimal,
    val date: String
)

object Currencies {
    private val defaults = listOf(
        CurrencyInfo("AUD", "Australian Dollar", "A$", "🇦🇺", 2),
        CurrencyInfo("BGN", "Bulgarian Lev", "lv", "🇧🇬", 2),
        CurrencyInfo("BRL", "Brazilian Real", "R$", "🇧🇷", 2),
        CurrencyInfo("CAD", "Canadian Dollar", "C$", "🇨🇦", 2),
        CurrencyInfo("CHF", "Swiss Franc", "CHF", "🇨🇭", 2),
        CurrencyInfo("CNY", "Chinese Yuan", "¥", "🇨🇳", 2),
        CurrencyInfo("CZK", "Czech Koruna", "Kč", "🇨🇿", 2),
        CurrencyInfo("DKK", "Danish Krone", "kr", "🇩🇰", 2),
        CurrencyInfo("EUR", "Euro", "€", "🇪🇺", 2),
        CurrencyInfo("GBP", "British Pound", "£", "🇬🇧", 2),
        CurrencyInfo("HKD", "Hong Kong Dollar", "HK$", "🇭🇰", 2),
        CurrencyInfo("HUF", "Hungarian Forint", "Ft", "🇭🇺", 0),
        CurrencyInfo("IDR", "Indonesian Rupiah", "Rp", "🇮🇩", 2),
        CurrencyInfo("ILS", "Israeli New Shekel", "₪", "🇮🇱", 2),
        CurrencyInfo("INR", "Indian Rupee", "₹", "🇮🇳", 2),
        CurrencyInfo("ISK", "Icelandic Króna", "kr", "🇮🇸", 0),
        CurrencyInfo("JPY", "Japanese Yen", "¥", "🇯🇵", 0),
        CurrencyInfo("KRW", "South Korean Won", "₩", "🇰🇷", 0),
        CurrencyInfo("MXN", "Mexican Peso", "$", "🇲🇽", 2),
        CurrencyInfo("MYR", "Malaysian Ringgit", "RM", "🇲🇾", 2),
        CurrencyInfo("NOK", "Norwegian Krone", "kr", "🇳🇴", 2),
        CurrencyInfo("NZD", "New Zealand Dollar", "NZ$", "🇳🇿", 2),
        CurrencyInfo("PHP", "Philippine Peso", "₱", "🇵🇭", 2),
        CurrencyInfo("PLN", "Polish Zloty", "zł", "🇵🇱", 2),
        CurrencyInfo("RON", "Romanian Leu", "lei", "🇷🇴", 2),
        CurrencyInfo("SEK", "Swedish Krona", "kr", "🇸🇪", 2),
        CurrencyInfo("SGD", "Singapore Dollar", "S$", "🇸🇬", 2),
        CurrencyInfo("THB", "Thai Baht", "฿", "🇹🇭", 2),
        CurrencyInfo("TRY", "Turkish Lira", "₺", "🇹🇷", 2),
        CurrencyInfo("USD", "US Dollar", "$", "🇺🇸", 2),
        CurrencyInfo("ZAR", "South African Rand", "R", "🇿🇦", 2)
    )

    val popularCodes = listOf("INR", "USD", "EUR", "GBP", "JPY", "AED", "SGD", "AUD", "CAD", "CHF", "THB")

    val list: List<CurrencyInfo>
        get() = defaults

    fun find(code: String, name: String? = null): CurrencyInfo {
        val upper = code.uppercase()
        val found = defaults.firstOrNull { it.code.equals(upper, ignoreCase = true) }
        if (found != null) {
            return if (!name.isNullOrBlank() && found.name != name) found.copy(name = name) else found
        }

        val decimals = when (upper) {
            "JPY", "KRW", "VND", "CLP", "HUF", "ISK", "PYG", "UGX", "RWF" -> 0
            "BHD", "KWD", "OMR", "TND", "JOD" -> 3
            else -> 2
        }

        return CurrencyInfo(
            code = upper,
            name = name ?: upper,
            symbol = upper,
            flagEmoji = "",
            decimals = decimals
        )
    }
}
