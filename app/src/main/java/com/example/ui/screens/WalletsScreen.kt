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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.FormatUtils
import com.example.data.model.Wallet
import com.example.data.model.WalletType
import com.example.ui.components.EmptyFinanceCard
import com.example.ui.theme.TabularAmountStyle

@Composable
fun WalletsScreen(
    wallets: List<Wallet>,
    hideBalances: Boolean,
    onSaveWallet: (
        id: Long,
        name: String,
        type: WalletType,
        balance: Long,
        accountNumber: String,
        notes: String,
        colorHex: Long
    ) -> Unit,
    onDeleteWallet: (Wallet) -> Unit
) {
    var editingWallet by remember { mutableStateOf<Wallet?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val totalBalance = remember(wallets) { wallets.sumOf { it.balance } }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("add_wallet_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Rekening")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Rekening & Dompet",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Total Saldo Seluruh Rekening",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = FormatUtils.formatRupiah(totalBalance, hideBalances),
                            style = MaterialTheme.typography.headlineMedium.merge(TabularAmountStyle),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (wallets.isEmpty()) {
                item {
                    EmptyFinanceCard(
                        title = "Belum Ada Rekening",
                        subtitle = "Tambahkan Tunai, Rekening Bank, E-Wallet, atau akun Investasi Anda.",
                        action = {
                            Button(onClick = { showCreateDialog = true }) {
                                Text("Tambah Rekening")
                            }
                        }
                    )
                }
            } else {
                items(wallets, key = { it.id }) { wallet ->
                    WalletCard(
                        wallet = wallet,
                        hideBalances = hideBalances,
                        onEdit = { editingWallet = wallet },
                        onDelete = { onDeleteWallet(wallet) }
                    )
                }
            }
        }
    }

    if (showCreateDialog || editingWallet != null) {
        WalletEditorDialog(
            existing = editingWallet,
            onDismiss = {
                showCreateDialog = false
                editingWallet = null
            },
            onConfirm = { id, name, type, balance, accNo, notes, color ->
                showCreateDialog = false
                editingWallet = null
                onSaveWallet(id, name, type, balance, accNo, notes, color)
            }
        )
    }
}

@Composable
private fun WalletCard(
    wallet: Wallet,
    hideBalances: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var revealAccNo by remember { mutableStateOf(false) }
    val icon = when (wallet.type) {
        WalletType.TUNAI -> Icons.Default.Payments
        WalletType.BANK -> Icons.Default.AccountBalance
        WalletType.EWALLET -> Icons.Default.CreditCard
        WalletType.INVESTASI -> Icons.Default.TrendingUp
    }
    val accentColor = Color(wallet.colorHex)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = wallet.type.label, tint = accentColor)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(wallet.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    wallet.type.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (wallet.accountNumber.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (revealAccNo) wallet.accountNumber else FormatUtils.maskAccountNumber(wallet.accountNumber),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = { revealAccNo = !revealAccNo },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (revealAccNo) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Lihat nomor rekening",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = FormatUtils.formatRupiah(wallet.balance, hideBalances),
                    style = MaterialTheme.typography.titleLarge.merge(TabularAmountStyle),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Ubah rekening")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus rekening")
            }
        }
    }
}

@Composable
private fun WalletEditorDialog(
    existing: Wallet?,
    onDismiss: () -> Unit,
    onConfirm: (
        id: Long,
        name: String,
        type: WalletType,
        balance: Long,
        accountNumber: String,
        notes: String,
        colorHex: Long
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: WalletType.BANK) }
    var balanceText by remember { mutableStateOf(existing?.balance?.toString() ?: "") }
    var accountNumber by remember { mutableStateOf(existing?.accountNumber ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    val palette = listOf(0xFF0E7C5BL, 0xFF1565C0L, 0xFFD4A843L, 0xFF8E24AAL, 0xFFD81B60L)
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: palette.first()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Rekening" else "Edit Rekening") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Rekening (mis. BCA, GoPay, Tunai)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wallet_name_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WalletType.entries.forEach { wt ->
                        FilterChip(
                            selected = type == wt,
                            onClick = { type = wt },
                            label = { Text(wt.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { if (it.isEmpty() || it.all { c -> c.isDigit() }) balanceText = it },
                    label = { Text("Saldo Saat Ini (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wallet_balance_input")
                )
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it },
                    label = { Text("No. Rekening / ID (dienkripsi lokal)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan (opsional)") },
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
                                .border(
                                    width = if (colorHex == hex) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        error = "Nama rekening wajib diisi."
                    } else {
                        onConfirm(
                            existing?.id ?: 0L,
                            name.trim(),
                            type,
                            balanceText.toLongOrNull() ?: 0L,
                            accountNumber.trim(),
                            notes.trim(),
                            colorHex
                        )
                    }
                },
                modifier = Modifier.testTag("save_wallet_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
