package com.proptit.mad.domain.repository

import android.content.Context
import android.net.Uri
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.proptit.mad.BuildConfig
import com.proptit.mad.api.ApiService
import com.proptit.mad.domain.model.ReceiptRequest
import com.proptit.mad.domain.model.ReceiptResponse
import com.proptit.mad.domain.model.TextBlock
import com.proptit.mad.domain.model.TransactionToSave
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class ReceiptRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apiService: ApiService
) {

    private val db: FirebaseFirestore = Firebase.firestore
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val receiptApiUrl: String by lazy {
        "${BuildConfig.RECEIPT_API_BASE_URL.trimEnd('/')}/scan-receipt"
    }

    // ── Bước 1: ML Kit đọc chữ từ ảnh ──────────────────────
    suspend fun extractTextFromImage(imageUri: Uri): List<TextBlock> {
        val image = InputImage.fromFilePath(context, imageUri)
        val imageHeight = image.height.toFloat()
        val imageWidth  = image.width.toFloat()

        // suspendCancellableCoroutine chuyển callback → coroutine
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

    // ── Bước 2: Gọi API Render ───────────────────────────────
    suspend fun processReceipt(blocks: List<TextBlock>): ReceiptResponse {
        return apiService.processReceipt(receiptApiUrl, ReceiptRequest(blocks))
    }

    // ── Bước 3: Upload ảnh lên Cloudinary ───────────────────
    suspend fun uploadImage(imageUri: Uri, userId: String): String {
        // TODO: implement Cloudinary upload
        // Trả về URL sau khi upload
        // Tạm thời trả về empty string để test flow trước
        return ""
    }

    // ── Bước 4: Lưu giao dịch vào Firestore ─────────────────
    suspend fun saveTransaction(tx: TransactionToSave): String {
        val txId = UUID.randomUUID().toString()
        val data = hashMapOf(
            "id"              to txId,
            "user_id"         to tx.userId,
            "wallet_id"       to tx.walletId,
            "category_id"     to tx.categoryId,
            "amount"          to tx.amount,
            "type"            to tx.type,
            "date"            to tx.date,
            "note"            to tx.note,
            "merchant"        to tx.merchant,
            "source"          to "ocr",
            "image_url"       to tx.imageUrl,
            "ocr_raw_text"    to tx.ocrRawText,
            "ocr_items"       to tx.ocrItems,
            "ocr_breakdown"   to tx.ocrBreakdown,
            "is_auto_category" to tx.isAutoCategory,
            "is_verified"     to tx.isVerified,
            "created_at"      to Timestamp.now(),
            "updated_at"      to Timestamp.now(),
        )
        db.collection("transactions").document(txId).set(data).await()
        return txId
    }

    // ── Bước 5: Lưu scan log ─────────────────────────────────
    suspend fun saveScanLog(
        userId: String,
        transactionId: String?,
        imageUrl: String,
        status: String,
        errorMessage: String? = null,
        durationMs: Long = 0
    ) {
        val logId = UUID.randomUUID().toString()
        val data = hashMapOf(
            "id"             to logId,
            "user_id"        to userId,
            "transaction_id" to transactionId,
            "image_url"      to imageUrl,
            "status"         to status,
            "error_message"  to errorMessage,
            "duration_ms"    to durationMs,
            "scanned_at"     to Timestamp.now(),
        )
        db.collection("ocr_scan_logs").document(logId).set(data).await()
    }

    // ── Bước 6: Lưu feedback sửa danh mục ───────────────────
    suspend fun saveCategoryFeedback(
        userId: String,
        transactionId: String,
        itemName: String,
        predictedCategory: String,
        correctedCategory: String,
        confidence: Float,
        source: String
    ) {
        val fbId = UUID.randomUUID().toString()
        val data = hashMapOf(
            "id"                    to fbId,
            "user_id"               to userId,
            "transaction_id"        to transactionId,
            "item_name"             to itemName,
            "predicted_category"    to predictedCategory,
            "corrected_category"    to correctedCategory,
            "confidence"            to confidence,
            "source"                to source,
            "is_used_for_training"  to false,
            "created_at"            to Timestamp.now(),
        )
        db.collection("ocr_category_feedbacks").document(fbId).set(data).await()
    }
}