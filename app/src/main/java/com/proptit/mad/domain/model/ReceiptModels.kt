package com.proptit.mad.domain.model

import com.google.gson.annotations.SerializedName

data class TextBlock(
    @SerializedName("text")   val text: String,
    @SerializedName("y")      val y: Float,
    @SerializedName("height") val height: Float,
    @SerializedName("x")      val x: Float = 0f,
    @SerializedName("width")  val width: Float = 1f
)
 
data class ReceiptRequest(
    @SerializedName("blocks") val blocks: List<TextBlock>
)
 
// ── Nhận từ API ──────────────────────────────────────────────
 
data class ReceiptResponse(
    @SerializedName("receipt_type")         val receiptType: String,        // "normal" | "supermarket"
    @SerializedName("merchant_name")        val merchantName: String?,
    @SerializedName("date")                 val date: String?,              // "YYYY-MM-DD"
    @SerializedName("total_amount")         val totalAmount: Int?,
    @SerializedName("merchant_category")    val merchantCategory: String,
    @SerializedName("merchant_confidence")  val merchantConfidence: Float,
    @SerializedName("merchant_low_conf")    val merchantLowConf: Boolean,
    @SerializedName("items")                val items: List<LineItem>,
    @SerializedName("breakdown")            val breakdown: Map<String, Int>?,
    @SerializedName("is_multi_cat")         val isMultiCat: Boolean,
    @SerializedName("raw_text")             val rawText: String = "",
    // NLP fields — optional
    @SerializedName("nlp_raw_text")         val nlpRawText: String = "",
    @SerializedName("nlp_confidence")       val nlpConfidence: Float = 0f
)
 
data class LineItem(
    @SerializedName("name")           val name: String?,
    @SerializedName("quantity")       val quantity: Float?,
    @SerializedName("unit_price")     val unitPrice: Int?,
    @SerializedName("total_price")    val totalPrice: Int?,
    @SerializedName("category")       val category: String?,
    @SerializedName("confidence")     val confidence: Float?,
    @SerializedName("low_confidence") val lowConfidence: Boolean?,
    // Cho phép user chỉnh sửa — dùng cho UI. 
    // GSON có thể làm giá trị này thành null dù ta gán mặc định.
    var editedCategory: String? = null,
    var editedAmount: Int? = null
)
 
// ── Dữ liệu giao dịch sau khi user xác nhận ──────────────────
 
data class TransactionToSave(
    val userId: String,
    val walletId: String,
    val categoryId: String,
    val budgetId: String? = null,
    val amount: Int,
    val type: String = "expense",
    val date: String,
    val time: String? = null,
    val paymentMethod: String = "Tiền mặt",
    val note: String,
    val merchant: String,
    val source: String = "ocr",
    val imageUrl: String,
    val ocrRawText: String,
    val ocrItems: List<LineItem>? = null,
    val ocrBreakdown: Map<String, Int>? = null,
    val nlpRawText: String = "",
    val nlpConfidence: Float = 0f,
    val isAutoCategory: Boolean = true,
    val isVerified: Boolean = true
)
 
// ── Trạng thái UI ─────────────────────────────────────────────
 
sealed class OcrUiState {
    object Idle                                   : OcrUiState()
    object Scanning                               : OcrUiState()
    object Processing                             : OcrUiState()
    data class Success(val result: ReceiptResponse): OcrUiState()
    data class Error(val message: String)          : OcrUiState()
    data class Saved(val count: Int, val transactionId: String? = null) : OcrUiState()
}
