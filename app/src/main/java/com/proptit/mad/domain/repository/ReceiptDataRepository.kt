package com.proptit.mad.domain.repository

import android.net.Uri
import com.proptit.mad.domain.model.ReceiptResponse
import com.proptit.mad.domain.model.TextBlock
import com.proptit.mad.domain.model.TransactionToSave

interface ReceiptDataRepository {
    suspend fun extractTextFromImage(imageUri: Uri): List<TextBlock>

    suspend fun processReceipt(blocks: List<TextBlock>): ReceiptResponse

    suspend fun uploadImage(imageUri: Uri, userId: String): String

    suspend fun resolveWalletId(userId: String): String

    suspend fun resolveBudgetId(userId: String, categoryId: String, dateIso: String): String?

    suspend fun saveTransaction(tx: TransactionToSave): String

    suspend fun saveScanLog(
        userId: String,
        transactionId: String?,
        imageUrl: String,
        status: String,
        errorMessage: String? = null,
        durationMs: Long = 0,
    )

    suspend fun saveCategoryFeedback(
        userId: String,
        transactionId: String,
        itemName: String,
        predictedCategory: String,
        correctedCategory: String,
        confidence: Float,
        source: String,
    )

    suspend fun updateTransactionFields(
        transactionId: String,
        categoryId: String?,
        budgetId: String?,
        clearBudget: Boolean,
        date: String?,
        time: String?,
        amount: Int?,
        merchant: String?,
        note: String?,
        paymentMethod: String?,
    )

    suspend fun deleteTransaction(transactionId: String)

    suspend fun getSystemCategories(): List<String>

    suspend fun getSystemCategoriesWithId(): List<CategoryInfo>

    data class CategoryInfo(
        val id: String,
        val name: String,
        val type: String,
    )
}
