package com.pes.travelexplorer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.google.firebase.auth.FirebaseAuth
import com.pes.travelexplorer.data.push.PushLinks
import com.pes.travelexplorer.data.push.PushNotifier
import com.pes.travelexplorer.data.push.PushTokens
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
        PushNotifier.ensureChannel(this)
        // Not after the system restores the app: that tap was already handled.
        if (savedInstanceState == null) PushLinks.onOpened(intent)
        registerPushToken()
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

    /** A notification was tapped while the app was open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        PushLinks.onOpened(intent)
    }

    /**
     * Saves this phone's push token whenever an account signs in or its sign-in is renewed,
     * which also happens once its email is verified.
     */
    private fun registerPushToken() {
        val auth = try { FirebaseAuth.getInstance() } catch (_: Exception) { return }
        val listener = FirebaseAuth.IdTokenListener { if (it.currentUser != null) PushTokens.register(this) }
        auth.addIdTokenListener(listener)
        lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) = auth.removeIdTokenListener(listener)
        })
    }
}
