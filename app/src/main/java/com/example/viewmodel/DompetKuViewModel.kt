package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ThemePreferences
import com.example.data.model.BudgetProgress
import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.FinanceTransaction
import com.example.data.model.FormatUtils
import com.example.data.model.Profile
import com.example.data.model.SavingsGoal
import com.example.data.model.ThemeMode
import com.example.data.model.TransactionType
import com.example.data.model.Wallet
import com.example.data.model.WalletType
import com.example.data.repository.BackupSnapshot
import com.example.data.repository.DompetKuRepository
import com.example.data.repository.FirestoreBackupRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DompetKuViewModel(
    private val repo: DompetKuRepository,
    private val backupRepo: FirestoreBackupRepository,
    private val prefs: ThemePreferences
) : ViewModel() {

    private val auth: FirebaseAuth? = runCatching { Firebase.auth }
        .onFailure { err -> Log.w("DompetKuVM", "FirebaseAuth tidak tersedia", err) }
        .getOrNull()

    private val _selectedProfileId = MutableStateFlow<Long?>(null)
    val selectedProfileId: StateFlow<Long?> = _selectedProfileId.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _isBackingUp = MutableStateFlow(false)
    val isBackingUp: StateFlow<Boolean> = _isBackingUp.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages = _uiMessages.asSharedFlow()

    val currentMonthKey: StateFlow<String> = MutableStateFlow(FormatUtils.currentMonthKey())

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .catch { emit(ThemeMode.SYSTEM) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val hideBalances: StateFlow<Boolean> = prefs.hideBalances
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val profiles: StateFlow<List<Profile>> = repo.observeProfiles()
        .catch { err ->
            Log.e("DompetKuVM", "Gagal memuat daftar profil", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProfile: StateFlow<Profile?> = combine(profiles, selectedProfileId) { list, selId ->
        list.firstOrNull { it.id == selId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val firebaseUser: StateFlow<FirebaseUser?> = callbackFlow {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { fa ->
            trySend(fa.currentUser)
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), auth?.currentUser)

    val wallets: StateFlow<List<Wallet>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList()) else repo.observeWallets(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<FinanceTransaction>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList()) else repo.observeTransactions(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgets: StateFlow<List<BudgetProgress>> = combine(
        activeProfile,
        currentMonthKey
    ) { profile, monthKey -> profile to monthKey }
        .flatMapLatest { (profile, monthKey) ->
            if (profile == null) {
                flowOf(emptyList())
            } else {
                combine(
                    repo.observeBudgets(profile.id, monthKey),
                    repo.observeTransactions(profile.id)
                ) { budgetList, txList ->
                    val monthExpenses = txList.filter {
                        it.type == TransactionType.EXPENSE &&
                            FormatUtils.currentMonthKey(it.timestamp) == monthKey
                    }
                    budgetList.map { b ->
                        val spent = monthExpenses
                            .filter { it.category == b.category }
                            .sumOf { it.amount }
                        BudgetProgress(budget = b, spentAmount = spent)
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savingsGoals: StateFlow<List<SavingsGoal>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList()) else repo.observeSavingsGoals(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debts: StateFlow<List<DebtRecord>> = activeProfile
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList()) else repo.observeDebts(profile.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudBackups: StateFlow<List<BackupSnapshot>> = firebaseUser
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(emptyList())
            } else {
                backupRepo.observeBackups()
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w("DompetKuVM", "Gagal memuat daftar cadangan cloud", firestoreError ?: error)
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            try {
                val defaultProfile = repo.ensureDefaultProfileSeeded()
                prefs.activeProfileId
                    .catch { emit(null) }
                    .collect { savedId ->
                        if (_selectedProfileId.value == null) {
                            _selectedProfileId.value = savedId ?: defaultProfile.id
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DompetKuVM", "Gagal menginisialisasi akun awal", e)
                _uiMessages.emit("Gagal memuat database lokal: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    fun selectProfile(profileId: Long, requirePin: Boolean = true) {
        viewModelScope.launch {
            _selectedProfileId.value = profileId
            prefs.setActiveProfileId(profileId)
            _pinError.value = null
            if (requirePin) {
                _isUnlocked.value = false
            }
        }
    }

    fun clearPinError() {
        _pinError.value = null
    }

    fun submitPin(pinInput: String) {
        val profile = activeProfile.value ?: return
        viewModelScope.launch {
            val ok = repo.verifyPin(profile.id, pinInput)
            if (ok) {
                _pinError.value = null
                _isUnlocked.value = true
            } else {
                _pinError.value = "PIN salah. Coba lagi (PIN default: 123456)."
            }
        }
    }

    fun lockApp() {
        _isUnlocked.value = false
        _pinError.value = null
    }

    fun onGoogleSignedIn(user: FirebaseUser) {
        viewModelScope.launch {
            val profile = repo.getOrCreateGoogleProfile(
                googleUid = user.uid,
                displayName = user.displayName ?: "Akun Google",
                email = user.email ?: ""
            )
            _selectedProfileId.value = profile.id
            prefs.setActiveProfileId(profile.id)
            _pinError.value = null
            _isUnlocked.value = true
            backupRepo.syncUserProfileMetadata()
            _uiMessages.emit("Masuk sebagai ${profile.name}")
        }
    }

    fun createNewProfile(name: String, pin: String, colorHex: Long) {
        viewModelScope.launch {
            val created = repo.createProfile(name = name, pin = pin, avatarColorHex = colorHex)
            _selectedProfileId.value = created.id
            prefs.setActiveProfileId(created.id)
            _isUnlocked.value = false
            _pinError.value = null
            _uiMessages.emit("Akun '${created.name}' dibuat. Masukkan PIN untuk membuka.")
        }
    }

    fun changeActiveProfilePin(currentPin: String, newPin: String) {
        val profile = activeProfile.value ?: return
        viewModelScope.launch {
            val result = repo.changePin(profile.id, currentPin, newPin)
            result.onSuccess {
                _uiMessages.emit("PIN akun '${profile.name}' berhasil diperbarui.")
            }.onFailure { err ->
                _uiMessages.emit(err.message ?: "Gagal mengubah PIN.")
            }
        }
    }

    fun deleteProfile(profileId: Long) {
        viewModelScope.launch {
            val result = repo.deleteProfile(profileId)
            result.onSuccess {
                _isUnlocked.value = false
                _uiMessages.emit("Akun dihapus.")
            }.onFailure { err ->
                _uiMessages.emit(err.message ?: "Tidak dapat menghapus akun.")
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun toggleHideBalances() {
        viewModelScope.launch { prefs.setHideBalances(!hideBalances.value) }
    }

    // --- Wallets ---

    fun saveWallet(
        id: Long = 0L,
        name: String,
        type: WalletType,
        balance: Long,
        accountNumber: String,
        notes: String,
        colorHex: Long
    ) {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.saveWallet(id, profileId, name, type, balance, accountNumber, notes, colorHex)
            _uiMessages.emit(if (id == 0L) "Rekening ditambahkan" else "Rekening diperbarui")
        }
    }

    fun deleteWallet(wallet: Wallet) {
        viewModelScope.launch {
            repo.deleteWallet(wallet)
            _uiMessages.emit("Rekening '${wallet.name}' dihapus")
        }
    }

    // --- Transactions ---

    fun recordTransaction(
        type: TransactionType,
        amount: Long,
        adminFee: Long = 0L,
        category: String,
        walletId: Long,
        targetWalletId: Long? = null,
        timestamp: Long = System.currentTimeMillis(),
        note: String = ""
    ) {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.recordTransaction(
                profileId = profileId,
                type = type,
                amount = amount,
                adminFee = adminFee,
                category = category,
                walletId = walletId,
                targetWalletId = targetWalletId,
                timestamp = timestamp,
                note = note
            )
            _uiMessages.emit("${type.label} berhasil dicatat")
        }
    }

    fun deleteTransaction(txId: Long) {
        viewModelScope.launch {
            repo.deleteTransaction(txId)
            _uiMessages.emit("Transaksi dihapus & saldo disesuaikan")
        }
    }

    // --- Budgets ---

    fun saveBudget(id: Long = 0L, category: String, limitAmount: Long) {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.saveBudget(id, profileId, category, limitAmount, currentMonthKey.value)
            _uiMessages.emit("Budget '$category' disimpan")
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch {
            repo.deleteBudget(budgetId)
            _uiMessages.emit("Budget dihapus")
        }
    }

    // --- Savings Goals ---

    fun saveSavingsGoal(
        id: Long = 0L,
        name: String,
        targetAmount: Long,
        currentAmount: Long,
        deadlineMillis: Long,
        walletId: Long?,
        colorHex: Long
    ) {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.saveSavingsGoal(id, profileId, name, targetAmount, currentAmount, deadlineMillis, walletId, colorHex)
            _uiMessages.emit("Target tabungan '$name' disimpan")
        }
    }

    fun topUpSavingsGoal(goalId: Long, amount: Long, sourceWalletId: Long?, note: String) {
        viewModelScope.launch {
            repo.topUpSavingsGoal(goalId, amount, sourceWalletId, note)
            _uiMessages.emit("Dana tabungan berhasil ditambahkan")
        }
    }

    fun deleteSavingsGoal(goalId: Long) {
        viewModelScope.launch {
            repo.deleteSavingsGoal(goalId)
            _uiMessages.emit("Target tabungan dihapus")
        }
    }

    // --- Debts & Receivables ---

    fun saveDebt(
        id: Long = 0L,
        type: DebtType,
        personName: String,
        contact: String,
        totalAmount: Long,
        paidAmount: Long,
        dueDateMillis: Long,
        note: String
    ) {
        val profileId = activeProfile.value?.id ?: return
        viewModelScope.launch {
            repo.saveDebt(id, profileId, type, personName, contact, totalAmount, paidAmount, dueDateMillis, note)
            _uiMessages.emit("Catatan ${type.label} disimpan")
        }
    }

    fun payDebtInstallment(debt: DebtRecord, paymentAmount: Long, walletId: Long?) {
        viewModelScope.launch {
            repo.payDebtInstallment(debt.id, paymentAmount, walletId, debt.personName)
            _uiMessages.emit("Pembayaran dengan ${debt.personName} dicatat")
        }
    }

    fun deleteDebt(debtId: Long) {
        viewModelScope.launch {
            repo.deleteDebt(debtId)
            _uiMessages.emit("Catatan utang/piutang dihapus")
        }
    }

    // --- Cloud Backup ---

    fun backupActiveProfileToCloud() {
        val profile = activeProfile.value ?: return
        viewModelScope.launch {
            _isBackingUp.value = true
            val result = backupRepo.uploadEncryptedBackup(
                profile = profile,
                wallets = wallets.value,
                transactions = transactions.value,
                debts = debts.value
            )
            _isBackingUp.value = false
            result.onSuccess {
                _uiMessages.emit("Cadangan terenkripsi berhasil diunggah ke Cloud")
            }.onFailure { err ->
                _uiMessages.emit(err.message ?: "Gagal mengunggah cadangan ke Cloud")
            }
        }
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch { _uiMessages.emit(message) }
    }
}
