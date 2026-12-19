package com.supmti.sos_application.core.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import com.supmti.sos_application.features.auth.canOpenPrivateArea
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import com.supmti.sos_application.features.contributions.ContributionsViewModelFactory
import com.supmti.sos_application.features.contributions.ProposalViewModel
import com.supmti.sos_application.features.contributions.ReportViewModel
import com.supmti.sos_application.features.contributions.ui.ProposalFormScreen
import com.supmti.sos_application.features.contributions.ui.ProposalListScreen
import com.supmti.sos_application.features.contributions.ui.ReportFormScreen
import com.supmti.sos_application.features.contributions.ui.ReportListScreen
import java.util.UUID
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.supmti.sos_application.BuildConfig
import com.supmti.sos_application.R
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.network.ApiClient
import com.supmti.sos_application.core.network.SessionState
import com.supmti.sos_application.core.ui.theme.SOSColors
import com.supmti.sos_application.core.ui.theme.SOSDimensions
import com.supmti.sos_application.features.auth.AccountAccess
import com.supmti.sos_application.features.auth.DebugAuthScreen
import com.supmti.sos_application.features.emergency.EmergencyScreen
import com.supmti.sos_application.features.favorites.FavoritesScreen
import com.supmti.sos_application.features.home.HomeScreen
import com.supmti.sos_application.features.map.MapScreen
import com.supmti.sos_application.features.profile.LogoutState
import com.supmti.sos_application.features.profile.LogoutViewModel
import com.supmti.sos_application.features.profile.ProfileScreen
import com.supmti.sos_application.features.resources.CategoryApi
import com.supmti.sos_application.features.resources.ComponentGalleryScreen
import com.supmti.sos_application.features.resources.ResourceApi
import com.supmti.sos_application.features.resources.ResourceDetailScreen
import com.supmti.sos_application.features.resources.ResourceRepository
import com.supmti.sos_application.features.resources.ResourceViewModel
import com.supmti.sos_application.features.search.SearchScreen
import com.supmti.sos_application.features.settings.ChangePasswordScreen
import com.supmti.sos_application.features.settings.DeleteAccountScreen
import com.supmti.sos_application.features.settings.Operation
import com.supmti.sos_application.features.settings.LanguageViewModel
import com.supmti.sos_application.features.settings.SecurityViewModel
import com.supmti.sos_application.features.settings.SettingsScreen

internal object ContributionRoutes {
    const val Proposals = "contributions/proposals"
    const val NewProposal = "contributions/proposals/new"
    const val Reports = "contributions/reports"
    const val NewReport = "contributions/reports/new"
}

// Callbacks for public screens, including future resource details.
internal class ContributionActions(private val nav: NavHostController) {
    fun propose() = nav.navigate(ContributionRoutes.NewProposal) { launchSingleTop = true }

    fun report(resourceId: UUID? = null, emergency: Boolean = false) {
        if (nav.currentDestination?.route == ContributionRoutes.NewReport) return
        nav.navigate(ContributionRoutes.NewReport)
        nav.currentBackStackEntry?.savedStateHandle?.set("emergency", emergency)
        nav.currentBackStackEntry?.savedStateHandle?.set("resourceId", resourceId?.toString())
    }
}

private object SOSRoutes {
    const val Home = "home"
    const val Search = "search"
    const val Emergency = "emergency"
    const val Map = "map"
    const val Favorites = "favorites"
    const val ComponentGallery = "component-gallery"
    const val NetworkDebug = "network-debug"
    const val Profile = "profile"
    const val Settings = "settings"
    const val Password = "change-password"
    const val Delete = "delete-account"
    const val ResourceDetail = "resource-detail"
}



private data class BottomDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun SOSNavigation() {
    val navController = rememberNavController()
    val contributions = remember(navController) { ContributionActions(navController) }
    val navEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navEntry?.destination?.route ?: SOSRoutes.Home

    val context = LocalContext.current
    val application = context.applicationContext as SOSApplication
    val client = application.apiClient
    val logout: LogoutViewModel = viewModel(factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LogoutViewModel() as T
    })
    val result by logout.state.collectAsState()
    val notices = remember { SnackbarHostState() }
    val session by client.sessionManager.state.collectAsState()

    val security: SecurityViewModel = viewModel(factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SecurityViewModel(client) as T
    })
    val languages: LanguageViewModel = viewModel(factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LanguageViewModel(application.languages, client) as T
    })
    val generation by client.sessionManager.generations.collectAsState()

    val resourceApi = remember { client.createService(ResourceApi::class.java) }
    val categoryApi = remember { client.createService(CategoryApi::class.java) }
    val resourceRepository = remember { ResourceRepository(resourceApi, categoryApi) }
    val resourceViewModel = remember { ResourceViewModel(resourceRepository) }

    val securityState by security.state.collectAsState()
    fun openAccount(route: String) {
        navController.navigate(route) {
            popUpTo(SOSRoutes.Home)
            launchSingleTop = true
        }
    }
    LaunchedEffect(securityState.completed) {
        val completed = securityState.completed ?: return@LaunchedEffect
        if (client.sessionManager.state.value == SessionState.Guest) {
            if (currentRoute != SOSRoutes.Emergency) {
                if (completed == Operation.Password) openAccount(SOSRoutes.Profile)
                else navController.popBackStack(SOSRoutes.Home, false)
            }
            notices.showSnackbar(context.getString(if (completed == Operation.Password)
                R.string.password_done else R.string.delete_done))
        }
        security.reset()
    }
    LaunchedEffect(result) {
        if (result == LogoutState.Idle || result == LogoutState.Pending) return@LaunchedEffect
        if (result != LogoutState.Failed && currentRoute in listOf(SOSRoutes.Profile, SOSRoutes.Settings)) {
            navController.popBackStack(SOSRoutes.Home, false)
        }
        val message = when (result) {
            LogoutState.LocalOnly -> R.string.profile_local_logout
            LogoutState.Failed -> R.string.profile_logout_failed
            else -> null
        }
        if (message != null) notices.showSnackbar(context.getString(message))
        logout.consume()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(notices) },
        containerColor = SOSColors.Background,
        bottomBar = {
            if (!currentRoute.startsWith(SOSRoutes.ResourceDetail)) {
                SOSBottomNavigation(
                    currentRoute = currentRoute,
                    onNavigate = { destination ->
                        navController.navigate(destination) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = currentRoute in listOf(SOSRoutes.Search, SOSRoutes.Map, SOSRoutes.Favorites)
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = SOSRoutes.Home,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            composable(SOSRoutes.Home) {
                HomeScreen(
                    onPropose = contributions::propose,
                    onSettings = { openAccount(SOSRoutes.Settings) },
                    onOpenProfile = { navController.navigate(SOSRoutes.Profile) { launchSingleTop = true } },
                    onSearch = { navController.navigate(SOSRoutes.Search) },
                    onEmergency = { navController.navigate(SOSRoutes.Emergency) },
                    viewModel = resourceViewModel,
                    onResourceClick = { resourceId -> navController.navigate("${SOSRoutes.ResourceDetail}/$resourceId") },
                    onOpenComponents = if (BuildConfig.DEBUG) {
                        { navController.navigate(SOSRoutes.ComponentGallery) }
                    } else {
                        null
                    },
                    onOpenNetworkDebug = if (BuildConfig.DEBUG) {
                        { navController.navigate(SOSRoutes.NetworkDebug) }
                    } else {
                        null
                    },
                )
            }
            composable(SOSRoutes.Search) {
                SearchScreen(
                    viewModel = resourceViewModel,
                    onResourceClick = { resourceId -> navController.navigate("${SOSRoutes.ResourceDetail}/$resourceId") }
                )
            }
            composable(SOSRoutes.Emergency) { EmergencyScreen(report = { contributions.report(UUID.fromString(it), true) }) }
            composable(SOSRoutes.Map) { MapScreen { id -> navController.navigate("${SOSRoutes.ResourceDetail}/$id") } }
            composable(SOSRoutes.Favorites) {
                PrivateDestination(onGuest = { navController.popBackStack(SOSRoutes.Home, false) }) {
                    FavoritesScreen(open = { id -> navController.navigate("${SOSRoutes.ResourceDetail}/$id") }, onFindHelp = { navController.navigate(SOSRoutes.Search) })
                }
            }
            composable(SOSRoutes.Profile) {
                if (result == LogoutState.Pending) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    PrivateDestination(onGuest = { navController.popBackStack(SOSRoutes.Home, false) }) { client ->
                        ProfileScreen(client, onBack = { navController.popBackStack() }, onLogout = { logout.logout(client) },
                            onSettings = { openAccount(SOSRoutes.Settings) },
                            onProposals = { navController.navigate(ContributionRoutes.Proposals) { launchSingleTop = true } },
                            onReports = { navController.navigate(ContributionRoutes.Reports) { launchSingleTop = true } })
                    }
                }
            }
            listOf(
                ContributionRoutes.Proposals, ContributionRoutes.NewProposal,
                ContributionRoutes.Reports, ContributionRoutes.NewReport,
            ).forEach { route ->
                composable(route) { entry ->
                    PrivateDestination(onGuest = { navController.popBackStack(SOSRoutes.Home, false) }) { api ->
                        if (generation != api.sessionManager.generation()) return@PrivateDestination
                        key(generation) {
                            val factory = remember(api) { ContributionsViewModelFactory(api) }
                            val back: () -> Unit = {
                                if (navController.currentBackStackEntry == entry) navController.popBackStack()
                            }
                            fun submitted(list: String) {
                                if (api.sessionManager.generation() != generation ||
                                    navController.currentBackStackEntry != entry) return
                                navController.navigate(list) {
                                    popUpTo(route) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                            when (route) {
                                ContributionRoutes.Proposals, ContributionRoutes.NewProposal -> {
                                    val model = viewModel<ProposalViewModel>(key = "proposals-$generation", factory = factory)
                                    if (route == ContributionRoutes.Proposals) {
                                        ProposalListScreen(model, onBack = back, onCreateProposal = contributions::propose)
                                    } else {
                                        ProposalFormScreen(model, onBack = back,
                                            onSubmitted = { submitted(ContributionRoutes.Proposals) })
                                    }
                                }
                                else -> {
                                    val model = viewModel<ReportViewModel>(key = "reports-$generation", factory = factory)
                                    if (route == ContributionRoutes.Reports) {
                                        ReportListScreen(model, onBack = back, onCreateReport = { contributions.report() })
                                    } else {
                                        ReportFormScreen(model, onBack = back,
                                            emergency = entry.savedStateHandle.get<Boolean>("emergency") == true,
                                            initialResourceId = entry.savedStateHandle.get<String>("resourceId"),
                                            onSubmitted = { submitted(ContributionRoutes.Reports) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
            composable(SOSRoutes.Settings) {
                if (result == LogoutState.Pending) CircularProgressIndicator()
                else SettingsScreen(languages, session.canOpenPrivateArea(), { navController.popBackStack() },
                    { openAccount(SOSRoutes.Profile) },
                    { security.reset(); navController.navigate(SOSRoutes.Password) },
                    { security.reset(); navController.navigate(SOSRoutes.Delete) },
                    { logout.logout(client) })
            }
            listOf(SOSRoutes.Password, SOSRoutes.Delete).forEach { route ->
                composable(route) {
                    if (!session.canOpenPrivateArea()) {
                        LaunchedEffect(Unit) {
                            if (navController.currentDestination?.route == route) navController.popBackStack()
                        }
                    } else key(generation) {
                        val back: () -> Unit = { navController.popBackStack() }
                        if (route == SOSRoutes.Password) ChangePasswordScreen(security, generation, back)
                        else DeleteAccountScreen(security, generation, back)
                    }
                }
            }
            composable("${SOSRoutes.ResourceDetail}/{resourceId}") { backStackEntry ->
                val resourceId = backStackEntry.arguments?.getString("resourceId") ?: ""
                ResourceDetailScreen(
                    resourceId = resourceId,
                    report = { contributions.report(UUID.fromString(resourceId)) },
                    login = { navController.navigate(SOSRoutes.Favorites) },
                    viewModel = resourceViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            if (BuildConfig.DEBUG) {
                composable(SOSRoutes.ComponentGallery) { ComponentGalleryScreen() }
                composable(SOSRoutes.NetworkDebug) {
                    DebugAuthScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

@Composable
private fun PrivateDestination(onGuest: () -> Unit, content: @Composable (ApiClient) -> Unit) {
    val client = (LocalContext.current.applicationContext as SOSApplication).apiClient
    val session by client.sessionManager.state.collectAsState()
    if (session.canOpenPrivateArea()) content(client)
    else AccountAccess(client, expired = session == SessionState.SessionExpired, onGuest = onGuest)
}

@Composable
fun SOSBottomNavigation(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val destinations = listOf(
        BottomDestination(SOSRoutes.Home, stringResource(R.string.nav_home), Icons.Outlined.Home),
        BottomDestination(SOSRoutes.Search, stringResource(R.string.nav_search), Icons.Outlined.Search),
        BottomDestination(SOSRoutes.Map, stringResource(R.string.nav_map), Icons.Outlined.Map),
        BottomDestination(SOSRoutes.Favorites, stringResource(R.string.nav_favorites), Icons.Outlined.FavoriteBorder),
    )
    Surface(
        modifier = modifier.fillMaxWidth().navigationBarsPadding(),
        color = SOSColors.White,
        border = BorderStroke(0.5.dp, SOSColors.Border),
    ) {
        Box(Modifier.fillMaxWidth().height(SOSDimensions.BottomBarTotalHeight)) {
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(SOSDimensions.BottomBarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NavigationBarItem(
                    selected = currentRoute == destinations[0].route,
                    onClick = { onNavigate(destinations[0].route) },
                    icon = { Icon(destinations[0].icon, contentDescription = null) },
                    label = { Text(destinations[0].label, maxLines = 1, softWrap = false) },
                    colors = sosNavigationItemColors(),
                    modifier = Modifier.weight(1f),
                )
                NavigationBarItem(
                    selected = currentRoute == destinations[1].route,
                    onClick = { onNavigate(destinations[1].route) },
                    icon = { Icon(destinations[1].icon, contentDescription = null) },
                    label = { Text(destinations[1].label, maxLines = 1, softWrap = false) },
                    colors = sosNavigationItemColors(),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.weight(1f))
                NavigationBarItem(
                    selected = currentRoute == destinations[2].route,
                    onClick = { onNavigate(destinations[2].route) },
                    icon = { Icon(destinations[2].icon, contentDescription = null) },
                    label = { Text(destinations[2].label, maxLines = 1, softWrap = false) },
                    colors = sosNavigationItemColors(),
                    modifier = Modifier.weight(1f),
                )
                NavigationBarItem(
                    selected = currentRoute == destinations[3].route,
                    onClick = { onNavigate(destinations[3].route) },
                    icon = { Icon(destinations[3].icon, contentDescription = null) },
                    label = { Text(destinations[3].label, maxLines = 1, softWrap = false) },
                    colors = sosNavigationItemColors(),
                    modifier = Modifier.weight(1f),
                )
            }
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Box(
                    modifier = Modifier.size(SOSDimensions.EmergencyButton + 8.dp).background(SOSColors.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    FloatingActionButton(
                        onClick = { onNavigate(SOSRoutes.Emergency) },
                        modifier = Modifier.size(SOSDimensions.EmergencyButton),
                        shape = CircleShape,
                        containerColor = SOSColors.Emergency,
                        contentColor = Color.White,
                    ) {
                        Icon(Icons.Outlined.PhoneInTalk, contentDescription = stringResource(R.string.sos_label), modifier = Modifier.size(28.dp))
                    }
                }
                Text("SOS", color = SOSColors.Emergency, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun sosNavigationItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = SOSColors.Primary,
    selectedTextColor = SOSColors.Primary,
    unselectedIconColor = SOSColors.TextSecondary,
    unselectedTextColor = SOSColors.TextSecondary,
    indicatorColor = Color.Transparent,
)
