package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DompetKuDao {

    // --- Profiles ---
    @Query("SELECT * FROM profiles ORDER BY createdAt ASC")
    fun observeProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfileById(profileId: Long): ProfileEntity?

    @Query("SELECT * FROM profiles ORDER BY createdAt ASC LIMIT 1")
    suspend fun getFirstProfile(): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE googleUid = :googleUid LIMIT 1")
    suspend fun getProfileByGoogleUid(googleUid: String): ProfileEntity?

    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun getProfileCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :profileId")
    suspend fun deleteProfileById(profileId: Long)

    // --- Wallets ---
    @Query("SELECT * FROM wallets WHERE profileId = :profileId ORDER BY createdAt ASC")
    fun observeWallets(profileId: Long): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE profileId = :profileId ORDER BY createdAt ASC")
    suspend fun getWalletsOnce(profileId: Long): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :walletId LIMIT 1")
    suspend fun getWalletById(walletId: Long): WalletEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallet(wallet: WalletEntity): Long

    @Update
    suspend fun updateWallet(wallet: WalletEntity)

    @Query("UPDATE wallets SET balance = balance + :delta WHERE id = :walletId")
    suspend fun adjustWalletBalance(walletId: Long, delta: Long)

    @Delete
    suspend fun deleteWallet(wallet: WalletEntity)

    // --- Transactions ---
    @Query("SELECT * FROM transactions WHERE profileId = :profileId ORDER BY timestamp DESC, id DESC")
    fun observeTransactions(profileId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE profileId = :profileId ORDER BY timestamp DESC, id DESC")
    suspend fun getTransactionsOnce(profileId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Transaction
    suspend fun recordTransactionAtomic(tx: TransactionEntity): Long {
        val insertedId = insertTransaction(tx)
        when (tx.type) {
            "INCOME" -> adjustWalletBalance(tx.walletId, tx.amount)
            "EXPENSE" -> adjustWalletBalance(tx.walletId, -tx.amount)
            "TRANSFER" -> {
                adjustWalletBalance(tx.walletId, -(tx.amount + tx.adminFee))
                tx.targetWalletId?.let { targetId ->
                    adjustWalletBalance(targetId, tx.amount)
                }
            }
        }
        return insertedId
    }

    @Transaction
    suspend fun deleteTransactionAtomic(txId: Long) {
        val existing = getTransactionById(txId) ?: return
        when (existing.type) {
            "INCOME" -> adjustWalletBalance(existing.walletId, -existing.amount)
            "EXPENSE" -> adjustWalletBalance(existing.walletId, existing.amount)
            "TRANSFER" -> {
                adjustWalletBalance(existing.walletId, existing.amount + existing.adminFee)
                existing.targetWalletId?.let { targetId ->
                    adjustWalletBalance(targetId, -existing.amount)
                }
            }
        }
        deleteTransactionById(txId)
    }

    // --- Budgets ---
    @Query("SELECT * FROM budgets WHERE profileId = :profileId AND monthKey = :monthKey ORDER BY category ASC")
    fun observeBudgets(profileId: Long, monthKey: String): Flow<List<BudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity): Long

    @Update
    suspend fun updateBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :budgetId")
    suspend fun deleteBudgetById(budgetId: Long)

    // --- Savings Goals ---
    @Query("SELECT * FROM savings_goals WHERE profileId = :profileId ORDER BY deadlineMillis ASC")
    fun observeSavingsGoals(profileId: Long): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE id = :goalId LIMIT 1")
    suspend fun getSavingsGoalById(goalId: Long): SavingsGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateSavingsGoal(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals WHERE id = :goalId")
    suspend fun deleteSavingsGoalById(goalId: Long)

    @Transaction
    suspend fun topUpSavingsGoalAtomic(
        goalId: Long,
        amount: Long,
        sourceWalletId: Long?,
        encryptedNote: String
    ) {
        val goal = getSavingsGoalById(goalId) ?: return
        updateSavingsGoal(goal.copy(currentAmount = goal.currentAmount + amount))
        if (sourceWalletId != null) {
            adjustWalletBalance(sourceWalletId, -amount)
            insertTransaction(
                TransactionEntity(
                    profileId = goal.profileId,
                    type = "EXPENSE",
                    amount = amount,
                    category = "Tabungan",
                    walletId = sourceWalletId,
                    timestamp = System.currentTimeMillis(),
                    encryptedNote = encryptedNote
                )
            )
        }
    }

    // --- Debts & Receivables ---
    @Query("SELECT * FROM debts WHERE profileId = :profileId ORDER BY isSettled ASC, dueDateMillis ASC")
    fun observeDebts(profileId: Long): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE profileId = :profileId ORDER BY isSettled ASC, dueDateMillis ASC")
    suspend fun getDebtsOnce(profileId: Long): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :debtId LIMIT 1")
    suspend fun getDebtById(debtId: Long): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity): Long

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :debtId")
    suspend fun deleteDebtById(debtId: Long)

    @Transaction
    suspend fun payDebtInstallmentAtomic(
        debtId: Long,
        paymentAmount: Long,
        walletId: Long?,
        encryptedTxNote: String
    ) {
        val debt = getDebtById(debtId) ?: return
        val newPaid = (debt.paidAmount + paymentAmount).coerceAtMost(debt.totalAmount)
        val settled = newPaid >= debt.totalAmount
        updateDebt(debt.copy(paidAmount = newPaid, isSettled = settled))
        if (walletId != null) {
            val isUtang = debt.debtType == "UTANG"
            val txType = if (isUtang) "EXPENSE" else "INCOME"
            val delta = if (isUtang) -paymentAmount else paymentAmount
            adjustWalletBalance(walletId, delta)
            insertTransaction(
                TransactionEntity(
                    profileId = debt.profileId,
                    type = txType,
                    amount = paymentAmount,
                    category = if (isUtang) "Bayar Utang" else "Terima Piutang",
                    walletId = walletId,
                    timestamp = System.currentTimeMillis(),
                    encryptedNote = encryptedTxNote
                )
            )
        }
    }
}
