package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.DompetKuDatabase
import com.example.data.local.ThemePreferences
import com.example.data.model.ThemeMode
import com.example.data.model.TransactionType
import com.example.data.repository.DompetKuRepository
import com.example.data.repository.FirestoreBackupRepository
import com.example.security.CryptoManager
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PlanningScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletsScreen
import com.example.ui.theme.DompetKuTheme
import com.example.viewmodel.DompetKuViewModel

object Routes {
    const val DASHBOARD = "dashboard"
    const val TRANSACTIONS = "transactions"
    const val WALLETS = "wallets"
    const val PLANNING = "planning"
    const val REPORTS = "reports"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DompetKuRootApp()
        }
    }
}

@Composable
fun DompetKuRootApp() {
    val viewModel: DompetKuViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val crypto = CryptoManager()
                val db = DompetKuDatabase.getInstance(app)
                val repo = DompetKuRepository(db.dao(), crypto)
                val backupRepo = FirestoreBackupRepository(app, crypto)
                val prefs = ThemePreferences(app)
                DompetKuViewModel(repo, backupRepo, prefs)
            }
        }
    )

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val pinError by viewModel.pinError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DompetKuTheme(themeMode = themeMode) {
        if (!isUnlocked) {
            PinLockScreen(
                profiles = profiles,
                activeProfile = activeProfile,
                firebaseUser = firebaseUser,
                pinError = pinError,
                onSelectProfile = { viewModel.selectProfile(it, requirePin = true) },
                onSubmitPin = { viewModel.submitPin(it) },
                onClearPinError = { viewModel.clearPinError() },
                onCreateProfile = { name, pin, color -> viewModel.createNewProfile(name, pin, color) },
                onGoogleSignInSuccess = { user -> viewModel.onGoogleSignedIn(user) }
            )
        } else {
            key(activeProfile?.id ?: 0L) {
                MainUnlockedShell(
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }
}

@Composable
private fun MainUnlockedShell(
    viewModel: DompetKuViewModel,
    snackbarHostState: SnackbarHostState
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.DASHBOARD

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var pendingTransactionType by remember { mutableStateOf<TransactionType?>(null) }

    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val hideBalances by viewModel.hideBalances.collectAsStateWithLifecycle()
    val wallets by viewModel.wallets.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val savingsGoals by viewModel.savingsGoals.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val cloudBackups by viewModel.cloudBackups.collectAsStateWithLifecycle()
    val isBackingUp by viewModel.isBackingUp.collectAsStateWithLifecycle()

    if (showSettings) {
        BackHandler { showSettings = false }
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            androidx.compose.foundation.layout.Box(modifier = Modifier.padding(padding)) {
                SettingsScreen(
                    profiles = profiles,
                    activeProfile = activeProfile,
                    firebaseUser = firebaseUser,
                    themeMode = themeMode,
                    cloudBackups = cloudBackups,
                    isBackingUp = isBackingUp,
                    onBack = { showSettings = false },
                    onSetThemeMode = { viewModel.setThemeMode(it) },
                    onSwitchProfile = {
                        showSettings = false
                        viewModel.selectProfile(it, requirePin = true)
                    },
                    onCreateProfile = { name, pin, color -> viewModel.createNewProfile(name, pin, color) },
                    onDeleteProfile = { viewModel.deleteProfile(it) },
                    onChangePin = { old, new -> viewModel.changeActiveProfilePin(old, new) },
                    onLockApp = {
                        showSettings = false
                        viewModel.lockApp()
                    },
                    onGoogleSignInSuccess = { user -> viewModel.onGoogleSignedIn(user) },
                    onBackupToCloud = { viewModel.backupActiveProfileToCloud() },
                    onNotify = { viewModel.notifyMessage(it) }
                )
            }
        }
        return
    }

    val navItems = listOf(
        NavTabItem(Routes.DASHBOARD, "Beranda", Icons.Default.Dashboard),
        NavTabItem(Routes.TRANSACTIONS, "Transaksi", Icons.AutoMirrored.Filled.ReceiptLong),
        NavTabItem(Routes.WALLETS, "Rekening", Icons.Default.AccountBalanceWallet),
        NavTabItem(Routes.PLANNING, "Rencana", Icons.Default.Flag),
        NavTabItem(Routes.REPORTS, "Laporan", Icons.Default.Assessment)
    )

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        navItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateToTab(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateToTab(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            profile = activeProfile,
                            wallets = wallets,
                            transactions = transactions,
                            budgets = budgets,
                            savingsGoals = savingsGoals,
                            debts = debts,
                            hideBalances = hideBalances,
                            themeMode = themeMode,
                            onToggleHideBalances = { viewModel.toggleHideBalances() },
                            onCycleThemeMode = {
                                val next = when (themeMode) {
                                    ThemeMode.SYSTEM -> ThemeMode.DARK
                                    ThemeMode.DARK -> ThemeMode.LIGHT
                                    ThemeMode.LIGHT -> ThemeMode.SYSTEM
                                }
                                viewModel.setThemeMode(next)
                            },
                            onLockApp = { viewModel.lockApp() },
                            onOpenSettings = { showSettings = true },
                            onQuickTransaction = { type ->
                                pendingTransactionType = type
                                navigateToTab(Routes.TRANSACTIONS)
                            },
                            onNavigateToWallets = { navigateToTab(Routes.WALLETS) },
                            onNavigateToTransactions = { navigateToTab(Routes.TRANSACTIONS) },
                            onNavigateToReports = { navigateToTab(Routes.REPORTS) }
                        )
                    }

                    composable(Routes.TRANSACTIONS) {
                        TransactionsScreen(
                            transactions = transactions,
                            wallets = wallets,
                            hideBalances = hideBalances,
                            initialDialogType = pendingTransactionType,
                            onClearInitialDialogType = { pendingTransactionType = null },
                            onRecordTransaction = { type, amount, fee, category, walletId, targetId, note ->
                                viewModel.recordTransaction(
                                    type = type,
                                    amount = amount,
                                    adminFee = fee,
                                    category = category,
                                    walletId = walletId,
                                    targetWalletId = targetId,
                                    note = note
                                )
                            },
                            onDeleteTransaction = { viewModel.deleteTransaction(it) },
                            onNavigateToWallets = { navigateToTab(Routes.WALLETS) }
                        )
                    }

                    composable(Routes.WALLETS) {
                        WalletsScreen(
                            wallets = wallets,
                            hideBalances = hideBalances,
                            onSaveWallet = { id, name, type, balance, accNo, notes, color ->
                                viewModel.saveWallet(id, name, type, balance, accNo, notes, color)
                            },
                            onDeleteWallet = { viewModel.deleteWallet(it) }
                        )
                    }

                    composable(Routes.PLANNING) {
                        PlanningScreen(
                            budgets = budgets,
                            savingsGoals = savingsGoals,
                            debts = debts,
                            wallets = wallets,
                            hideBalances = hideBalances,
                            onSaveBudget = { id, cat, limit -> viewModel.saveBudget(id, cat, limit) },
                            onDeleteBudget = { viewModel.deleteBudget(it) },
                            onSaveSavingsGoal = { id, name, target, current, deadline, walletId, color ->
                                viewModel.saveSavingsGoal(id, name, target, current, deadline, walletId, color)
                            },
                            onTopUpSavingsGoal = { goalId, amount, walletId, note ->
                                viewModel.topUpSavingsGoal(goalId, amount, walletId, note)
                            },
                            onDeleteSavingsGoal = { viewModel.deleteSavingsGoal(it) },
                            onSaveDebt = { id, type, person, contact, total, paid, due, note ->
                                viewModel.saveDebt(id, type, person, contact, total, paid, due, note)
                            },
                            onPayDebtInstallment = { debt, amount, walletId ->
                                viewModel.payDebtInstallment(debt, amount, walletId)
                            },
                            onDeleteDebt = { viewModel.deleteDebt(it) }
                        )
                    }

                    composable(Routes.REPORTS) {
                        ReportsScreen(
                            profile = activeProfile,
                            wallets = wallets,
                            transactions = transactions,
                            debts = debts,
                            hideBalances = hideBalances,
                            onNotify = { viewModel.notifyMessage(it) }
                        )
                    }
                }
            }
        }
    }
}
