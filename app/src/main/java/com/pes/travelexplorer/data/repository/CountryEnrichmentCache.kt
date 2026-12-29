package com.pes.travelexplorer.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import java.util.concurrent.ConcurrentHashMap

/** The only values REST Countries adds to the bundled data. */
data class CountryExtras(val population: Long?, val flagUrl: String?, val fetchedAt: Long)

interface CountryEnrichmentCache {
    fun read(code: String): CountryExtras?
    fun write(code: String, extras: CountryExtras)
}

/** Kept on the device so each country is requested at most once per refresh period. */
object DeviceCountryEnrichmentCache : CountryEnrichmentCache {
    private val memory = ConcurrentHashMap<String, CountryExtras>()
    private val gson = Gson()
    @Volatile private var preferences: SharedPreferences? = null

    fun init(context: Context) {
        preferences = context.applicationContext
            .getSharedPreferences("country_enrichment", Context.MODE_PRIVATE)
    }

    override fun read(code: String): CountryExtras? = memory[code]
        ?: preferences?.getString(code, null)
            ?.let { runCatching { gson.fromJson(it, CountryExtras::class.java) }.getOrNull() }
            ?.also { memory[code] = it }

    override fun write(code: String, extras: CountryExtras) {
        memory[code] = extras
        preferences?.edit()?.putString(code, gson.toJson(extras))?.apply()
    }
}
