package com.personalfinance.placeholder.presentation.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.personalfinance.placeholder.R
import com.personalfinance.placeholder.presentation.categories.CategoriesAndRulesScreen
import com.personalfinance.placeholder.presentation.notifications.NotificationCenterScreen
import com.personalfinance.placeholder.presentation.screens.AccountsScreen
import com.personalfinance.placeholder.presentation.screens.AnalyticsScreen
import com.personalfinance.placeholder.presentation.screens.HomeScreen
import com.personalfinance.placeholder.presentation.screens.PlannerScreen
import com.personalfinance.placeholder.presentation.screens.SettingsScreen
import com.personalfinance.placeholder.presentation.screens.TransactionsScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceAppScaffold(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val isSecondaryRoute = currentRoute == AppDestination.Settings.route ||
        currentRoute == AppDestination.NotificationCenter.route ||
        currentRoute == AppDestination.CategoriesAndRules.route

    val topBarTitle = when (currentRoute) {
        AppDestination.Home.route -> stringResource(R.string.nav_home)
        AppDestination.Transactions.route -> stringResource(R.string.nav_transactions)
        AppDestination.Analytics.route -> stringResource(R.string.nav_analytics)
        AppDestination.Accounts.route -> stringResource(R.string.nav_accounts)
        AppDestination.Planner.route -> stringResource(R.string.nav_planner)
        AppDestination.Settings.route -> stringResource(R.string.nav_settings)
        AppDestination.NotificationCenter.route -> stringResource(R.string.nav_notification_center)
        AppDestination.CategoriesAndRules.route -> stringResource(R.string.nav_categories_rules)
        else -> stringResource(R.string.app_name)
    }

    val navigateToTopLevel: (AppDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = topBarTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (isSecondaryRoute) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back)
                            )
                        }
                    }
                },
                actions = {
                    if (!isSecondaryRoute) {
                        IconButton(onClick = {
                            navController.navigate(AppDestination.Settings.route) {
                                launchSingleTop = true
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.cd_settings)
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!isSecondaryRoute) {
                NavigationBar {
                    topLevelDestinations.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == item.destination.route
                        } == true
                        val label = stringResource(item.labelRes)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTopLevel(item.destination) },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = label
                                )
                            },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppDestination.Home.route) {
                HomeScreen(
                    onOpenTransactions = { navigateToTopLevel(AppDestination.Transactions) },
                    onOpenAnalytics = { navigateToTopLevel(AppDestination.Analytics) },
                    onOpenAccounts = { navigateToTopLevel(AppDestination.Accounts) },
                    onOpenNotificationCenter = {
                        navController.navigate(AppDestination.NotificationCenter.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.Transactions.route) {
                TransactionsScreen()
            }
            composable(AppDestination.Analytics.route) {
                AnalyticsScreen()
            }
            composable(AppDestination.Accounts.route) {
                AccountsScreen()
            }
            composable(AppDestination.Planner.route) {
                PlannerScreen()
            }
            composable(AppDestination.Settings.route) {
                SettingsScreen(
                    onOpenNotificationCenter = {
                        navController.navigate(AppDestination.NotificationCenter.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenCategoriesAndRules = {
                        navController.navigate(AppDestination.CategoriesAndRules.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.NotificationCenter.route) {
                NotificationCenterScreen()
            }
            composable(AppDestination.CategoriesAndRules.route) {
                CategoriesAndRulesScreen()
            }
        }
    }
}

