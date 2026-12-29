package com.pes.travelexplorer.ui.navigation

import com.pes.travelexplorer.data.repository.CountryCatalog
import com.pes.travelexplorer.ui.explorer.ExplorationProgressViewModel
import com.pes.travelexplorer.ui.explorer.ExplorationProgressCard
import com.pes.travelexplorer.ui.explorer.RegionDetailScreen
import com.pes.travelexplorer.ui.explorer.CountryExplorerHome
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.Alignment
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pes.travelexplorer.R
import com.pes.travelexplorer.data.local.AppDatabase
import com.pes.travelexplorer.data.local.WishlistEntity
import com.pes.travelexplorer.data.model.Country
import com.pes.travelexplorer.ui.auth.*
import com.pes.travelexplorer.ui.cities.CityScreen
import com.pes.travelexplorer.ui.currency.CurrencyConverterScreen
import com.pes.travelexplorer.ui.details.CountryDetailScreen
import com.pes.travelexplorer.ui.explorer.CountryExplorerScreen
import com.pes.travelexplorer.ui.explorer.CountryExplorerViewModel
import com.pes.travelexplorer.ui.factory.AppViewModelFactory
import com.pes.travelexplorer.ui.home.HomeScreen
import com.pes.travelexplorer.ui.home.detailsCode
import com.pes.travelexplorer.ui.journal.JournalScreen
import com.pes.travelexplorer.ui.journal.JournalViewModel
import com.pes.travelexplorer.ui.map.GlobalTravelMapScreen
import com.pes.travelexplorer.ui.map.TravelMapScreen
import com.pes.travelexplorer.ui.profile.ProfileScreen
import com.pes.travelexplorer.ui.social.*
import com.pes.travelexplorer.ui.states.StateScreen
import com.pes.travelexplorer.ui.tourist.TouristPlacesScreen
import com.pes.travelexplorer.ui.trips.*
import com.pes.travelexplorer.ui.wishlist.*
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private data class NavDestinationInfo(
    val route: String,
    val title: String,
    val icon: ImageVector,
)

@Composable
fun AppNavGraph() {
    val navController = rememberNavController()

    val context = LocalContext.current
    val database = remember { AppDatabase.getDatabase(context) }
    val factory = remember(database) { AppViewModelFactory(database) }
    val wishlist: WishlistViewModel = viewModel(factory = factory)
    val trips: TripsViewModel = viewModel(factory = factory)
    val journal: JournalViewModel = viewModel(factory = factory)
    val countryExplorerVM: CountryExplorerViewModel = viewModel(factory = factory)
    val explorationVM: ExplorationProgressViewModel = viewModel(factory = factory)
    // Created outside the NavHost so the bell and the list share it across screens.
    val notificationsVM: NotificationsViewModel = viewModel()
    val notificationsState by notificationsVM.state.collectAsState()

    val saved by wishlist.wishlist.collectAsState()
    val savedCodes = saved.map { CountryCatalog.canonicalCode(it.cca3) }.toSet()
    val tripList by trips.trips.collectAsState()
    val journalEntries by journal.entries.collectAsState()

    var showExitConfirmation by remember { mutableStateOf(false) }

    fun toggle(country: Country) {
        val code = country.detailsCode() ?: return
        if (code in savedCodes) {
            saved.filter { CountryCatalog.canonicalCode(it.cca3) == code }
                .forEach { wishlist.removeCountry(it.cca3) }
        } else {
            wishlist.addCountry(
                WishlistEntity(
                    code,
                    country.names?.common.orEmpty(),
                    country.names?.official.orEmpty(),
                    country.flag?.urlPng,
                    country.region
                )
            )
        }
    }

    fun openRegion(countryCode: String, regionId: String) {
        val encodedId = URLEncoder.encode(regionId, StandardCharsets.UTF_8.toString())
        navController.navigate("region/$countryCode/$encodedId")
    }

    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route

    if (currentRoute == "explore" || currentRoute == "login" || currentRoute == "welcome") {
        BackHandler {
            showExitConfirmation = true
        }
    }

    val authRoutes = listOf("welcome", "login", "register", "forgot", "email_verification", "set_password", "create_profile")
    val showBottomBar = currentRoute != null && currentRoute !in authRoutes &&
        !currentRoute.startsWith("trip_form") && !currentRoute.startsWith("country_explorer")

    val bottomNavDestinations = listOf(
        NavDestinationInfo("explore", "Explore", Icons.Default.Explore),
        NavDestinationInfo("community", "Feed", Icons.Default.DynamicFeed),
        NavDestinationInfo("wishlist", "Wishlist", Icons.Default.Favorite),
        NavDestinationInfo("trips", "Trips", Icons.Default.FlightTakeoff),
        NavDestinationInfo("journal", "Journal", Icons.Default.Book)
    )

    val communityRoutes = listOf(
        "find_friends", "friends", "friend_requests", "friends_activity", "privacy_settings",
        "notifications", "review/{reviewId}", "post_detail/{postId}", "user_profile/{userId}"
    )
    val exploreRoutes = listOf("country_details", "states", "cities", "region", "tourist_places", "map", "currency_converter")

    val openReview = { reviewId: String ->
        navController.navigate("review/" + URLEncoder.encode(reviewId, StandardCharsets.UTF_8.toString()).replace("+", "%20"))
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    bottomNavDestinations.forEach { dest ->
                        // Child screens keep their parent tab highlighted.
                        val isSelected = currentRoute == dest.route ||
                            (dest.route == "community" && currentRoute in communityRoutes) ||
                            (dest.route == "explore" && exploreRoutes.any { currentRoute?.startsWith(it) == true })
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(imageVector = dest.icon, contentDescription = null) },
                            label = {
                                Text(
                                    text = dest.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { rootPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) rootPadding.calculateBottomPadding() else 0.dp)
                .consumeWindowInsets(PaddingValues(bottom = if (showBottomBar) rootPadding.calculateBottomPadding() else 0.dp))
        ) {
            val wishlistError by wishlist.error.collectAsState()
            val tripError by trips.error.collectAsState()
            val error = wishlistError ?: tripError

            if (error != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.storage_error),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    TextButton(onClick = { wishlist.clearError(); trips.clearError() }) {
                        Text(stringResource(R.string.dismiss))
                    }
                }
            }

            // Firebase keeps the account between launches, so only signed-out users start at login.
            // Read once: the start destination must not change while the app is running.
            val startRoute = remember {
                val user = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
                when {
                    user == null || user.isAnonymous -> "login"
                    !user.isEmailVerified -> "email_verification"
                    else -> "explore"
                }
            }

            // Account already confirmed to have a profile, so Explore checks once per account.
            var profileCheckedFor by remember { mutableStateOf<String?>(null) }

            NavHost(
                navController = navController,
                startDestination = startRoute
            ) {
                composable("welcome") {
                    WelcomeScreen(
                        onNavigateLogin = { navController.navigate("login") },
                        onNavigateRegister = { navController.navigate("register") },
                        onContinueAsGuest = {
                            try {
                                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                            } catch (_: Exception) {}
                            navController.navigate("explore") {
                                popUpTo("welcome") { inclusive = true }
                            }
                        }
                    )
                }

                composable("login") {
                    val authVM: AuthViewModel = viewModel()
                    val authState by authVM.uiState.collectAsState()
                    LoginScreen(
                        onLogin = { email, pass -> authVM.login(email, pass) },
                        onNavigateRegister = { authVM.clearState(); navController.navigate("register") },
                        onNavigateForgot = { authVM.clearState(); navController.navigate("forgot") },
                        onContinueAsGuest = {
                            try {
                                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                            } catch (_: Exception) {}
                            navController.navigate("explore") {
                                popUpTo("login") { inclusive = true }
                            }
                        },
                        errorMessage = (authState as? AuthUiState.Error)?.message,
                        loading = authState is AuthUiState.Loading
                    )
                    if (authState is AuthUiState.Success) {
                        val user = (authState as AuthUiState.Success).user
                        LaunchedEffect(user) {
                            authVM.clearState()
                            if (user != null && !user.isEmailVerified && !user.isAnonymous) {
                                navController.navigate("email_verification") {
                                    popUpTo("login") { inclusive = true }
                                }
                            } else {
                                navController.navigate("explore") {
                                    popUpTo("login") { inclusive = true }
                                }
                            }
                        }
                    }
                }

                composable("register") {
                    val authVM: AuthViewModel = viewModel()
                    val authState by authVM.uiState.collectAsState()
                    RegisterScreen(
                        onSendVerification = { name, email -> authVM.initiateRegistration(name, email) },
                        onBack = { navController.popBackStack() },
                        errorMessage = (authState as? AuthUiState.Error)?.message,
                        loading = authState is AuthUiState.Loading
                    )
                    if (authState is AuthUiState.Success) {
                        val user = (authState as AuthUiState.Success).user
                        LaunchedEffect(user) {
                            authVM.clearState()
                            navController.navigate("email_verification") {
                                popUpTo("register") { inclusive = true }
                            }
                        }
                    }
                }

                composable("email_verification") {
                    val authVM: AuthViewModel = viewModel()
                    EmailVerificationScreen(
                        viewModel = authVM,
                        onVerifiedSuccess = {
                            navController.navigate("set_password") {
                                popUpTo("email_verification") { inclusive = true }
                            }
                        },
                        onLogout = {
                            navController.navigate("login") {
                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                            }
                        }
                    )
                }

                composable("set_password") {
                    val authVM: AuthViewModel = viewModel()
                    SetPasswordScreen(
                        viewModel = authVM,
                        onPasswordSetSuccess = {
                            navController.navigate("create_profile") {
                                popUpTo("set_password") { inclusive = true }
                            }
                        }
                    )
                }

                composable("create_profile") {
                    CreateProfileScreen(
                        onProfileCreated = {
                            navController.navigate("explore") {
                                popUpTo("create_profile") { inclusive = true }
                            }
                        }
                    )
                }

                composable("forgot") {
                    val authVM: AuthViewModel = viewModel()
                    val authState by authVM.uiState.collectAsState()
                    ForgotPasswordScreen(
                        onSendReset = { email -> authVM.sendPasswordReset(email) },
                        onBack = { navController.popBackStack() },
                        errorMessage = (authState as? AuthUiState.Error)?.message,
                        successSent = authState is AuthUiState.PasswordResetSent,
                        loading = authState is AuthUiState.Loading
                    )
                }

                composable("explore") {
                    // Finish registration if it was interrupted before the profile was created.
                    LaunchedEffect(Unit) {
                        val user = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
                        if (user != null && !user.isAnonymous && user.isEmailVerified && profileCheckedFor != user.uid) {
                            when (com.pes.travelexplorer.data.repository.SocialRepository().hasOwnProfile()) {
                                true -> profileCheckedFor = user.uid
                                false -> navController.navigate("create_profile") {
                                    popUpTo("explore") { inclusive = true }
                                }
                                null -> Unit
                            }
                        }
                    }
                    HomeScreen(
                        onCountryClick = { countryCode -> navController.navigate("country_details/$countryCode") },
                        onOpenMap = { navController.navigate("map_global") },
                        onOpenProfile = { navController.navigate("profile") },
                        savedCodes = savedCodes,
                        onToggleSaved = ::toggle,
                        countryExplorer = { countriesState, onRetry, modeSwitcher ->
                            CountryExplorerHome(
                                countriesState = countriesState,
                                onRetryCountries = onRetry,
                                modeSwitcher = modeSwitcher,
                                explorerViewModel = countryExplorerVM,
                                progressViewModel = explorationVM,
                                journalCodes = journalEntries.map { it.cca3 },
                                tripCodes = tripList.map { it.destinationCountryCode },
                                onOpenRegion = ::openRegion,
                                onOpenMap = { navController.navigate("map_global") },
                                onOpenProfile = { navController.navigate("profile") }
                            )
                        }
                    )
                }

                composable(
                    route = "region/{countryCode}/{regionId}",
                    arguments = listOf(
                        navArgument("countryCode") { type = NavType.StringType },
                        navArgument("regionId") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    RegionDetailScreen(
                        countryCode = backStackEntry.arguments?.getString("countryCode").orEmpty(),
                        regionId = backStackEntry.arguments?.getString("regionId").orEmpty(),
                        viewModel = viewModel(factory = factory),
                        onBack = { navController.popBackStack() }
                    )
                }

                composable("map_global") {
                    GlobalTravelMapScreen(
                        wishlist = saved,
                        visitedList = journalEntries,
                        trips = tripList,
                        onCountryClick = { countryCode -> navController.navigate("country_details/$countryCode") },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable("wishlist") {
                    WishlistScreen(
                        viewModel = wishlist,
                        onCountryClick = { navController.navigate("country_details/$it") },
                        onPlanTrip = { navController.navigate("trip_form?countryCode=$it") },
                        onOpenProfile = { navController.navigate("profile") }
                    )
                }

                composable("trips") {
                    TripsScreen(
                        viewModel = trips,
                        onAddTrip = { navController.navigate("trip_form") },
                        onEditTrip = { navController.navigate("trip_form?tripId=$it") },
                        onOpenProfile = { navController.navigate("profile") }
                    )
                }

                composable("journal") {
                    JournalScreen(
                        viewModel = journal,
                        savedDestinations = saved,
                        onCountryClick = { countryCode -> navController.navigate("country_details/$countryCode") },
                        onOpenProfile = { navController.navigate("profile") }
                    )
                }

                composable("currency_converter") {
                    CurrencyConverterScreen(
                        onBack = { navController.popBackStack() }
                    )
                }

                composable("profile") {
                    ProfileScreen(
                        visitedList = journalEntries,
                        wishlist = saved,
                        trips = tripList,
                        onOpenPost = { postId -> navController.navigate("post_detail/$postId") },
                        onEditProfile = { navController.navigate("edit_profile") },
                        onSignIn = { navController.navigate("login") },
                        onLogout = {
                            try {
                                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                            } catch (_: Exception) {}
                            navController.navigate("login") {
                                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() },
                        explorationProgress = {
                            ExplorationProgressCard(
                                explorationVM,
                                journalEntries.map { it.cca3 },
                                tripList.map { it.destinationCountryCode }
                            )
                        }
                    )
                }

                composable("community") {
                    CommunityScreen(
                        onOpenFindFriends = { navController.navigate("find_friends") },
                        onOpenFriends = { navController.navigate("friends") },
                        onOpenFriendRequests = { navController.navigate("friend_requests") },
                        onOpenFriendsActivity = { navController.navigate("friends_activity") },
                        onOpenPrivacySettings = { navController.navigate("privacy_settings") },
                        unreadNotifications = notificationsState.unread,
                        onOpenNotifications = { navController.navigate("notifications") },
                        onOpenProfile = { navController.navigate("profile") },
                        onOpenPostDetail = { postId -> navController.navigate("post_detail/$postId") },
                        onOpenReview = openReview
                    )
                }

                composable("find_friends") {
                    FindFriendsScreen(onBack = { navController.popBackStack() })
                }

                composable("friends") {
                    FriendsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenProfile = { uid -> navController.navigate("user_profile/$uid") }
                    )
                }

                composable("friend_requests") {
                    FriendRequestsScreen(onBack = { navController.popBackStack() })
                }

                composable("privacy_settings") {
                    PrivacySettingsScreen(onBack = { navController.popBackStack() })
                }

                composable("friends_activity") {
                    FriendsActivityScreen(
                        onBack = { navController.popBackStack() },
                        onPostClick = { postId -> navController.navigate("post_detail/$postId") }
                    )
                }

                composable(
                    route = "user_profile/{userId}",
                    arguments = listOf(navArgument("userId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val userId = backStackEntry.arguments?.getString("userId") ?: ""
                    UserProfileScreen(userId = userId, onBack = { navController.popBackStack() })
                }

                composable(
                    route = "post_detail/{postId}",
                    arguments = listOf(navArgument("postId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val postId = backStackEntry.arguments?.getString("postId") ?: ""
                    PostDetailScreen(postId = postId, onBack = { navController.popBackStack() })
                }

                composable("edit_profile") {
                    EditProfileScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPrivacy = { navController.navigate("privacy_settings") }
                    )
                }

                composable("notifications") {
                    NotificationsScreen(
                        viewModel = notificationsVM,
                        onBack = { navController.popBackStack() },
                        onOpen = { route -> navController.navigate(route) }
                    )
                }

                composable(
                    route = "review/{reviewId}",
                    arguments = listOf(navArgument("reviewId") { type = NavType.StringType })
                ) { backStackEntry ->
                    ReviewDetailScreen(
                        reviewId = backStackEntry.arguments?.getString("reviewId").orEmpty(),
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = "country_explorer/{countryCode}/{countryName}",
                    arguments = listOf(
                        navArgument("countryCode") { type = NavType.StringType },
                        navArgument("countryName") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val countryCode = backStackEntry.arguments?.getString("countryCode") ?: "IN"
                    val encodedName = backStackEntry.arguments?.getString("countryName") ?: "India"
                    val countryName = URLDecoder.decode(encodedName, StandardCharsets.UTF_8.toString())
                    CountryExplorerScreen(
                        countryCode = countryCode,
                        countryName = countryName,
                        viewModel = countryExplorerVM,
                        onBackClick = { navController.popBackStack() },
                        onOpenRegion = { openRegion(countryCode, it) }
                    )
                }

                composable(
                    "trip_form?tripId={tripId}&countryCode={countryCode}",
                    arguments = listOf(
                        navArgument("tripId") { type = NavType.IntType; defaultValue = -1 },
                        navArgument("countryCode") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { formEntry ->
                    TripFormRoute(
                        trips,
                        formEntry.arguments?.getInt("tripId") ?: -1,
                        formEntry.arguments?.getString("countryCode").orEmpty(),
                        saved,
                        onSaved = {
                            navController.popBackStack()
                            navController.navigate("trips") { launchSingleTop = true }
                        },
                        onCancel = { navController.popBackStack() }
                    )
                }

                composable(
                    route = "country_details/{countryCode}?openReview={openReview}",
                    arguments = listOf(
                        navArgument("countryCode") { type = NavType.StringType },
                        navArgument("openReview") { type = NavType.BoolType; defaultValue = false }
                    )
                ) { backStackEntry ->
                    val countryCode = backStackEntry.arguments?.getString("countryCode") ?: "IND"
                    val startReview = backStackEntry.arguments?.getBoolean("openReview") ?: false
                    CountryDetailScreen(
                        countryCode = countryCode,
                        isSaved = CountryCatalog.canonicalCode(countryCode) in savedCodes,
                        onToggleSaved = ::toggle,
                        onPlanTrip = { navController.navigate("trip_form?countryCode=$countryCode") },
                        onOpenCurrencyConverter = { navController.navigate("currency_converter") },
                        onBackClick = { navController.popBackStack() },
                        onViewStatesClick = { alpha2 ->
                            navController.navigate("states/$alpha2")
                        },
                        initialOpenReview = startReview,
                        onOpenReview = openReview
                    )
                }

                composable(
                    route = "states/{countryCode}",
                    arguments = listOf(navArgument("countryCode") { type = NavType.StringType })
                ) { backStackEntry ->
                    val countryCode = backStackEntry.arguments?.getString("countryCode") ?: "IN"
                    StateScreen(
                        countryCode = countryCode,
                        onStateClick = { admin1Id, stateName ->
                            val encodedName = URLEncoder.encode(stateName, StandardCharsets.UTF_8.toString())
                            navController.navigate("cities/$countryCode/$admin1Id/$encodedName")
                        },
                        onBackClick = { navController.popBackStack() },
                        onOpenReview = openReview
                    )
                }

                composable(
                    route = "cities/{countryCode}/{admin1Id}/{stateName}",
                    arguments = listOf(
                        navArgument("countryCode") { type = NavType.StringType },
                        navArgument("admin1Id") { type = NavType.StringType },
                        navArgument("stateName") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val countryCode = backStackEntry.arguments?.getString("countryCode") ?: "IN"
                    val admin1Id = backStackEntry.arguments?.getString("admin1Id") ?: ""
                    val encodedName = backStackEntry.arguments?.getString("stateName") ?: "State"
                    val stateName = URLDecoder.decode(encodedName, StandardCharsets.UTF_8.toString())
                    CityScreen(
                        countryCode = countryCode,
                        admin1Id = admin1Id,
                        stateName = stateName,
                        onBackClick = { navController.popBackStack() },
                        onTouristPlacesClick = { cityName, lat, lon ->
                            val encodedCity = URLEncoder.encode(cityName, StandardCharsets.UTF_8.toString())
                            navController.navigate("tourist_places/$encodedCity/$lat/$lon")
                        },
                        onOpenReview = openReview
                    )
                }

                composable(
                    route = "tourist_places/{cityName}/{lat}/{lon}",
                    arguments = listOf(
                        navArgument("cityName") { type = NavType.StringType },
                        navArgument("lat") { type = NavType.StringType },
                        navArgument("lon") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val encodedCity = backStackEntry.arguments?.getString("cityName") ?: "City"
                    val cityName = URLDecoder.decode(encodedCity, StandardCharsets.UTF_8.toString())
                    val lat = backStackEntry.arguments?.getString("lat")?.toDoubleOrNull()
                    val lon = backStackEntry.arguments?.getString("lon")?.toDoubleOrNull()
                    if (lat == null || lon == null || !com.pes.travelexplorer.utils.validCoordinates(lat, lon)) {
                        Text(stringResource(R.string.location_unavailable))
                        return@composable
                    }
                    TouristPlacesScreen(
                        cityName = cityName,
                        latitude = lat,
                        longitude = lon,
                        onBackClick = { navController.popBackStack() },
                        onOpenReview = openReview,
                        onViewOnMapClick = { name, latitude, longitude, radius, query ->
                            val enc = URLEncoder.encode(name, StandardCharsets.UTF_8.toString())
                            val encodedQuery = URLEncoder.encode(query, StandardCharsets.UTF_8.toString())
                            navController.navigate("map/$enc/$latitude/$longitude?radius=$radius&query=$encodedQuery")
                        }
                    )
                }

                composable(
                    route = "map/{cityName}/{lat}/{lon}?radius={radius}&query={query}",
                    arguments = listOf(
                        navArgument("cityName") { type = NavType.StringType },
                        navArgument("lat") { type = NavType.StringType },
                        navArgument("lon") { type = NavType.StringType },
                        navArgument("radius") { type = NavType.IntType; defaultValue = 5000 },
                        navArgument("query") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { backStackEntry ->
                    val encodedCity = backStackEntry.arguments?.getString("cityName") ?: "City"
                    val cityName = URLDecoder.decode(encodedCity, StandardCharsets.UTF_8.toString())
                    val lat = backStackEntry.arguments?.getString("lat")?.toDoubleOrNull()
                    val lon = backStackEntry.arguments?.getString("lon")?.toDoubleOrNull()
                    if (lat == null || lon == null || !com.pes.travelexplorer.utils.validCoordinates(lat, lon)) {
                        Text(stringResource(R.string.location_unavailable))
                        return@composable
                    }
                    TravelMapScreen(
                        cityName = cityName,
                        latitude = lat,
                        longitude = lon,
                        radiusMeters = backStackEntry.arguments?.getInt("radius") ?: 5000,
                        query = URLDecoder.decode(backStackEntry.arguments?.getString("query").orEmpty(), StandardCharsets.UTF_8.toString()),
                        onBackClick = { navController.popBackStack() }
                    )
                }
            }
        }
    }

    if (showExitConfirmation) {
        ExploConfirmDialog(
            title = "Exit App",
            message = "Are you sure you want to exit Travel Destination Explorer?",
            confirmLabel = "Exit",
            onConfirm = {
                showExitConfirmation = false
                (context as? android.app.Activity)?.finish()
            },
            onDismiss = { showExitConfirmation = false }
        )
    }
}
