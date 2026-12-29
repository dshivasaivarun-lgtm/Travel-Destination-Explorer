package com.pes.travelexplorer.ui.factory

import com.pes.travelexplorer.ui.explorer.RegionDetailViewModel
import com.pes.travelexplorer.ui.explorer.ExplorationProgressViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pes.travelexplorer.data.local.AppDatabase
import com.pes.travelexplorer.data.repository.JournalRepository
import com.pes.travelexplorer.data.repository.StateTravelRepository
import com.pes.travelexplorer.data.repository.TripRepository
import com.pes.travelexplorer.data.repository.WishlistRepository
import com.pes.travelexplorer.ui.explorer.CountryExplorerViewModel
import com.pes.travelexplorer.ui.journal.JournalViewModel
import com.pes.travelexplorer.ui.trips.TripsViewModel
import com.pes.travelexplorer.ui.wishlist.WishlistViewModel

class AppViewModelFactory(
    private val database: AppDatabase
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        return when {
            modelClass.isAssignableFrom(WishlistViewModel::class.java) -> {
                WishlistViewModel(
                    WishlistRepository(database.wishlistDao())
                ) as T
            }

            modelClass.isAssignableFrom(TripsViewModel::class.java) -> {
                TripsViewModel(
                    TripRepository(database.tripDao(), database.tripItineraryDao())
                ) as T
            }

            modelClass.isAssignableFrom(JournalViewModel::class.java) -> {
                JournalViewModel(
                    JournalRepository(database.journalDao())
                ) as T
            }

            modelClass.isAssignableFrom(CountryExplorerViewModel::class.java) -> {
                CountryExplorerViewModel(
                    stateTravelRepository = StateTravelRepository(database.stateTravelDao())
                ) as T
            }

            modelClass.isAssignableFrom(ExplorationProgressViewModel::class.java) -> {
                ExplorationProgressViewModel(StateTravelRepository(database.stateTravelDao())) as T
            }

            modelClass.isAssignableFrom(RegionDetailViewModel::class.java) -> {
                RegionDetailViewModel(
                    database.regionDao(),
                    StateTravelRepository(database.stateTravelDao())
                ) as T
            }

            else -> throw IllegalArgumentException(
                "Unknown ViewModel class: ${modelClass.name}"
            )
        }
    }
}
