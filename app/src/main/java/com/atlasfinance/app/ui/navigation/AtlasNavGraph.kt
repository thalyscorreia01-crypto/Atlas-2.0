package com.atlasfinance.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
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
import com.atlasfinance.app.ui.screens.ai.AiChatScreen
import com.atlasfinance.app.ui.screens.cards.CardsScreen
import com.atlasfinance.app.ui.screens.dashboard.DashboardScreen
import com.atlasfinance.app.ui.screens.planning.PlanningScreen
import com.atlasfinance.app.ui.screens.reports.ReportsScreen
import com.atlasfinance.app.ui.screens.settings.SettingsScreen
import com.atlasfinance.app.ui.screens.tools.ToolsScreen
import com.atlasfinance.app.ui.screens.transactions.TransactionsScreen
import com.atlasfinance.app.ui.theme.AtlasBlack
import com.atlasfinance.app.ui.theme.AtlasGreen
import com.atlasfinance.app.ui.theme.AtlasTextSecondary

sealed class Screen(val route: String, val title: String, val selectedIcon: ImageVector, val unselectedIcon: ImageVector) {
    data object Dashboard : Screen("dashboard", "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard)
    data object Ai : Screen("ai", "Atlas IA", Icons.Filled.Psychology, Icons.Outlined.Psychology)
    data object Transactions : Screen("transactions", "Movimentações", Icons.Filled.SwapHoriz, Icons.Outlined.SwapHoriz)
    data object Cards : Screen("cards", "Cartões", Icons.Filled.CreditCard, Icons.Outlined.CreditCard)
    data object Planning : Screen("planning", "Planejamento", Icons.Filled.Flag, Icons.Outlined.Flag)
    data object Reports : Screen("reports", "Relatórios", Icons.Filled.BarChart, Icons.Outlined.BarChart)
    data object Settings : Screen("settings", "Configurações", Icons.Filled.Settings, Icons.Outlined.Settings)
    data object Tools : Screen("tools", "Ferramentas", Icons.Filled.Build, Icons.Outlined.Build)
}

val bottomNavItems = listOf(
    Screen.Dashboard,
    Screen.Ai,
    Screen.Transactions,
    Screen.Cards,
    Screen.Planning,
    Screen.Tools
)

@Composable
fun AtlasNavGraph() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        containerColor = AtlasBlack,
        bottomBar = {
            NavigationBar(
                containerColor = AtlasBlack,
                contentColor = AtlasGreen
            ) {
                bottomNavItems.forEach { screen ->
                    val selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = if (selected) screen.selectedIcon else screen.unselectedIcon,
                                contentDescription = screen.title
                            )
                        },
                        label = { Text(screen.title, style = MaterialTheme.typography.labelSmall) },
                        selected = selected,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AtlasGreen,
                            selectedTextColor = AtlasGreen,
                            unselectedIconColor = AtlasTextSecondary,
                            unselectedTextColor = AtlasTextSecondary,
                            indicatorColor = AtlasGreen.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    onNavigateToReports = { navController.navigate(Screen.Reports.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onNavigateToTools = { navController.navigate(Screen.Tools.route) }
                )
            }
            composable(Screen.Ai.route) { AiChatScreen() }
            composable(Screen.Transactions.route) { TransactionsScreen() }
            composable(Screen.Cards.route) { CardsScreen() }
            composable(Screen.Planning.route) { PlanningScreen() }
            composable(Screen.Tools.route) { ToolsScreen() }
            composable(Screen.Reports.route) { ReportsScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Settings.route) { SettingsScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
