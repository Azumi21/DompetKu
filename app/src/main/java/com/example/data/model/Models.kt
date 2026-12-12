package com.example.data.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Mode Terang"),
    DARK("Mode Gelap")
}

enum class WalletType(val label: String) {
    TUNAI("Tunai"),
    BANK("Rekening Bank"),
    EWALLET("E-Wallet"),
    INVESTASI("Investasi")
}

enum class TransactionType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran"),
    TRANSFER("Transfer")
}

enum class DebtType(val label: String) {
    UTANG("Utang Saya"),
    PIUTANG("Piutang")
}

enum class ReportPeriod(val label: String) {
    THIS_MONTH("Bulan Ini"),
    LAST_MONTH("Bulan Lalu"),
    LAST_3_MONTHS("3 Bulan"),
    ALL_TIME("Semua Waktu")
}

data class Profile(
    val id: Long,
    val name: String,
    val googleUid: String?,
    val email: String,
    val isDefaultPin: Boolean,
    val avatarColorHex: Long,
    val createdAt: Long
)

data class Wallet(
    val id: Long,
    val profileId: Long,
    val name: String,
    val type: WalletType,
    val balance: Long,
    val accountNumber: String,
    val notes: String,
    val colorHex: Long,
    val createdAt: Long
)

data class FinanceTransaction(
    val id: Long,
    val profileId: Long,
    val type: TransactionType,
    val amount: Long,
    val adminFee: Long,
    val category: String,
    val walletId: Long,
    val targetWalletId: Long?,
    val timestamp: Long,
    val note: String
)

data class Budget(
    val id: Long,
    val profileId: Long,
    val category: String,
    val limitAmount: Long,
    val monthKey: String
)

data class BudgetProgress(
    val budget: Budget,
    val spentAmount: Long
) {
    val ratio: Float
        get() = if (budget.limitAmount <= 0L) 0f else (spentAmount.toFloat() / budget.limitAmount.toFloat())
}

data class SavingsGoal(
    val id: Long,
    val profileId: Long,
    val name: String,
    val targetAmount: Long,
    val currentAmount: Long,
    val deadlineMillis: Long,
    val walletId: Long?,
    val colorHex: Long
) {
    val progressRatio: Float
        get() = if (targetAmount <= 0L) 0f else (currentAmount.toFloat() / targetAmount.toFloat()).coerceIn(0f, 1f)
}

data class DebtRecord(
    val id: Long,
    val profileId: Long,
    val type: DebtType,
    val personName: String,
    val contact: String,
    val totalAmount: Long,
    val paidAmount: Long,
    val dueDateMillis: Long,
    val note: String,
    val isSettled: Boolean
) {
    val remainingAmount: Long
        get() = (totalAmount - paidAmount).coerceAtLeast(0L)
    val progressRatio: Float
        get() = if (totalAmount <= 0L) 1f else (paidAmount.toFloat() / totalAmount.toFloat()).coerceIn(0f, 1f)
}

object FinanceCategories {
    val expenseCategories = listOf(
        "Makan & Minum",
        "Transportasi",
        "Belanja",
        "Tagihan & Utilitas",
        "Kesehatan",
        "Hiburan",
        "Pendidikan",
        "Keluarga",
        "Tabungan",
        "Bayar Utang",
        "Lainnya"
    )

    val incomeCategories = listOf(
        "Gaji",
        "Bonus & Tunjangan",
        "Bisnis & Usaha",
        "Investasi",
        "Hadiah",
        "Terima Piutang",
        "Lainnya"
    )

    val categoryColors = mapOf(
        "Makan & Minum" to 0xFFE65100L,
        "Transportasi" to 0xFF0277BDL,
        "Belanja" to 0xFF8E24AAL,
        "Tagihan & Utilitas" to 0xFFD81B60L,
        "Kesehatan" to 0xFF00897BL,
        "Hiburan" to 0xFFF9A825L,
        "Pendidikan" to 0xFF3949ABL,
        "Keluarga" to 0xFF6D4C41L,
        "Tabungan" to 0xFF0E7C5BL,
        "Bayar Utang" to 0xFFC62828L,
        "Gaji" to 0xFF0E7C5BL,
        "Bonus & Tunjangan" to 0xFF2E7D32L,
        "Bisnis & Usaha" to 0xFF1565C0L,
        "Investasi" to 0xFFD4AF37L,
        "Lainnya" to 0xFF546E7AL
    )
}

object FormatUtils {
    private val idrLocale = Locale("id", "ID")
    private val currencyFormat = NumberFormat.getNumberInstance(idrLocale)

    fun formatRupiah(amount: Long, hide: Boolean = false): String {
        if (hide) return "Rp •••••••"
        val sign = if (amount < 0) "-" else ""
        val absVal = kotlin.math.abs(amount)
        return "${sign}Rp ${currencyFormat.format(absVal)}"
    }

    fun formatCompactRupiah(amount: Long): String {
        val absVal = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000_000L -> "${sign}Rp ${String.format(idrLocale, "%.1fM", absVal / 1_000_000_000.0)}"
            absVal >= 1_000_000L -> "${sign}Rp ${String.format(idrLocale, "%.1fJt", absVal / 1_000_000.0)}"
            absVal >= 1_000L -> "${sign}Rp ${String.format(idrLocale, "%.0fRb", absVal / 1_000.0)}"
            else -> "${sign}Rp $absVal"
        }
    }

    fun formatDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", idrLocale)
        return sdf.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", idrLocale)
        return sdf.format(Date(millis))
    }

    fun currentMonthKey(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date(millis))
    }

    fun monthLabel(monthKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM", Locale.US)
            val formatter = SimpleDateFormat("MMMM yyyy", idrLocale)
            val date = parser.parse(monthKey) ?: return monthKey
            formatter.format(date)
        } catch (_: Exception) {
            monthKey
        }
    }

    fun periodBounds(period: ReportPeriod): Pair<Long, Long> {
        val now = Calendar.getInstance()
        val end = now.timeInMillis
        val startCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when (period) {
            ReportPeriod.THIS_MONTH -> {
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                startCal.timeInMillis to end
            }
            ReportPeriod.LAST_MONTH -> {
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                val endLastMonth = startCal.timeInMillis - 1L
                startCal.add(Calendar.MONTH, -1)
                startCal.timeInMillis to endLastMonth
            }
            ReportPeriod.LAST_3_MONTHS -> {
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                startCal.add(Calendar.MONTH, -2)
                startCal.timeInMillis to end
            }
            ReportPeriod.ALL_TIME -> 0L to end
        }
    }

    fun maskAccountNumber(accountNumber: String): String {
        val trimmed = accountNumber.trim()
        if (trimmed.length <= 4) return trimmed
        return "•••• " + trimmed.takeLast(4)
    }
}
