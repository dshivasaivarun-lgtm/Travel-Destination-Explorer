package com.pes.travelexplorer.ui.components

import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.draw.clip
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.RatingGold
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.integration.compose.placeholder
import com.pes.travelexplorer.R
import com.pes.travelexplorer.data.model.Country
import com.pes.travelexplorer.ui.home.detailsCode

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun CountryCard(
    country: Country,
    onCountryClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    isSaved: Boolean = false,
    onToggleSaved: ((Country) -> Unit)? = null,
    onWriteReviewClick: (() -> Unit)? = null
) {
    val code = country.detailsCode()
    val name = country.names?.common?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.explore_unknown_country)

    Card(
        onClick = { code?.let(onCountryClick) },
        enabled = code != null,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Dimens.CardElevation)
    ) {
        Row(
            modifier = Modifier
                .padding(Dimens.CardPadding)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceLg)
        ) {
            GlideImage(
                model = country.flag?.urlPng?.takeIf { it.isNotBlank() },
                contentDescription = stringResource(R.string.explore_flag_description, name),
                modifier = Modifier
                    .size(64.dp, 44.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Fit,
                loading = placeholder(android.R.drawable.ic_menu_gallery),
                failure = placeholder(android.R.drawable.ic_menu_gallery)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = country.region?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.explore_unknown_region),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (code == null) {
                    Text(
                        text = stringResource(R.string.explore_details_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (code != null) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (onToggleSaved != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.SpaceSm),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(enabled = code != null, onClick = { onWriteReviewClick?.invoke() ?: code?.let(onCountryClick) }) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = RatingGold,
                        modifier = Modifier.size(Dimens.IconSm)
                    )
                    Spacer(Modifier.width(Dimens.SpaceXs))
                    Text("Write Review")
                }
                TextButton(enabled = code != null, onClick = { onToggleSaved(country) }) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(Dimens.IconSm)
                    )
                    Spacer(Modifier.width(Dimens.SpaceXs))
                    Text(
                        text = stringResource(if (isSaved) R.string.remove_from_wishlist else R.string.add_to_wishlist),
                        color = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
