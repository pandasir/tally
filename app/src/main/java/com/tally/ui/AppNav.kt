package com.tally.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tally.di.AppContainer
import com.tally.ui.accounts.AccountsScreen
import com.tally.ui.accounts.AccountsViewModel
import com.tally.ui.detail.DetailScreen
import com.tally.ui.detail.DetailViewModel
import com.tally.ui.home.HomeScreen
import com.tally.ui.home.HomeViewModel
import com.tally.ui.record.RecordScreen
import com.tally.ui.record.RecordViewModel
import com.tally.ui.settings.SettingsScreen
import com.tally.ui.settings.SettingsViewModel

object Routes {
    const val HOME = "home"
    const val DETAIL = "detail"
    const val ACCOUNTS = "accounts"
    const val SETTINGS = "settings"
    const val RECORD = "record"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "首页", Icons.Default.Home),
    Tab(Routes.DETAIL, "明细", Icons.AutoMirrored.Filled.List),
    Tab(Routes.ACCOUNTS, "账户", Icons.Default.Person),
    Tab(Routes.SETTINGS, "设置", Icons.Default.Settings),
)

@Composable
fun AppNav(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBar = tabs.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    viewModel = viewModel(factory = container.viewModelFactory),
                    onAdd = { navController.navigate(Routes.RECORD) },
                    onSeeAll = { navController.navigate(Routes.DETAIL) },
                )
            }
            composable(Routes.DETAIL) {
                val vm: DetailViewModel = viewModel(factory = container.viewModelFactory)
                DetailScreen(vm)
            }
            composable(Routes.ACCOUNTS) {
                val vm: AccountsViewModel = viewModel(factory = container.viewModelFactory)
                AccountsScreen(vm)
            }
            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = container.viewModelFactory)
                SettingsScreen(vm)
            }
            composable(Routes.RECORD) {
                val vm: RecordViewModel = viewModel(factory = container.viewModelFactory)
                RecordScreen(vm, onClose = { navController.popBackStack() })
            }
        }
    }
}
