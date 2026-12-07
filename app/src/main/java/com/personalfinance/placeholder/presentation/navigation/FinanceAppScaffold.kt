package com.personalfinance.placeholder.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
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
                FinanceBottomNavigationBar(
                    selectedRoute = currentRoute,
                    isRouteSelected = { targetRoute ->
                        currentDestination?.hierarchy?.any { it.route == targetRoute } == true
                    },
                    onSelectDestination = navigateToTopLevel
                )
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

@Composable
internal fun FinanceBottomNavigationBar(
    selectedRoute: String?,
    onSelectDestination: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
    isRouteSelected: (String) -> Boolean = { it == selectedRoute }
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("finance_bottom_nav"),
        color = NavigationBarDefaults.containerColor,
        tonalElevation = NavigationBarDefaults.Elevation
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .height(80.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            topLevelDestinations.forEach { item ->
                val selected = isRouteSelected(item.destination.route)
                val label = stringResource(item.labelRes)
                FinanceBottomNavItem(
                    label = label,
                    icon = item.icon,
                    selected = selected,
                    onClick = { onSelectDestination(item.destination) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FinanceBottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val labelColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab
            )
            .semantics {
                this.selected = selected
                this.contentDescription = label
            }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(
                    if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = labelColor,
            style = MaterialTheme.typography.labelMedium.copy(lineHeight = TextUnit.Unspecified),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 9.sp,
                maxFontSize = 12.sp,
                stepSize = 0.5.sp
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

