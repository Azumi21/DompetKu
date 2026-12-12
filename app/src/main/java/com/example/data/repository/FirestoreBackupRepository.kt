package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.model.DebtRecord
import com.example.data.model.FinanceTransaction
import com.example.data.model.Profile
import com.example.data.model.Wallet
import com.example.security.CryptoManager
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class BackupSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profileName: String = "",
    val accountCount: Long = 0L,
    val transactionCount: Long = 0L,
    val netWorthIdr: Long = 0L,
    val encryptedPayload: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class FirestoreBackupRepository(
    private val db: FirebaseFirestore?,
    private val crypto: CryptoManager
) {
    constructor(context: Context, crypto: CryptoManager) : this(
        runCatching {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }.onFailure { err ->
            Log.w("FirestoreBackup", "FirebaseFirestore tidak tersedia saat startup", err)
        }.getOrNull(),
        crypto
    )

    private val auth: FirebaseAuth? = runCatching { Firebase.auth }
        .onFailure { err -> Log.w("FirestoreBackup", "FirebaseAuth tidak tersedia saat startup", err) }
        .getOrNull()

    private fun requireDb(): FirebaseFirestore {
        return db ?: throw IllegalStateException("Layanan Cloud Firestore belum siap di perangkat ini.")
    }

    private fun requireUserId(): String {
        return auth?.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google sebelum mencadangkan ke Cloud.")
    }

    fun observeBackups(): Flow<List<BackupSnapshot>> = flow {
        val firestore = db
        val uid = auth?.currentUser?.uid
        if (firestore == null || uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/backups"
        emitAll(
            firestore.collection("users").document(uid).collection("backups")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BackupSnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth?.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncUserProfileMetadata(): Result<Unit> {
        val firestore = db ?: return Result.failure(IllegalStateException("Firestore tidak tersedia."))
        val user = auth?.currentUser
            ?: return Result.failure(IllegalStateException("Belum masuk dengan Google."))
        val docPath = "users/${user.uid}"
        return try {
            val docRef = firestore.collection("users").document(user.uid)
            val existing = docRef.get().await()
            val displayName = (user.displayName ?: "Pengguna DompetKu").take(80).ifBlank { "Pengguna" }
            val email = user.email?.take(120)
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) {
                    updates["email"] = email
                }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to user.uid,
                    "displayName" to displayName,
                    "email" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun uploadEncryptedBackup(
        profile: Profile,
        wallets: List<Wallet>,
        transactions: List<FinanceTransaction>,
        debts: List<DebtRecord>
    ): Result<Unit> {
        var docPath = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/backups"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            syncUserProfileMetadata()

            val backupId = "profile_${profile.id}"
            val docRef = firestore.collection("users").document(uid).collection("backups").document(backupId)
            docPath = docRef.path

            val netWorth = wallets.sumOf { it.balance }
            val json = JSONObject().apply {
                put("profileName", profile.name)
                put("exportedAt", System.currentTimeMillis())
                put("wallets", JSONArray().apply {
                    wallets.forEach { w ->
                        put(JSONObject().apply {
                            put("name", w.name)
                            put("type", w.type.name)
                            put("balance", w.balance)
                        })
                    }
                })
                put("transactionCount", transactions.size)
                put("debtCount", debts.size)
            }.toString()

            val encryptedPayload = crypto.encrypt(json).take(195000)
            val safeProfileName = profile.name.take(80).ifBlank { "Akun Utama" }

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "profileName" to safeProfileName,
                        "accountCount" to wallets.size.toLong(),
                        "transactionCount" to transactions.size.toLong(),
                        "netWorthIdr" to netWorth,
                        "encryptedPayload" to encryptedPayload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "profileName" to safeProfileName,
                        "accountCount" to wallets.size.toLong(),
                        "transactionCount" to transactions.size.toLong(),
                        "netWorthIdr" to netWorth,
                        "encryptedPayload" to encryptedPayload,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
