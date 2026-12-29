package com.pes.travelexplorer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.pes.travelexplorer.ui.navigation.AppNavGraph
import com.pes.travelexplorer.ui.theme.TravelExplorerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.pes.travelexplorer.data.repository.RegionCache.shared.directory = java.io.File(filesDir, "regions")
        com.pes.travelexplorer.data.repository.DeviceCountryEnrichmentCache.init(this)
        try {
            if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
                com.google.firebase.FirebaseApp.initializeApp(this)
            }
        } catch (_: Exception) {}
        setContent {
            TravelExplorerTheme {
                // Repairs review visibility left inconsistent by an interrupted privacy change.
                LaunchedEffect(Unit) {
                    com.pes.travelexplorer.data.repository.SocialRepository().repairOwnReviewVisibility()
                }
                AppNavGraph()
            }
        }
    }
}
