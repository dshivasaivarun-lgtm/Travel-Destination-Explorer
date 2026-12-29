package com.pes.travelexplorer.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class AppDatabaseMigrationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "migration-test-${System.nanoTime()}.db"

    // Table definitions as Room generates them for the entities at each schema version.
    // Version 1: WishlistEntity and TripEntity (commit 8bbeef0).
    private val v1Tables = listOf(
        "CREATE TABLE IF NOT EXISTS `wishlist` (`cca3` TEXT NOT NULL, `countryName` TEXT NOT NULL, " +
            "`officialName` TEXT NOT NULL, `flagUrl` TEXT, `region` TEXT, PRIMARY KEY(`cca3`))",
        "CREATE TABLE IF NOT EXISTS `trips` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`title` TEXT NOT NULL, `destinationCountryCode` TEXT NOT NULL, `destinationCountryName` TEXT NOT NULL, " +
            "`startDate` TEXT NOT NULL, `endDate` TEXT NOT NULL, `notes` TEXT NOT NULL)"
    )

    // Added in version 2 (MIGRATION_1_2).
    private val v2Tables = listOf(
        "CREATE TABLE IF NOT EXISTS `visited_journal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`cca3` TEXT NOT NULL, `countryName` TEXT NOT NULL, `visitDate` TEXT NOT NULL, `notes` TEXT NOT NULL, " +
            "`rating` INTEGER NOT NULL, `photoUri` TEXT, `createdAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `trip_itinerary` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`tripId` INTEGER NOT NULL, `dayNumber` INTEGER NOT NULL, `placeName` TEXT NOT NULL, " +
            "`placeCategory` TEXT NOT NULL, `notes` TEXT NOT NULL, `estimatedCost` REAL NOT NULL, " +
            "`lat` REAL, `lon` REAL, FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
    )

    @Before
    fun setUp() {
        context.deleteDatabase(name)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(name)
    }

    private fun rawDatabase(): SQLiteDatabase =
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null)

    private fun openRoom(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .build()

    @Test
    fun version1DataSurvivesUpgradeToCurrent() = runBlocking {
        rawDatabase().use { raw ->
            v1Tables.forEach(raw::execSQL)
            raw.execSQL(
                "INSERT INTO wishlist VALUES ('IND', 'India', 'Republic of India', 'https://flags/in.png', 'Asia')"
            )
            raw.execSQL(
                "INSERT INTO trips (title, destinationCountryCode, destinationCountryName, startDate, endDate, notes) " +
                    "VALUES ('Goa', 'IND', 'India', '2026-12-01', '2026-12-05', 'Beaches')"
            )
            raw.version = 1
        }

        val db = openRoom()
        try {
            val wishlist = db.wishlistDao().getAllWishlist().first()
            assertEquals(listOf("IND"), wishlist.map { it.cca3 })
            assertEquals("Republic of India", wishlist.single().officialName)

            val trips = db.tripDao().getAllTrips().first()
            assertEquals(1, trips.size)
            assertEquals("Goa", trips.single().title)
            assertEquals("Beaches", trips.single().notes)

            assertTrue(db.journalDao().getAllJournalEntries().first().isEmpty())
            assertTrue(db.stateTravelDao().getStatesForCountry("IND").first().isEmpty())
            assertTrue(db.tripItineraryDao().getItineraryForTrip(trips.single().id).first().isEmpty())
        } finally {
            db.close()
        }
        rawDatabase().use { assertEquals(4, it.version) }
    }

    @Test
    fun version2DataSurvivesUpgradeAndCascadesStillWork() = runBlocking {
        rawDatabase().use { raw ->
            (v1Tables + v2Tables).forEach(raw::execSQL)
            raw.execSQL(
                "INSERT INTO trips (id, title, destinationCountryCode, destinationCountryName, startDate, endDate, notes) " +
                    "VALUES (7, 'Japan', 'JPN', 'Japan', '2026-10-01', '2026-10-10', '')"
            )
            raw.execSQL(
                "INSERT INTO trip_itinerary (tripId, dayNumber, placeName, placeCategory, notes, estimatedCost, lat, lon) " +
                    "VALUES (7, 1, 'Senso-ji', 'Historic', 'Morning', 12.5, 35.71, 139.79)"
            )
            raw.execSQL(
                "INSERT INTO visited_journal (cca3, countryName, visitDate, notes, rating, photoUri, createdAt) " +
                    "VALUES ('JPN', 'Japan', '2026-10-05', 'Great ramen', 4, NULL, 1700000000000)"
            )
            raw.version = 2
        }

        val db = openRoom()
        try {
            val journal = db.journalDao().getAllJournalEntries().first().single()
            assertEquals("Great ramen", journal.notes)
            assertNull(journal.photoUri)

            val itinerary = db.tripItineraryDao().getItineraryForTrip(7).first().single()
            assertEquals("Senso-ji", itinerary.placeName)
            assertEquals(12.5, itinerary.estimatedCost, 0.0)

            db.openHelper.writableDatabase.execSQL("PRAGMA foreign_keys = ON")
            db.tripDao().deleteTrip(db.tripDao().getTripById(7)!!)
            assertTrue(db.tripItineraryDao().getItineraryForTrip(7).first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun version3StateTrackingSurvivesAndRegionTablesWork() = runBlocking {
        rawDatabase().use { raw ->
            (v1Tables + v2Tables).forEach(raw::execSQL)
            raw.execSQL(
                "CREATE TABLE IF NOT EXISTS `state_travel_status` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`countryCode` TEXT NOT NULL, `stateId` TEXT NOT NULL, `stateName` TEXT NOT NULL, " +
                    "`status` TEXT NOT NULL, `notes` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)"
            )
            raw.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_state_travel_status_countryCode_stateId` " +
                    "ON `state_travel_status` (`countryCode`, `stateId`)"
            )
            raw.execSQL(
                "INSERT INTO state_travel_status (countryCode, stateId, stateName, status, notes, updatedAt) " +
                    "VALUES ('IN', '1171', 'Goa', 'VISITED', '', 1)"
            )
            raw.version = 3
        }

        val db = openRoom()
        try {
            assertEquals("VISITED", db.stateTravelDao().getStatesForCountry("IN").first().single().status)

            val dao = db.regionDao()
            dao.upsertReview(RegionReviewEntity("a", "IN", "1171", "India", "Goa", 4, "Nice", "", 1, 1))
            dao.upsertReview(RegionReviewEntity("a", "IN", "1171", "India", "Goa", 5, "Better", "", 1, 2))
            assertEquals(5, dao.observeReview("a", "IN", "1171").first()?.rating)
            assertNull(dao.observeReview("b", "IN", "1171").first())

            val place = RegionPlaceEntity(0, "a", "IN", "1171", "Palolem", "palolem", "Beach", "", "", 0, "", 1)
            dao.insertPlace(place)
            try {
                dao.insertPlace(place)
                fail("A duplicate place must be rejected")
            } catch (expected: android.database.sqlite.SQLiteConstraintException) {
                // Expected.
            }
            assertEquals(1, dao.observePlaces("a", "IN", "1171").first().size)
            assertTrue(dao.observePlaces("b", "IN", "1171").first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun unknownNewerSchemaIsRejectedWithoutWipingData() {
        rawDatabase().use { raw ->
            v1Tables.forEach(raw::execSQL)
            raw.execSQL(
                "INSERT INTO wishlist VALUES ('FRA', 'France', 'French Republic', NULL, 'Europe')"
            )
            raw.version = 99
        }

        val db = openRoom()
        try {
            try {
                db.openHelper.writableDatabase
                fail("Opening a database with no migration path must not silently recreate it")
            } catch (expected: IllegalStateException) {
                // Expected: no destructive fallback.
            }
        } finally {
            db.close()
        }

        rawDatabase().use { raw ->
            assertEquals(99, raw.version)
            raw.rawQuery("SELECT cca3 FROM wishlist", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("FRA", cursor.getString(0))
                assertFalse(cursor.moveToNext())
            }
        }
    }
}
