package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.model.AdministrativeDivision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RegionCacheTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val goa = listOf(AdministrativeDivision("1171", "Goa", null, null, "IN-GA"))

    @Test
    fun survivesRestartThroughDisk() {
        RegionCache(folder.root, now = { 1000L }).put("IN", goa)
        assertEquals(goa, RegionCache(folder.root, now = { 2000L }).fresh("IN"))
    }

    @Test
    fun staleEntryIsOnlyAFallback() {
        var time = 0L
        val cache = RegionCache(folder.root, maxAgeMillis = 10, now = { time })
        cache.put("IN", goa)
        time = 11
        assertNull(cache.fresh("IN"))
        assertEquals(goa, cache.any("IN"))
    }

    @Test
    fun emptyAnswersAreNotCached() {
        val cache = RegionCache()
        cache.put("AQ", emptyList())
        assertNull(cache.any("AQ"))
    }
}
