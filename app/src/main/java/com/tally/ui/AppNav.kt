package com.tally.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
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
import com.tally.domain.StatsGranularity
import com.tally.domain.StatsTab
import com.tally.ui.accounts.AccountDetailScreen
import com.tally.ui.accounts.AccountDetailViewModel
import com.tally.ui.accounts.AccountEditScreen
import com.tally.ui.accounts.AccountEditViewModel
import com.tally.ui.accounts.AccountsScreen
import com.tally.ui.accounts.AccountsViewModel
import com.tally.ui.categories.CategoriesScreen
import com.tally.ui.categories.CategoriesViewModel
import com.tally.ui.components.HybridBackground
import com.tally.ui.detail.DetailFilter
import com.tally.ui.detail.DetailPeriodMode
import com.tally.ui.detail.DetailScreen
import com.tally.ui.detail.DetailViewModel
import com.tally.ui.home.HomeScreen
import com.tally.ui.importing.BillImportScreen
import com.tally.ui.importing.BillImportViewModel
import com.tally.ui.importing.ImportMappingsScreen
import com.tally.ui.importing.ImportMappingsViewModel
import com.tally.ui.record.RecordScreen
import com.tally.ui.record.RecordViewModel
import com.tally.ui.settings.RecycleBinScreen
import com.tally.ui.settings.RecycleBinViewModel
import com.tally.ui.settings.SettingsScreen
import com.tally.ui.settings.SettingsViewModel
import com.tally.ui.stats.BreakdownKind
import com.tally.ui.stats.StatsScreen
import com.tally.ui.stats.StatsViewModel
import com.tally.ui.theme.LocalTallyDark
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import zed.rainxch.rikkaui.components.ui.icon.Icon
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

object Routes {
    const val HOME = "home"
    const val DETAIL = "detail"
    const val ACCOUNTS = "accounts"
    const val SETTINGS = "settings"
    const val BILL_IMPORT = "bill_import"
    const val RECYCLE_BIN = "recycle_bin"
    const val IMPORT_MAPPINGS = "import_mappings"
    const val CATEGORIES = "categories"
    const val STATS_ROUTE = "stats?tab={tab}"

    fun stats(tab: StatsTab = StatsTab.FLOW): String = "stats?tab=${tab.name}"

    const val RECORD_ROUTE = "record?kind={kind}&txnId={txnId}&toAccountId={toAccountId}"

    fun record(
        kind: TxnKind = TxnKind.EXPENSE,
        txnId: Long = 0L,
        toAccountId: Long = 0L,
    ): String = "record?kind=${kind.name}&txnId=$txnId&toAccountId=$toAccountId"

    const val ACCOUNT_DETAIL_ROUTE = "account_detail?accountId={accountId}"

    fun accountDetail(accountId: Long): String = "account_detail?accountId=$accountId"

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

    val hazeState = rememberHazeState()
    val barBlurStyle = remember {
        HazeBlurStyle {
            blurRadius(24.dp)
        }
    }

    fun navigateTab(route: String) {
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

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

    // 统计页分类下钻到明细页的预置筛选条件
    val pendingDetailFilter = remember { kotlinx.coroutines.flow.MutableStateFlow<DetailFilter?>(null) }
    val incomingDetailFilter by pendingDetailFilter.collectAsState()

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        // 白底雾光 + 页面内容作为玻璃底栏的模糊来源
        Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
            HybridBackground()
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        viewModel = viewModel(factory = container.viewModelFactory),
                        onAdd = { navController.navigate(Routes.record()) },
                        onSeeAll = { navigateTab(Routes.DETAIL) },
                        onOpenStats = { tab -> navController.navigate(Routes.stats(tab)) },
                        onEditTxn = { txnId -> navController.navigate(Routes.record(txnId = txnId)) },
                    )
                }
                composable(Routes.DETAIL) {
                    val vm: DetailViewModel = viewModel(factory = container.viewModelFactory)
                    LaunchedEffect(incomingDetailFilter) {
                        val preset = incomingDetailFilter
                        if (preset != null) {
                            vm.applyFilter(preset)
                            pendingDetailFilter.value = null
                        }
                    }
                    DetailScreen(
                        viewModel = vm,
                        onEditTxn = { txnId -> navController.navigate(Routes.record(txnId = txnId)) },
                    )
                }
                composable(Routes.ACCOUNTS) {
                    val vm: AccountsViewModel = viewModel(factory = container.viewModelFactory)
                    AccountsScreen(
                        viewModel = vm,
                        onEdit = { navController.navigate(Routes.accountDetail(it)) },
                        onAdd = { navController.navigate(Routes.accountEdit()) },
                        onOpenNetWorthTrend = { navController.navigate(Routes.stats(StatsTab.ASSETS)) },
                        onRepay = { accountId ->
                            navController.navigate(
                                Routes.record(kind = TxnKind.TRANSFER, toAccountId = accountId),
                            )
                        },
                    )
                }
                composable(
                    route = Routes.ACCOUNT_DETAIL_ROUTE,
                    arguments = listOf(
                        navArgument("accountId") {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                    ),
                ) { entry ->
                    val accountId = entry.arguments?.getLong("accountId") ?: 0L
                    val vm: AccountDetailViewModel = viewModel(factory = container.viewModelFactory)
                    AccountDetailScreen(
                        viewModel = vm,
                        accountId = accountId,
                        onClose = { navController.popBackStack() },
                        onEditAccount = { navController.navigate(Routes.accountEdit(it)) },
                        onRepay = { targetId ->
                            navController.navigate(
                                Routes.record(kind = TxnKind.TRANSFER, toAccountId = targetId),
                            )
                        },
                        onEditTxn = { txnId -> navController.navigate(Routes.record(txnId = txnId)) },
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
                    SettingsScreen(
                        viewModel = vm,
                        onOpenBillImport = { navController.navigate(Routes.BILL_IMPORT) },
                        onOpenRecycleBin = { navController.navigate(Routes.RECYCLE_BIN) },
                        onOpenImportMappings = { navController.navigate(Routes.IMPORT_MAPPINGS) },
                        onOpenCategories = { navController.navigate(Routes.CATEGORIES) },
                    )
                }
                composable(Routes.CATEGORIES) {
                    val vm: CategoriesViewModel = viewModel(factory = container.viewModelFactory)
                    CategoriesScreen(vm, onClose = { navController.popBackStack() })
                }
                composable(Routes.RECYCLE_BIN) {
                    val vm: RecycleBinViewModel = viewModel(factory = container.viewModelFactory)
                    RecycleBinScreen(vm, onClose = { navController.popBackStack() })
                }
                composable(Routes.IMPORT_MAPPINGS) {
                    val vm: ImportMappingsViewModel = viewModel(factory = container.viewModelFactory)
                    ImportMappingsScreen(vm, onClose = { navController.popBackStack() })
                }
                composable(Routes.BILL_IMPORT) {
                    val vm: BillImportViewModel = viewModel(factory = container.viewModelFactory)
                    BillImportScreen(vm, onClose = { navController.popBackStack() })
                }
                composable(
                    route = Routes.STATS_ROUTE,
                    arguments = listOf(
                        navArgument("tab") {
                            type = NavType.StringType
                            defaultValue = StatsTab.FLOW.name
                        },
                    ),
                ) { entry ->
                    val tabArg = entry.arguments?.getString("tab") ?: StatsTab.FLOW.name
                    val vm: StatsViewModel = viewModel(factory = container.viewModelFactory)
                    LaunchedEffect(tabArg) {
                        runCatching { StatsTab.valueOf(tabArg) }.getOrNull()?.let(vm::setTab)
                    }
                    StatsScreen(
                        viewModel = vm,
                        onClose = { navController.popBackStack() },
                        onOpenCategoryDetail = { yearMonth, granularity, breakdownKind, categoryId ->
                            pendingDetailFilter.value = DetailFilter(
                                periodMode = if (granularity == StatsGranularity.MONTH) {
                                    DetailPeriodMode.MONTH
                                } else {
                                    DetailPeriodMode.YEAR
                                },
                                yearMonth = yearMonth,
                                kind = if (breakdownKind == BreakdownKind.EXPENSE) {
                                    TxnKind.EXPENSE
                                } else {
                                    TxnKind.INCOME
                                },
                                categoryId = categoryId,
                            )
                            navigateTab(Routes.DETAIL)
                        },
                    )
                }
                composable(
                    route = Routes.RECORD_ROUTE,
                    arguments = listOf(
                        navArgument("kind") {
                            type = NavType.StringType
                            defaultValue = TxnKind.EXPENSE.name
                        },
                        navArgument("txnId") {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                        navArgument("toAccountId") {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                    ),
                ) { entry ->
                    val kindArg = entry.arguments?.getString("kind") ?: TxnKind.EXPENSE.name
                    val txnId = entry.arguments?.getLong("txnId") ?: 0L
                    val toAccountId = entry.arguments?.getLong("toAccountId") ?: 0L
                    val vm: RecordViewModel = viewModel(factory = container.viewModelFactory)
                    LaunchedEffect(kindArg, txnId, toAccountId) {
                        when {
                            txnId > 0L -> vm.loadForEdit(txnId)
                            toAccountId > 0L -> vm.setTransferTarget(toAccountId)
                            else -> runCatching { TxnKind.valueOf(kindArg) }.getOrNull()?.let(vm::setKind)
                        }
                    }
                    RecordScreen(vm, onClose = { navController.popBackStack() })
                }
            }
        }

        if (showBar) {
            GlassBottomBar(
                currentRoute = currentRoute,
                hazeState = hazeState,
                blurStyle = barBlurStyle,
                onNavigate = ::navigateTab,
                onAdd = { navController.navigate(Routes.record()) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .height(72.dp),
            )
        }
    }
}

@Composable
private fun GlassBottomBar(
    currentRoute: String?,
    hazeState: HazeState,
    blurStyle: HazeBlurStyle,
    onNavigate: (String) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RikkaTheme.colors
    val dark = LocalTallyDark.current
    val shape = RoundedCornerShape(36.dp)
    val borderBrush = if (dark) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.04f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.95f),
                colors.onBackground.copy(alpha = 0.10f),
            ),
        )
    }
    val barFill = if (dark) colors.surface.copy(alpha = 0.66f) else Color.White.copy(alpha = 0.56f)

    Row(
        modifier = modifier
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.55f else 0.12f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.40f else 0.08f),
            )
            .clip(shape)
            .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle)
            .background(barFill)
            .border(1.dp, borderBrush, shape)
            .padding(horizontal = 7.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.take(2).forEach { tab ->
            GlassTabItem(
                tab = tab,
                selected = currentRoute == tab.route,
                onClick = { onNavigate(tab.route) },
            )
        }

        Box(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.16f),
                        spotColor = Color.Black.copy(alpha = if (dark) 0.35f else 0.12f),
                    )
                    .clip(CircleShape)
                    .background(colors.primary)
                    .clickable(onClick = onAdd, role = Role.Button),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "记一笔",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        tabs.drop(2).forEach { tab ->
            GlassTabItem(
                tab = tab,
                selected = currentRoute == tab.route,
                onClick = { onNavigate(tab.route) },
            )
        }
    }
}

@Composable
private fun RowScope.GlassTabItem(
    tab: Tab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onBackground else colors.onMuted,
        label = "tabContentColor",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) colors.muted.copy(alpha = 0.92f) else Color.Transparent,
        label = "tabIndicatorColor",
    )

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .background(indicatorColor)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = tab.label,
            variant = TextVariant.Small,
            color = contentColor,
            style = TextStyle(
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
        )
    }
}
