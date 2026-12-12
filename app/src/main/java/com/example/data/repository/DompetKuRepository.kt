package com.example.data.repository

import com.example.data.local.BudgetEntity
import com.example.data.local.DebtEntity
import com.example.data.local.DompetKuDao
import com.example.data.local.ProfileEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.WalletEntity
import com.example.data.model.Budget
import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.FinanceTransaction
import com.example.data.model.Profile
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.data.model.Wallet
import com.example.data.model.WalletType
import com.example.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DompetKuRepository(
    private val dao: DompetKuDao,
    private val crypto: CryptoManager
) {

    // --- Profile & PIN Security ---

    fun observeProfiles(): Flow<List<Profile>> =
        dao.observeProfiles().map { list -> list.map { it.toDomain() } }

    suspend fun ensureDefaultProfileSeeded(): Profile {
        if (dao.getProfileCount() == 0) {
            val salt = crypto.generateSalt()
            val hash = crypto.hashPin(CryptoManager.DEFAULT_PIN, salt)
            val id = dao.insertProfile(
                ProfileEntity(
                    name = "Akun Utama",
                    googleUid = null,
                    encryptedEmail = "",
                    pinHash = hash,
                    pinSalt = salt,
                    isDefaultPin = true,
                    avatarColorHex = 0xFF0E7C5B
                )
            )
            return dao.getProfileById(id)!!.toDomain()
        }
        return dao.getProfileById(1L)?.toDomain()
            ?: throw IllegalStateException("Profil gagal dimuat")
    }

    suspend fun createProfile(
        name: String,
        pin: String = CryptoManager.DEFAULT_PIN,
        googleUid: String? = null,
        email: String = "",
        avatarColorHex: Long = 0xFF0E7C5B
    ): Profile {
        val cleanPin = if (pin.length == 6 && pin.all { it.isDigit() }) pin else CryptoManager.DEFAULT_PIN
        val salt = crypto.generateSalt()
        val hash = crypto.hashPin(cleanPin, salt)
        val id = dao.insertProfile(
            ProfileEntity(
                name = name.trim().ifEmpty { "Akun Baru" },
                googleUid = googleUid,
                encryptedEmail = crypto.encrypt(email.trim()),
                pinHash = hash,
                pinSalt = salt,
                isDefaultPin = cleanPin == CryptoManager.DEFAULT_PIN,
                avatarColorHex = avatarColorHex
            )
        )
        return dao.getProfileById(id)!!.toDomain()
    }

    suspend fun getOrCreateGoogleProfile(
        googleUid: String,
        displayName: String,
        email: String
    ): Profile {
        val existing = dao.getProfileByGoogleUid(googleUid)
        if (existing != null) {
            val updated = existing.copy(
                name = displayName.ifBlank { existing.name },
                encryptedEmail = if (email.isNotBlank()) crypto.encrypt(email) else existing.encryptedEmail
            )
            dao.updateProfile(updated)
            return updated.toDomain()
        }
        return createProfile(
            name = displayName.ifBlank { "Akun Google" },
            pin = CryptoManager.DEFAULT_PIN,
            googleUid = googleUid,
            email = email,
            avatarColorHex = 0xFF1565C0
        )
    }

    suspend fun linkProfileToGoogle(profileId: Long, googleUid: String, email: String) {
        val existing = dao.getProfileById(profileId) ?: return
        dao.updateProfile(
            existing.copy(
                googleUid = googleUid,
                encryptedEmail = crypto.encrypt(email)
            )
        )
    }

    suspend fun verifyPin(profileId: Long, pinInput: String): Boolean {
        val entity = dao.getProfileById(profileId) ?: return false
        return crypto.verifyPin(pinInput, entity.pinSalt, entity.pinHash)
    }

    suspend fun changePin(profileId: Long, currentPin: String, newPin: String): Result<Unit> {
        if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("PIN harus terdiri dari 6 digit angka."))
        }
        val entity = dao.getProfileById(profileId)
            ?: return Result.failure(IllegalStateException("Akun tidak ditemukan."))
        if (!crypto.verifyPin(currentPin, entity.pinSalt, entity.pinHash)) {
            return Result.failure(IllegalArgumentException("PIN lama tidak sesuai."))
        }
        val newSalt = crypto.generateSalt()
        val newHash = crypto.hashPin(newPin, newSalt)
        dao.updateProfile(
            entity.copy(
                pinHash = newHash,
                pinSalt = newSalt,
                isDefaultPin = newPin == CryptoManager.DEFAULT_PIN
            )
        )
        return Result.success(Unit)
    }

    suspend fun deleteProfile(profileId: Long): Result<Unit> {
        if (dao.getProfileCount() <= 1) {
            return Result.failure(IllegalStateException("Minimal harus ada satu akun di DompetKu."))
        }
        dao.deleteProfileById(profileId)
        return Result.success(Unit)
    }

    // --- Wallets (Rekening) ---

    fun observeWallets(profileId: Long): Flow<List<Wallet>> =
        dao.observeWallets(profileId).map { list -> list.map { it.toDomain() } }

    suspend fun getWalletsOnce(profileId: Long): List<Wallet> =
        dao.getWalletsOnce(profileId).map { it.toDomain() }

    suspend fun saveWallet(
        id: Long = 0L,
        profileId: Long,
        name: String,
        type: WalletType,
        balance: Long,
        accountNumber: String,
        notes: String,
        colorHex: Long
    ) {
        val entity = WalletEntity(
            id = id,
            profileId = profileId,
            name = name.trim(),
            walletType = type.name,
            balance = balance,
            encryptedAccountNumber = crypto.encrypt(accountNumber.trim()),
            encryptedNotes = crypto.encrypt(notes.trim()),
            colorHex = colorHex
        )
        if (id == 0L) dao.insertWallet(entity) else dao.updateWallet(entity)
    }

    suspend fun deleteWallet(wallet: Wallet) {
        dao.deleteWallet(
            WalletEntity(
                id = wallet.id,
                profileId = wallet.profileId,
                name = wallet.name,
                walletType = wallet.type.name,
                balance = wallet.balance,
                encryptedAccountNumber = "",
                encryptedNotes = "",
                colorHex = wallet.colorHex,
                createdAt = wallet.createdAt
            )
        )
    }

    // --- Transactions ---

    fun observeTransactions(profileId: Long): Flow<List<FinanceTransaction>> =
        dao.observeTransactions(profileId).map { list -> list.map { it.toDomain() } }

    suspend fun getTransactionsOnce(profileId: Long): List<FinanceTransaction> =
        dao.getTransactionsOnce(profileId).map { it.toDomain() }

    suspend fun recordTransaction(
        profileId: Long,
        type: TransactionType,
        amount: Long,
        adminFee: Long = 0L,
        category: String,
        walletId: Long,
        targetWalletId: Long? = null,
        timestamp: Long = System.currentTimeMillis(),
        note: String = ""
    ) {
        dao.recordTransactionAtomic(
            TransactionEntity(
                profileId = profileId,
                type = type.name,
                amount = amount,
                adminFee = if (type == TransactionType.TRANSFER) adminFee else 0L,
                category = if (type == TransactionType.TRANSFER) "Transfer" else category,
                walletId = walletId,
                targetWalletId = if (type == TransactionType.TRANSFER) targetWalletId else null,
                timestamp = timestamp,
                encryptedNote = crypto.encrypt(note.trim())
            )
        )
    }

    suspend fun deleteTransaction(txId: Long) {
        dao.deleteTransactionAtomic(txId)
    }

    // --- Budgets ---

    fun observeBudgets(profileId: Long, monthKey: String): Flow<List<Budget>> =
        dao.observeBudgets(profileId, monthKey).map { list -> list.map { it.toDomain() } }

    suspend fun saveBudget(
        id: Long = 0L,
        profileId: Long,
        category: String,
        limitAmount: Long,
        monthKey: String
    ) {
        val entity = BudgetEntity(
            id = id,
            profileId = profileId,
            category = category,
            limitAmount = limitAmount,
            monthKey = monthKey
        )
        if (id == 0L) dao.insertBudget(entity) else dao.updateBudget(entity)
    }

    suspend fun deleteBudget(budgetId: Long) = dao.deleteBudgetById(budgetId)

    // --- Savings Goals ---

    fun observeSavingsGoals(profileId: Long): Flow<List<SavingsGoal>> =
        dao.observeSavingsGoals(profileId).map { list -> list.map { it.toDomain() } }

    suspend fun saveSavingsGoal(
        id: Long = 0L,
        profileId: Long,
        name: String,
        targetAmount: Long,
        currentAmount: Long,
        deadlineMillis: Long,
        walletId: Long?,
        colorHex: Long
    ) {
        val entity = SavingsGoalEntity(
            id = id,
            profileId = profileId,
            name = name.trim(),
            targetAmount = targetAmount,
            currentAmount = currentAmount,
            deadlineMillis = deadlineMillis,
            walletId = walletId,
            colorHex = colorHex
        )
        if (id == 0L) dao.insertSavingsGoal(entity) else dao.updateSavingsGoal(entity)
    }

    suspend fun topUpSavingsGoal(goalId: Long, amount: Long, sourceWalletId: Long?, note: String) {
        dao.topUpSavingsGoalAtomic(
            goalId = goalId,
            amount = amount,
            sourceWalletId = sourceWalletId,
            encryptedNote = crypto.encrypt(note.ifBlank { "Isi target tabungan" })
        )
    }

    suspend fun deleteSavingsGoal(goalId: Long) = dao.deleteSavingsGoalById(goalId)

    // --- Debts & Receivables ---

    fun observeDebts(profileId: Long): Flow<List<DebtRecord>> =
        dao.observeDebts(profileId).map { list -> list.map { it.toDomain() } }

    suspend fun getDebtsOnce(profileId: Long): List<DebtRecord> =
        dao.getDebtsOnce(profileId).map { it.toDomain() }

    suspend fun saveDebt(
        id: Long = 0L,
        profileId: Long,
        type: DebtType,
        personName: String,
        contact: String,
        totalAmount: Long,
        paidAmount: Long,
        dueDateMillis: Long,
        note: String
    ) {
        val entity = DebtEntity(
            id = id,
            profileId = profileId,
            debtType = type.name,
            personName = personName.trim(),
            encryptedContact = crypto.encrypt(contact.trim()),
            totalAmount = totalAmount,
            paidAmount = paidAmount,
            dueDateMillis = dueDateMillis,
            encryptedNote = crypto.encrypt(note.trim()),
            isSettled = paidAmount >= totalAmount
        )
        if (id == 0L) dao.insertDebt(entity) else dao.updateDebt(entity)
    }

    suspend fun payDebtInstallment(
        debtId: Long,
        paymentAmount: Long,
        walletId: Long?,
        personName: String
    ) {
        dao.payDebtInstallmentAtomic(
            debtId = debtId,
            paymentAmount = paymentAmount,
            walletId = walletId,
            encryptedTxNote = crypto.encrypt("Cicilan dengan $personName")
        )
    }

    suspend fun deleteDebt(debtId: Long) = dao.deleteDebtById(debtId)

    // --- Mapping helpers ---

    private fun ProfileEntity.toDomain() = Profile(
        id = id,
        name = name,
        googleUid = googleUid,
        email = crypto.decrypt(encryptedEmail),
        isDefaultPin = isDefaultPin,
        avatarColorHex = avatarColorHex,
        createdAt = createdAt
    )

    private fun WalletEntity.toDomain() = Wallet(
        id = id,
        profileId = profileId,
        name = name,
        type = WalletType.entries.firstOrNull { it.name == walletType } ?: WalletType.TUNAI,
        balance = balance,
        accountNumber = crypto.decrypt(encryptedAccountNumber),
        notes = crypto.decrypt(encryptedNotes),
        colorHex = colorHex,
        createdAt = createdAt
    )

    private fun TransactionEntity.toDomain() = FinanceTransaction(
        id = id,
        profileId = profileId,
        type = TransactionType.entries.firstOrNull { it.name == type } ?: TransactionType.EXPENSE,
        amount = amount,
        adminFee = adminFee,
        category = category,
        walletId = walletId,
        targetWalletId = targetWalletId,
        timestamp = timestamp,
        note = crypto.decrypt(encryptedNote)
    )

    private fun BudgetEntity.toDomain() = Budget(
        id = id,
        profileId = profileId,
        category = category,
        limitAmount = limitAmount,
        monthKey = monthKey
    )

    private fun SavingsGoalEntity.toDomain() = SavingsGoal(
        id = id,
        profileId = profileId,
        name = name,
        targetAmount = targetAmount,
        currentAmount = currentAmount,
        deadlineMillis = deadlineMillis,
        walletId = walletId,
        colorHex = colorHex
    )

    private fun DebtEntity.toDomain() = DebtRecord(
        id = id,
        profileId = profileId,
        type = DebtType.entries.firstOrNull { it.name == debtType } ?: DebtType.UTANG,
        personName = personName,
        contact = crypto.decrypt(encryptedContact),
        totalAmount = totalAmount,
        paidAmount = paidAmount,
        dueDateMillis = dueDateMillis,
        note = crypto.decrypt(encryptedNote),
        isSettled = isSettled
    )
}
