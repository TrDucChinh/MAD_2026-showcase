package com.proptit.mad.ui.main.receipt

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.proptit.mad.domain.repository.ReceiptRepository
import com.proptit.mad.domain.model.LineItem
import com.proptit.mad.domain.model.OcrUiState
import com.proptit.mad.domain.model.ReceiptResponse
import com.proptit.mad.domain.model.TransactionToSave
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.system.measureTimeMillis
 
@HiltViewModel
class ReceiptViewModel @Inject constructor(
    private val repository: ReceiptRepository
) : ViewModel() {
 
    // ── UI State ─────────────────────────────────────────────
    private val _uiState = MutableStateFlow<OcrUiState>(OcrUiState.Idle)
    val uiState: StateFlow<OcrUiState> = _uiState
 
    // Kết quả scan hiện tại
    private var currentResult: ReceiptResponse? = null
    private var currentImageUri: Uri? = null
    private var currentImageUrl: String = ""
 
    // ── Scan hóa đơn ─────────────────────────────────────────
    fun scanReceipt(imageUri: Uri, userId: String) {
        viewModelScope.launch {
            currentImageUri = imageUri
            _uiState.value = OcrUiState.Scanning
 
            var durationMs = 0L
            try {
                // Bước 1: ML Kit đọc chữ
                val blocks = repository.extractTextFromImage(imageUri)
 
                if (blocks.isEmpty()) {
                    _uiState.value = OcrUiState.Error("Không thể đọc hóa đơn. Vui lòng thử lại với ảnh rõ hơn.")
                    repository.saveScanLog(userId, null, "", "failed", "No text blocks detected")
                    return@launch
                }
 
                // Bước 2: Gọi API phân loại
                _uiState.value = OcrUiState.Processing
                var result: ReceiptResponse? = null
                durationMs = measureTimeMillis {
                    result = repository.processReceipt(blocks)
                }
 
                currentResult = result
                _uiState.value = OcrUiState.Success(result!!)
 
                // Log scan thành công (chưa có txId vì chưa lưu)
                repository.saveScanLog(
                    userId      = userId,
                    transactionId = null,
                    imageUrl    = currentImageUrl,
                    status      = "success",
                    durationMs  = durationMs
                )
 
            } catch (e: Exception) {
                val msg = when {
                    e.message?.contains("timeout") == true ->
                        "Server đang khởi động, vui lòng thử lại sau 30 giây"
                    e.message?.contains("Unable to resolve host") == true ->
                        "Không có kết nối mạng"
                    else -> "Có lỗi xảy ra: ${e.message}"
                }
                _uiState.value = OcrUiState.Error(msg)
                repository.saveScanLog(
                    userId        = userId,
                    transactionId = null,
                    imageUrl      = currentImageUrl,
                    status        = "failed",
                    errorMessage  = e.message,
                    durationMs    = durationMs
                )
            }
        }
    }
 
    // ── Lưu 1 giao dịch (hóa đơn thông thường) ──────────────
    fun saveSingleTransaction(
        userId: String,
        walletId: String,
        categoryId: String,
        amount: Int,
        note: String,
        date: String
    ) {
        val result = currentResult ?: return
        viewModelScope.launch {
            try {
                val tx = TransactionToSave(
                    userId = userId,
                    walletId = walletId,
                    categoryId = categoryId,
                    amount = amount,
                    date = date,
                    note = note,
                    merchant = result.merchantName ?: "",
                    imageUrl = currentImageUrl,
                    ocrRawText = result.rawText,
                    isVerified = true,
                )
                val txId = repository.saveTransaction(tx)
 
                // Nếu user đã sửa category → lưu feedback
                if (categoryId != result.merchantCategory) {
                    repository.saveCategoryFeedback(
                        userId             = userId,
                        transactionId      = txId,
                        itemName           = result.merchantName ?: "",
                        predictedCategory  = result.merchantCategory,
                        correctedCategory  = categoryId,
                        confidence         = result.merchantConfidence,
                        source             = if (result.merchantLowConf) "fallback" else "model"
                    )
                }
 
                _uiState.value = OcrUiState.Saved(1)
 
            } catch (e: Exception) {
                _uiState.value = OcrUiState.Error("Lưu thất bại: ${e.message}")
            }
        }
    }
 
    // ── Lưu nhiều giao dịch (hóa đơn siêu thị) ──────────────
    fun saveMultipleTransactions(
        userId: String,
        walletId: String,
        editedItems: List<LineItem>,   // danh sách sau khi user chỉnh sửa
        date: String
    ) {
        val result = currentResult ?: return
        viewModelScope.launch {
            try {
                var savedCount = 0
                val breakdown = editedItems.groupBy { it.editedCategory }
                    .mapValues { (_, items) -> items.sumOf { it.editedAmount } }
 
                // Lưu 1 transaction tổng với breakdown
                val tx = TransactionToSave(
                    userId = userId,
                    walletId = walletId,
                    categoryId = breakdown.maxByOrNull { it.value }?.key ?: "Khac",
                    amount = editedItems.sumOf { it.editedAmount },
                    date = date,
                    note = result.merchantName ?: "",
                    merchant = result.merchantName ?: "",
                    imageUrl = currentImageUrl,
                    ocrRawText = result.rawText,
                    ocrItems = editedItems,
                    ocrBreakdown = breakdown,
                    isVerified = true,
                )
                val txId = repository.saveTransaction(tx)
                savedCount++
 
                // Lưu feedback cho những item bị sửa category
                editedItems.forEach { item ->
                    if (item.editedCategory != item.category) {
                        repository.saveCategoryFeedback(
                            userId            = userId,
                            transactionId     = txId,
                            itemName          = item.name,
                            predictedCategory = item.category,
                            correctedCategory = item.editedCategory,
                            confidence        = item.confidence,
                            source            = if (item.lowConfidence) "fallback" else "model"
                        )
                    }
                }
 
                _uiState.value = OcrUiState.Saved(savedCount)
 
            } catch (e: Exception) {
                _uiState.value = OcrUiState.Error("Lưu thất bại: ${e.message}")
            }
        }
    }
 
    fun resetState() {
        _uiState.value = OcrUiState.Idle
    }
 
}
 