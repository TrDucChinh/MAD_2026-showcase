package com.proptit.mad.domain.model

data class HomeWalletSnapshot(
    val totalIncome: Double = 0.0,
    val totalSpending: Double = 0.0,
    val monthlySpending: Double = 0.0,
    val recentTransactions: List<RecentTransaction> = emptyList(),
)
