package com.atlasfinance.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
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
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.ui.screens.settings.SettingsScreen
import com.atlasfinance.app.ui.screens.interview.InterviewScreen
import com.atlasfinance.app.ui.screens.observe.ObserveScreen
import com.atlasfinance.app.ui.screens.spreadsheet.SpreadsheetScreen
import kotlinx.coroutines.flow.combine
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
    data object Spreadsheet : Screen("planilha", "Minha planilha", Icons.Filled.TableChart, Icons.Outlined.TableChart)
    data object Interview : Screen("entrevista", "Meu perfil financeiro", Icons.Filled.Psychology, Icons.Outlined.Psychology)
    data object Observe : Screen("observar", "Observar meu dinheiro", Icons.Filled.Visibility, Icons.Outlined.Visibility)
}

val bottomNavItems = listOf(
    Screen.Dashboard,
    Screen.Ai,
    Screen.Transactions,
    Screen.Cards,
    Screen.Planning,
    Screen.Tools
)

/** Modo simples: só o essencial; o resto fica em "Mais". */
val simpleNavItems = listOf(
    Screen.Dashboard,
    Screen.Transactions,
    Screen.Ai,
    Screen.Tools
)

@Composable
fun AtlasNavGraph() {
    val context = LocalContext.current
    val app = remember { context.applicationContext as AtlasApplication }
    // Entrevista inicial inteligente: aparece antes da página
    // principal na primeira abertura de quem ainda não tem dados.
    // Quem já usa o Atlas não é forçado — fica em Configurações →
    // Meu perfil financeiro (e a planilha continua editável também).
    val startFlow = remember {
        combine(
            app.settingsRepository.interviewDone,
            app.settingsRepository.spreadsheetDone,
            app.financeRepository.getAllTransactions(),
            app.financeRepository.getAllBills()
        ) { interviewDone, spreadsheetDone, transactions, bills ->
            when {
                interviewDone || spreadsheetDone -> Screen.Dashboard.route
                transactions.isNotEmpty() || bills.isNotEmpty() ->
                    Screen.Dashboard.route
                else -> Screen.Interview.route
            }
        }
    }
    val startDestination by startFlow.collectAsState(initial = null)
    if (startDestination == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AtlasGreen)
        }
        return
    }

    val simpleMode by app.settingsRepository.simpleMode
        .collectAsState(initial = true)
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        containerColor = AtlasBlack,
        bottomBar = {
            if (currentDestination?.route != Screen.Spreadsheet.route &&
                currentDestination?.route != Screen.Interview.route) NavigationBar(
                containerColor = AtlasBlack,
                contentColor = AtlasGreen
            ) {
                (if (simpleMode) simpleNavItems else bottomNavItems).forEach { screen ->
                    val selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = if (selected) screen.selectedIcon else screen.unselectedIcon,
                                contentDescription = screen.title
                            )
                        },
                        label = {
                        Text(
                            when {
                                simpleMode && screen == Screen.Dashboard -> "Início"
                                simpleMode && screen == Screen.Tools -> "Mais"
                                simpleMode && screen == Screen.Transactions ->
                                    "Movimentos"
                                else -> screen.title
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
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
            startDestination = startDestination ?: Screen.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    onNavigateToReports = { navController.navigate(Screen.Reports.route) },
                    onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                    onNavigateToTools = { navController.navigate(Screen.Tools.route) },
                    onNavigateToTransactions = {
                        navController.navigate(Screen.Transactions.route)
                    },
                    onNavigateToCards = { navController.navigate(Screen.Cards.route) },
                    onNavigateToPlanning = {
                        navController.navigate(Screen.Planning.route)
                    },
                    onNavigateToInterview = {
                        navController.navigate(Screen.Interview.route)
                    },
                    onNavigateToAi = {
                        navController.navigate(Screen.Ai.route)
                    },
                    onNavigateToObserve = {
                        navController.navigate(Screen.Observe.route)
                    }
                )
            }
            composable(Screen.Ai.route) {
                AiChatScreen(
                    onOpenSettings = {
                        navController.navigate(Screen.Settings.route)
                    }
                )
            }
            composable(Screen.Transactions.route) { TransactionsScreen() }
            composable(Screen.Cards.route) { CardsScreen() }
            composable(Screen.Planning.route) { PlanningScreen() }
            composable(Screen.Tools.route) {
                ToolsScreen(
                    onOpenInterview = { navController.navigate(Screen.Interview.route) },
                    onOpenSpreadsheet = { navController.navigate(Screen.Spreadsheet.route) },
                    onOpenCards = { navController.navigate(Screen.Cards.route) },
                    onOpenPlanning = { navController.navigate(Screen.Planning.route) },
                    onOpenReports = { navController.navigate(Screen.Reports.route) },
                    onOpenObserve = { navController.navigate(Screen.Observe.route) },
                    simpleMode = simpleMode
                )
            }
            composable(Screen.Observe.route) {
                ObserveScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.Reports.route) { ReportsScreen(onBack = { navController.popBackStack() }) }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenSpreadsheet = { navController.navigate(Screen.Spreadsheet.route) },
                    onOpenInterview = { navController.navigate(Screen.Interview.route) }
                )
            }
            composable(Screen.Interview.route) {
                val isFirstRun = startDestination == Screen.Interview.route &&
                    navController.previousBackStackEntry == null
                InterviewScreen(
                    isFirstRun = isFirstRun,
                    onDone = {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.Interview.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onBack = if (isFirstRun) null else {
                        { navController.popBackStack() }
                    },
                    onOpenSettings = {
                        navController.navigate(Screen.Settings.route)
                    }
                )
            }
            composable(Screen.Spreadsheet.route) {
                val isFirstRun = startDestination == Screen.Spreadsheet.route &&
                    navController.previousBackStackEntry == null
                SpreadsheetScreen(
                    isFirstRun = isFirstRun,
                    onDone = {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.Spreadsheet.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onBack = if (isFirstRun) null else {
                        { navController.popBackStack() }
                    }
                )
            }
        }
    }
}
