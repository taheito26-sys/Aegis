package com.taha.aegis.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.screens.AppDetailScreen
import com.taha.aegis.ui.screens.AppLockScreen
import com.taha.aegis.ui.screens.AppsScreen
import com.taha.aegis.ui.screens.AutoTapScreen
import com.taha.aegis.ui.screens.CallShieldScreen
import com.taha.aegis.ui.screens.DashboardScreen
import com.taha.aegis.ui.screens.DeveloperScreen
import com.taha.aegis.ui.screens.FirewallScreen
import com.taha.aegis.ui.screens.KeepOnlinePickerScreen
import com.taha.aegis.ui.screens.KeepOnlineScreen
import com.taha.aegis.ui.screens.MoreScreen
import com.taha.aegis.ui.screens.NetworkScreen
import com.taha.aegis.ui.screens.ProtectionScreen
import com.taha.aegis.ui.screens.RecorderScreen
import com.taha.aegis.ui.screens.SecurityScreen
import com.taha.aegis.ui.screens.SecureCaptureScreen
import com.taha.aegis.ui.screens.StorageScreen
import com.taha.aegis.ui.screens.ToolsScreen
import com.taha.aegis.ui.screens.VpnScreen
import com.taha.aegis.ui.theme.AegisBg
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.Surface
import com.taha.aegis.ui.theme.TextSecondary

private data class BottomDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomDestinations = listOf(
    BottomDestination("home", "Home", Icons.Rounded.Home),
    BottomDestination("security", "Scan", Icons.Rounded.Security),
    BottomDestination("apps", "Apps", Icons.Rounded.Apps),
    BottomDestination("lock", "Lock", Icons.Rounded.Lock),
    BottomDestination("tools", "Tools", Icons.Rounded.Bolt),
    BottomDestination("more", "More", Icons.Rounded.MoreHoriz)
)

@Composable
fun AegisRoot() {
    val viewModel: AegisViewModel = viewModel()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val useRail = LocalConfiguration.current.screenWidthDp >= 600

    if (useRail) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(AegisBg)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            AegisRail(navController = navController, currentRoute = currentRoute)
            Box(modifier = Modifier.weight(1f)) {
                AegisNavGraph(navController = navController, viewModel = viewModel)
            }
        }
    } else {
        val showBottomBar = bottomDestinations.any { it.route == currentRoute }
        Scaffold(
            containerColor = AegisBg,
            bottomBar = {
                if (showBottomBar) {
                    AegisBottomBar(navController = navController, currentRoute = currentRoute)
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                AegisNavGraph(navController = navController, viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun AegisNavGraph(navController: NavHostController, viewModel: AegisViewModel) {
    NavHost(
        navController = navController,
        startDestination = "home",
        modifier = Modifier.fillMaxSize()
    ) {
        composable("home") {
            DashboardScreen(
                viewModel = viewModel,
                onNavigate = { route -> navController.navigate(route) }
            )
        }
        composable("security") {
            SecurityScreen(viewModel = viewModel)
        }
        composable("apps") {
            AppsScreen(
                viewModel = viewModel,
                onOpenApp = { packageName ->
                    navController.navigate("app/$packageName")
                }
            )
        }
        appDetailRoute(navController, viewModel)
        composable("lock") {
            AppLockScreen(viewModel = viewModel)
        }
        composable("tools") {
            ToolsScreen(onNavigate = { route -> navController.navigate(route) })
        }
        composable("recorder") {
            RecorderScreen(onBack = { navController.popBackStack() })
        }
        composable("autotap") {
            AutoTapScreen(onBack = { navController.popBackStack() })
        }
        composable("secure") {
            SecureCaptureScreen(onBack = { navController.popBackStack() })
        }
        composable("calls") {
            CallShieldScreen(onBack = { navController.popBackStack() })
        }
        composable("vpn") {
            VpnScreen(onBack = { navController.popBackStack() })
        }
        composable("developer") {
            DeveloperScreen(onBack = { navController.popBackStack() })
        }
        composable("keeponline") {
            KeepOnlineScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onAddApp = { navController.navigate("keeponline/picker") }
            )
        }
        composable("keeponline/picker") {
            KeepOnlinePickerScreen(onBack = { navController.popBackStack() })
        }
        composable("more") {
            MoreScreen(
                viewModel = viewModel,
                onNavigate = { route -> navController.navigate(route) }
            )
        }
        composable("network") {
            NetworkScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable("storage") {
            StorageScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable("protection") {
            ProtectionScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onNavigate = { route -> navController.navigate(route) }
            )
        }
        composable("firewall") {
            FirewallScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}

private fun NavGraphBuilder.appDetailRoute(
    navController: NavController,
    viewModel: AegisViewModel
) {
    composable(
        route = "app/{packageName}",
        arguments = listOf(navArgument("packageName") { type = NavType.StringType })
    ) { entry ->
        AppDetailScreen(
            viewModel = viewModel,
            packageName = entry.arguments?.getString("packageName").orEmpty(),
            onBack = { navController.popBackStack() }
        )
    }
}

@Composable
private fun AegisBottomBar(navController: NavController, currentRoute: String?) {
    NavigationBar(
        containerColor = Surface,
        tonalElevation = 0.dp
    ) {
        bottomDestinations.forEach { destination ->
            NavigationBarItem(
                selected = currentRoute == destination.route,
                onClick = {
                    if (currentRoute != destination.route) {
                        navController.navigate(destination.route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    Icon(
                        destination.icon,
                        contentDescription = destination.label
                    )
                },
                label = { Text(destination.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Mint,
                    selectedTextColor = Mint,
                    indicatorColor = Mint.copy(alpha = 0.12f),
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                )
            )
        }
    }
}

@Composable
private fun AegisRail(navController: NavController, currentRoute: String?) {
    NavigationRail(
        containerColor = Surface,
        modifier = Modifier.fillMaxHeight()
    ) {
        bottomDestinations.forEach { destination ->
            NavigationRailItem(
                selected = currentRoute == destination.route,
                onClick = {
                    if (currentRoute != destination.route) {
                        navController.navigate(destination.route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    Icon(
                        destination.icon,
                        contentDescription = destination.label
                    )
                },
                label = { Text(destination.label) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = Mint,
                    selectedTextColor = Mint,
                    indicatorColor = Mint.copy(alpha = 0.12f),
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                )
            )
        }
    }
}
