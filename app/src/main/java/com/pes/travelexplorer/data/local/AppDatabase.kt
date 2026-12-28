package com.pes.travelexplorer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WishlistEntity::class,
        TripEntity::class,
        JournalEntity::class,
        TripItineraryEntity::class,
        StateTravelEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun wishlistDao(): WishlistDao
    abstract fun tripDao(): TripDao
    abstract fun journalDao(): JournalDao
    abstract fun tripItineraryDao(): TripItineraryDao
    abstract fun stateTravelDao(): StateTravelDao

    companion object {

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `visited_journal` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `cca3` TEXT NOT NULL,
                        `countryName` TEXT NOT NULL,
                        `visitDate` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `rating` INTEGER NOT NULL,
                        `photoUri` TEXT,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trip_itinerary` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `tripId` INTEGER NOT NULL,
                        `dayNumber` INTEGER NOT NULL,
                        `placeName` TEXT NOT NULL,
                        `placeCategory` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `estimatedCost` REAL NOT NULL,
                        `lat` REAL,
                        `lon` REAL,
                        FOREIGN KEY(`tripId`) REFERENCES `trips`(`id`) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `state_travel_status` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `countryCode` TEXT NOT NULL,
                        `stateId` TEXT NOT NULL,
                        `stateName` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_state_travel_status_countryCode_stateId` ON `state_travel_status` (`countryCode`, `stateId`)"
                )
            }
        }

        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "travel_explorer_database"
                )
                    .addMigrations(*MIGRATIONS)
                    .build().also { database ->
                        INSTANCE = database
                    }
            }
        }
    }
}
