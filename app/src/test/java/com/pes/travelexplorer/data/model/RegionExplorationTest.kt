package com.pes.travelexplorer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RegionExplorationTest {

    private fun division(name: String, iso: String? = null, type: String? = null, unassigned: Boolean? = null) =
        AdministrativeDivision(id = name, name = name, code = null, type = type, isoCode = iso, unassigned = unassigned)

    @Test
    fun indiaDistinguishesStatesFromUnionTerritoriesByIsoCode() {
        assertEquals("State", regionTypeLabel("IN", division("Karnataka", "IN-KA")))
        assertEquals("Union Territory", regionTypeLabel("IN", division("Ladakh", "IN-LA")))
    }

    @Test
    fun otherCountriesUseTheApiTypeOrANeutralLabel() {
        assertEquals("State / province", regionTypeLabel("US", division("Alaska", "US-AK")))
        assertEquals("Canton", regionTypeLabel("CH", division("Bern", "CH-BE", type = "Canton")))
    }

    @Test
    fun unassignedBucketIsNotARegion() {
        val list = listOf(division("Goa"), division("Division not recorded", unassigned = true))
        assertEquals(listOf("Goa"), list.realRegions().map { it.name })
    }

    @Test
    fun placeValidation() {
        val today = "2026-12-29"
        assertNull(RegionValidation.placeError("Hampi", "Historical Site", "", 0, today))
        assertNull(RegionValidation.placeError("Hampi", "City", "2026-12-29", 5, today))
        assertNotNull(RegionValidation.placeError("  ", "City", "", 0, today))
        assertNotNull(RegionValidation.placeError("Hampi", "Castle", "", 0, today))
        assertNotNull(RegionValidation.placeError("Hampi", "City", "2026-02-30", 0, today))
        assertNotNull(RegionValidation.placeError("Hampi", "City", "2027-01-01", 0, today))
        assertNotNull(RegionValidation.placeError("Hampi", "City", "1/2/2026", 0, today))
        assertNotNull(RegionValidation.placeError("Hampi", "City", "", 6, today))
    }

    @Test
    fun duplicateNamesIgnoreCaseAndSpacing() {
        assertEquals(RegionValidation.nameKey("Mysore Palace"), RegionValidation.nameKey("  mysore   PALACE "))
    }

    @Test
    fun reviewNeedsRatingAndText() {
        assertNull(RegionValidation.reviewError(4, "Great", ""))
        assertNotNull(RegionValidation.reviewError(0, "Great", ""))
        assertNotNull(RegionValidation.reviewError(4, "  ", ""))
    }

    @Test
    fun summaryKeepsRegionCountsIndependentOfTrips() {
        val summary = summarizeExploration(
            regions = listOf(
                TrackedRegion("IN", "1", TravelStatus.VISITED),
                TrackedRegion("IN", "2", TravelStatus.PLANNED),
                TrackedRegion("US", "3", TravelStatus.PLANNED),
                TrackedRegion("FR", "4", TravelStatus.WANT_TO_VISIT)
            ),
            journalCountries = setOf("JP"),
            tripCountries = setOf("IN", "IT")
        )
        assertEquals(setOf("IN", "JP"), summary.countriesVisited)
        assertEquals(setOf("US", "IT"), summary.countriesPlanned)
        assertEquals(1, summary.regionsVisited)
        assertEquals(2, summary.regionsPlanned)
        assertEquals("IN", summary.perCountry.first().countryCode)
    }
}
