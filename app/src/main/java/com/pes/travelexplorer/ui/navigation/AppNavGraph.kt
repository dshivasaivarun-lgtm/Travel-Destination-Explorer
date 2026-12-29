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
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploTopBar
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
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    var signingOut by remember { mutableStateOf(false) }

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

    val nav = remember(navController) { AppNavigator(navController) }
    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route

    // Back on the first screen asks before leaving the app. Placed before the NavHost, so a
    // screen's own back handling comes first.
    val atFirstScreen = remember(entry) { nav.isFirstScreen() }
    BackHandler(enabled = atFirstScreen) { showExitConfirmation = true }

    val showBottomBar = showsBottomBar(currentRoute)

    // Asked inside the app, not on the sign-in screens.
    AskForPhoneNotifications(signedIn = notificationsState.uid != null && currentRoute != null && !isAuthRoute(currentRoute))

    // A tapped phone notification opens the screen the same row in the list would open.
    val pushLink by com.pes.travelexplorer.data.push.PushLinks.pending.collectAsState()
    LaunchedEffect(pushLink, currentRoute) {
        val link = pushLink ?: return@LaunchedEffect
        if (currentRoute == null) return@LaunchedEffect
        com.pes.travelexplorer.data.push.PushLinks.pending.value = null
        val user = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?.takeUnless { it.isAnonymous }
        // Not for another account, and not over signing in or setting up a profile.
        if (isAuthRoute(currentRoute) || user == null ||
            !com.pes.travelexplorer.data.push.opensFor(link, user.uid, user.isEmailVerified)
        ) return@LaunchedEffect
        notificationsVM.markOpened(user.uid, link.notificationId)
        nav.openFromOutside(link.route)
    }
    // The tab the open screen was reached from, so a country opened from Wishlist stays in Wishlist.
    val selectedTab = remember(entry) { nav.selectedTab() }

    val bottomNavDestinations = listOf(
        NavDestinationInfo("explore", "Explore", Icons.Default.Explore),
        NavDestinationInfo("community", "Feed", Icons.Default.DynamicFeed),
        NavDestinationInfo("wishlist", "Wishlist", Icons.Default.Favorite),
        NavDestinationInfo("trips", "Trips", Icons.Default.FlightTakeoff),
        NavDestinationInfo("journal", "Journal", Icons.Default.Book)
    )

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    bottomNavDestinations.forEach { dest ->
                        NavigationBarItem(
                            selected = dest.route == selectedTab,
                            onClick = { nav.selectTab(dest.route) },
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
                composable("welcome") { from ->
                    WelcomeScreen(
                        onNavigateLogin = { nav.open(from, "login") },
                        onNavigateRegister = { nav.open(from, "register") },
                        onContinueAsGuest = {
                            try {
                                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                            } catch (_: Exception) {}
                            nav.resetTo("explore")
                        }
                    )
                }

                composable("login") { from ->
                    val authVM: AuthViewModel = viewModel()
                    val authState by authVM.uiState.collectAsState()
                    LoginScreen(
                        onLogin = { email, pass -> authVM.login(email, pass) },
                        onNavigateRegister = { authVM.clearState(); nav.open(from, "register") },
                        onNavigateForgot = { authVM.clearState(); nav.open(from, "forgot") },
                        onContinueAsGuest = {
                            try {
                                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                            } catch (_: Exception) {}
                            nav.resetTo("explore")
                        },
                        errorMessage = (authState as? AuthUiState.Error)?.message,
                        loading = authState is AuthUiState.Loading
                    )
                    if (authState is AuthUiState.Success) {
                        val user = (authState as AuthUiState.Success).user
                        LaunchedEffect(user) {
                            authVM.clearState()
                            // Screens the guest had open are not kept for the account.
                            nav.resetTo(
                                if (user != null && !user.isEmailVerified && !user.isAnonymous) "email_verification" else "explore"
                            )
                        }
                    }
                }

                composable("register") { from ->
                    val authVM: AuthViewModel = viewModel()
                    val authState by authVM.uiState.collectAsState()
                    RegisterScreen(
                        onSendVerification = { name, email -> authVM.initiateRegistration(name, email) },
                        onBack = { nav.close(from) },
                        errorMessage = (authState as? AuthUiState.Error)?.message,
                        loading = authState is AuthUiState.Loading
                    )
                    if (authState is AuthUiState.Success) {
                        val user = (authState as AuthUiState.Success).user
                        LaunchedEffect(user) {
                            authVM.clearState()
                            // The account exists now, so Back no longer leads to the sign-in form.
                            nav.resetTo("email_verification")
                        }
                    }
                }

                composable("email_verification") {
                    val authVM: AuthViewModel = viewModel()
                    EmailVerificationScreen(
                        viewModel = authVM,
                        onVerifiedSuccess = { nav.resetTo("set_password") },
                        onLogout = { nav.resetTo("login") }
                    )
                }

                composable("set_password") {
                    val authVM: AuthViewModel = viewModel()
                    SetPasswordScreen(
                        viewModel = authVM,
                        onPasswordSetSuccess = { nav.resetTo("create_profile") }
                    )
                }

                composable("create_profile") {
                    CreateProfileScreen(
                        onProfileCreated = { nav.resetTo("explore") }
                    )
                }

                composable("forgot") { from ->
                    val authVM: AuthViewModel = viewModel()
                    val authState by authVM.uiState.collectAsState()
                    ForgotPasswordScreen(
                        onSendReset = { email -> authVM.sendPasswordReset(email) },
                        onBack = { nav.close(from) },
                        errorMessage = (authState as? AuthUiState.Error)?.message,
                        successSent = authState is AuthUiState.PasswordResetSent,
                        loading = authState is AuthUiState.Loading
                    )
                }

                composable("explore") { from ->
                    // Finish registration if it was interrupted before the profile was created.
                    LaunchedEffect(Unit) {
                        val user = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
                        if (user != null && !user.isAnonymous && user.isEmailVerified && profileCheckedFor != user.uid) {
                            when (com.pes.travelexplorer.data.repository.SocialRepository().hasOwnProfile()) {
                                true -> profileCheckedFor = user.uid
                                false -> nav.resetTo("create_profile")
                                null -> Unit
                            }
                        }
                    }
                    HomeScreen(
                        onCountryClick = { countryCode -> nav.open(from, Routes.country(countryCode)) },
                        onOpenMap = { nav.open(from, "map_global") },
                        onOpenProfile = { nav.open(from, "profile") },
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
                                onOpenRegion = { countryCode, regionId -> nav.open(from, Routes.region(countryCode, regionId)) },
                                onOpenMap = { nav.open(from, "map_global") },
                                onOpenProfile = { nav.open(from, "profile") }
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
                ) { from ->
                    RegionDetailScreen(
                        countryCode = from.arguments?.getString("countryCode").orEmpty(),
                        regionId = from.arguments?.getString("regionId").orEmpty(),
                        viewModel = viewModel(factory = factory),
                        onBack = { nav.close(from) }
                    )
                }

                composable("map_global") { from ->
                    GlobalTravelMapScreen(
                        wishlist = saved,
                        visitedList = journalEntries,
                        trips = tripList,
                        onCountryClick = { countryCode -> nav.open(from, Routes.country(countryCode)) },
                        onBack = { nav.close(from) }
                    )
                }

                composable("wishlist") { from ->
                    WishlistScreen(
                        viewModel = wishlist,
                        onCountryClick = { nav.open(from, Routes.country(it)) },
                        onPlanTrip = { nav.open(from, Routes.newTrip(it)) },
                        onOpenProfile = { nav.open(from, "profile") }
                    )
                }

                composable("trips") { from ->
                    TripsScreen(
                        viewModel = trips,
                        onAddTrip = { nav.open(from, "trip_form") },
                        onEditTrip = { nav.open(from, Routes.editTrip(it)) },
                        onOpenProfile = { nav.open(from, "profile") }
                    )
                }

                composable("journal") { from ->
                    JournalScreen(
                        viewModel = journal,
                        savedDestinations = saved,
                        onCountryClick = { countryCode -> nav.open(from, Routes.country(countryCode)) },
                        onOpenProfile = { nav.open(from, "profile") }
                    )
                }

                composable("currency_converter") { from ->
                    CurrencyConverterScreen(
                        onBack = { nav.close(from) }
                    )
                }

                composable("profile") { from ->
                    ProfileScreen(
                        visitedList = journalEntries,
                        wishlist = saved,
                        trips = tripList,
                        onOpenPost = { postId -> nav.open(from, Routes.post(postId)) },
                        onEditProfile = { nav.open(from, "edit_profile") },
                        onSignIn = { nav.open(from, "login") },
                        onLogout = {
                            // This phone stops receiving the account's notifications before it signs out.
                            if (!signingOut) {
                                signingOut = true
                                scope.launch {
                                    com.pes.travelexplorer.data.push.PushTokens.signOut(context)
                                    signingOut = false
                                    nav.resetTo("login")
                                }
                            }
                        },
                        onBack = { nav.close(from) },
                        explorationProgress = {
                            ExplorationProgressCard(
                                explorationVM,
                                journalEntries.map { it.cca3 },
                                tripList.map { it.destinationCountryCode }
                            )
                        }
                    )
                }

                composable("community") { from ->
                    CommunityScreen(
                        onOpenFindFriends = { nav.open(from, "find_friends") },
                        onOpenFriends = { nav.open(from, "friends") },
                        onOpenFriendRequests = { nav.open(from, "friend_requests") },
                        onOpenFriendsActivity = { nav.open(from, "friends_activity") },
                        onOpenPrivacySettings = { nav.open(from, "privacy_settings") },
                        unreadNotifications = notificationsState.unread,
                        onOpenNotifications = { nav.open(from, "notifications") },
                        onOpenProfile = { nav.open(from, "profile") },
                        onOpenPostDetail = { postId -> nav.open(from, Routes.post(postId)) },
                        onOpenReview = { nav.open(from, Routes.review(it)) }
                    )
                }

                composable("find_friends") { from ->
                    FindFriendsScreen(onBack = { nav.close(from) })
                }

                composable("friends") { from ->
                    FriendsScreen(
                        onBack = { nav.close(from) },
                        onOpenProfile = { uid -> nav.open(from, Routes.user(uid)) }
                    )
                }

                composable("friend_requests") { from ->
                    FriendRequestsScreen(onBack = { nav.close(from) })
                }

                composable("privacy_settings") { from ->
                    PrivacySettingsScreen(onBack = { nav.close(from) })
                }

                composable("friends_activity") { from ->
                    FriendsActivityScreen(
                        onBack = { nav.close(from) },
                        onPostClick = { postId -> nav.open(from, Routes.post(postId)) }
                    )
                }

                composable(
                    route = "user_profile/{userId}",
                    arguments = listOf(navArgument("userId") { type = NavType.StringType })
                ) { from ->
                    val userId = from.arguments?.getString("userId") ?: ""
                    UserProfileScreen(userId = userId, onBack = { nav.close(from) })
                }

                composable(
                    route = "post_detail/{postId}",
                    arguments = listOf(navArgument("postId") { type = NavType.StringType })
                ) { from ->
                    val postId = from.arguments?.getString("postId") ?: ""
                    PostDetailScreen(postId = postId, onBack = { nav.close(from) })
                }

                composable("edit_profile") { from ->
                    EditProfileScreen(
                        onBack = { nav.close(from) },
                        onOpenPrivacy = { nav.open(from, "privacy_settings") }
                    )
                }

                composable("notifications") { from ->
                    NotificationsScreen(
                        viewModel = notificationsVM,
                        onBack = { nav.close(from) },
                        onOpen = { route -> nav.open(from, route) }
                    )
                }

                composable(
                    route = "review/{reviewId}",
                    arguments = listOf(navArgument("reviewId") { type = NavType.StringType })
                ) { from ->
                    ReviewDetailScreen(
                        reviewId = from.arguments?.getString("reviewId").orEmpty(),
                        onBack = { nav.close(from) }
                    )
                }

                composable(
                    route = "country_explorer/{countryCode}/{countryName}",
                    arguments = listOf(
                        navArgument("countryCode") { type = NavType.StringType },
                        navArgument("countryName") { type = NavType.StringType }
                    )
                ) { from ->
                    val countryCode = from.arguments?.getString("countryCode") ?: "IN"
                    val countryName = from.arguments?.getString("countryName") ?: "India"
                    CountryExplorerScreen(
                        countryCode = countryCode,
                        countryName = countryName,
                        viewModel = countryExplorerVM,
                        onBackClick = { nav.close(from) },
                        onOpenRegion = { nav.open(from, Routes.region(countryCode, it)) }
                    )
                }

                composable(
                    "trip_form?tripId={tripId}&countryCode={countryCode}",
                    arguments = listOf(
                        navArgument("tripId") { type = NavType.IntType; defaultValue = -1 },
                        navArgument("countryCode") { type = NavType.StringType; defaultValue = "" }
                    )
                ) { from ->
                    TripFormRoute(
                        trips,
                        from.arguments?.getInt("tripId") ?: -1,
                        from.arguments?.getString("countryCode").orEmpty(),
                        saved,
                        // A saved trip is shown in the Trips tab.
                        onSaved = {
                            if (nav.close(from) && navController.currentDestination?.route != "trips") nav.showTab("trips")
                        },
                        onCancel = { nav.close(from) }
                    )
                }

                composable(
                    route = "country_details/{countryCode}?openReview={openReview}",
                    arguments = listOf(
                        navArgument("countryCode") { type = NavType.StringType },
                        navArgument("openReview") { type = NavType.BoolType; defaultValue = false }
                    )
                ) { from ->
                    val countryCode = from.arguments?.getString("countryCode") ?: "IND"
                    val startReview = from.arguments?.getBoolean("openReview") ?: false
                    CountryDetailScreen(
                        countryCode = countryCode,
                        isSaved = CountryCatalog.canonicalCode(countryCode) in savedCodes,
                        onToggleSaved = ::toggle,
                        onPlanTrip = { nav.open(from, Routes.newTrip(countryCode)) },
                        onOpenCurrencyConverter = { nav.open(from, "currency_converter") },
                        onBackClick = { nav.close(from) },
                        onViewStatesClick = { alpha2 -> nav.open(from, Routes.states(alpha2)) },
                        initialOpenReview = startReview,
                        onOpenReview = { nav.open(from, Routes.review(it)) }
                    )
                }

                composable(
                    route = "states/{countryCode}",
                    arguments = listOf(navArgument("countryCode") { type = NavType.StringType })
                ) { from ->
                    val countryCode = from.arguments?.getString("countryCode") ?: "IN"
                    StateScreen(
                        countryCode = countryCode,
                        onStateClick = { admin1Id, stateName -> nav.open(from, Routes.cities(countryCode, admin1Id, stateName)) },
                        onBackClick = { nav.close(from) },
                        onOpenReview = { nav.open(from, Routes.review(it)) }
                    )
                }

                composable(
                    route = "cities/{countryCode}/{admin1Id}/{stateName}",
                    arguments = listOf(
                        navArgument("countryCode") { type = NavType.StringType },
                        navArgument("admin1Id") { type = NavType.StringType },
                        navArgument("stateName") { type = NavType.StringType }
                    )
                ) { from ->
                    val countryCode = from.arguments?.getString("countryCode") ?: "IN"
                    val admin1Id = from.arguments?.getString("admin1Id") ?: ""
                    val stateName = from.arguments?.getString("stateName") ?: "State"
                    CityScreen(
                        countryCode = countryCode,
                        admin1Id = admin1Id,
                        stateName = stateName,
                        onBackClick = { nav.close(from) },
                        onTouristPlacesClick = { cityName, lat, lon -> nav.open(from, Routes.touristPlaces(cityName, lat, lon)) },
                        onOpenReview = { nav.open(from, Routes.review(it)) }
                    )
                }

                composable(
                    route = "tourist_places/{cityName}/{lat}/{lon}",
                    arguments = listOf(
                        navArgument("cityName") { type = NavType.StringType },
                        navArgument("lat") { type = NavType.StringType },
                        navArgument("lon") { type = NavType.StringType }
                    )
                ) { from ->
                    val cityName = from.arguments?.getString("cityName") ?: "City"
                    val lat = from.arguments?.getString("lat")?.toDoubleOrNull()
                    val lon = from.arguments?.getString("lon")?.toDoubleOrNull()
                    if (lat == null || lon == null || !com.pes.travelexplorer.utils.validCoordinates(lat, lon)) {
                        LocationUnavailable(cityName, onBack = { nav.close(from) })
                        return@composable
                    }
                    TouristPlacesScreen(
                        cityName = cityName,
                        latitude = lat,
                        longitude = lon,
                        onBackClick = { nav.close(from) },
                        onOpenReview = { nav.open(from, Routes.review(it)) },
                        onViewOnMapClick = { name, latitude, longitude, radius, query ->
                            nav.open(from, Routes.map(name, latitude, longitude, radius, query))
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
                ) { from ->
                    val cityName = from.arguments?.getString("cityName") ?: "City"
                    val lat = from.arguments?.getString("lat")?.toDoubleOrNull()
                    val lon = from.arguments?.getString("lon")?.toDoubleOrNull()
                    if (lat == null || lon == null || !com.pes.travelexplorer.utils.validCoordinates(lat, lon)) {
                        LocationUnavailable(cityName, onBack = { nav.close(from) })
                        return@composable
                    }
                    TravelMapScreen(
                        cityName = cityName,
                        latitude = lat,
                        longitude = lon,
                        radiusMeters = from.arguments?.getInt("radius") ?: 5000,
                        query = from.arguments?.getString("query").orEmpty(),
                        onBackClick = { nav.close(from) }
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

/** Shown instead of a place's screen when its coordinates are missing or invalid. */
@Composable
private fun LocationUnavailable(title: String, onBack: () -> Unit) {
    Scaffold(topBar = { ExploTopBar(title = title, onBack = onBack) }) { padding ->
        ExploErrorState(
            message = stringResource(R.string.location_unavailable),
            modifier = Modifier.fillMaxSize().padding(padding),
            title = "Can't open this place"
        )
    }
}
