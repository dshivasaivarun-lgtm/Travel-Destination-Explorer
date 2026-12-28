package com.pes.travelexplorer.ui.wishlist

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pes.travelexplorer.data.local.WishlistEntity
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.pes.travelexplorer.R
import com.pes.travelexplorer.ui.components.ExploCard

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalGlideComposeApi::class
)
@Composable
fun WishlistScreen(
    viewModel: WishlistViewModel,
    onCountryClick: (String) -> Unit = {},
    onPlanTrip: (String) -> Unit = {},
    onOpenProfile: () -> Unit = {}
) {
    val wishlist by viewModel.wishlist.collectAsState()
    var removing by remember { mutableStateOf<WishlistEntity?>(null) }

    removing?.let { country ->
        ExploConfirmDialog(
            title = "Remove from wishlist?",
            message = "${country.countryName} will be removed from your saved destinations.",
            confirmLabel = "Remove",
            onConfirm = { viewModel.removeCountry(country.cca3); removing = null },
            onDismiss = { removing = null }
        )
    }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = "My Wishlist",
                subtitle = if (wishlist.isEmpty()) null else "${wishlist.size} saved destinations",
                actions = {
                    IconButton(onClick = onOpenProfile) {
                        Icon(imageVector = Icons.Default.AccountCircle, contentDescription = "Profile", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        }
    ) { paddingValues ->
        if (wishlist.isEmpty()) {
            ExploEmptyState(
                icon = Icons.Default.FavoriteBorder,
                title = stringResource(R.string.empty_wishlist),
                message = stringResource(R.string.empty_wishlist_help),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                contentPadding = PaddingValues(
                    start = Dimens.ScreenPadding, end = Dimens.ScreenPadding,
                    top = Dimens.SpaceMd, bottom = Dimens.SpaceXl
                )
            ) {
                items(
                    items = wishlist,
                    key = { it.cca3 }
                ) { country ->
                    ExploCard(
                        onClick = { onCountryClick(country.cca3) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.fillMaxWidth().padding(start = Dimens.SpaceMd, end = Dimens.SpaceXs, top = Dimens.SpaceMd, bottom = Dimens.SpaceXs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                            ) {
                                if (!country.flagUrl.isNullOrBlank()) {
                                    GlideImage(
                                        model = country.flagUrl,
                                        contentDescription = "${country.countryName} flag",
                                        modifier = Modifier.size(60.dp, 40.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = country.countryName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = country.region ?: "Unknown region",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                IconButton(onClick = { removing = country }) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = "Remove from wishlist",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            TextButton(
                                onClick = { onPlanTrip(country.cca3) },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Icon(Icons.Default.FlightTakeoff, contentDescription = null, modifier = Modifier.size(Dimens.IconSm))
                                Spacer(Modifier.width(Dimens.SpaceXs))
                                Text(stringResource(R.string.plan_trip))
                            }
                        }
                    }
                }
            }
        }
    }
}
