package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.model.*
import com.pes.travelexplorer.data.remote.CountryApi
import com.pes.travelexplorer.ui.home.CountryRegion
import com.pes.travelexplorer.ui.home.filterCountries
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.util.Locale

class CountryRepositoryTest {
    private class Api(val fetch: (String) -> CountryResponse = { error("No request expected") }) : CountryApi {
        var requests = 0
        override suspend fun getAllCountries() = error("The full list must not be downloaded")
        override suspend fun getCountryByName(name: String) = error("Search is local")
        override suspend fun getCountriesByRegion(region: String, limit: Int, offset: Int) =
            error("The full list must not be downloaded")
        override suspend fun getCountryByCode(code: String): CountryResponse {
            requests++
            return fetch(code)
        }
    }

    private class Cache : CountryEnrichmentCache {
        val values = mutableMapOf<String, CountryExtras>()
        override fun read(code: String) = values[code]
        override fun write(code: String, extras: CountryExtras) { values[code] = extras }
    }

    private fun repository(api: Api, cache: Cache = Cache(), now: Long = 0) =
        CountryRepository(api, { true }, cache, { now }, mutableSetOf())

    private fun remote(code: String, population: Long) = CountryResponse(CountryData(listOf(
        Country(null, CountryCodes(null, code), null, CountryFlag("https://example.test/flag.png", null, null, null),
            null, null, population, null, null)
    )))

    private val all get() = CountryCatalog.countries

    @Test fun bundledCountriesAreCompleteAndUnique() {
        assertEquals(250, all.size)
        assertEquals(250, all.map { it.codes?.alpha3 }.toSet().size)
        assertEquals(250, all.map { it.codes?.alpha2 }.toSet().size)
        all.forEach {
            assertTrue(it.codes?.alpha3.orEmpty().matches(Regex("[A-Z]{3}")))
            assertTrue(it.codes?.alpha2.orEmpty().matches(Regex("[A-Z]{2}")))
            assertFalse(it.names?.common.isNullOrBlank())
            assertFalse(it.names?.official.isNullOrBlank())
            assertFalse(it.region.isNullOrBlank())
            assertFalse(it.flag?.emoji.isNullOrBlank())
        }
    }

    @Test fun everyPlatformCountryCodeIsBundled() {
        val bundled = all.mapNotNull { it.codes?.alpha2 }.toSet()
        assertEquals(emptyList<String>(), Locale.getISOCountries().filterNot { it in bundled })
    }

    @Test fun listingSearchAndDetailsNeedNoRequest() = runBlocking {
        val api = Api()
        val repository = repository(api)
        val countries = repository.getAllCountries().getOrThrow()
        assertEquals(listOf("IND"), filterCountries(countries, "india", CountryRegion.Asia).map { it.codes?.alpha3 })
        CountryRegion.entries.forEach { assertTrue(filterCountries(countries, "", it).isNotEmpty()) }
        assertTrue(repository.searchCountryByName("Republic of India").getOrThrow().isNotEmpty())
        val india = repository.getCountryByCode("ind").getOrThrow()!!
        assertEquals("New Delhi", india.capitals?.single()?.name)
        assertEquals("INR", india.currencies?.first()?.code)
        assertTrue(india.languages.orEmpty().any { it.name == "Hindi" })
        assertEquals(0, api.requests)
    }

    @Test fun alternativeKosovoCodeResolvesToOneCountry() = runBlocking {
        val repository = repository(Api())
        assertEquals("UNK", repository.getCountryByCode("XKX").getOrThrow()?.codes?.alpha3)
        assertEquals("UNK", repository.getCountryByCode("UNK").getOrThrow()?.codes?.alpha3)
    }

    @Test fun extrasAreRequestedOnceAndThenReusedUntilTheyExpire() = runBlocking {
        val api = Api { remote(it, 5) }
        val cache = Cache()
        val india = CountryCatalog.find("IND")!!
        val first = repository(api, cache).enrich(india)
        assertEquals(5L, first.population)
        assertEquals("https://example.test/flag.png", first.flag?.urlPng)
        assertEquals(india.flag?.emoji, first.flag?.emoji)
        assertEquals(first, repository(api, cache).enrich(india))
        assertEquals(1, api.requests)
        repository(api, cache, now = 91L * 24 * 60 * 60 * 1000).enrich(india)
        assertEquals(2, api.requests)
    }

    @Test fun offlineEnrichmentKeepsTheBundledCountry() = runBlocking {
        val cache = Cache()
        val india = CountryCatalog.find("IND")!!
        assertEquals(india, repository(Api { error("offline") }, cache).enrich(india))
        assertTrue(cache.values.isEmpty())
    }

    @Test fun refusedRequestIsNotRepeated() = runBlocking {
        val api = Api { throw HttpException(Response.error<Any>(429, "".toResponseBody(null))) }
        val repository = repository(api)
        val india = CountryCatalog.find("IND")!!
        repository.enrich(india)
        repository.enrich(india)
        assertEquals(1, api.requests)
    }

    @Test fun unbundledCodeFallsBackToTheService() = runBlocking {
        assertEquals(7L, repository(Api { remote(it, 7) }).getCountryByCode("ZZZ").getOrThrow()?.population)
        assertTrue(repository(Api { error("offline") }).getCountryByCode("ZZZ").isFailure)
        assertNull(repository(Api { CountryResponse(CountryData(emptyList())) }).getCountryByCode("ZZZ").getOrThrow())
    }

    @Test fun cancellationIsPreserved() = runBlocking {
        try {
            repository(Api { throw CancellationException("cancelled") }).enrich(CountryCatalog.find("IND")!!)
            fail("Cancellation must propagate")
        } catch (_: CancellationException) { }
    }
}
