package com.pes.travelexplorer.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.integration.compose.placeholder

/** Flag image when one is known and reachable, otherwise the bundled emoji, which works offline. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun CountryFlagImage(url: String?, emoji: String?, description: String?, modifier: Modifier = Modifier) {
    val fallback: @Composable () -> Unit = {
        Box(Modifier, contentAlignment = Alignment.Center) {
            Text(emoji.orEmpty(), style = MaterialTheme.typography.headlineMedium)
        }
    }
    if (url.isNullOrBlank()) {
        Box(
            modifier.clearAndSetSemantics { description?.let { contentDescription = it } },
            contentAlignment = Alignment.Center
        ) { fallback() }
    } else {
        GlideImage(
            model = url,
            contentDescription = description,
            modifier = modifier,
            contentScale = ContentScale.Fit,
            loading = placeholder(fallback),
            failure = placeholder(fallback)
        )
    }
}
