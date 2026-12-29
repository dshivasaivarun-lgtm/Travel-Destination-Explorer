package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.model.Country
import com.pes.travelexplorer.data.model.CountryFlag
import com.pes.travelexplorer.data.remote.CountryApi
import com.pes.travelexplorer.data.remote.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Bundled data is the source for listing, search and details. REST Countries is only asked for
 * one country at a time: to add population and a flag image, or for a code that is not bundled.
 */
class CountryRepository(
    private val api: CountryApi = RetrofitClient.api,
    private val hasApiKey: () -> Boolean = { true },
    private val cache: CountryEnrichmentCache = DeviceCountryEnrichmentCache,
    private val now: () -> Long = System::currentTimeMillis,
    private val rejected: MutableSet<String> = rejectedThisSession
) {

    suspend fun getAllCountries(): Result<List<Country>> = local { CountryCatalog.countries }

    suspend fun searchCountryByName(name: String): Result<List<Country>> = local {
        val query = name.trim()
        CountryCatalog.countries.filter {
            query.isNotEmpty() && (it.names?.common?.contains(query, ignoreCase = true) == true ||
                it.names?.official?.contains(query, ignoreCase = true) == true)
        }
    }

    suspend fun getCountryByCode(countryCode: String): Result<Country?> = try {
        val code = countryCode.trim().uppercase(Locale.ROOT)
        require(code.matches(Regex("[A-Z]{3}"))) { "Country code must contain three letters" }
        val bundled = local { CountryCatalog.find(code) }.getOrThrow()
        Result.success(bundled ?: fetch(code))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Returns [country] with whatever extras are available. Never fails because of the network. */
    suspend fun enrich(country: Country): Country {
        val code = country.codes?.alpha3 ?: return country
        val cached = cache.read(code)
        if (cached != null && now() - cached.fetchedAt < REFRESH_AFTER_MS) return country.with(cached)
        // Keep showing an old value if it cannot be refreshed.
        val stale = cached?.let { country.with(it) } ?: country
        if (!hasApiKey() || code in rejected) return stale
        return try {
            val remote = fetch(code)
            val extras = CountryExtras(remote?.population, remote?.flag?.urlPng, now())
            cache.write(code, extras)
            country.with(extras)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            // A refused request (quota, key, unknown code) is not repeated until the app restarts.
            rejected.add(code)
            stale
        } catch (e: Exception) {
            stale
        }
    }

    private suspend fun fetch(code: String): Country? {
        check(hasApiKey()) { "Country service API key is not configured" }
        return api.getCountryByCode(code).data?.objects.orEmpty()
            .firstOrNull { it.codes?.alpha3.equals(code, ignoreCase = true) }
    }

    private fun Country.with(extras: CountryExtras) = copy(
        population = extras.population ?: population,
        flag = extras.flagUrl?.let { CountryFlag(it, flag?.urlSvg, flag?.emoji, flag?.description) } ?: flag
    )

    private suspend fun <T> local(read: () -> T): Result<T> =
        withContext(Dispatchers.IO) { runCatching(read) }

    private companion object {
        const val REFRESH_AFTER_MS = 90L * 24 * 60 * 60 * 1000
        val rejectedThisSession: MutableSet<String> = ConcurrentHashMap.newKeySet()
    }
}
