package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FinanceCategories
import com.example.data.model.FinanceTransaction
import com.example.data.model.FormatUtils
import com.example.data.model.TransactionType
import com.example.data.model.Wallet
import com.example.ui.components.EmptyFinanceCard
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.TabularAmountStyle

@Composable
fun TransactionsScreen(
    transactions: List<FinanceTransaction>,
    wallets: List<Wallet>,
    hideBalances: Boolean,
    initialDialogType: TransactionType?,
    onClearInitialDialogType: () -> Unit,
    onRecordTransaction: (
        type: TransactionType,
        amount: Long,
        adminFee: Long,
        category: String,
        walletId: Long,
        targetWalletId: Long?,
        note: String
    ) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onNavigateToWallets: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf<TransactionType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddSheet by remember(initialDialogType) { mutableStateOf(initialDialogType != null) }

    val walletNames = remember(wallets) { wallets.associate { it.id to it.name } }

    val filtered = remember(transactions, selectedFilter, searchQuery, walletNames) {
        transactions.filter { tx ->
            val matchType = selectedFilter == null || tx.type == selectedFilter
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                tx.category.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                (walletNames[tx.walletId]?.lowercase()?.contains(q) == true)
            matchType && matchQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_transaction_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Catat Transaksi")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Riwayat Transaksi",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari kategori, catatan, atau rekening...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("Semua") }
                )
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = selectedFilter == t,
                        onClick = { selectedFilter = t },
                        label = { Text(t.label) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyFinanceCard(
                    title = if (wallets.isEmpty()) "Tambahkan Rekening Terlebih Dahulu" else "Belum Ada Transaksi",
                    subtitle = if (wallets.isEmpty()) {
                        "Anda perlu memiliki minimal 1 rekening sebelum mencatat pemasukan atau pengeluaran."
                    } else {
                        "Ketuk tombol + di kanan bawah untuk mencatat pemasukan, pengeluaran, atau transfer antar rekening."
                    },
                    action = if (wallets.isEmpty()) {
                        {
                            Button(onClick = onNavigateToWallets) {
                                Text("Buka Menu Rekening")
                            }
                        }
                    } else null
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            walletNames = walletNames,
                            hideBalances = hideBalances,
                            onDelete = { onDeleteTransaction(tx.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddTransactionSheet(
            wallets = wallets,
            initialType = initialDialogType ?: TransactionType.EXPENSE,
            onDismiss = {
                showAddSheet = false
                onClearInitialDialogType()
            },
            onSave = { type, amount, adminFee, category, walletId, targetWalletId, note ->
                showAddSheet = false
                onClearInitialDialogType()
                onRecordTransaction(type, amount, adminFee, category, walletId, targetWalletId, note)
            },
            onNavigateToWallets = {
                showAddSheet = false
                onClearInitialDialogType()
                onNavigateToWallets()
            }
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: FinanceTransaction,
    walletNames: Map<Long, String>,
    hideBalances: Boolean,
    onDelete: (() -> Unit)?
) {
    val financeColors = LocalFinanceColors.current
    val (tint, icon, prefix) = when (tx.type) {
        TransactionType.INCOME -> Triple(financeColors.income, Icons.Default.ArrowDownward, "+")
        TransactionType.EXPENSE -> Triple(financeColors.expense, Icons.Default.ArrowUpward, "-")
        TransactionType.TRANSFER -> Triple(financeColors.transfer, Icons.AutoMirrored.Filled.CompareArrows, "")
    }
    val walletDesc = if (tx.type == TransactionType.TRANSFER) {
        "${walletNames[tx.walletId] ?: "Asal"} → ${walletNames[tx.targetWalletId] ?: "Tujuan"}"
    } else {
        walletNames[tx.walletId] ?: "Rekening"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = tx.type.label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.category,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$walletDesc • ${FormatUtils.formatDate(tx.timestamp)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.note.isNotBlank()) {
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$prefix${FormatUtils.formatRupiah(tx.amount, hideBalances)}",
                    style = MaterialTheme.typography.titleMedium.merge(TabularAmountStyle),
                    color = tint
                )
                if (tx.adminFee > 0) {
                    Text(
                        text = "Admin ${FormatUtils.formatRupiah(tx.adminFee, hideBalances)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Hapus transaksi",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    wallets: List<Wallet>,
    initialType: TransactionType,
    onDismiss: () -> Unit,
    onSave: (
        type: TransactionType,
        amount: Long,
        adminFee: Long,
        category: String,
        walletId: Long,
        targetWalletId: Long?,
        note: String
    ) -> Unit,
    onNavigateToWallets: () -> Unit
) {
    var txType by remember { mutableStateOf(initialType) }
    var amountText by remember { mutableStateOf("") }
    var adminFeeText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedWalletId by remember { mutableStateOf(wallets.firstOrNull()?.id) }
    var targetWalletId by remember { mutableStateOf(wallets.getOrNull(1)?.id) }
    val categories = when (txType) {
        TransactionType.INCOME -> FinanceCategories.incomeCategories
        TransactionType.EXPENSE -> FinanceCategories.expenseCategories
        TransactionType.TRANSFER -> listOf("Transfer")
    }
    var selectedCategory by remember(txType) { mutableStateOf(categories.first()) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Catat Transaksi Baru", style = MaterialTheme.typography.titleLarge)

            if (wallets.isEmpty()) {
                Text(
                    "Belum ada rekening tersedia. Buat rekening terlebih dahulu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                Button(onClick = onNavigateToWallets, modifier = Modifier.fillMaxWidth()) {
                    Text("Tambah Rekening Sekarang")
                }
                return@ModalBottomSheet
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = txType == t,
                        onClick = { txType = t },
                        label = { Text(t.label) }
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { if (it.all { ch -> ch.isDigit() }) amountText = it },
                label = { Text("Nominal (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
            )

            if (txType == TransactionType.TRANSFER) {
                OutlinedTextField(
                    value = adminFeeText,
                    onValueChange = { if (it.all { ch -> ch.isDigit() }) adminFeeText = it },
                    label = { Text("Biaya Admin (Opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = if (txType == TransactionType.TRANSFER) "Rekening Asal" else "Pilih Rekening",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                wallets.forEach { w ->
                    FilterChip(
                        selected = selectedWalletId == w.id,
                        onClick = { selectedWalletId = w.id },
                        label = { Text("${w.name} (${FormatUtils.formatCompactRupiah(w.balance)})") }
                    )
                }
            }

            if (txType == TransactionType.TRANSFER) {
                Text("Rekening Tujuan", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    wallets.forEach { w ->
                        FilterChip(
                            selected = targetWalletId == w.id,
                            onClick = { targetWalletId = w.id },
                            label = { Text(w.name) }
                        )
                    }
                }
            } else {
                Text("Kategori", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan (dienkripsi lokal AES-256-GCM)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (error != null) {
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    val fee = adminFeeText.toLongOrNull() ?: 0L
                    val srcId = selectedWalletId
                    when {
                        amount <= 0L -> error = "Nominal harus lebih dari 0."
                        srcId == null -> error = "Pilih rekening."
                        txType == TransactionType.TRANSFER && targetWalletId == null ->
                            error = "Pilih rekening tujuan."
                        txType == TransactionType.TRANSFER && targetWalletId == srcId ->
                            error = "Rekening asal dan tujuan harus berbeda."
                        else -> onSave(txType, amount, fee, selectedCategory, srcId, targetWalletId, note)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_transaction_button")
            ) {
                Text("Simpan Transaksi")
            }
        }
    }
}
