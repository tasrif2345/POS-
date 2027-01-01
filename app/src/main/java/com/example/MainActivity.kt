package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppLanguage
import com.example.core.LocalStrings
import com.example.data.BusinessSettingsEntity
import com.example.ui.AuthScreenMode
import com.example.ui.MainTab
import com.example.ui.MoreRoute
import com.example.ui.PosViewModel
import com.example.ui.screens.AccountSecurityScreen
import com.example.ui.screens.AuditLogScreen
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.CreateAccountScreen
import com.example.ui.screens.DayClosingScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InvoiceDetailDialog
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MoreMenuScreen
import com.example.ui.screens.PrinterSettingsScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.PurchasesScreen
import com.example.ui.screens.RecoveryKeyOneTimeDialog
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UsersScreen
import com.example.ui.theme.UniversalPosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UniversalPosRoot()
        }
    }
}

@Composable
private fun UniversalPosRoot(vm: PosViewModel = viewModel()) {
    val initialized by vm.initialized.collectAsStateWithLifecycle()
    val settingsState by vm.settings.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val currentSession by vm.currentSession.collectAsStateWithLifecycle()
    val authScreenMode by vm.authScreenMode.collectAsStateWithLifecycle()
    val showAuthCreateFromSession by vm.showAuthCreateFromSession.collectAsStateWithLifecycle()
    val authAttempts by vm.authAttempts.collectAsStateWithLifecycle()
    val pendingRecoveryKey by vm.pendingRecoveryKey.collectAsStateWithLifecycle()
    val users by vm.users.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val parties by vm.parties.collectAsStateWithLifecycle()
    val sales by vm.sales.collectAsStateWithLifecycle()
    val allSaleItems by vm.allSaleItems.collectAsStateWithLifecycle()
    val allSalePayments by vm.allSalePayments.collectAsStateWithLifecycle()
    val purchases by vm.purchases.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val cashSessions by vm.cashSessions.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val backupRecords by vm.backupRecords.collectAsStateWithLifecycle()

    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val moreRoute by vm.moreRoute.collectAsStateWithLifecycle()
    val cartItems by vm.cartItems.collectAsStateWithLifecycle()
    val selectedCustomerId by vm.selectedCustomerId.collectAsStateWithLifecycle()
    val wholesaleMode by vm.wholesaleMode.collectAsStateWithLifecycle()
    val billDiscountType by vm.billDiscountType.collectAsStateWithLifecycle()
    val billDiscountValue by vm.billDiscountValue.collectAsStateWithLifecycle()
    val completedInvoice by vm.completedInvoice.collectAsStateWithLifecycle()
    val liveCashSummary by vm.liveCashSummary.collectAsStateWithLifecycle()

    val effectiveSettings = settingsState ?: BusinessSettingsEntity()
    val language = AppLanguage.fromCode(effectiveSettings.languageCode)
    val snackbarHostState = remember { SnackbarHostState() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> vm.onAppBackgrounded()
                Lifecycle.Event.ON_START -> vm.onAppResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    UniversalPosTheme(themeMode = effectiveSettings.themeMode, language = language) {
        val s = LocalStrings.current

        if (!initialized) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@UniversalPosTheme
        }

        val ownerExists = users.any { it.active && it.role == "OWNER" }

        if (pendingRecoveryKey != null) {
            RecoveryKeyOneTimeDialog(
                recoveryKey = pendingRecoveryKey.orEmpty(),
                onConfirmed = { vm.dismissRecoveryKey() }
            )
        }

        // Unauthenticated flow: Login <-> Create Account (ALWAYS both accessible!)
        if (currentUser == null) {
            Scaffold(
                contentWindowInsets = WindowInsets.systemBars,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    when (authScreenMode) {
                        AuthScreenMode.CREATE_ACCOUNT -> {
                            BackHandler(enabled = ownerExists) { vm.openLoginScreen() }
                            CreateAccountScreen(
                                existingShopName = effectiveSettings.shopName,
                                ownerAlreadyExists = ownerExists,
                                isSignedInOwner = false,
                                currentLanguage = language,
                                showBackButton = ownerExists,
                                onBack = { vm.openLoginScreen() },
                                onToggleLanguage = vm::toggleLanguageQuick,
                                onGoToLogin = { vm.openLoginScreen() },
                                onCreateAccount = vm::createAccount
                            )
                        }
                        AuthScreenMode.LOGIN -> {
                            LoginScreen(
                                shopName = effectiveSettings.shopName,
                                currentLanguage = language,
                                onLoginRolePassword = vm::loginWithRoleAndPassword,
                                onResetRecovery = vm::resetOwnerWithRecoveryKey,
                                onToggleLanguage = vm::toggleLanguageQuick,
                                onGoToCreateAccount = { vm.openCreateAccountScreen(fromSignedInSession = false) }
                            )
                        }
                    }
                }
            }
            return@UniversalPosTheme
        }

        // Authenticated Owner opening Create Account directly from Account & Security
        if (showAuthCreateFromSession) {
            Scaffold(
                contentWindowInsets = WindowInsets.systemBars,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    BackHandler { vm.closeCreateAccountFromSession() }
                    CreateAccountScreen(
                        existingShopName = effectiveSettings.shopName,
                        ownerAlreadyExists = ownerExists,
                        isSignedInOwner = currentUser?.role == "OWNER",
                        currentLanguage = language,
                        showBackButton = true,
                        onBack = { vm.closeCreateAccountFromSession() },
                        onToggleLanguage = vm::toggleLanguageQuick,
                        onGoToLogin = { vm.closeCreateAccountFromSession() },
                        onCreateAccount = vm::createAccount
                    )
                }
            }
            return@UniversalPosTheme
        }

        // Back button returns to Home from non-Home tabs when not inside a More sub-route
        BackHandler(enabled = currentTab != MainTab.HOME && moreRoute == MoreRoute.MENU) {
            vm.setTab(MainTab.HOME)
        }

        val showBottomBar = !(currentTab == MainTab.MORE && moreRoute != MoreRoute.MENU)

        Scaffold(
            contentWindowInsets = WindowInsets.systemBars,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 4.dp
                    ) {
                        androidx.compose.foundation.layout.Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                val tabs = listOf(
                                    Triple(MainTab.HOME, s.tabHome, Icons.Filled.Home to Icons.Outlined.Home),
                                    Triple(MainTab.SALES, s.tabSales, Icons.Filled.PointOfSale to Icons.Outlined.PointOfSale),
                                    Triple(MainTab.PRODUCTS, s.tabProducts, Icons.Filled.Inventory2 to Icons.Outlined.Inventory2),
                                    Triple(MainTab.LEDGER, s.tabLedger, Icons.Filled.AccountBalanceWallet to Icons.Outlined.AccountBalanceWallet),
                                    Triple(MainTab.MORE, s.tabMore, Icons.Filled.MoreHoriz to Icons.Outlined.MoreHoriz)
                                )
                                tabs.forEach { (tab, label, icons) ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { vm.setTab(tab) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                maxLines = 1,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent()
                                vm.recordUserInteraction()
                            }
                        }
                    }
            ) {
                when (currentTab) {
                    MainTab.HOME -> HomeScreen(
                        vm = vm,
                        settings = effectiveSettings,
                        sales = sales,
                        expenses = expenses,
                        parties = parties,
                        products = products,
                        onNavigateTab = vm::setTab,
                        onNavigateMore = vm::openMoreRoute,
                        onOpenInvoice = vm::openSaleInvoice
                    )
                    MainTab.SALES -> SalesScreen(
                        vm = vm,
                        settings = effectiveSettings,
                        products = products,
                        categories = categories,
                        units = units,
                        parties = parties,
                        sales = sales,
                        cartItems = cartItems,
                        selectedCustomerId = selectedCustomerId,
                        wholesaleMode = wholesaleMode,
                        billDiscountType = billDiscountType,
                        billDiscountValue = billDiscountValue
                    )
                    MainTab.PRODUCTS -> ProductsScreen(
                        vm = vm,
                        products = products,
                        categories = categories,
                        units = units
                    )
                    MainTab.LEDGER -> LedgerScreen(
                        vm = vm,
                        parties = parties
                    )
                    MainTab.MORE -> when (moreRoute) {
                        MoreRoute.MENU -> MoreMenuScreen(
                            vm = vm,
                            settings = effectiveSettings,
                            onSelectRoute = vm::openMoreRoute
                        )
                        MoreRoute.PURCHASES -> PurchasesScreen(
                            vm = vm,
                            purchases = purchases,
                            suppliers = parties.filter { it.type == "SUPPLIER" },
                            products = products,
                            onBack = vm::backFromMoreSubRoute
                        )
                        MoreRoute.EXPENSES -> ExpensesScreen(
                            vm = vm,
                            expenses = expenses,
                            onBack = vm::backFromMoreSubRoute
                        )
                        MoreRoute.DAY_CLOSING -> DayClosingScreen(
                            vm = vm,
                            sessions = cashSessions,
                            liveSummary = liveCashSummary,
                            onBack = vm::backFromMoreSubRoute
                        )
                        MoreRoute.REPORTS -> ReportsScreen(
                            sales = sales,
                            saleItems = allSaleItems,
                            salePayments = allSalePayments,
                            expenses = expenses,
                            products = products,
                            onBack = vm::backFromMoreSubRoute
                        )
                        MoreRoute.USERS -> UsersScreen(
                            vm = vm,
                            users = users,
                            onBack = vm::backFromMoreSubRoute
                        )
                        MoreRoute.SECURITY -> currentUser?.let { activeUser ->
                            AccountSecurityScreen(
                                vm = vm,
                                currentUser = activeUser,
                                currentSession = currentSession,
                                authAttempts = authAttempts,
                                onOpenCreateAccount = { vm.openCreateAccountScreen(fromSignedInSession = true) },
                                onBack = vm::backFromMoreSubRoute
                            )
                        }
                        MoreRoute.SETTINGS -> SettingsScreen(
                            vm = vm,
                            settings = effectiveSettings,
                            onBack = vm::backFromMoreSubRoute
                        )
                        MoreRoute.BACKUP -> BackupScreen(
                            vm = vm,
                            settings = effectiveSettings,
                            records = backupRecords,
                            onBack = vm::backFromMoreSubRoute
                        )
                        MoreRoute.PRINTER -> PrinterSettingsScreen(
                            vm = vm,
                            settings = effectiveSettings,
                            onBack = vm::backFromMoreSubRoute
                        )
                        MoreRoute.AUDIT_LOG -> AuditLogScreen(
                            logs = auditLogs,
                            onBack = vm::backFromMoreSubRoute
                        )
                    }
                }
            }
        }

        completedInvoice?.let { bundle ->
            InvoiceDetailDialog(
                vm = vm,
                settings = effectiveSettings,
                bundle = bundle,
                onDismiss = vm::dismissCompletedInvoice
            )
        }
    }
}
