package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BudgetProgress
import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.FinanceCategories
import com.example.data.model.FormatUtils
import com.example.data.model.SavingsGoal
import com.example.data.model.Wallet
import com.example.ui.components.EmptyFinanceCard
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.TabularAmountStyle
import java.util.concurrent.TimeUnit

@Composable
fun PlanningScreen(
    budgets: List<BudgetProgress>,
    savingsGoals: List<SavingsGoal>,
    debts: List<DebtRecord>,
    wallets: List<Wallet>,
    hideBalances: Boolean,
    onSaveBudget: (id: Long, category: String, limitAmount: Long) -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onSaveSavingsGoal: (id: Long, name: String, target: Long, current: Long, deadlineMillis: Long, walletId: Long?, colorHex: Long) -> Unit,
    onTopUpSavingsGoal: (goalId: Long, amount: Long, sourceWalletId: Long?, note: String) -> Unit,
    onDeleteSavingsGoal: (Long) -> Unit,
    onSaveDebt: (id: Long, type: DebtType, personName: String, contact: String, total: Long, paid: Long, dueDateMillis: Long, note: String) -> Unit,
    onPayDebtInstallment: (debt: DebtRecord, paymentAmount: Long, walletId: Long?) -> Unit,
    onDeleteDebt: (Long) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Budget", "Tabungan", "Utang/Piutang")

    var showBudgetDialog by remember { mutableStateOf(false) }
    var showSavingsDialog by remember { mutableStateOf(false) }
    var topUpTargetGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showDebtDialog by remember { mutableStateOf(false) }
    var payDebtTarget by remember { mutableStateOf<DebtRecord?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> showBudgetDialog = true
                        1 -> showSavingsDialog = true
                        else -> showDebtDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_planning_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Text(
                text = "Perencanaan Keuangan",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )

            @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) }
                    )
                }
            }

            when (selectedTab) {
                0 -> BudgetsTab(
                    budgets = budgets,
                    hideBalances = hideBalances,
                    onAdd = { showBudgetDialog = true },
                    onDelete = onDeleteBudget
                )
                1 -> SavingsTab(
                    goals = savingsGoals,
                    hideBalances = hideBalances,
                    onAdd = { showSavingsDialog = true },
                    onTopUp = { topUpTargetGoal = it },
                    onDelete = onDeleteSavingsGoal
                )
                else -> DebtsTab(
                    debts = debts,
                    hideBalances = hideBalances,
                    onAdd = { showDebtDialog = true },
                    onPay = { payDebtTarget = it },
                    onDelete = onDeleteDebt
                )
            }
        }
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            onDismiss = { showBudgetDialog = false },
            onConfirm = { category, limit ->
                showBudgetDialog = false
                onSaveBudget(0L, category, limit)
            }
        )
    }

    if (showSavingsDialog) {
        SavingsEditorDialog(
            wallets = wallets,
            onDismiss = { showSavingsDialog = false },
            onConfirm = { name, target, initial, days, walletId, color ->
                showSavingsDialog = false
                val deadline = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days)
                onSaveSavingsGoal(0L, name, target, initial, deadline, walletId, color)
            }
        )
    }

    topUpTargetGoal?.let { goal ->
        TopUpSavingsDialog(
            goal = goal,
            wallets = wallets,
            onDismiss = { topUpTargetGoal = null },
            onConfirm = { amount, walletId, note ->
                topUpTargetGoal = null
                onTopUpSavingsGoal(goal.id, amount, walletId, note)
            }
        )
    }

    if (showDebtDialog) {
        DebtEditorDialog(
            onDismiss = { showDebtDialog = false },
            onConfirm = { type, person, contact, total, days, note ->
                showDebtDialog = false
                val due = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days)
                onSaveDebt(0L, type, person, contact, total, 0L, due, note)
            }
        )
    }

    payDebtTarget?.let { debt ->
        PayDebtDialog(
            debt = debt,
            wallets = wallets,
            onDismiss = { payDebtTarget = null },
            onConfirm = { amount, walletId ->
                payDebtTarget = null
                onPayDebtInstallment(debt, amount, walletId)
            }
        )
    }
}

@Composable
private fun BudgetsTab(
    budgets: List<BudgetProgress>,
    hideBalances: Boolean,
    onAdd: () -> Unit,
    onDelete: (Long) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (budgets.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = "Belum Ada Budget Bulanan",
                    subtitle = "Tetapkan batas pengeluaran per kategori agar keuangan bulanan tetap terkendali.",
                    action = { Button(onClick = onAdd) { Text("Buat Budget") } }
                )
            }
        } else {
            items(budgets, key = { it.budget.id }) { bp ->
                val barColor = when {
                    bp.ratio > 1f -> financeColors.expense
                    bp.ratio >= 0.8f -> financeColors.warning
                    else -> financeColors.income
                }
                val statusLabel = when {
                    bp.ratio > 1f -> "Melebihi batas"
                    bp.ratio >= 0.8f -> "Hampir habis"
                    else -> "Aman"
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bp.budget.category, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    statusLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = barColor
                                )
                            }
                            IconButton(onClick = { onDelete(bp.budget.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus budget")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { bp.ratio.coerceIn(0f, 1f) },
                            color = barColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Terpakai: ${FormatUtils.formatRupiah(bp.spentAmount, hideBalances)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "Batas: ${FormatUtils.formatRupiah(bp.budget.limitAmount, hideBalances)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavingsTab(
    goals: List<SavingsGoal>,
    hideBalances: Boolean,
    onAdd: () -> Unit,
    onTopUp: (SavingsGoal) -> Unit,
    onDelete: (Long) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (goals.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = "Belum Ada Target Tabungan",
                    subtitle = "Buat target seperti Dana Darurat, Liburan, atau Pendidikan dan pantau progresnya.",
                    action = { Button(onClick = onAdd) { Text("Buat Target Tabungan") } }
                )
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                val accent = Color(goal.colorHex)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Savings, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(goal.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Target: ${FormatUtils.formatDate(goal.deadlineMillis)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onDelete(goal.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus target")
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { goal.progressRatio },
                            color = accent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${FormatUtils.formatRupiah(goal.currentAmount, hideBalances)} / ${FormatUtils.formatRupiah(goal.targetAmount, hideBalances)}",
                                    style = MaterialTheme.typography.bodyMedium.merge(TabularAmountStyle)
                                )
                                Text(
                                    text = "${(goal.progressRatio * 100).toInt()}% tercapai",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                            }
                            OutlinedButton(onClick = { onTopUp(goal) }) {
                                Text("Isi Dana")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtsTab(
    debts: List<DebtRecord>,
    hideBalances: Boolean,
    onAdd: () -> Unit,
    onPay: (DebtRecord) -> Unit,
    onDelete: (Long) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    var debtFilter by remember { mutableStateOf<DebtType?>(null) }
    val filtered = remember(debts, debtFilter) {
        if (debtFilter == null) debts else debts.filter { it.type == debtFilter }
    }
    val totalUtang = debts.filter { it.type == DebtType.UTANG && !it.isSettled }.sumOf { it.remainingAmount }
    val totalPiutang = debts.filter { it.type == DebtType.PIUTANG && !it.isSettled }.sumOf { it.remainingAmount }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = financeColors.expense.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Sisa Utang Saya", style = MaterialTheme.typography.labelMedium, color = financeColors.expense)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            FormatUtils.formatRupiah(totalUtang, hideBalances),
                            style = MaterialTheme.typography.titleMedium.merge(TabularAmountStyle),
                            color = financeColors.expense
                        )
                    }
                }
                Surface(
                    color = financeColors.income.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Sisa Piutang", style = MaterialTheme.typography.labelMedium, color = financeColors.income)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            FormatUtils.formatRupiah(totalPiutang, hideBalances),
                            style = MaterialTheme.typography.titleMedium.merge(TabularAmountStyle),
                            color = financeColors.income
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = debtFilter == null,
                    onClick = { debtFilter = null },
                    label = { Text("Semua") }
                )
                DebtType.entries.forEach { t ->
                    FilterChip(
                        selected = debtFilter == t,
                        onClick = { debtFilter = t },
                        label = { Text(t.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = "Belum Ada Catatan Utang / Piutang",
                    subtitle = "Catat pinjaman atau piutang dengan jatuh tempo dan kontak terenkripsi.",
                    action = { Button(onClick = onAdd) { Text("Catat Utang / Piutang") } }
                )
            }
        } else {
            items(filtered, key = { it.id }) { debt ->
                val accent = if (debt.type == DebtType.UTANG) financeColors.expense else financeColors.income
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = accent.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = debt.type.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(debt.personName, style = MaterialTheme.typography.titleMedium)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Jatuh tempo: ${FormatUtils.formatDate(debt.dueDateMillis)}" +
                                        if (debt.contact.isNotBlank()) " • ${debt.contact}" else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (debt.note.isNotBlank()) {
                                    Text(
                                        text = debt.note,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onDelete(debt.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus catatan")
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { debt.progressRatio },
                            color = if (debt.isSettled) financeColors.income else accent,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (debt.isSettled) "Lunas" else "Sisa: ${FormatUtils.formatRupiah(debt.remainingAmount, hideBalances)}",
                                    style = MaterialTheme.typography.titleMedium.merge(TabularAmountStyle),
                                    color = if (debt.isSettled) financeColors.income else accent
                                )
                                Text(
                                    text = "Total ${FormatUtils.formatRupiah(debt.totalAmount, hideBalances)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (debt.isSettled) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Lunas", tint = financeColors.income, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Lunas", color = financeColors.income, style = MaterialTheme.typography.labelLarge)
                                }
                            } else {
                                Button(onClick = { onPay(debt) }) {
                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cicil / Lunas")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetEditorDialog(
    onDismiss: () -> Unit,
    onConfirm: (category: String, limit: Long) -> Unit
) {
    var category by remember { mutableStateOf(FinanceCategories.expenseCategories.first()) }
    var limitText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Budget Bulanan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FinanceCategories.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) limitText = it },
                    label = { Text("Batas Anggaran (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                val limit = limitText.toLongOrNull() ?: 0L
                if (limit <= 0L) error = "Masukkan nominal batas budget."
                else onConfirm(category, limit)
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun SavingsEditorDialog(
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, target: Long, initial: Long, days: Long, walletId: Long?, color: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var initialText by remember { mutableStateOf("0") }
    var daysText by remember { mutableStateOf("180") }
    var walletId by remember { mutableStateOf(wallets.firstOrNull()?.id) }
    val palette = listOf(0xFF0E7C5BL, 0xFF1565C0L, 0xFFD4A843L, 0xFF8E24AAL)
    var colorHex by remember { mutableStateOf(palette.first()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Target Tabungan Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Target (mis. Dana Darurat)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) targetText = it },
                    label = { Text("Nominal Target (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = initialText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) initialText = it },
                    label = { Text("Saldo Terkumpul Awal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) daysText = it },
                    label = { Text("Durasi Target (Hari)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (colorHex == hex) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { colorHex = hex }
                        )
                    }
                }
                if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                val target = targetText.toLongOrNull() ?: 0L
                val initial = initialText.toLongOrNull() ?: 0L
                val days = (daysText.toLongOrNull() ?: 180L).coerceAtLeast(1L)
                when {
                    name.isBlank() -> error = "Nama target wajib diisi."
                    target <= 0L -> error = "Nominal target harus > 0."
                    else -> onConfirm(name.trim(), target, initial, days, walletId, colorHex)
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun TopUpSavingsDialog(
    goal: SavingsGoal,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (amount: Long, walletId: Long?, note: String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf(goal.walletId ?: wallets.firstOrNull()?.id) }
    var deductWallet by remember { mutableStateOf(wallets.isNotEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Isi Tabungan: ${goal.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) amountText = it },
                    label = { Text("Nominal Tambahan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (wallets.isNotEmpty()) {
                    FilterChip(
                        selected = deductWallet,
                        onClick = { deductWallet = !deductWallet },
                        label = { Text("Potong dari saldo rekening") }
                    )
                    if (deductWallet) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            wallets.forEach { w ->
                                FilterChip(
                                    selected = selectedWalletId == w.id,
                                    onClick = { selectedWalletId = w.id },
                                    label = { Text(w.name) }
                                )
                            }
                        }
                    }
                }
                if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                val amount = amountText.toLongOrNull() ?: 0L
                if (amount <= 0L) error = "Masukkan nominal valid."
                else onConfirm(amount, if (deductWallet) selectedWalletId else null, "Tabungan ${goal.name}")
            }) { Text("Tambahkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun DebtEditorDialog(
    onDismiss: () -> Unit,
    onConfirm: (type: DebtType, person: String, contact: String, total: Long, days: Long, note: String) -> Unit
) {
    var type by remember { mutableStateOf(DebtType.UTANG) }
    var person by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    var daysText by remember { mutableStateOf("30") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Utang / Piutang") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebtType.entries.forEach { dt ->
                        FilterChip(selected = type == dt, onClick = { type = dt }, label = { Text(dt.label) })
                    }
                }
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it },
                    label = { Text("Nama Pihak") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text("No. HP / Kontak (dienkripsi lokal)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) totalText = it },
                    label = { Text("Total Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) daysText = it },
                    label = { Text("Jatuh Tempo (Hari dari sekarang)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (dienkripsi lokal)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                val total = totalText.toLongOrNull() ?: 0L
                val days = (daysText.toLongOrNull() ?: 30L).coerceAtLeast(1L)
                when {
                    person.isBlank() -> error = "Nama pihak wajib diisi."
                    total <= 0L -> error = "Nominal harus > 0."
                    else -> onConfirm(type, person.trim(), contact.trim(), total, days, note.trim())
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun PayDebtDialog(
    debt: DebtRecord,
    wallets: List<Wallet>,
    onDismiss: () -> Unit,
    onConfirm: (amount: Long, walletId: Long?) -> Unit
) {
    var amountText by remember { mutableStateOf(debt.remainingAmount.toString()) }
    var syncWallet by remember { mutableStateOf(wallets.isNotEmpty()) }
    var selectedWalletId by remember { mutableStateOf(wallets.firstOrNull()?.id) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${debt.type.label}: ${debt.personName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Sisa tagihan: ${FormatUtils.formatRupiah(debt.remainingAmount)}")
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.all { c -> c.isDigit() }) amountText = it },
                    label = { Text("Nominal Pembayaran (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (wallets.isNotEmpty()) {
                    FilterChip(
                        selected = syncWallet,
                        onClick = { syncWallet = !syncWallet },
                        label = { Text(if (debt.type == DebtType.UTANG) "Potong dari rekening" else "Tambahkan ke rekening") }
                    )
                    if (syncWallet) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            wallets.forEach { w ->
                                FilterChip(
                                    selected = selectedWalletId == w.id,
                                    onClick = { selectedWalletId = w.id },
                                    label = { Text(w.name) }
                                )
                            }
                        }
                    }
                }
                if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toLongOrNull() ?: 0L
                if (amt <= 0L) error = "Masukkan nominal pembayaran valid."
                else onConfirm(amt, if (syncWallet) selectedWalletId else null)
            }) { Text("Catat Pembayaran") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
