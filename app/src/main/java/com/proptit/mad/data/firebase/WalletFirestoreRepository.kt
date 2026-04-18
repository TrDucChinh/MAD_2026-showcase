package com.proptit.mad.data.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.proptit.mad.domain.model.HomeWalletSnapshot
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.domain.model.Wallet
import com.proptit.mad.domain.repository.WalletRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletFirestoreRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : WalletRepository {
    override fun createWallet(
        userId: String,
        onSuccess: (walletId: String) -> Unit,
        onError: (String) -> Unit,
    ) {
        val docRef = firestore.collection(COLLECTION_WALLETS).document()
        val data = hashMapOf<String, Any>(
            KEY_ID to docRef.id,
            KEY_USER_ID to userId,
            KEY_NAME to DEFAULT_WALLET_NAME,
            KEY_BALANCE to DEFAULT_BALANCE,
            KEY_TOTAL_SPENDING to DEFAULT_BALANCE,
        )
        docRef.set(data)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    val err = task.exception?.message ?: "Tạo wallet thất bại"
                    Timber.e(task.exception, "createWallet: set() failed userId=%s", userId)
                    onError(err)
                    return@addOnCompleteListener
                }
                Timber.d("createWallet: OK walletId=%s userId=%s", docRef.id, userId)
                onSuccess(docRef.id)
            }
    }

    override suspend fun getWalletByUserId(userId: String): Wallet? {
        return try {
            val walletDoc = firestore.collection(COLLECTION_WALLETS)
                .whereEqualTo(KEY_USER_ID, userId)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull() ?: return null
            val walletId = walletDoc.getString(KEY_ID) ?: walletDoc.id
            Wallet(
                id = walletId,
                userId = walletDoc.getString(KEY_USER_ID).orEmpty(),
                name = walletDoc.getString(KEY_NAME) ?: DEFAULT_WALLET_NAME,
                balance = walletDoc.getDouble(KEY_BALANCE) ?: DEFAULT_BALANCE,
                totalSpending = walletDoc.getDouble(KEY_TOTAL_SPENDING) ?: DEFAULT_BALANCE,
            )
        } catch (e: Exception) {
            Timber.e(e, "getWalletByUserId: lỗi userId=%s", userId)
            null
        }
    }

    override suspend fun getTotalSpending(walletId: String): Double {
        return try {
            firestore.collection(COLLECTION_WALLETS)
                .document(walletId)
                .get()
                .await()
                .getDouble(KEY_TOTAL_SPENDING) ?: 0.0
        } catch (e: Exception) {
            Timber.e(e, "getTotalSpending: lỗi walletId=%s", walletId)
            0.0
        }
    }

    override suspend fun getTotalIncome(walletId: String): Double {
        return try {
            val doc = firestore.collection(COLLECTION_WALLETS)
                .document(walletId)
                .get()
                .await()
            doc.getDouble(KEY_TOTAL_INCOME) ?: 0.0
        } catch (e: Exception) {
            Timber.e(e, "getTotalIncome: lỗi walletId=%s", walletId)
            0.0
        }
    }

    override suspend fun getMonthlySpending(walletId: String, month: Int, year: Int): Double {
        return try {
            val fieldKey = "monthly_spending_%04d_%02d".format(year, month)
            val doc = firestore.collection(COLLECTION_WALLETS)
                .document(walletId)
                .get()
                .await()
            doc.getDouble(fieldKey) ?: 0.0
        } catch (e: Exception) {
            Timber.e(e, "getMonthlySpending: lỗi walletId=%s month=%d year=%d", walletId, month, year)
            0.0
        }
    }

    override suspend fun getRecentTransactions(userId: String, limit: Long): List<RecentTransaction> {
        return try {
            firestore.collection(COLLECTION_TRANSACTIONS)
                .whereEqualTo("user_id", userId)
                .orderBy("created_at", Query.Direction.DESCENDING)
                .limit(limit)
                .get()
                .await()
                .documents
                .map { doc ->
                    RecentTransaction(
                        id            = doc.getString("id").orEmpty(),
                        categoryId    = doc.getString("category_id").orEmpty(),
                        budgetId      = doc.getString("budget_id").orEmpty(),
                        amount        = doc.getLong("amount")?.toInt()
                                     ?: doc.getDouble("amount")?.toInt()
                                     ?: 0,
                        type          = doc.getString("type") ?: "expense",
                        date          = doc.getString("date").orEmpty(),
                        time          = doc.getString("time").orEmpty(),
                        paymentMethod = doc.getString("payment_method").orEmpty(),
                        note          = doc.getString("note").orEmpty(),
                        merchant      = doc.getString("merchant").orEmpty(),
                        source        = doc.getString("source").orEmpty(),
                    )
                }
        } catch (e: Exception) {
            Timber.e(e, "getRecentTransactions: lỗi userId=%s", userId)
            emptyList()
        }
    }

    override fun observeHomeWalletSnapshot(userId: String, limit: Long): Flow<HomeWalletSnapshot> = callbackFlow {
        var totalIncome = 0.0
        var totalSpending = 0.0
        var monthlySpending = 0.0
        var recentTransactions: List<RecentTransaction> = emptyList()
        val emitSnapshot = {
            trySend(
                HomeWalletSnapshot(
                    totalIncome = totalIncome,
                    totalSpending = totalSpending,
                    monthlySpending = monthlySpending,
                    recentTransactions = recentTransactions,
                )
            )
        }

        val transactionRegistration = firestore.collection(COLLECTION_TRANSACTIONS)
            .whereEqualTo("user_id", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Timber.e(error, "observeHomeWalletSnapshot transaction listener lỗi userId=%s", userId)
                    return@addSnapshotListener
                }
                val allTransactions = snapshot
                    .toRecentTransactions()
                    .sortedByDescending { it.timeSortableKey() }

                val expenseTransactions = allTransactions.filter { it.type.equals("expense", ignoreCase = true) }
                val incomeTransactions = allTransactions.filter { it.type.equals("income", ignoreCase = true) }
                val now = Calendar.getInstance()
                val month = now.get(Calendar.MONTH) + 1
                val year = now.get(Calendar.YEAR)

                totalSpending = expenseTransactions.sumOf { it.amount.toDouble() }
                totalIncome = incomeTransactions.sumOf { it.amount.toDouble() }
                monthlySpending = expenseTransactions
                    .filter { tx -> tx.isInMonth(month, year) }
                    .sumOf { it.amount.toDouble() }
                recentTransactions = allTransactions.take(limit.toInt())
                emitSnapshot()
            }
        awaitClose {
            transactionRegistration.remove()
        }
    }

    override fun observeRecentTransactionsByType(userId: String, type: String, limit: Long): Flow<List<RecentTransaction>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_TRANSACTIONS)
            .whereEqualTo("user_id", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Timber.e(error, "observeRecentTransactionsByType listener lỗi userId=%s type=%s", userId, type)
                    return@addSnapshotListener
                }
                val transactions = snapshot
                    .toRecentTransactions()
                    .filter { it.type.equals(type, ignoreCase = true) }
                    .sortedByDescending { it.timeSortableKey() }
                    .take(limit.toInt())
                trySend(transactions)
            }
        awaitClose { registration.remove() }
    }

    override fun observeAllTransactions(userId: String): Flow<List<RecentTransaction>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_TRANSACTIONS)
            .whereEqualTo("user_id", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Timber.e(error, "observeAllTransactions listener lỗi userId=%s", userId)
                    return@addSnapshotListener
                }
                val transactions = snapshot
                    .toRecentTransactions()
                    .sortedByDescending { it.timeSortableKey() }
                trySend(transactions)
            }
        awaitClose { registration.remove() }
    }

    private fun QuerySnapshot?.toRecentTransactions(): List<RecentTransaction> {
        if (this == null) return emptyList()
        return documents.map { doc ->
            RecentTransaction(
                id = doc.getString("id").orEmpty(),
                categoryId = doc.getString("category_id").orEmpty(),
                budgetId = doc.getString("budget_id").orEmpty(),
                amount = doc.getLong("amount")?.toInt()
                    ?: doc.getDouble("amount")?.toInt()
                    ?: 0,
                type = doc.getString("type") ?: "expense",
                date = doc.getString("date").orEmpty(),
                time = doc.getString("time").orEmpty(),
                paymentMethod = doc.getString("payment_method").orEmpty(),
                note = doc.getString("note").orEmpty(),
                merchant = doc.getString("merchant").orEmpty(),
                source = doc.getString("source").orEmpty(),
            )
        }
    }
    private fun RecentTransaction.timeSortableKey(): String {
        val dateKey = date.ifBlank { "0000-00-00" }
        val timeKey = time.ifBlank { "00:00" }
        return "$dateKey $timeKey"
    }

    private fun RecentTransaction.isInMonth(month: Int, year: Int): Boolean {
        if (date.length < 7) return false
        val y = date.substring(0, 4).toIntOrNull() ?: return false
        val m = date.substring(5, 7).toIntOrNull() ?: return false
        return y == year && m == month
    }

    companion object {
        private const val COLLECTION_WALLETS = "wallets"
        private const val COLLECTION_TRANSACTIONS = "transactions"
        private const val DEFAULT_WALLET_NAME = "Ví của tôi"
        private const val DEFAULT_BALANCE = 0.0
        const val KEY_ID = "id"
        const val KEY_USER_ID = "user_id"
        const val KEY_NAME = "name"
        const val KEY_BALANCE = "balance"
        const val KEY_TOTAL_SPENDING = "total_spending"
        const val KEY_TOTAL_INCOME = "total_income"
    }
}
