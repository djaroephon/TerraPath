package com.terrapath.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.terrapath.app.ui.gear.GearChecklistScreen
import com.terrapath.app.ui.map.MapScreen
import com.terrapath.app.ui.offlinemaps.OfflineMapsScreen
import com.terrapath.app.ui.theme.AmoledBlack
import com.terrapath.app.ui.theme.ObsidianCard
import com.terrapath.app.ui.theme.ObsidianSurface
import com.terrapath.app.ui.theme.TextMuted
import com.terrapath.app.ui.theme.TopoEmerald
import com.terrapath.app.ui.tracks.TracksScreen

private enum class TerraPathTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    MAP("map", "Peta", Icons.Default.Terrain),
    TRACKS("tracks", "Riwayat", Icons.Default.History),
    OFFLINE_MAPS("offline_maps", "Offline", Icons.Default.Map),
    GEAR("gear", "Logistik", Icons.Default.Backpack)
}

@Composable
fun TerraPathNavHost() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateToMapTab: () -> Unit = {
        navController.navigate(TerraPathTab.MAP.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = AmoledBlack,
        bottomBar = {
            NavigationBar(containerColor = ObsidianSurface) {
                TerraPathTab.entries.forEach { tab ->
                    val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = TopoEmerald,
                            selectedTextColor = TopoEmerald,
                            indicatorColor = ObsidianCard,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TerraPathTab.MAP.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(TerraPathTab.MAP.route) { MapScreen() }
            composable(TerraPathTab.TRACKS.route) {
                TracksScreen(onOpenMap = navigateToMapTab)
            }
            composable(TerraPathTab.OFFLINE_MAPS.route) {
                OfflineMapsScreen(onOpenMap = navigateToMapTab)
            }
            composable(TerraPathTab.GEAR.route) { GearChecklistScreen() }
        }
    }
}
