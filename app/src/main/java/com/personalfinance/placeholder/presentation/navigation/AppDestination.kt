package com.personalfinance.placeholder.presentation.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.ui.graphics.vector.ImageVector
import com.personalfinance.placeholder.R

sealed interface AppDestination {
    val route: String

    data object Home : AppDestination {
        override val route: String = "home"
    }

    data object Transactions : AppDestination {
        override val route: String = "transactions"
    }

    data object Analytics : AppDestination {
        override val route: String = "analytics"
    }

    data object Accounts : AppDestination {
        override val route: String = "accounts"
    }

    data object Planner : AppDestination {
        override val route: String = "planner"
    }

    data object Settings : AppDestination {
        override val route: String = "settings"
    }

    data object NotificationCenter : AppDestination {
        override val route: String = "notification_center"
    }

    data object CategoriesAndRules : AppDestination {
        override val route: String = "categories_rules"
    }
}

data class TopLevelDestination(
    val destination: AppDestination,
    @param:StringRes val labelRes: Int,
    val icon: ImageVector
)

val topLevelDestinations: List<TopLevelDestination> = listOf(
    TopLevelDestination(
        destination = AppDestination.Home,
        labelRes = R.string.nav_home,
        icon = Icons.Outlined.Home
    ),
    TopLevelDestination(
        destination = AppDestination.Transactions,
        labelRes = R.string.nav_transactions,
        icon = Icons.AutoMirrored.Outlined.ReceiptLong
    ),
    TopLevelDestination(
        destination = AppDestination.Analytics,
        labelRes = R.string.nav_analytics,
        icon = Icons.Outlined.BarChart
    ),
    TopLevelDestination(
        destination = AppDestination.Accounts,
        labelRes = R.string.nav_accounts,
        icon = Icons.Outlined.AccountBalanceWallet
    ),
    TopLevelDestination(
        destination = AppDestination.Planner,
        labelRes = R.string.nav_planner,
        icon = Icons.Outlined.CalendarMonth
    )
)

