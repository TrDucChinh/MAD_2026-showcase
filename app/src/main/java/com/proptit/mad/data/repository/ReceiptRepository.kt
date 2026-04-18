package com.proptit.mad.data.repository

import android.content.Context
import android.net.Uri
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.proptit.mad.BuildConfig
import com.proptit.mad.api.ApiService
import com.proptit.mad.domain.model.ReceiptRequest
import com.proptit.mad.domain.model.ReceiptResponse
import com.proptit.mad.domain.model.TextBlock
import com.proptit.mad.domain.model.TransactionToSave
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.notification.BudgetAlertNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class ReceiptRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiService: ApiService,
    private val db: FirebaseFirestore,
    private val budgetAlertNotifier: BudgetAlertNotifier,
) : ReceiptDataRepository {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val receiptApiUrl: String by lazy {
        "${BuildConfig.RECEIPT_API_BASE_URL.trimEnd('/')}/receipt"
    }
    private val isCloudinaryInitialized = AtomicBoolean(false)

    override suspend fun extractTextFromImage(imageUri: Uri): List<TextBlock> {
        val image = InputImage.fromFilePath(context, imageUri)
        val imageHeight = image.height.toFloat()
        val imageWidth = image.width.toFloat()

        return suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val blocks = visionText.textBlocks.map { block ->
                        val box = block.boundingBox
                        TextBlock(
                            text = block.text,
                            y = (box?.top?.toFloat() ?: 0f) / imageHeight,
                            height = (box?.height()?.toFloat() ?: 0f) / imageHeight,
                            x = (box?.left?.toFloat() ?: 0f) / imageWidth,
                            width = (box?.width()?.toFloat() ?: 1f) / imageWidth,
                        )
                    }
                    cont.resume(blocks)
                }
                .addOnFailureListener { e ->
                    cont.resumeWithException(e)
                }
        }
    }

    override suspend fun processReceipt(blocks: List<TextBlock>): ReceiptResponse {
        val response = apiService.processReceipt(receiptApiUrl, ReceiptRequest(blocks))
        validateReceiptResponse(response)
        return response
    }

    override suspend fun uploadImage(imageUri: Uri, userId: String): String {
        val cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME.trim()
        val uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET.trim()

        if (cloudName.isBlank() || uploadPreset.isBlank()) {
            Timber.d("Cloudinary is not configured; using local URI for OCR upload user=%s", userId)
            return imageUri.toString()
        }

        return try {
            ensureCloudinaryInitialized(cloudName)
            suspendCancellableCoroutine { cont ->
                val requestId = MediaManager.get().upload(imageUri)
                    .unsigned(uploadPreset)
                    .option("folder", "ocr_receipts/$userId")
                    .callback(object : UploadCallback {
                        override fun onStart(requestId: String?) = Unit

                        override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) = Unit

                        override fun onReschedule(requestId: String?, error: ErrorInfo?) = Unit

                        override fun onSuccess(
                            requestId: String?,
                            resultData: MutableMap<Any?, Any?>?
                        ) {
                            val secureUrl = resultData?.get("secure_url")?.toString()
                                ?: resultData?.get("url")?.toString()
                            if (secureUrl.isNullOrBlank()) {
                                cont.resume(imageUri.toString())
                            } else {
                                cont.resume(secureUrl)
                            }
                        }

                        override fun onError(requestId: String?, error: ErrorInfo?) {
                            if (cont.isActive) {
                                cont.resumeWithException(
                                    IllegalStateException(error?.description ?: "Cloudinary upload failed")
                                )
                            }
                        }
                    })
                    .dispatch()

                cont.invokeOnCancellation {
                    MediaManager.get().cancelRequest(requestId)
                }
            }
        } catch (e: Exception) {
            Timber.w(e, "Cloudinary upload failed, falling back to local OCR image reference")
            imageUri.toString()
        }
    }

    override suspend fun resolveWalletId(userId: String): String {
        return try {
            // Bước 1: lấy wallet_id từ document user và chỉ dùng khi document wallet thực sự tồn tại.
            val userSnapshot = db.collection(COLLECTION_USERS).document(userId).get().await()
            val walletCandidates = listOf(
                userSnapshot.getString("default_wallet_id"),
                userSnapshot.getString("wallet_id"),
                userSnapshot.getString("defaultWalletId"),
                userSnapshot.getString("walletId"),
            ).filterNotNull().filter { it.isNotBlank() }

            val validWalletFromUserDoc = walletCandidates.firstOrNull { candidateId ->
                db.collection(COLLECTION_WALLETS).document(candidateId).get().await().exists()
            }
            if (validWalletFromUserDoc != null) return validWalletFromUserDoc

            // Bước 2: tìm trong collection wallets
            val existingWallet = db.collection(COLLECTION_WALLETS)
                .whereEqualTo("user_id", userId)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull()
            if (existingWallet != null) {
                // Đồng bộ lại users/{uid}.default_wallet_id để các lần lưu sau không bị lệch.
                runCatching {
                    db.collection(COLLECTION_USERS).document(userId)
                        .set(mapOf("default_wallet_id" to existingWallet.id), com.google.firebase.firestore.SetOptions.merge())
                        .await()
                }
                return existingWallet.id
            }

            // Bước 3: không có wallet nào — tự tạo "Ví của tôi" mặc định
            val newWalletId = UUID.randomUUID().toString()
            val walletData = hashMapOf(
                "id"         to newWalletId,
                "user_id"    to userId,
                "name"       to "Ví của tôi",
                "balance"    to 0.0,
                "currency"   to "VND",
                "type"       to "cash",
                "created_at" to Timestamp.now(),
                "updated_at" to Timestamp.now(),
            )
            db.collection(COLLECTION_WALLETS).document(newWalletId).set(walletData).await()
            // Cập nhật lại field default_wallet_id trong users/{uid}
            db.collection(COLLECTION_USERS).document(userId)
                .update("default_wallet_id", newWalletId)
                .await()
            Timber.d("resolveWalletId: đã tạo wallet mới walletId=%s cho userId=%s", newWalletId, userId)
            newWalletId
        } catch (e: Exception) {
            Timber.w(e, "resolveWalletId: lỗi khi resolve, fallback query theo user_id")
            db.collection(COLLECTION_WALLETS)
                .whereEqualTo("user_id", userId)
                .limit(1)
                .get()
                .await()
                .documents
                .firstOrNull()
                ?.id
                .orEmpty()
        }
    }

    override suspend fun resolveBudgetId(userId: String, categoryId: String, dateIso: String): String? {
        if (userId.isBlank() || categoryId.isBlank() || dateIso.isBlank()) return null
        return try {
            db.collection(COLLECTION_BUDGETS)
                .whereEqualTo("user_id", userId)
                .whereEqualTo("category_id", categoryId)
                .get()
                .await()
                .documents
                .asSequence()
                .mapNotNull { doc ->
                    val fromDate = doc.getString("from_date").orEmpty()
                    val toDate = doc.getString("to_date").orEmpty()
                    if (fromDate.isBlank() || toDate.isBlank()) return@mapNotNull null
                    if (dateIso < fromDate || dateIso > toDate) return@mapNotNull null
                    val createdAt = doc.getTimestamp("created_at")?.seconds ?: 0L
                    BudgetCandidate(doc.id, fromDate, toDate, createdAt)
                }
                .sortedWith(
                    compareByDescending<BudgetCandidate> { it.fromDate }
                        .thenByDescending { it.toDate }
                        .thenByDescending { it.createdAt }
                )
                .firstOrNull()
                ?.id
        } catch (e: Exception) {
            Timber.w(e, "resolveBudgetId: failed userId=%s categoryId=%s date=%s", userId, categoryId, dateIso)
            null
        }
    }

    override suspend fun saveTransaction(tx: TransactionToSave): String {
        val txId = UUID.randomUUID().toString()
        val allowAutoResolveBudget = tx.source != "manual" && tx.source != "voice"
        val effectiveBudgetId = if (tx.type == "expense") {
            tx.budgetId ?: if (allowAutoResolveBudget) {
                resolveBudgetId(
                    userId = tx.userId,
                    categoryId = tx.categoryId,
                    dateIso = tx.date,
                )
            } else {
                null
            }
        } else {
            null
        }
        val data = hashMapOf(
            "id"               to txId,
            "user_id"          to tx.userId,
            "wallet_id"        to tx.walletId,
            "category_id"      to tx.categoryId,
            "budget_id"        to effectiveBudgetId,
            "amount"           to tx.amount,
            "type"             to tx.type,
            "date"             to tx.date,
            "time"             to (tx.time ?: ""),
            "payment_method"   to tx.paymentMethod,
            "note"             to tx.note,
            "merchant"         to tx.merchant,
            "source"           to tx.source,
            "image_url"        to tx.imageUrl,
            "ocr_raw_text"     to tx.ocrRawText,
            "ocr_items"        to tx.ocrItems,
            "ocr_breakdown"    to tx.ocrBreakdown,
            "nlp_raw_text"     to tx.nlpRawText,
            "nlp_confidence"   to tx.nlpConfidence,
            "is_auto_category" to tx.isAutoCategory,
            "is_verified"      to tx.isVerified,
            "created_at"       to Timestamp.now(),
            "updated_at"       to Timestamp.now(),
        )
        db.collection("transactions").document(txId).set(data).await()
        val alertPayload = applyBudgetUsageAndBuildAlert(tx.copy(budgetId = effectiveBudgetId), txId)

        // Cập nhật các counter trên wallet document (atomic, không cần đọc trước)
        if (tx.walletId.isNotBlank() || tx.userId.isNotBlank()) {
            try {
                var walletIdToUpdate = tx.walletId
                if (walletIdToUpdate.isBlank()) {
                    walletIdToUpdate = resolveWalletId(tx.userId)
                }
                if (walletIdToUpdate.isBlank()) {
                    Timber.w("saveTransaction: không resolve được walletId để cập nhật counter")
                    return txId
                }

                var walletRef = db.collection(COLLECTION_WALLETS).document(walletIdToUpdate)
                val updates = hashMapOf<String, Any>()

                when (tx.type) {
                    "expense" -> {
                        updates["total_spending"] = FieldValue.increment(tx.amount.toDouble())
                        // monthly_spending_YYYY_MM — tính theo tháng của field date ("YYYY-MM-DD")
                        val monthKey = monthKeyFromDate(tx.date)
                        if (monthKey != null) {
                            updates["monthly_spending_$monthKey"] = FieldValue.increment(tx.amount.toDouble())
                        }
                    }
                    "income" -> {
                        updates["total_income"] = FieldValue.increment(tx.amount.toDouble())
                        updates["balance"] = FieldValue.increment(tx.amount.toDouble())
                    }
                }

                if (updates.isNotEmpty()) {
                    runCatching { walletRef.update(updates).await() }
                        .recoverCatching {
                            // Nếu wallet_id từ transaction không hợp lệ thì retry với wallet resolve theo user.
                            val fallbackWalletId = resolveWalletId(tx.userId)
                            if (fallbackWalletId.isBlank()) throw it
                            walletRef = db.collection(COLLECTION_WALLETS).document(fallbackWalletId)
                            walletRef.update(updates).await()
                        }
                        .getOrThrow()
                    Timber.d(
                        "saveTransaction: wallet updated type=%s amount=%d walletId=%s",
                        tx.type, tx.amount, walletRef.id
                    )
                }
            } catch (e: Exception) {
                Timber.w(e, "saveTransaction: cập nhật wallet thất bại walletId=%s", tx.walletId)
            }
        }
        alertPayload?.let { payload ->
            createAndNotifyBudgetAlert(payload)
        }

        return txId
    }

    private suspend fun applyBudgetUsageAndBuildAlert(
        tx: TransactionToSave,
        txId: String,
    ): BudgetAlertPayload? {
        val budgetId = tx.budgetId ?: return null
        if (tx.type != "expense") return null
        return try {
            val budgetRef = db.collection(COLLECTION_BUDGETS).document(budgetId)
            db.runTransaction { trx ->
                val snap = trx.get(budgetRef)
                val budgetAmount = snap.getDouble("amount") ?: 0.0
                val usedAmount = snap.getDouble("used_amount") ?: 0.0
                val newUsed = usedAmount + tx.amount
                trx.update(
                    budgetRef,
                    mapOf(
                        "used_amount" to newUsed,
                        "updated_at" to Timestamp.now(),
                    ),
                )
                if (budgetAmount <= 0.0) return@runTransaction null
                val previousPercent = (usedAmount / budgetAmount) * 100.0
                val currentPercent = (newUsed / budgetAmount) * 100.0
                if (currentPercent >= 100.0) {
                    BudgetAlertPayload(
                        userId = tx.userId,
                        budgetId = budgetId,
                        transactionId = txId,
                        budgetName = snap.getString("budget_name").orEmpty(),
                        categoryId = tx.categoryId,
                        usedAmount = newUsed,
                        budgetAmount = budgetAmount,
                        percent = currentPercent.toInt(),
                        wasAlreadyExceeded = previousPercent >= 100.0,
                    )
                } else {
                    null
                }
            }.await()
        } catch (e: Exception) {
            Timber.w(e, "applyBudgetUsageAndBuildAlert: failed budgetId=%s", budgetId)
            null
        }
    }

    private suspend fun createAndNotifyBudgetAlert(payload: BudgetAlertPayload) {
        val budgetDisplayName = payload.budgetName
            .trim()
            .ifBlank { "Danh mục ${payload.categoryId}" }
        val title = "Vượt ngân sách: $budgetDisplayName"
        val message = if (payload.wasAlreadyExceeded) {
            "Bạn tiếp tục chi vượt ngân sách \"$budgetDisplayName\" (${payload.percent}%). Xem chi tiết để có gợi ý tối ưu."
        } else {
            "Bạn đã chi vượt ngân sách \"$budgetDisplayName\" (${payload.percent}%). Xem chi tiết để có gợi ý tối ưu."
        }
        val doc = db.collection(COLLECTION_BUDGET_ALERTS).document()
        // Notify with the alert document id so detail screen can load the exact alert document.
        budgetAlertNotifier.notifyBudgetExceeded(context, doc.id, title, message)
        runCatching {
            val data = hashMapOf(
                "id" to doc.id,
                "user_id" to payload.userId,
                "budget_id" to payload.budgetId,
                "transaction_id" to payload.transactionId,
                "title" to title,
                "message" to message,
                "budget_name" to payload.budgetName,
                "category_id" to payload.categoryId,
                "used_amount" to payload.usedAmount,
                "budget_amount" to payload.budgetAmount,
                "percent" to payload.percent,
                "is_read" to false,
                "created_at" to Timestamp.now(),
            )
            doc.set(data).await()
            Timber.d("Budget alert saved id=%s budgetId=%s percent=%d", doc.id, payload.budgetId, payload.percent)
        }.onFailure {
            Timber.w(it, "createAndNotifyBudgetAlert: failed budgetId=%s", payload.budgetId)
        }
    }

    /**
     * Trích xuất "YYYY_MM" từ date string dạng "YYYY-MM-DD".
     * Dùng làm suffix cho field monthly_spending trên wallet.
     */
    private fun monthKeyFromDate(date: String): String? {
        val parts = date.trim().split("-")
        if (parts.size < 2) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        return "%04d_%02d".format(year, month)
    }

    override suspend fun saveScanLog(
        userId: String,
        transactionId: String?,
        imageUrl: String,
        status: String,
        errorMessage: String?,
        durationMs: Long
    ) {
        val logId = UUID.randomUUID().toString()
        val data = hashMapOf(
            "id" to logId,
            "user_id" to userId,
            "transaction_id" to transactionId,
            "image_url" to imageUrl,
            "status" to status,
            "error_message" to errorMessage,
            "duration_ms" to durationMs,
            "scanned_at" to Timestamp.now(),
        )
        db.collection("ocr_scan_logs").document(logId).set(data).await()
    }

    override suspend fun saveCategoryFeedback(
        userId: String,
        transactionId: String,
        itemName: String,
        predictedCategory: String,
        correctedCategory: String,
        confidence: Float,
        source: String
    ) {
        val feedbackId = UUID.randomUUID().toString()
        val data = hashMapOf(
            "id" to feedbackId,
            "user_id" to userId,
            "transaction_id" to transactionId,
            "item_name" to itemName,
            "predicted_category" to predictedCategory,
            "corrected_category" to correctedCategory,
            "confidence" to confidence,
            "source" to source,
            "is_used_for_training" to false,
            "created_at" to Timestamp.now(),
        )
        db.collection("ocr_category_feedbacks").document(feedbackId).set(data).await()
    }

    override suspend fun updateTransactionFields(
        transactionId: String,
        categoryId: String?,
        budgetId: String?,
        clearBudget: Boolean,
        date: String?,
        time: String?,
        amount: Int?,
        merchant: String?,
        note: String?,
        paymentMethod: String?
    ) {
        val txRef = db.collection("transactions").document(transactionId)
        db.runTransaction { trx ->
            val txSnap = trx.get(txRef)
            if (!txSnap.exists()) return@runTransaction null

            val oldType = txSnap.getString("type").orEmpty().lowercase()
            val oldAmount = txSnap.getLong("amount")?.toDouble()
                ?: txSnap.getDouble("amount")
                ?: 0.0
            val oldBudgetId = txSnap.getString("budget_id").orEmpty()

            val newAmount = amount?.takeIf { it > 0 }?.toDouble() ?: oldAmount
            val newBudgetId = when {
                !budgetId.isNullOrBlank() -> budgetId
                clearBudget -> null
                oldBudgetId.isNotBlank() -> oldBudgetId
                else -> null
            }

            val updates = hashMapOf<String, Any>(
                "updated_at" to Timestamp.now()
            )
            if (!categoryId.isNullOrBlank()) {
                updates["category_id"] = categoryId
            }
            if (!budgetId.isNullOrBlank()) {
                updates["budget_id"] = budgetId
            } else if (clearBudget) {
                updates["budget_id"] = FieldValue.delete()
            }
            if (!date.isNullOrBlank()) {
                updates["date"] = date
            }
            if (!time.isNullOrBlank()) {
                updates["time"] = time
            }
            if (amount != null && amount > 0) {
                updates["amount"] = amount
            }
            if (!merchant.isNullOrBlank()) {
                updates["merchant"] = merchant
            }
            if (note != null) {
                updates["note"] = note
            }
            if (!paymentMethod.isNullOrBlank()) {
                updates["payment_method"] = paymentMethod
            }

            if (oldType == "expense") {
                val budgetChanged = oldBudgetId != (newBudgetId ?: "")
                val amountChanged = oldAmount != newAmount
                if (budgetChanged || amountChanged) {
                    val budgetDeltas = linkedMapOf<String, Double>()
                    if (oldBudgetId.isNotBlank() && oldAmount > 0.0) {
                        budgetDeltas[oldBudgetId] = (budgetDeltas[oldBudgetId] ?: 0.0) - oldAmount
                    }
                    if (!newBudgetId.isNullOrBlank() && newAmount > 0.0) {
                        budgetDeltas[newBudgetId] = (budgetDeltas[newBudgetId] ?: 0.0) + newAmount
                    }

                    budgetDeltas.forEach { (targetBudgetId, delta) ->
                        if (delta == 0.0) return@forEach
                        val budgetRef = db.collection(COLLECTION_BUDGETS).document(targetBudgetId)
                        val budgetSnap = trx.get(budgetRef)
                        if (!budgetSnap.exists()) return@forEach
                        val usedAmount = budgetSnap.getDouble("used_amount") ?: 0.0
                        val newUsedAmount = (usedAmount + delta).coerceAtLeast(0.0)
                        trx.update(
                            budgetRef,
                            mapOf(
                                "used_amount" to newUsedAmount,
                                "updated_at" to Timestamp.now(),
                            ),
                        )
                    }
                }
            }

            if (updates.isNotEmpty()) {
                trx.update(txRef, updates)
            }
            null
        }.await()
    }

    override suspend fun deleteTransaction(transactionId: String) {
        val txRef = db.collection("transactions").document(transactionId)
        db.runTransaction { trx ->
            val txSnap = trx.get(txRef)
            if (!txSnap.exists()) return@runTransaction null

            val type = txSnap.getString("type").orEmpty().lowercase()
            val amount = txSnap.getLong("amount")?.toDouble()
                ?: txSnap.getDouble("amount")
                ?: 0.0
            val budgetId = txSnap.getString("budget_id").orEmpty()
            val walletId = txSnap.getString("wallet_id").orEmpty()
            val date = txSnap.getString("date").orEmpty()

            if (type == "expense" && budgetId.isNotBlank() && amount > 0.0) {
                val budgetRef = db.collection(COLLECTION_BUDGETS).document(budgetId)
                val budgetSnap = trx.get(budgetRef)
                if (budgetSnap.exists()) {
                    val usedAmount = budgetSnap.getDouble("used_amount") ?: 0.0
                    val newUsedAmount = (usedAmount - amount).coerceAtLeast(0.0)
                    trx.update(
                        budgetRef,
                        mapOf(
                            "used_amount" to newUsedAmount,
                            "updated_at" to Timestamp.now(),
                        ),
                    )
                }
            }

            if (walletId.isNotBlank() && amount > 0.0) {
                val walletRef = db.collection(COLLECTION_WALLETS).document(walletId)
                when (type) {
                    "expense" -> {
                        val updates = hashMapOf<String, Any>(
                            "total_spending" to FieldValue.increment(-amount),
                        )
                        monthKeyFromDate(date)?.let { monthKey ->
                            updates["monthly_spending_$monthKey"] = FieldValue.increment(-amount)
                        }
                        trx.update(walletRef, updates)
                    }
                    "income" -> {
                        trx.update(
                            walletRef,
                            mapOf(
                                "total_income" to FieldValue.increment(-amount),
                                "balance" to FieldValue.increment(-amount),
                            ),
                        )
                    }
                }
            }

            trx.delete(txRef)
            null
        }.await()
    }

    /**
     * Lấy danh sách tên category từ collection "categories" trên Firestore.
     * Fallback trả list rỗng nếu lỗi.
     */
    override suspend fun getSystemCategories(): List<String> {
        return getSystemCategoriesWithId().map { it.name }
    }

    /**
     * Trả về danh sách {id, name, type} để lưu đúng category_id vào transactions.
     */
    override suspend fun getSystemCategoriesWithId(): List<ReceiptDataRepository.CategoryInfo> {
        return try {
            val snapshot = db.collection(COLLECTION_CATEGORIES)
                .get()
                .await()
            snapshot.documents
                .mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    val type = doc.getString("type") ?: "expense"
                    ReceiptDataRepository.CategoryInfo(id = doc.id, name = name, type = type)
                }
                .filter { it.name.isNotBlank() }
                .sortedBy { it.name }
        } catch (e: Exception) {
            Timber.w(e, "getSystemCategoriesWithId: failed to load from Firestore")
            emptyList()
        }
    }

    private fun validateReceiptResponse(response: ReceiptResponse) {
        require(response.receiptType.isNotBlank()) {
            "Receipt response is missing receiptType"
        }
        require(response.merchantCategory.isNotBlank()) {
            "Receipt response is missing merchantCategory"
        }
    }

    private fun ensureCloudinaryInitialized(cloudName: String) {
        if (isCloudinaryInitialized.compareAndSet(false, true)) {
            MediaManager.init(
                context,
                hashMapOf(
                    "cloud_name" to cloudName
                )
            )
        }
    }

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_WALLETS = "wallets"
        const val COLLECTION_BUDGETS = "budgets"
        const val COLLECTION_BUDGET_ALERTS = "budget_alerts"
        const val COLLECTION_CATEGORIES = "categories"
        const val DEFAULT_WALLET_ID = "default_wallet"
    }

    private data class BudgetCandidate(
        val id: String,
        val fromDate: String,
        val toDate: String,
        val createdAt: Long,
    )

    private data class BudgetAlertPayload(
        val userId: String,
        val budgetId: String,
        val transactionId: String,
        val budgetName: String,
        val categoryId: String,
        val usedAmount: Double,
        val budgetAmount: Double,
        val percent: Int,
        val wasAlreadyExceeded: Boolean,
    )
}
