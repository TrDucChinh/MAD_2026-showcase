package com.proptit.mad.domain.model

data class RecentTransaction(
    val id: String = "",
    val categoryId: String = "",
    val budgetId: String = "",
    val amount: Int = 0,
    val type: String = "expense",   // "expense" | "income"
    val date: String = "",          // "YYYY-MM-DD"
    val time: String = "",
    val paymentMethod: String = "",
    val note: String = "",
    val merchant: String = "",
    val source: String = "",        // "ocr" | "manual" | "voice"
)
