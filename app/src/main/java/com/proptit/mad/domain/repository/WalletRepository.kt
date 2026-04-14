package com.proptit.mad.domain.repository

import com.proptit.mad.domain.model.Wallet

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
}
