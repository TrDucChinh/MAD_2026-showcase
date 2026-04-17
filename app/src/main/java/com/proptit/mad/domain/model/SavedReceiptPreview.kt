package com.proptit.mad.domain.model

data class ReceiptCategoryAllocation(
    val category: String,
    val amount: Int
)

data class SavedReceiptPreview(
    val transactionId: String,
    val merchant: String,
    val date: String,
    val time: String? = null,
    val totalAmount: Int,
    val paymentMethod: String = "Tiền mặt",
    val imageUrl: String,
    val imageUri: String?,
    val primaryCategory: String,
    val budgetId: String? = null,
    val budgetName: String? = null,
    val receiptType: String,
    val categoryAllocations: List<ReceiptCategoryAllocation> = emptyList(),
    val note: String = "",
    val rawText: String = "",
    val itemCount: Int = 0
)
