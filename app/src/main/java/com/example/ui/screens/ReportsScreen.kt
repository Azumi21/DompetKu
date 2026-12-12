package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DebtRecord
import com.example.data.model.FinanceCategories
import com.example.data.model.FinanceTransaction
import com.example.data.model.FormatUtils
import com.example.data.model.Profile
import com.example.data.model.ReportPeriod
import com.example.data.model.TransactionType
import com.example.data.model.Wallet
import com.example.export.ReportExportBundle
import com.example.export.ReportExporter
import com.example.ui.components.CategorySlice
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.TabularAmountStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReportsScreen(
    profile: Profile?,
    wallets: List<Wallet>,
    transactions: List<FinanceTransaction>,
    debts: List<DebtRecord>,
    hideBalances: Boolean,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val financeColors = LocalFinanceColors.current

    var selectedPeriod by remember { mutableStateOf(ReportPeriod.THIS_MONTH) }
    val bounds = remember(selectedPeriod) { FormatUtils.periodBounds(selectedPeriod) }
    val periodTransactions = remember(transactions, bounds) {
        transactions.filter { it.timestamp in bounds.first..bounds.second }
    }

    val totalIncome = remember(periodTransactions) {
        periodTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val totalExpense = remember(periodTransactions) {
        periodTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }
    val netFlow = totalIncome - totalExpense
    val savingsRate = if (totalIncome > 0) (((totalIncome - totalExpense).toFloat() / totalIncome) * 100).toInt() else 0

    val expenseSlices = remember(periodTransactions) {
        periodTransactions.filter { it.type == TransactionType.EXPENSE }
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

    val currentBundle = remember(profile, selectedPeriod, wallets, periodTransactions, debts) {
        profile?.let {
            ReportExportBundle(
                profile = it,
                periodLabel = selectedPeriod.label,
                wallets = wallets,
                transactions = periodTransactions,
                debts = debts
            )
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bundle = currentBundle ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ReportExporter.writePdf(out, bundle)
                        }
                    }.isSuccess
                }
                onNotify(if (ok) "Laporan PDF berhasil disimpan." else "Gagal menyimpan file PDF.")
            }
        }
    }

    val saveExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val bundle = currentBundle ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ReportExporter.writeExcelXlsx(out, bundle)
                        }
                    }.isSuccess
                }
                onNotify(if (ok) "Laporan Excel (.xlsx) berhasil disimpan." else "Gagal menyimpan file Excel.")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Laporan & Ekspor",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportPeriod.entries.forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(period.label) }
                    )
                }
            }
        }

        // KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReportMetricCard(
                    title = "Pemasukan",
                    value = FormatUtils.formatRupiah(totalIncome, hideBalances),
                    accent = financeColors.income,
                    modifier = Modifier.weight(1f)
                )
                ReportMetricCard(
                    title = "Pengeluaran",
                    value = FormatUtils.formatRupiah(totalExpense, hideBalances),
                    accent = financeColors.expense,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReportMetricCard(
                    title = "Arus Kas Bersih",
                    value = FormatUtils.formatRupiah(netFlow, hideBalances),
                    accent = if (netFlow >= 0) financeColors.income else financeColors.expense,
                    modifier = Modifier.weight(1f)
                )
                ReportMetricCard(
                    title = "Rasio Tabungan",
                    value = "$savingsRate%",
                    accent = financeColors.goldAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Export Actions Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Ekspor Laporan Keuangan", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Simpan ke penyimpanan perangkat atau bagikan langsung melalui WhatsApp/Email.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val fileName = "DompetKu_Laporan_${System.currentTimeMillis()}.pdf"
                                savePdfLauncher.launch(fileName)
                            },
                            modifier = Modifier.weight(1f).testTag("export_pdf_save_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Simpan PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val bundle = currentBundle ?: return@OutlinedButton
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        ReportExporter.exportToCacheAndShare(
                                            context = context,
                                            fileName = "DompetKu_Laporan.pdf",
                                            mimeType = "application/pdf"
                                        ) { out -> ReportExporter.writePdf(out, bundle) }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("export_pdf_share_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Bagikan PDF")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val fileName = "DompetKu_Laporan_${System.currentTimeMillis()}.xlsx"
                                saveExcelLauncher.launch(fileName)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = financeColors.transfer),
                            modifier = Modifier.weight(1f).testTag("export_excel_save_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Simpan Excel")
                        }
                        OutlinedButton(
                            onClick = {
                                val bundle = currentBundle ?: return@OutlinedButton
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        ReportExporter.exportToCacheAndShare(
                                            context = context,
                                            fileName = "DompetKu_Laporan.xlsx",
                                            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                        ) { out -> ReportExporter.writeExcelXlsx(out, bundle) }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("export_excel_share_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Bagikan Excel")
                        }
                    }
                }
            }
        }

        // Category Donut Breakdown
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Distribusi Pengeluaran", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    ExpenseDonutChart(slices = expenseSlices, hideBalances = hideBalances)
                }
            }
        }

        // Category Breakdown Table
        if (expenseSlices.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Rincian per Kategori", style = MaterialTheme.typography.titleMedium)
                        expenseSlices.forEach { slice ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(slice.category, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    FormatUtils.formatRupiah(slice.amount, hideBalances),
                                    style = MaterialTheme.typography.bodyMedium.merge(TabularAmountStyle),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetricCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.merge(TabularAmountStyle),
                color = accent,
                maxLines = 1
            )
        }
    }
}
