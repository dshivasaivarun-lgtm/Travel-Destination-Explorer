package com.pes.travelexplorer.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object EmojiCategories {
    val travel = listOf(
        "🌍", "🌎", "🌏", "🗺️", "🏔️", "🌋", "🏖️", "🏕️", "🧭",
        "✈️", "🚀", "⛵", "🚂", "🎒", "🗼", "🗽", "🗿", "🏛️", "🎡"
    )
    val nature = listOf(
        "🌴", "🌲", "🌳", "🌊", "☀️", "🌙", "⭐", "🌈", "❄️",
        "🌵", "🌻", "🌺", "🍂", "🍁", "🍀", "🌌"
    )
    val animals = listOf(
        "🦁", "🐯", "🐘", "🐪", "🐬", "🦅", "🐧", "🦊", "🐼",
        "🐨", "🦄", "🦉", "🐺", "🐢", "🐙"
    )
    val faces = listOf(
        "😎", "🥳", "🤠", "🤩", "🧐", "😄", "😊", "😇", "😜",
        "🤪", "🤓", "🤖", "👻", "👽"
    )
    val general = listOf(
        "🏆", "🥇", "🎯", "🎨", "🎵", "📸", "💖", "🌟", "⚓",
        "🛡️", "⚡", "🔥", "💎", "💡", "🔮"
    )

    val allCategories = listOf(
        "Travel" to travel,
        "Nature" to nature,
        "Animals" to animals,
        "Faces" to faces,
        "General" to general
    )
}

@Composable
fun EmojiPickerModal(
    currentEmoji: String = "🌍",
    onDismiss: () -> Unit,
    onSaveEmoji: (String) -> Unit
) {
    var selectedCategoryIndex by remember { mutableIntStateOf(0) }
    var selectedEmoji by remember { mutableStateOf(currentEmoji.ifBlank { "🌍" }) }

    val activeCategory = EmojiCategories.allCategories[selectedCategoryIndex]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Choose Your Profile Avatar Emoji", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("Select an emoji to represent your travel profile", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Large Avatar Preview Box
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = selectedEmoji,
                            fontSize = 38.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Category Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EmojiCategories.allCategories.forEachIndexed { index, (name, _) ->
                        FilterChip(
                            selected = selectedCategoryIndex == index,
                            onClick = { selectedCategoryIndex = index },
                            label = { Text(name, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                // Grid of Emojis for Active Category
                Box(modifier = Modifier.height(200.dp)) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(activeCategory.second) { emoji ->
                            val isSelected = emoji == selectedEmoji
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .selectable(selected = isSelected, role = Role.RadioButton) { selectedEmoji = emoji }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 22.sp, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveEmoji(selectedEmoji) },
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Save Avatar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
