package com.proptit.mad.ui.main.inputmethod

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.common.BaseViewModel
import com.proptit.mad.domain.model.TransactionToSave
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class RecognitionResultViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val receiptDataRepository: ReceiptDataRepository,
    private val walletRepository: WalletRepository,
) : BaseViewModel() {

    private val categoryClassifier = RuleBasedCategoryClassifier()

    private val _uiState = MutableLiveData(RecognitionResultUiState())
    val uiState: LiveData<RecognitionResultUiState> = _uiState

    private val _saveResult = MutableLiveData<SaveResult?>()
    val saveResult: LiveData<SaveResult?> = _saveResult

    fun bindRecognizedText(text: String) {
        val normalizedText = text.trim()
        val prediction = categoryClassifier.classify(normalizedText)

        _uiState.value = RecognitionResultUiState(
            recognizedText = normalizedText,
            amount = parseAmount(normalizedText),
            category = prediction.bestCategory,
            suggestedCategories = prediction.candidates,
            date = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()),
            note = normalizedText.ifBlank { "An trua" },
        )
    }

    /**
     * Lưu transaction lên Firestore.
     * [amountStr] và [dateStr] lấy trực tiếp từ các EditText trên UI (dd/MM/yyyy).
     */
    fun saveTransaction(
        amountStr: String,
        category: String,
        dateDisplay: String,   // "dd/MM/yyyy"
        note: String,
    ) {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _saveResult.value = SaveResult.Error("Chưa đăng nhập")
            return
        }
        val amount = amountStr.trim().replace(",", "").toIntOrNull()
        if (amount == null || amount <= 0) {
            _saveResult.value = SaveResult.Error("Số tiền không hợp lệ")
            return
        }
        if (category.isBlank()) {
            _saveResult.value = SaveResult.Error("Vui lòng chọn danh mục")
            return
        }

        // Chuyển "dd/MM/yyyy" → "YYYY-MM-DD" cho ReceiptRepository
        val dateIso = runCatching {
            val sdfIn  = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val sdfOut = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            sdfOut.format(sdfIn.parse(dateDisplay)!!)
        }.getOrElse { dateDisplay }

        val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

        viewModelScope.launch {
            showLoading()
            try {
                val walletId = walletRepository.getWalletByUserId(uid)?.id.orEmpty()
                val tx = TransactionToSave(
                    userId = uid,
                    walletId = walletId,
                    categoryId = category,
                    amount = amount,
                    type = "expense",
                    date = dateIso,
                    time = timeStr,
                    paymentMethod = "Tiền mặt",
                    note = note,
                    merchant = "",
                    source = "voice",
                    imageUrl = "",
                    ocrRawText = _uiState.value?.recognizedText.orEmpty(),
                    isAutoCategory = true,
                    isVerified = true,
                )
                receiptDataRepository.saveTransaction(tx)
                _saveResult.value = SaveResult.Success
            } catch (e: Exception) {
                _saveResult.value = SaveResult.Error(e.message ?: "Lưu thất bại")
            } finally {
                hideLoading()
            }
        }
    }

    fun clearSaveResult() {
        _saveResult.value = null
    }

    private fun parseAmount(text: String): String {
        val number = Regex("(\\d+[\\d.,]*)").find(text)?.value ?: return "0"
        val digits = number.filter { it.isDigit() }
        if (digits.isBlank()) return "0"

        var amount = digits.toLongOrNull() ?: return "0"
        val lower = text.lowercase(Locale.getDefault())
        if ("nghin" in lower || "ngan" in lower || "k " in "$lower ") {
            amount *= 1_000
        } else if ("trieu" in lower) {
            amount *= 1_000_000
        }
        return amount.toString()
    }
}

data class RecognitionResultUiState(
    val recognizedText: String = "",
    val amount: String = "35000",
    val category: String = "An uong",
    val suggestedCategories: List<String> = listOf("An uong"),
    val date: String = "25/02/2026",
    val note: String = "An trua",
)

sealed class SaveResult {
    object Success : SaveResult()
    data class Error(val message: String) : SaveResult()
}
