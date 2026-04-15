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
import com.proptit.mad.domain.usecase.settings.GetOrCreateUserSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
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
    private val getOrCreateUserSettings: GetOrCreateUserSettingsUseCase,
) : BaseViewModel() {

    private var currentTransactionType: String = TYPE_EXPENSE

    private val categoryNameToId = mutableMapOf<String, String>()

    private val _uiState = MutableLiveData(RecognitionResultUiState())
    val uiState: LiveData<RecognitionResultUiState> = _uiState

    private val _saveResult = MutableLiveData<SaveResult?>()
    val saveResult: LiveData<SaveResult?> = _saveResult

    private val _categoryActionResult = MutableLiveData<CategoryActionResult?>()
    val categoryActionResult: LiveData<CategoryActionResult?> = _categoryActionResult

    fun bindRecognizedText(text: String) {
        val normalizedText = text.trim()
        currentTransactionType = when (TransactionTypeRuleBasedClassifier.classify(normalizedText)) {
            TransactionTypeRuleBasedClassifier.TransactionType.INCOME -> TYPE_INCOME
            TransactionTypeRuleBasedClassifier.TransactionType.EXPENSE -> TYPE_EXPENSE
        }
        val parsedAmount = VoiceAmountExtractor.parseAmountDigits(normalizedText)
        _uiState.value = RecognitionResultUiState(
            recognizedText = normalizedText,
            amount = parsedAmount,
            transactionType = currentTransactionType,
            date = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()),
            note = buildNoteWithoutAmount(normalizedText, parsedAmount),
        )

        viewModelScope.launch {
            loadCategorySuggestions(normalizedText)
        }
    }

    fun onTransactionTypeChanged(type: String) {
        if (type != TYPE_EXPENSE && type != TYPE_INCOME) return
        if (currentTransactionType == type) return

        currentTransactionType = type
        _uiState.value = (_uiState.value ?: RecognitionResultUiState()).copy(
            transactionType = currentTransactionType,
            category = "",
            suggestedCategories = emptyList(),
        )

        viewModelScope.launch {
            loadCategorySuggestions((_uiState.value ?: RecognitionResultUiState()).recognizedText)
        }
    }

    fun addCategory(name: String, type: String) {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _categoryActionResult.value = CategoryActionResult.Error("Chưa đăng nhập")
            return
        }
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            _categoryActionResult.value = CategoryActionResult.Error("Vui lòng nhập tên danh mục")
            return
        }

        viewModelScope.launch {
            runCatching {
                categoryRepository.createCategory(uid, trimmedName, type)
            }.onSuccess { created ->
                if (created == null) {
                    _categoryActionResult.value = CategoryActionResult.Error("Không thể tạo danh mục")
                    return@onSuccess
                }

                currentTransactionType = type
                loadCategorySuggestions((_uiState.value ?: RecognitionResultUiState()).recognizedText)

                val existingState = _uiState.value ?: RecognitionResultUiState()
                val withSelected = existingState.copy(
                    transactionType = currentTransactionType,
                    category = created.name,
                    suggestedCategories = (listOf(created.name) + existingState.suggestedCategories)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinctBy { it.lowercase(Locale.getDefault()) },
                )
                _uiState.value = withSelected
                _categoryActionResult.value = CategoryActionResult.Success(created.name)
            }.onFailure {
                _categoryActionResult.value = CategoryActionResult.Error(it.message ?: "Không thể tạo danh mục")
            }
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
        transactionTypeDisplay: String,
        budgetName: String?,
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
                val autoCategoryEnabled = getOrCreateUserSettings(uid)
                    .getOrNull()
                    ?.isAutoCategory
                    ?: false

                if (categoryNameToId.isEmpty()) {
                    runCatching {
                        categoryRepository.getCategoriesForUser(uid, type = currentTransactionType)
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
                    type = currentTransactionType,
                    date = dateIso,
                    time = timeStr,
                    paymentMethod = "Tiền mặt",
                    note = note,
                    merchant = "",
                    source = "voice",
                    imageUrl = "",
                    ocrRawText = "",
                    nlpRawText = _uiState.value?.recognizedText.orEmpty(),
                    isAutoCategory = autoCategoryEnabled,
                    isVerified = true,
                )
                receiptDataRepository.saveTransaction(tx)
                _saveResult.value = SaveResult.Success(
                    summary = SavedTransactionSummary(
                        amount = "${formatWithDots(amount.toLong())} đ",
                        transactionType = transactionTypeDisplay.trim().ifBlank {
                            if (currentTransactionType == TYPE_INCOME) "Thu nhập" else "Chi tiêu"
                        },
                        category = category.trim(),
                        budget = budgetName?.trim().orEmpty().ifBlank { "Không chọn" },
                        date = dateDisplay.trim(),
                        note = note.trim().ifBlank { "-" },
                    )
                )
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

        val autoCategoryEnabled = getOrCreateUserSettings(uid)
            .getOrNull()
            ?.isAutoCategory
            ?: false

        val categories = categoryRepository.getCategoriesForUser(uid, type = currentTransactionType)
        if (categories.isEmpty()) {
            _uiState.postValue(
                (_uiState.value ?: RecognitionResultUiState()).copy(
                    transactionType = currentTransactionType,
                    category = "",
                    suggestedCategories = emptyList(),
                )
            )
            return
        }

        cacheCategoryMappings(categories)

        val currentCategory = (_uiState.value ?: RecognitionResultUiState()).category.trim()

        if (!autoCategoryEnabled) {
            val dropdownItems = categories
                .map { it.name.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase(Locale.getDefault()) }

            val selectedCategory = when {
                currentCategory.isNotBlank() && dropdownItems.any {
                    it.equals(currentCategory, ignoreCase = true)
                } -> dropdownItems.first { it.equals(currentCategory, ignoreCase = true) }
                else -> dropdownItems.firstOrNull().orEmpty()
            }

            _uiState.postValue(
                (_uiState.value ?: RecognitionResultUiState()).copy(
                    transactionType = currentTransactionType,
                    category = selectedCategory,
                    suggestedCategories = dropdownItems,
                )
            )
            return
        }

        val amount = VoiceAmountExtractor.parseAmountDigits(transactionNote).toDoubleOrNull()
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

        val selectedCategory = when {
            currentCategory.isNotBlank() && dropdownItems.any {
                it.equals(currentCategory, ignoreCase = true)
            } -> dropdownItems.first { it.equals(currentCategory, ignoreCase = true) }
            suggestedNames.isNotEmpty() -> suggestedNames.first()
            else -> dropdownItems.firstOrNull().orEmpty()
        }

        if (selectedCategory.isBlank()) return

        _uiState.postValue(
            (_uiState.value ?: RecognitionResultUiState()).copy(
                transactionType = currentTransactionType,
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

    fun clearCategoryActionResult() {
        _categoryActionResult.value = null
    }

    fun resolveCategoryIdForBudget(categoryName: String): String {
        return resolveCategoryId(categoryName)
    }

    private fun buildNoteWithoutAmount(rawText: String, amountDigits: String): String {
        val base = rawText.ifBlank { "An trua" }
        val amount = amountDigits.toLongOrNull() ?: return base
        if (amount <= 0L) return base

        return removeAmountSegment(base, amount.toString())
    }

    private fun removeAmountSegment(input: String, targetAmountDigits: String): String {
        val tokenSpans = Regex("\\S+").findAll(input).toList()
        if (tokenSpans.isEmpty()) return input

        var bestStartTokenIndex = -1
        var bestEndTokenIndex = -1
        var bestLength = Int.MAX_VALUE

        for (start in tokenSpans.indices) {
            for (end in start until tokenSpans.size) {
                val candidateRange = tokenSpans[start].range.first..tokenSpans[end].range.last
                val candidate = input.substring(candidateRange)
                if (!candidate.isAmountLikeSpan()) continue

                val parsed = VoiceAmountExtractor.parseAmountDigits(candidate)
                if (parsed == targetAmountDigits) {
                    val length = candidateRange.last - candidateRange.first + 1
                    val bestStart = if (bestStartTokenIndex >= 0) tokenSpans[bestStartTokenIndex].range.first else Int.MAX_VALUE
                    if (length < bestLength || (length == bestLength && candidateRange.first > bestStart)) {
                        bestLength = length
                        bestStartTokenIndex = start
                        bestEndTokenIndex = end
                    }
                }
            }
        }

        if (bestStartTokenIndex < 0 || bestEndTokenIndex < 0) return normalizeNoteWhitespace(input)

        var removeStartTokenIndex = bestStartTokenIndex
        while (removeStartTokenIndex > 0 && shouldAbsorbPreviousAmountToken(
                currentToken = input.substring(tokenSpans[removeStartTokenIndex].range),
                previousToken = input.substring(tokenSpans[removeStartTokenIndex - 1].range),
            )) {
            removeStartTokenIndex -= 1
        }

        var removeStart = tokenSpans[removeStartTokenIndex].range.first
        val removeEnd = tokenSpans[bestEndTokenIndex].range.last

        // Remove filler connector before amount, e.g. "het", so note keeps only core content.
        val previousTokenIndex = removeStartTokenIndex - 1
        if (previousTokenIndex >= 0) {
            val previousToken = input.substring(tokenSpans[previousTokenIndex].range)
            if (previousToken.isAmountConnectorWord()) {
                removeStart = tokenSpans[previousTokenIndex].range.first
            }
        }

        val withoutAmount = buildString {
            append(input.substring(0, removeStart))
            append(input.substring(removeEnd + 1))
        }
        return normalizeNoteWhitespace(withoutAmount)
    }

    private fun String.isAmountLikeSpan(): Boolean {
        val amountWordPattern = Regex("(?iu)^(khong|không|mot|một|hai|ba|bon|bốn|tu|tư|nam|năm|lam|lăm|sau|sáu|bay|bảy|tam|tám|chin|chín|muoi|mười|tram|trăm|nghin|nghìn|ngan|ngàn|trieu|triệu|ty|tỷ|k|lit|ruoi|rưỡi|linh|le|lẻ|va|và|dong|đồng|d|đ)$")
        val strippedTokens = trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (strippedTokens.isEmpty()) return false

        return strippedTokens.all { token ->
            val clean = token
                .lowercase(Locale.getDefault())
                .replace("^[,.;:!?()\\[\\]{}'\"“”‘’]+|[,.;:!?()\\[\\]{}'\"“”‘’]+$".toRegex(), "")
                .trim()

            clean.isNotBlank() && (
                clean.any { it.isDigit() } ||
                    amountWordPattern.matches(clean) ||
                    clean.contains('.', ignoreCase = true) ||
                    clean.contains(',', ignoreCase = true)
                )
        }
    }

    private fun String.isAmountConnectorWord(): Boolean {
        val clean = lowercase(Locale.getDefault())
            .replace("^[,.;:!?()\\[\\]{}'\"“”‘’]+|[,.;:!?()\\[\\]{}'\"“”‘’]+$".toRegex(), "")
            .trim()
        if (clean.isBlank()) return false

        val noAccent = Normalizer.normalize(clean, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")

        return noAccent in setOf("het", "mat", "khoang", "tam", "gan")
    }

    private fun shouldAbsorbPreviousAmountToken(currentToken: String, previousToken: String): Boolean {
        val current = currentToken.normalizedMoneyToken()
        val previous = previousToken.normalizedMoneyToken()
        if (current.isBlank() || previous.isBlank()) return false

        val startsWithImplicitUnit = current in setOf(
            "tram", "muoi", "chuc", "nghin", "ngan", "k", "trieu", "ty", "lit", "ruoi",
        )
        if (!startsWithImplicitUnit) return false

        return previous.any { it.isDigit() } || previous in setOf(
            "khong", "mot", "mots", "m", "hai", "ba", "bon", "tu", "nam", "lam", "sau", "bay", "tam", "chin",
            "linh", "le", "va",
        )
    }

    private fun String.normalizedMoneyToken(): String {
        if (isBlank()) return ""
        val clean = lowercase(Locale.getDefault())
            .replace("^[,.;:!?()\\[\\]{}'\"“”‘’]+|[,.;:!?()\\[\\]{}'\"“”‘’]+$".toRegex(), "")
            .trim()
        if (clean.isBlank()) return ""

        return Normalizer.normalize(clean, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .trim()
    }

    private fun normalizeNoteWhitespace(text: String): String {
        return text
            .replace(Regex("(?iu)\\b(h[eế]t|m[aấ]t|kho[aả]ng|t[aầ]m|g[aầ]n)\\s*([,.;:!?])?\\s*$"), "")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("\\s+([,.;:!?])"), "$1")
            .trim()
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
    val transactionType: String = TYPE_EXPENSE,
    val category: String = "An uong",
    val suggestedCategories: List<String> = listOf("An uong"),
    val date: String = "25/02/2026",
    val note: String = "An trua",
)

sealed class CategoryActionResult {
    data class Success(val name: String) : CategoryActionResult()
    data class Error(val message: String) : CategoryActionResult()
}

sealed class SaveResult {
    data class Success(val summary: SavedTransactionSummary) : SaveResult()
    data class Error(val message: String) : SaveResult()
}

data class SavedTransactionSummary(
    val amount: String,
    val transactionType: String,
    val category: String,
    val budget: String,
    val date: String,
    val note: String,
)

const val TYPE_EXPENSE = "expense"
const val TYPE_INCOME = "income"







