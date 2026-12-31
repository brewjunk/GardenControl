package nz.brewjunk.gardencontrol.ui.navigation

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import nz.brewjunk.gardencontrol.di.AppContainer
import nz.brewjunk.gardencontrol.ui.components.BotanicalEmptyState
import nz.brewjunk.gardencontrol.ui.components.BotanicalIllustration
import nz.brewjunk.gardencontrol.ui.components.DockNavItem
import nz.brewjunk.gardencontrol.ui.components.FloatingBottomDock
import nz.brewjunk.gardencontrol.ui.map.MapScreen
import nz.brewjunk.gardencontrol.ui.plant.AddPlantFlowScreen
import nz.brewjunk.gardencontrol.ui.schedule.ScheduleScreen
import nz.brewjunk.gardencontrol.ui.shed.ShedScreen
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme

sealed interface GardenRoute {
    @Serializable
    data object Map : GardenRoute

    @Serializable
    data object Schedule : GardenRoute

    @Serializable
    data object Shed : GardenRoute

    @Serializable
    data class AddPlant(val propertyId: Long) : GardenRoute
}

private data class TopLevelTab(
    val route: GardenRoute,
    val dockItem: DockNavItem,
)

private val TopLevelTabs = listOf(
    TopLevelTab(
        route = GardenRoute.Map,
        dockItem = DockNavItem(
            id = "map",
            label = "Map",
            selectedIcon = Icons.Rounded.Map,
            unselectedIcon = Icons.Outlined.Map,
        ),
    ),
    TopLevelTab(
        route = GardenRoute.Schedule,
        dockItem = DockNavItem(
            id = "schedule",
            label = "Schedule",
            selectedIcon = Icons.Rounded.CalendarMonth,
            unselectedIcon = Icons.Outlined.CalendarMonth,
        ),
    ),
    TopLevelTab(
        route = GardenRoute.Shed,
        dockItem = DockNavItem(
            id = "shed",
            label = "Shed",
            selectedIcon = Icons.Rounded.Inventory2,
            unselectedIcon = Icons.Outlined.Inventory2,
        ),
    ),
)

@Composable
fun GardenAppShell(
    appContainer: AppContainer? = null,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val selectedIndex = TopLevelTabs.indexOfFirst { tab ->
        currentDestination?.hasRoute(tab.route::class) == true
    }
    val showBottomDock = selectedIndex >= 0

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = GardenRoute.Map,
                modifier = Modifier.fillMaxSize(),
            ) {
                composable<GardenRoute.Map> {
                    if (appContainer != null) {
                        MapScreen(
                            appContainer = appContainer,
                            onAddPlantClick = { propertyId ->
                                navController.navigate(GardenRoute.AddPlant(propertyId))
                            },
                        )
                    } else {
                        PlaceholderScreen(
                            title = "Garden Map",
                            subtitle = "Switch properties, fetch satellite imagery, and place plants on your illustrated garden map.",
                            illustration = BotanicalIllustration.TERRACOTTA_POT,
                        )
                    }
                }
                composable<GardenRoute.Schedule> {
                    if (appContainer != null) {
                        ScheduleScreen(appContainer = appContainer)
                    } else {
                        PlaceholderScreen(
                            title = "Seasonal Schedule",
                            subtitle = "Track pruning, feeding, and seasonal reminders across all your properties.",
                            illustration = BotanicalIllustration.BOTANICAL_SPRIG,
                        )
                    }
                }
                composable<GardenRoute.Shed> {
                    if (appContainer != null) {
                        ShedScreen(appContainer = appContainer)
                    } else {
                        PlaceholderScreen(
                            title = "Shed Inventory",
                            subtitle = "Keep track of fertilizers, sprays, mulch, and tools you already own.",
                            illustration = BotanicalIllustration.GARDEN_TOOLS,
                        )
                    }
                }
                composable<GardenRoute.AddPlant> { entry ->
                    val route = entry.toRoute<GardenRoute.AddPlant>()
                    if (appContainer != null) {
                        AddPlantFlowScreen(
                            propertyId = route.propertyId,
                            appContainer = appContainer,
                            onClose = { navController.popBackStack() },
                            onPlantSaved = { navController.popBackStack() },
                        )
                    }
                }
            }

            if (showBottomDock) {
                FloatingBottomDock(
                    items = TopLevelTabs.map { it.dockItem },
                    selectedIndex = selectedIndex,
                    onSelectIndex = { index ->
                        val target = TopLevelTabs[index].route
                        navController.navigate(target) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaceholderScreen(
    title: String,
    subtitle: String,
    illustration: BotanicalIllustration,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        CenterAlignedTopAppBar(
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )
        BotanicalEmptyState(
            illustration = illustration,
            title = title,
            subtitle = subtitle,
            modifier = Modifier
                .weight(1f)
                .navigationBarsPadding()
                .padding(bottom = 88.dp),
        )
    }
}

@Preview(showBackground = true, name = "Light")
@Composable
private fun GardenAppShellLightPreview() {
    GardenControlTheme(darkTheme = false) {
        GardenAppShell()
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Dark",
)
@Composable
private fun GardenAppShellDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        GardenAppShell()
    }
}
