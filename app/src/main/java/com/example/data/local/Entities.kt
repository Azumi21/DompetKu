package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val googleUid: String? = null,
    val encryptedEmail: String = "",
    val pinHash: String,
    val pinSalt: String,
    val isDefaultPin: Boolean = true,
    val avatarColorHex: Long = 0xFF0E7C5B,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wallets",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val walletType: String, // TUNAI, BANK, EWALLET, INVESTASI
    val balance: Long,
    val encryptedAccountNumber: String = "",
    val encryptedNotes: String = "",
    val colorHex: Long = 0xFF0E7C5B,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId"), Index("walletId"), Index("timestamp")]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val type: String, // INCOME, EXPENSE, TRANSFER
    val amount: Long,
    val adminFee: Long = 0L,
    val category: String,
    val walletId: Long,
    val targetWalletId: Long? = null,
    val timestamp: Long,
    val encryptedNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val category: String,
    val limitAmount: Long,
    val monthKey: String, // YYYY-MM
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "savings_goals",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val targetAmount: Long,
    val currentAmount: Long = 0L,
    val deadlineMillis: Long,
    val walletId: Long? = null,
    val colorHex: Long = 0xFF0E7C5B,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "debts",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val debtType: String, // UTANG, PIUTANG
    val personName: String,
    val encryptedContact: String = "",
    val totalAmount: Long,
    val paidAmount: Long = 0L,
    val dueDateMillis: Long,
    val encryptedNote: String = "",
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
