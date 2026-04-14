package com.proptit.mad.data.firebase

import com.google.firebase.firestore.FirebaseFirestore
import com.proptit.mad.domain.model.Wallet
import com.proptit.mad.domain.repository.WalletRepository
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tạo và quản lý wallet của người dùng trên Cloud Firestore.
 * Collection: "wallets" — Document ID do Firestore tự sinh (auto-id).
 * Mỗi user có đúng 1 wallet, được tạo ngay khi đăng ký thành công.
 */
@Singleton
class WalletFirestoreRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : WalletRepository {

    /**
     * Tạo wallet mặc định cho [userId] với số dư ban đầu = 0.
     * [onSuccess] trả về walletId (document ID) vừa được tạo.
     */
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

    /**
     * Lấy wallet của [userId]. Trả về null nếu chưa có hoặc lỗi.
     * totalSpending được tính từ collection "transactions" cùng lúc.
     */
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

    /**
     * Tổng chi tiêu — đọc từ field "total_spending" được cộng dồn atomic trên wallet document.
     */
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

    /** Tổng thu nhập — đọc từ field "total_income" được cộng dồn atomic trên wallet document */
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

    /**
     * Tổng chi tiêu trong tháng [month]/[year] của wallet.
     * Đọc trực tiếp từ field "monthly_spending_YYYY_MM" trên document wallet
     * — field này được cộng dồn atomic mỗi khi saveTransaction được gọi.
     */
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

    companion object {
        private const val COLLECTION_WALLETS = "wallets"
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

