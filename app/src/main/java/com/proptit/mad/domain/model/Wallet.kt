package com.proptit.mad.domain.model

data class Wallet(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val balance: Double = 0.0,
    val totalSpending: Double = 0.0,
)
