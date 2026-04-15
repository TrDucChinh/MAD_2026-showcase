package com.proptit.mad.domain.repository

import com.proptit.mad.domain.model.HomeWalletSnapshot
import com.proptit.mad.domain.model.Wallet
import com.proptit.mad.domain.model.RecentTransaction
import kotlinx.coroutines.flow.Flow

interface WalletRepository {
    fun createWallet(
        userId: String,
        onSuccess: (walletId: String) -> Unit,
        onError: (String) -> Unit,
    )

    suspend fun getWalletByUserId(userId: String): Wallet?

    suspend fun getTotalSpending(walletId: String): Double

    /** Tổng thu nhập (type = "income") của wallet */
    suspend fun getTotalIncome(walletId: String): Double

    /** Tổng chi tiêu (type = "expense") trong tháng [month]/[year] của wallet */
    suspend fun getMonthlySpending(walletId: String, month: Int, year: Int): Double

    /** Lấy [limit] transaction gần nhất của [userId], sắp xếp mới nhất lên đầu */
    suspend fun getRecentTransactions(userId: String, limit: Long = 10): List<RecentTransaction>

    /** Stream realtime dữ liệu Home (overview + recent list) */
    fun observeHomeWalletSnapshot(userId: String, limit: Long = 10): Flow<HomeWalletSnapshot>

    /** Stream realtime transaction theo [type] ("income" | "expense") */
    fun observeRecentTransactionsByType(
        userId: String,
        type: String,
        limit: Long = 20,
    ): Flow<List<RecentTransaction>>

    /** Stream realtime toàn bộ transaction của [userId] */
    fun observeAllTransactions(userId: String): Flow<List<RecentTransaction>>
}
