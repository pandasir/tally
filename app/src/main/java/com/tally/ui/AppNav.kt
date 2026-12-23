package com.tally.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tally.data.db.TxnKind
import com.tally.di.AppContainer
import com.tally.ui.accounts.AccountEditScreen
import com.tally.ui.accounts.AccountEditViewModel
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
import zed.rainxch.rikkaui.components.ui.icon.Icon
import zed.rainxch.rikkaui.components.ui.navigationbar.NavigationBar
import zed.rainxch.rikkaui.components.ui.navigationbar.NavigationBarItem
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

object Routes {
    const val HOME = "home"
    const val DETAIL = "detail"
    const val ACCOUNTS = "accounts"
    const val SETTINGS = "settings"
    const val RECORD_ROUTE = "record?kind={kind}"

    fun record(kind: TxnKind = TxnKind.EXPENSE): String = "record?kind=${kind.name}"

    const val ACCOUNT_EDIT_ROUTE = "account_edit?accountId={accountId}"

    fun accountEdit(accountId: Long = 0L): String = "account_edit?accountId=$accountId"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "首页", Icons.Default.Home),
    Tab(Routes.DETAIL, "明细", Icons.AutoMirrored.Filled.List),
    Tab(Routes.ACCOUNTS, "账户", Icons.Default.AccountBalanceWallet),
    Tab(Routes.SETTINGS, "设置", Icons.Default.Settings),
)

@Composable
fun AppNav(
    container: AppContainer,
    shortcutKind: kotlinx.coroutines.flow.StateFlow<TxnKind?>? = null,
    onShortcutHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBar = tabs.any { it.route == currentRoute }
    val colors = RikkaTheme.colors

    // 桌面图标快捷方式：带类型直接进入记账页
    val fallbackShortcut = remember { kotlinx.coroutines.flow.MutableStateFlow<TxnKind?>(null) }
    val pendingShortcut by (shortcutKind ?: fallbackShortcut).collectAsState()
    LaunchedEffect(pendingShortcut) {
        val kind = pendingShortcut
        if (kind != null) {
            navController.navigate(Routes.record(kind))
            onShortcutHandled()
        }
    }

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            if (showBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background)
                        .navigationBarsPadding(),
                ) {
                    NavigationBar {
                        tabs.take(2).forEach { tab ->
                            TallyTabItem(
                                tab = tab,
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
                            )
                        }

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary)
                                    .clickable { navController.navigate(Routes.record()) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "记一笔",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        tabs.drop(2).forEach { tab ->
                            TallyTabItem(
                                tab = tab,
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
                            )
                        }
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
                    onAdd = { navController.navigate(Routes.record()) },
                    onSeeAll = { navController.navigate(Routes.DETAIL) },
                )
            }
            composable(Routes.DETAIL) {
                val vm: DetailViewModel = viewModel(factory = container.viewModelFactory)
                DetailScreen(vm)
            }
            composable(Routes.ACCOUNTS) {
                val vm: AccountsViewModel = viewModel(factory = container.viewModelFactory)
                AccountsScreen(
                    viewModel = vm,
                    onEdit = { navController.navigate(Routes.accountEdit(it)) },
                    onAdd = { navController.navigate(Routes.accountEdit()) },
                )
            }
            composable(
                route = Routes.ACCOUNT_EDIT_ROUTE,
                arguments = listOf(
                    navArgument("accountId") {
                        type = NavType.LongType
                        defaultValue = 0L
                    },
                ),
            ) { entry ->
                val accountId = entry.arguments?.getLong("accountId") ?: 0L
                val vm: AccountEditViewModel = viewModel(factory = container.viewModelFactory)
                AccountEditScreen(vm, accountId, onClose = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = container.viewModelFactory)
                SettingsScreen(vm)
            }
            composable(
                route = Routes.RECORD_ROUTE,
                arguments = listOf(
                    navArgument("kind") {
                        type = NavType.StringType
                        defaultValue = TxnKind.EXPENSE.name
                    },
                ),
            ) { entry ->
                val kindArg = entry.arguments?.getString("kind") ?: TxnKind.EXPENSE.name
                val vm: RecordViewModel = viewModel(factory = container.viewModelFactory)
                LaunchedEffect(kindArg) {
                    runCatching { TxnKind.valueOf(kindArg) }.getOrNull()?.let(vm::setKind)
                }
                RecordScreen(vm, onClose = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun RowScope.TallyTabItem(
    tab: Tab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val tint = if (selected) colors.onBackground else colors.onMuted
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.weight(1f),
        icon = {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = tint,
                modifier = Modifier.size(21.dp),
            )
        },
        label = {
            Text(
                text = tab.label,
                variant = TextVariant.Small,
                color = tint,
                style = TextStyle(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
            )
        },
    )
}
