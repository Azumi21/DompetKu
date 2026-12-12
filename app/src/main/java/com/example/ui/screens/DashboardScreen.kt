package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BudgetProgress
import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.FinanceCategories
import com.example.data.model.FinanceTransaction
import com.example.data.model.FormatUtils
import com.example.data.model.Profile
import com.example.data.model.SavingsGoal
import com.example.data.model.ThemeMode
import com.example.data.model.TransactionType
import com.example.data.model.Wallet
import com.example.ui.components.CashFlowBarChart
import com.example.ui.components.CashFlowPoint
import com.example.ui.components.CategorySlice
import com.example.ui.components.EmptyFinanceCard
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.TabularAmountStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun DashboardScreen(
    profile: Profile?,
    wallets: List<Wallet>,
    transactions: List<FinanceTransaction>,
    budgets: List<BudgetProgress>,
    savingsGoals: List<SavingsGoal>,
    debts: List<DebtRecord>,
    hideBalances: Boolean,
    themeMode: ThemeMode,
    onToggleHideBalances: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onLockApp: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickTransaction: (TransactionType) -> Unit,
    onNavigateToWallets: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val totalWalletsBalance = remember(wallets) { wallets.sumOf { it.balance } }
    val totalPiutang = remember(debts) {
        debts.filter { it.type == DebtType.PIUTANG && !it.isSettled }.sumOf { it.remainingAmount }
    }
    val totalUtang = remember(debts) {
        debts.filter { it.type == DebtType.UTANG && !it.isSettled }.sumOf { it.remainingAmount }
    }
    val netWorth = totalWalletsBalance + totalPiutang - totalUtang

    val monthKey = FormatUtils.currentMonthKey()
    val monthIncome = remember(transactions, monthKey) {
        transactions.filter {
            it.type == TransactionType.INCOME && FormatUtils.currentMonthKey(it.timestamp) == monthKey
        }.sumOf { it.amount }
    }
    val monthExpense = remember(transactions, monthKey) {
        transactions.filter {
            it.type == TransactionType.EXPENSE && FormatUtils.currentMonthKey(it.timestamp) == monthKey
        }.sumOf { it.amount }
    }

    val cashFlowPoints = remember(transactions) {
        buildLast6MonthsPoints(transactions)
    }

    val expenseSlices = remember(transactions, monthKey) {
        transactions
            .filter { it.type == TransactionType.EXPENSE && FormatUtils.currentMonthKey(it.timestamp) == monthKey }
            .groupBy { it.category }
            .map { (cat, list) ->
                CategorySlice(
                    category = cat,
                    amount = list.sumOf { it.amount },
                    color = Color(FinanceCategories.categoryColors[cat] ?: 0xFF546E7AL)
                )
            }
            .sortedByDescending { it.amount }
    }

    val walletNames = remember(wallets) { wallets.associate { it.id to it.name } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DompetKu",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Akun: ${profile?.name ?: "Utama"} • Terenkripsi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleHideBalances,
                        modifier = Modifier.testTag("toggle_privacy_button")
                    ) {
                        Icon(
                            imageVector = if (hideBalances) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Sembunyikan atau tampilkan saldo"
                        )
                    }
                    IconButton(
                        onClick = onCycleThemeMode,
                        modifier = Modifier.testTag("toggle_theme_button")
                    ) {
                        Icon(
                            imageVector = if (themeMode == ThemeMode.DARK) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Ubah mode tema"
                        )
                    }
                    IconButton(
                        onClick = onLockApp,
                        modifier = Modifier.testTag("lock_app_button")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = "Kunci akun")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Pengaturan")
                    }
                }
            }
        }

        // Hero Net Worth & Monthly Summary Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(financeColors.heroStart, financeColors.heroEnd)
                        )
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_wallet_hero),
                    contentDescription = null,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.20f),
                    contentScale = ContentScale.Crop
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Kekayaan Bersih",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${wallets.size} Rekening",
                                style = MaterialTheme.typography.labelSmall,
                                color = financeColors.goldAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = FormatUtils.formatRupiah(netWorth, hide = hideBalances),
                        style = MaterialTheme.typography.displaySmall.merge(TabularAmountStyle),
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Saldo Rekening: ${FormatUtils.formatRupiah(totalWalletsBalance, hide = hideBalances)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.82f)
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeroStatPill(
                            label = "Pemasukan Bulan Ini",
                            amount = FormatUtils.formatRupiah(monthIncome, hide = hideBalances),
                            icon = Icons.Default.ArrowDownward,
                            accent = Color(0xFF6EE7B7),
                            modifier = Modifier.weight(1f)
                        )
                        HeroStatPill(
                            label = "Pengeluaran Bulan Ini",
                            amount = FormatUtils.formatRupiah(monthExpense, hide = hideBalances),
                            icon = Icons.Default.ArrowUpward,
                            accent = Color(0xFFFCA5A5),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = "Pemasukan",
                    icon = Icons.Default.ArrowDownward,
                    tint = financeColors.income,
                    onClick = { onQuickTransaction(TransactionType.INCOME) },
                    modifier = Modifier.weight(1f).testTag("quick_income_btn")
                )
                QuickActionTile(
                    label = "Pengeluaran",
                    icon = Icons.Default.ArrowUpward,
                    tint = financeColors.expense,
                    onClick = { onQuickTransaction(TransactionType.EXPENSE) },
                    modifier = Modifier.weight(1f).testTag("quick_expense_btn")
                )
                QuickActionTile(
                    label = "Transfer",
                    icon = Icons.AutoMirrored.Filled.CompareArrows,
                    tint = financeColors.transfer,
                    onClick = { onQuickTransaction(TransactionType.TRANSFER) },
                    modifier = Modifier.weight(1f).testTag("quick_transfer_btn")
                )
                QuickActionTile(
                    label = "Laporan",
                    icon = Icons.Default.Assessment,
                    tint = financeColors.goldAccent,
                    onClick = onNavigateToReports,
                    modifier = Modifier.weight(1f).testTag("quick_report_btn")
                )
            }
        }

        // Empty guidance if user has no wallets yet
        if (wallets.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = "Mulai dengan Menambahkan Rekening",
                    subtitle = "Tambahkan dompet tunai, rekening bank, atau e-wallet Anda untuk mulai mencatat arus kas.",
                    action = {
                        Button(onClick = onNavigateToWallets) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Tambah Rekening Pertama")
                        }
                    }
                )
            }
        }

        // CashFlow 6-month Bar Chart
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                CashFlowBarChart(
                    points = cashFlowPoints,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // Expense Breakdown Donut Chart
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Pengeluaran per Kategori (${FormatUtils.monthLabel(monthKey)})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    ExpenseDonutChart(slices = expenseSlices, hideBalances = hideBalances)
                }
            }
        }

        // Top Budgets Preview
        if (budgets.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Status Budget Bulan Ini",
                            style = MaterialTheme.typography.titleMedium
                        )
                        budgets.take(3).forEach { bp ->
                            val ratio = bp.ratio.coerceIn(0f, 1f)
                            val barColor = when {
                                bp.ratio > 1f -> financeColors.expense
                                bp.ratio >= 0.8f -> financeColors.warning
                                else -> financeColors.income
                            }
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(bp.budget.category, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${FormatUtils.formatRupiah(bp.spentAmount, hideBalances)} / ${FormatUtils.formatRupiah(bp.budget.limitAmount, hideBalances)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = barColor
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Savings Goals Preview
        if (savingsGoals.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Target Tabungan Aktif",
                            style = MaterialTheme.typography.titleMedium
                        )
                        savingsGoals.take(2).forEach { goal ->
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(goal.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${(goal.progressRatio * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { goal.progressRatio },
                                    color = Color(goal.colorHex),
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transaksi Terakhir",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onNavigateToTransactions) {
                    Text("Lihat Semua")
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "Belum ada transaksi tercatat. Gunakan tombol cepat di atas untuk mencatat pemasukan, pengeluaran, atau transfer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(transactions.take(5), key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    walletNames = walletNames,
                    hideBalances = hideBalances,
                    onDelete = null
                )
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    amount: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium.merge(TabularAmountStyle),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun buildLast6MonthsPoints(transactions: List<FinanceTransaction>): List<CashFlowPoint> {
    val cal = Calendar.getInstance()
    val monthFmt = SimpleDateFormat("MMM", Locale("id", "ID"))
    val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)

    val buckets = (5 downTo 0).map { offset ->
        val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
        keyFmt.format(c.time) to monthFmt.format(c.time)
    }

    return buckets.map { (key, label) ->
        val monthTx = transactions.filter { FormatUtils.currentMonthKey(it.timestamp) == key }
        CashFlowPoint(
            label = label,
            income = monthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
            expense = monthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        )
    }
}
