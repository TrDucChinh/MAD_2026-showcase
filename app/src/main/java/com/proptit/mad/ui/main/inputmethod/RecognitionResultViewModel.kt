package com.proptit.mad.ui.main.inputmethod

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.proptit.mad.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class RecognitionResultViewModel @Inject constructor() : BaseViewModel() {

    private val categoryClassifier = RuleBasedCategoryClassifier()

    private val _uiState = MutableLiveData(RecognitionResultUiState())
    val uiState: LiveData<RecognitionResultUiState> = _uiState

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
