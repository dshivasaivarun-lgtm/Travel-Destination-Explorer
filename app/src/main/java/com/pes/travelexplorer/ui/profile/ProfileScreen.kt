package com.pes.travelexplorer.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pes.travelexplorer.data.local.JournalEntity
import com.pes.travelexplorer.data.local.TripEntity
import com.pes.travelexplorer.data.local.WishlistEntity
import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.model.UserProfile
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.EmojiPickerModal
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploSectionHeader
import com.pes.travelexplorer.ui.components.ExploStatCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    visitedList: List<JournalEntity> = emptyList(),
    wishlist: List<WishlistEntity> = emptyList(),
    trips: List<TripEntity> = emptyList(),
    onOpenCountryExplorer: (String, String) -> Unit = { _, _ -> },
    onEditProfile: () -> Unit = {},
    onSignIn: () -> Unit = {},
    onLogout: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    val visitedCount = remember(visitedList) { visitedList.map { it.cca3 }.toSet().size }
    val wishlistCount = wishlist.size
    val tripsCount = trips.size
    val memoriesCount = visitedList.size

    val currentUser = remember {
        try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        }
    }
    val isGuest = currentUser == null || try { currentUser.isAnonymous } catch (_: Exception) { true }

    var userProfile by remember { mutableStateOf<UserProfile?>(null) }
    var friendsCount by remember { mutableIntStateOf(0) }
    val repository = remember { SocialRepository() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (uid != null) {
            // Throttled inside the repository; a no-op if it ran recently.
            repository.repairOwnReviewVisibility()
            repository.getProfile(uid).onSuccess { prof ->
                if (prof != null) userProfile = prof
            }
            repository.getFriends(uid).onSuccess { list ->
                friendsCount = list.size
            }
        }
    }

    var showCountryPicker by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showMyReviewsDialog by remember { mutableStateOf(false) }
    var myReviews by remember { mutableStateOf<List<DestinationReview>>(emptyList()) }
    var customCode by remember { mutableStateOf("IN") }
    var customName by remember { mutableStateOf("India") }
    var showLogoutConfirmation by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Personal Dashboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(if (isGuest) "Guest Mode" else (userProfile?.displayName?.ifBlank { currentUser?.email } ?: currentUser?.email ?: "World & Country Tracking"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!isGuest) {
                        IconButton(onClick = onEditProfile) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Profile", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(onClick = { showLogoutConfirmation = true }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = MaterialTheme.colorScheme.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Guest Sign In Banner if guest
            if (isGuest) {
                ExploCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Browsing as Guest",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "Sign in to connect with friends, share travel stories, and sync your profile across devices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                        )
                        Button(
                            onClick = onSignIn,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign In / Register")
                        }
                    }
                }
            }

            // Hero Travel Profile Banner
            ExploCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        ExploAvatar(
                            emoji = userProfile?.safeAvatarEmoji() ?: "🌍",
                            size = 64.dp,
                            onClick = { if (!isGuest) showEmojiPicker = true }
                        )
                        if (!isGuest) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Avatar",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGuest) "Guest Traveler" else (userProfile?.displayName?.ifBlank { currentUser?.displayName }?.ifBlank { "Traveler" } ?: "Travel Explorer"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isGuest) "@guest" else "@${userProfile?.username?.ifBlank { currentUser?.email?.substringBefore("@") } ?: "traveler"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = userProfile?.homeCity?.ifBlank { "Global Traveler" } ?: "Global Traveler",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                            )
                        }

                        if (userProfile?.bio?.isNotBlank() == true) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = userProfile?.bio.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Social Stats Row (Friends & Reviews)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExploStatCard(
                    modifier = Modifier.weight(1f),
                    title = "Friends",
                    value = if (isGuest) "0" else (userProfile?.friendCount?.takeIf { it > 0 }?.toString() ?: friendsCount.toString()),
                    icon = Icons.Default.People
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = !isGuest) {
                            val uid = currentUser?.uid
                            if (uid != null) {
                                scope.launch {
                                    repository.getUserReviews(uid).onSuccess { list ->
                                        myReviews = list
                                    }
                                    showMyReviewsDialog = true
                                }
                            }
                        }
                ) {
                    ExploStatCard(
                        modifier = Modifier.fillMaxWidth(),
                        title = "Reviews",
                        value = if (isGuest) "0" else (userProfile?.reviewCount ?: 0).toString(),
                        icon = Icons.Default.Star
                    )
                }
            }

            // Travel Summary & Tracking Dashboard
            ExploSectionHeader(
                title = "Travel Tracking Dashboard",
                subtitle = "Manage your global journey, wishlist items, and planned adventures."
            )

            // Travel Tracking Stat Cards Grid (Structured in 2 Rows of 2 Cards each)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExploStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Visited Countries",
                        value = visitedCount.toString(),
                        icon = Icons.Default.Flight
                    )
                    ExploStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Wishlist Places",
                        value = wishlistCount.toString(),
                        icon = Icons.Default.Favorite
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExploStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Planned Trips",
                        value = tripsCount.toString(),
                        icon = Icons.Default.FlightTakeoff
                    )
                    ExploStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Logged Memories",
                        value = memoriesCount.toString(),
                        icon = Icons.Default.Book
                    )
                }
            }

            // Country Explorer Button
            Button(
                onClick = { showCountryPicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(imageVector = Icons.Default.Map, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Explore Country States & Cities", fontWeight = FontWeight.Bold)
            }

            // Quick Selection for Demo/Testing State Explorer
            if (showCountryPicker) {
                ExploCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Select Country to Explore States", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        
                        OutlinedTextField(
                            value = customCode,
                            onValueChange = { customCode = it.uppercase() },
                            label = { Text("Country Code (e.g. IN, US, FR)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = customName,
                            onValueChange = { customName = it },
                            label = { Text("Country Name (e.g. India)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                showCountryPicker = false
                                onOpenCountryExplorer(customCode, customName)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Open Explorer")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    if (showMyReviewsDialog) {
        AlertDialog(
            onDismissRequest = { showMyReviewsDialog = false },
            title = { Text("My Posted Reviews (${myReviews.size})", fontWeight = FontWeight.Bold) },
            text = {
                Box(modifier = Modifier.height(380.dp).fillMaxWidth()) {
                    if (myReviews.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(imageVector = Icons.Default.Star, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                            Spacer(Modifier.height(8.dp))
                            Text("You haven't posted any reviews yet.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text("Explore destinations and share your ratings and reviews!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(myReviews, key = { it.reviewId }) { rev ->
                                ExploCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(rev.destinationName.ifBlank { rev.destinationId }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(4.dp)) {
                                                    Text(rev.destinationType.ifBlank { rev.entityType }, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                                }
                                            }
                                            Row {
                                                repeat(rev.rating) {
                                                    Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFC107), modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                        if (rev.title.isNotBlank()) {
                                            Text(rev.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Text(rev.reviewText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = android.text.format.DateFormat.format("MMM dd, yyyy", rev.createdAt).toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(
                                                onClick = {
                                                    val uid = currentUser?.uid
                                                    if (uid != null) {
                                                        scope.launch {
                                                            repository.deleteReview(rev.reviewId)
                                                            repository.getUserReviews(uid).onSuccess { myReviews = it }
                                                        }
                                                    }
                                                }
                                            ) {
                                                Text("Delete", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showMyReviewsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showEmojiPicker) {
        EmojiPickerModal(
            currentEmoji = userProfile?.safeAvatarEmoji() ?: "🌍",
            onDismiss = { showEmojiPicker = false },
            onSaveEmoji = { newEmoji ->
                showEmojiPicker = false
                scope.launch {
                    repository.updateAvatarEmoji(newEmoji)
                    userProfile = userProfile?.copy(avatarEmoji = newEmoji) ?: UserProfile(avatarEmoji = newEmoji)
                }
            }
        )
    }

    if (showLogoutConfirmation) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmation = false },
            title = { Text(if (isGuest) "Exit Guest Mode" else "Logout") },
            text = { Text(if (isGuest) "Are you sure you want to return to the welcome screen?" else "Are you sure you want to log out of your account?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirmation = false
                        onLogout()
                    }
                ) {
                    Text(if (isGuest) "Exit" else "Logout", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
