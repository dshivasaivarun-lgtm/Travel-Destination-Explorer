package com.pes.travelexplorer.data.repository

import com.google.gson.Gson
import com.pes.travelexplorer.data.model.Country
import java.util.Locale

/** Countries bundled with the app (resources/countries.json), so Explore needs no network. */
object CountryCatalog {
    val countries: List<Country> by lazy {
        val stream = checkNotNull(javaClass.getResourceAsStream("/countries.json")) {
            "Bundled country data is missing"
        }
        stream.bufferedReader().use { Gson().fromJson(it, Array<Country>::class.java).toList() }
    }

    private val byCode by lazy { countries.associateBy { it.codes?.alpha3.orEmpty() } }

    /** Other alpha-3 codes that existing records may use for a bundled country (Kosovo). */
    private val aliases = mapOf("XKX" to "UNK")

    fun canonicalCode(alpha3: String): String {
        val code = alpha3.trim().uppercase(Locale.ROOT)
        return aliases[code] ?: code
    }

    fun find(alpha3: String): Country? = byCode[canonicalCode(alpha3)]
}
