package com.pes.travelexplorer.ui.map

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.clipToBounds
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.pes.travelexplorer.data.local.JournalEntity
import com.pes.travelexplorer.data.local.TripEntity
import com.pes.travelexplorer.data.local.WishlistEntity
import com.pes.travelexplorer.ui.components.ExploFilterPill
import com.pes.travelexplorer.utils.CountryCoordinates
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

enum class MapLayerFilter {
    ALL, WISHLIST, VISITED, TRIPS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalTravelMapScreen(
    wishlist: List<WishlistEntity> = emptyList(),
    visitedList: List<JournalEntity> = emptyList(),
    trips: List<TripEntity> = emptyList(),
    onBack: () -> Unit = {},
    onCountryClick: (String) -> Unit = {}
) {
    var selectedLayer by remember { mutableStateOf(MapLayerFilter.ALL) }
    var selectedItemName by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = "Global Travel Map",
                subtitle = "Your saved & visited destinations",
                onBack = onBack
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            GlobalOsmMapContainer(
                wishlist = if (selectedLayer == MapLayerFilter.ALL || selectedLayer == MapLayerFilter.WISHLIST) wishlist else emptyList(),
                visitedList = if (selectedLayer == MapLayerFilter.ALL || selectedLayer == MapLayerFilter.VISITED) visitedList else emptyList(),
                trips = if (selectedLayer == MapLayerFilter.ALL || selectedLayer == MapLayerFilter.TRIPS) trips else emptyList(),
                onSelectName = { name -> selectedItemName = name }
            )

            // Layer Selector Overlay
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceSm),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm, Alignment.CenterHorizontally)
            ) {
                ExploFilterPill(
                    selected = selectedLayer == MapLayerFilter.ALL,
                    onClick = { selectedLayer = MapLayerFilter.ALL },
                    label = "All"
                )
                ExploFilterPill(
                    selected = selectedLayer == MapLayerFilter.WISHLIST,
                    onClick = { selectedLayer = MapLayerFilter.WISHLIST },
                    label = "Wishlist (${wishlist.size})"
                )
                ExploFilterPill(
                    selected = selectedLayer == MapLayerFilter.VISITED,
                    onClick = { selectedLayer = MapLayerFilter.VISITED },
                    label = "Visited (${visitedList.size})"
                )
                ExploFilterPill(
                    selected = selectedLayer == MapLayerFilter.TRIPS,
                    onClick = { selectedLayer = MapLayerFilter.TRIPS },
                    label = "Trips (${trips.size})"
                )
            }

            if (selectedItemName == null) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomStart).padding(Dimens.SpaceSm),
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                ) {
                    Text(
                        "© OpenStreetMap contributors",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = Dimens.SpaceSm, vertical = Dimens.SpaceXs)
                    )
                }
            }

            selectedItemName?.let { name ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(20.dp)
                        .fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(text = name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(text = "Saved destination on map", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { selectedItemName = null }) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalOsmMapContainer(
    wishlist: List<WishlistEntity>,
    visitedList: List<JournalEntity>,
    trips: List<TripEntity>,
    onSelectName: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val mv = mapViewRef ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> mv.onResume()
                Lifecycle.Event.ON_PAUSE -> mv.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapViewRef?.onDetach()
        }
    }

    AndroidView(
        factory = { ctx ->
            Configuration.getInstance().userAgentValue = "TravelExplorer-AndroidApp/1.0"
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(3.5)
                controller.setCenter(GeoPoint(20.0, 10.0)) // Default World view center
                mapViewRef = this
            }
        },
        modifier = Modifier.fillMaxSize().clipToBounds(),
        update = { mv ->
            mv.overlays.clear()

            // Wishlist Markers
            wishlist.forEach { item ->
                val marker = Marker(mv).apply {
                    position = CountryCoordinates.getCoordinates(item.cca3)
                    title = "❤️ Wishlist: ${item.countryName}"
                    snippet = item.cca3
                    setOnMarkerClickListener { _, _ ->
                        onSelectName("Wishlist: ${item.countryName}")
                        true
                    }
                }
                mv.overlays.add(marker)
            }

            // Visited Markers
            visitedList.forEach { item ->
                val marker = Marker(mv).apply {
                    position = CountryCoordinates.getCoordinates(item.cca3)
                    title = "✅ Visited: ${item.countryName}"
                    snippet = item.visitDate
                    setOnMarkerClickListener { _, _ ->
                        onSelectName("Visited: ${item.countryName} (${item.visitDate})")
                        true
                    }
                }
                mv.overlays.add(marker)
            }

            // Trip Markers
            trips.forEach { item ->
                val marker = Marker(mv).apply {
                    position = CountryCoordinates.getCoordinates(item.destinationCountryCode)
                    title = "✈️ Trip: ${item.title}"
                    snippet = item.destinationCountryName
                    setOnMarkerClickListener { _, _ ->
                        onSelectName("Planned Trip: ${item.title} (${item.destinationCountryName})")
                        true
                    }
                }
                mv.overlays.add(marker)
            }

            mv.invalidate()
        }
    )
}
