package com.proptit.mad.ui.main.inputmethod

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.common.BaseViewModel
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.model.TransactionToSave
import com.proptit.mad.domain.repository.CategoryRepository
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.domain.repository.WalletRepository
import com.proptit.mad.domain.suggestion.CategorySuggestionPort
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class RecognitionResultViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val receiptDataRepository: ReceiptDataRepository,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val categorySuggestionPort: CategorySuggestionPort,
) : BaseViewModel() {

    private val categoryNameToId = mutableMapOf<String, String>()

    private val _uiState = MutableLiveData(RecognitionResultUiState())
    val uiState: LiveData<RecognitionResultUiState> = _uiState

    private val _saveResult = MutableLiveData<SaveResult?>()
    val saveResult: LiveData<SaveResult?> = _saveResult

    fun bindRecognizedText(text: String) {
        val normalizedText = text.trim()
        val parsedAmount = parseAmount(normalizedText)
        _uiState.value = RecognitionResultUiState(
            recognizedText = normalizedText,
            amount = parsedAmount,
            date = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()),
            note = buildNoteWithFormattedAmount(normalizedText, parsedAmount),
        )

        viewModelScope.launch {
            loadCategorySuggestions(normalizedText)
        }
    }

    /**
     * Lưu transaction lên Firestore.
     * [amountStr] và [dateDisplay] lấy trực tiếp từ các EditText trên UI (dd/MM/yyyy).
     */
    fun saveTransaction(
        amountStr: String,
        category: String,
        dateDisplay: String,   // "dd/MM/yyyy"
        note: String,
        budgetId: String? = null,
    ) {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _saveResult.value = SaveResult.Error("Chưa đăng nhập")
            return
        }
        val amount = amountStr.filter { it.isDigit() }.toIntOrNull()
        if (amount == null || amount <= 0) {
            _saveResult.value = SaveResult.Error("Số tiền không hợp lệ")
            return
        }
        if (category.isBlank()) {
            _saveResult.value = SaveResult.Error("Vui lòng chọn danh mục")
            return
        }
        val resolvedCategoryId = resolveCategoryId(category)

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
                if (categoryNameToId.isEmpty()) {
                    runCatching {
                        categoryRepository.getCategoriesForUser(uid, type = "expense")
                    }.getOrDefault(emptyList()).takeIf { it.isNotEmpty() }?.let { categories ->
                        cacheCategoryMappings(categories)
                    }
                }
                val walletId = walletRepository.getWalletByUserId(uid)?.id.orEmpty()
                val resolvedBudgetId = budgetId ?: receiptDataRepository.resolveBudgetId(
                    userId = uid,
                    categoryId = resolvedCategoryId,
                    dateIso = dateIso,
                )
                val tx = TransactionToSave(
                    userId = uid,
                    walletId = walletId,
                    categoryId = resolvedCategoryId,
                    budgetId = resolvedBudgetId,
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

    private suspend fun loadCategorySuggestions(transactionNote: String) {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return

        val categories = categoryRepository.getCategoriesForUser(uid, type = "expense")
        if (categories.isEmpty()) return

        cacheCategoryMappings(categories)

        val amount = parseAmount(transactionNote).toDoubleOrNull()
        val suggestedIds = categorySuggestionPort.suggestCategoryIds(
            transactionNote = transactionNote,
            amount = amount,
            categories = categories,
        )

        val suggestedNames = buildSuggestedCategoryNames(categories, suggestedIds)
        val dropdownItems = (suggestedNames + categories.map { it.name })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.getDefault()) }

        if (dropdownItems.isEmpty()) return

        val selectedCategory = suggestedNames.firstOrNull()
            ?: dropdownItems.firstOrNull()
            ?: return

        _uiState.postValue(
            (_uiState.value ?: RecognitionResultUiState()).copy(
                category = selectedCategory,
                suggestedCategories = dropdownItems,
            )
        )
    }

    private fun cacheCategoryMappings(categories: List<AppCategory>) {
        categoryNameToId.clear()
        categories.forEach { category ->
            categoryNameToId[normalizeCategoryKey(category.name)] = category.id
        }
    }

    private fun buildSuggestedCategoryNames(
        categories: List<AppCategory>,
        suggestedIds: List<String>,
    ): List<String> {
        return suggestedIds.mapNotNull { suggestedId ->
            categories.firstOrNull { it.id == suggestedId }?.name
        }.distinctBy { it.lowercase(Locale.getDefault()) }
    }

    private fun resolveCategoryId(categoryName: String): String {
        val normalizedCategoryName = normalizeCategoryKey(categoryName)
        return categoryNameToId[normalizedCategoryName]
            ?: categoryNameToId.entries.firstOrNull {
                it.key.equals(normalizedCategoryName, ignoreCase = true)
            }?.value
            ?: categoryName
    }

    private fun normalizeCategoryKey(raw: String): String {
        val trimmed = raw.trim().replace('_', ' ')
        val noAccent = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
        return noAccent.lowercase(Locale.getDefault()).replace("\\s+".toRegex(), " ").trim()
    }

    fun clearSaveResult() {
        _saveResult.value = null
    }

    private fun parseAmount(text: String): String {
        val normalized = normalizeAmountText(text)

        parseVietnameseAmount(normalized)?.let { return it.toString() }
        parseNumericAmount(normalized)?.let { return it.toString() }

        return "0"
    }

    private fun parseVietnameseAmount(normalizedText: String): Long? {
        if (normalizedText.isBlank()) return null

        val numberWords = mapOf(
            "khong" to 0L,
            "mot" to 1L,
            "mots" to 1L,
            "m" to 1L,
            "hai" to 2L,
            "ba" to 3L,
            "bon" to 4L,
            "tu" to 4L,
            "nam" to 5L,
            "lam" to 5L,
            "sau" to 6L,
            "bay" to 7L,
            "tam" to 8L,
            "chin" to 9L,
        )

        var total = 0L
        var current = 0L
        var pending: Long? = null
        var hasAmountSignal = false
        var lastLargeUnit = 0L

        fun pushStandaloneNumeric(parsed: Long?) {
            if (parsed == null) return
            hasAmountSignal = true

            val prev = pending
            val shouldMergeAsTail = prev != null && current == 0L && prev >= 1_000L && parsed < 1_000L
            if (shouldMergeAsTail) {
                current += prev
            }

            pending = parsed
        }

        val tokens = normalizedText.split(" ").filter { it.isNotBlank() }
        for (token in tokens) {
            when {
                Regex("^\\d{1,3}([.,]\\d{3})+$").matches(token) -> {
                    pushStandaloneNumeric(parseFlexibleNumber(token)?.setScale(0, RoundingMode.HALF_UP)?.toLong())
                }

                token.all { it.isDigit() } -> {
                    pushStandaloneNumeric(token.toLongOrNull())
                }

                token in numberWords -> {
                    pending = numberWords[token]
                    hasAmountSignal = true
                }

                token == "tram" -> {
                    hasAmountSignal = true
                    val value = pending ?: 1L
                    current += value * 100L
                    pending = null
                }

                token == "muoi" || token == "chuc" -> {
                    hasAmountSignal = true
                    val value = pending ?: 1L
                    current += value * 10L
                    pending = null
                }

                token == "nghin" || token == "ngan" || token == "k" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000L
                    current = 0L
                    pending = null
                    lastLargeUnit = 1_000L
                }

                token == "trieu" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000_000L
                    current = 0L
                    pending = null
                    lastLargeUnit = 1_000_000L
                }

                token == "ty" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000_000_000L
                    current = 0L
                    pending = null
                    lastLargeUnit = 1_000_000_000L
                }

                token == "linh" || token == "le" || token == "va" || token == "dong" -> {
                    hasAmountSignal = hasAmountSignal || total > 0L || current > 0L || pending != null
                }

                token == "ruoi" -> {
                    hasAmountSignal = true
                    if (lastLargeUnit > 1L) {
                        total += lastLargeUnit / 2L
                    }
                }
            }
        }

        total += current + (pending ?: 0L)
        return total.takeIf { hasAmountSignal && it > 0L }
    }

    private fun parseNumericAmount(normalizedText: String): Long? {
        val numberToken = Regex("(\\d+[\\d.,]*)").find(normalizedText)?.value ?: return null
        val number = parseFlexibleNumber(numberToken) ?: return null

        val multiplier = when {
            Regex("\\bty\\b").containsMatchIn(normalizedText) -> BigDecimal("1000000000")
            Regex("\\btrieu\\b").containsMatchIn(normalizedText) -> BigDecimal("1000000")
            Regex("\\b(nghin|ngan|k)\\b").containsMatchIn(normalizedText) -> BigDecimal("1000")
            else -> BigDecimal.ONE
        }

        var amount = number.multiply(multiplier)
        if (Regex("\\bruoi\\b").containsMatchIn(normalizedText) && multiplier > BigDecimal.ONE) {
            amount = amount.add(multiplier.divide(BigDecimal("2"), 0, RoundingMode.HALF_UP))
        }

        return amount.setScale(0, RoundingMode.HALF_UP).toLong()
    }

    private fun parseFlexibleNumber(rawToken: String): BigDecimal? {
        val token = rawToken.trim()
        if (token.isBlank()) return null

        // Example: 1,725.000 or 1.725,000 should be treated as grouped thousands.
        if (Regex("^\\d{1,3}([.,]\\d{3})+$").matches(token)) {
            return token.replace("[.,]".toRegex(), "").toBigDecimalOrNull()
        }

        val hasComma = token.contains(',')
        val hasDot = token.contains('.')
        val normalized = when {
            hasComma && hasDot -> {
                val decimalSep = if (token.lastIndexOf(',') > token.lastIndexOf('.')) ',' else '.'
                val thousandsSep = if (decimalSep == ',') '.' else ','
                token.replace(thousandsSep.toString(), "").replace(decimalSep, '.')
            }

            hasComma || hasDot -> {
                val sep = if (hasComma) ',' else '.'
                val parts = token.split(sep)
                if (parts.size == 2 && parts[1].length in 1..2) {
                    token.replace(sep, '.')
                } else {
                    token.replace(sep.toString(), "")
                }
            }

            else -> token
        }

        return normalized.toBigDecimalOrNull()
    }

    private fun normalizeAmountText(rawText: String): String {
        val noAccent = Normalizer.normalize(rawText.lowercase(Locale.getDefault()), Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
        return noAccent
            .replace("([0-9])([a-z])".toRegex(), "$1 $2")
            .replace("([a-z])([0-9])".toRegex(), "$1 $2")
            .replace("[^a-z0-9.,\\s]".toRegex(), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    private fun buildNoteWithFormattedAmount(rawText: String, amountDigits: String): String {
        val base = rawText.ifBlank { "An trua" }
        val amount = amountDigits.toLongOrNull() ?: return base
        if (amount <= 0L) return base

        val formattedAmount = formatWithDots(amount)
        val noteWithReplacedAmount = replaceAmountSegment(base, formattedAmount, amount.toString())
        return noteWithReplacedAmount.ifBlank { base }
    }

    private fun replaceAmountSegment(input: String, formattedAmount: String, targetAmountDigits: String): String {
        val amountToken = """\d[\d.,]*(?:\s*[dđ])?|khong|không|mot|một|hai|ba|bon|bốn|tu|tư|nam|năm|lam|lăm|sau|sáu|bay|bảy|tam|tám|chin|chín|muoi|mười|tram|trăm|nghin|nghìn|ngan|ngàn|trieu|triệu|ty|tỷ|k|ruoi|rưỡi|linh|le|lẻ|va|và|dong|đồng|d|đ"""
        val amountPattern = Regex("""(?iu)(?:$amountToken)(?:\s+(?:$amountToken))*""")
        val numericLedAmountPattern = Regex("""(?iu)\d[\d.,]*(?:\s*[dđ])?(?:\s+(?:$amountToken))*""")

        var bestMatch: MatchResult? = null
        for (match in amountPattern.findAll(input)) {
            val candidate = match.value.trim()
            val parsed = parseAmount(candidate)
            if (parsed == targetAmountDigits) {
                if (bestMatch == null || candidate.length > bestMatch.value.length) {
                    bestMatch = match
                }
            }
        }
        if (bestMatch != null) {
            return input.replaceRange(bestMatch.range, formattedAmount)
        }

        val numericLed = numericLedAmountPattern.find(input) ?: return input
        return input.replaceRange(numericLed.range, formattedAmount)
    }

    private fun formatWithDots(amount: Long): String {
        val digits = amount.toString()
        val reversed = digits.reversed()
        return reversed.chunked(3).joinToString(".").reversed()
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
