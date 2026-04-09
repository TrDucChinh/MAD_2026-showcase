package com.proptit.mad.ui.main.receipt

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.proptit.mad.domain.model.LineItem
import com.proptit.mad.domain.model.OcrUiState
import com.proptit.mad.domain.model.ReceiptCategoryAllocation
import com.proptit.mad.domain.model.ReceiptResponse
import com.proptit.mad.domain.model.SavedReceiptPreview
import com.proptit.mad.domain.model.TransactionToSave
import com.proptit.mad.domain.repository.ExpendRepository
import com.proptit.mad.domain.repository.ReceiptRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.max
import kotlin.system.measureTimeMillis

@HiltViewModel
class ReceiptViewModel @Inject constructor(
    private val repository: ReceiptRepository,
    private val expendRepository: ExpendRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<OcrUiState>(OcrUiState.Idle)
    val uiState: StateFlow<OcrUiState> = _uiState
    private val _categorySuggestions = MutableStateFlow<List<String>>(emptyList())
    val categorySuggestions = _categorySuggestions.asStateFlow()

    private val categoryNameToId = mutableMapOf<String, String>()

    private var currentResult: ReceiptResponse? = null
    private var currentImageUri: Uri? = null
    private var currentImageUrl: String = ""
    private var lastSavedReceiptPreview: SavedReceiptPreview? = null

    val currentResultSnapshot: ReceiptResponse? get() = currentResult
    val currentImageUriSnapshot: Uri? get() = currentImageUri
    val lastSavedReceiptPreviewSnapshot: SavedReceiptPreview? get() = lastSavedReceiptPreview

    fun resolveCategoryId(categoryName: String): String {
        val normalizedName = normalizeCategoryName(categoryName)
        return categoryNameToId[normalizedName]
            ?: categoryNameToId.entries.firstOrNull {
                it.key.equals(normalizedName, ignoreCase = true)
            }?.value
            ?: normalizedName
    }

    fun normalizeCategoryName(rawCategory: String?): String {
        val cleaned = rawCategory
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.replace('_', ' ')
            ?: return "Khác"

        val alias = when (normalizeKey(cleaned)) {
            "an uong", "food", "fnb" -> "Ăn uống"
            "di lai", "di chuyen", "transport" -> "Đi lại"
            "mua sam", "shopping" -> "Mua sắm"
            "suc khoe", "health" -> "Sức khỏe"
            "lam dep", "beauty" -> "Làm đẹp"
            "giai tri", "entertainment" -> "Giải trí"
            "hoa don", "utilities", "tien ich" -> "Hóa đơn"
            "nha o", "housing" -> "Nhà ở"
            "du lich", "travel" -> "Du lịch"
            "the thao", "sport", "sports" -> "Thể thao"
            "qua tang", "gift", "gifts" -> "Quà tặng"
            "hoc tap", "education" -> "Học tập"
            "khac", "other", "others" -> "Khác"
            else -> cleaned
        }

        val directMatch = categoryNameToId.keys.firstOrNull { it.equals(alias, ignoreCase = true) }
        if (directMatch != null) return directMatch

        val aliasKey = normalizeKey(alias)
        return categoryNameToId.keys.firstOrNull { normalizeKey(it) == aliasKey } ?: alias
    }

    init {
        refreshCategorySuggestions()
    }

    fun scanReceipt(imageUri: Uri, userId: String) {
        viewModelScope.launch {
            currentImageUri = imageUri
            _uiState.value = OcrUiState.Scanning
            Timber.d("OCR_DEBUG: Bắt đầu scan. ImageUri: %s", imageUri)

            var durationMs = 0L
            try {
                // Bước 1: ML Kit
                val blocks = repository.extractTextFromImage(imageUri)
                Timber.d("OCR_DEBUG: ML Kit hoàn tất. Số lượng blocks: %d", blocks.size)

                if (blocks.isEmpty()) {
                    Timber.e("OCR_DEBUG: ML Kit không nhận diện được chữ.")
                    _uiState.value = OcrUiState.Error("Không thể đọc hóa đơn. Vui lòng thử lại với ảnh rõ hơn.")
                    repository.saveScanLog(userId, null, "", "failed", "No text blocks detected")
                    return@launch
                }

                _uiState.value = OcrUiState.Processing
                
                // Bước 2: Upload ảnh
                Timber.d("OCR_DEBUG: Đang upload ảnh lên Cloudinary...")
                currentImageUrl = repository.uploadImage(imageUri, userId)
                Timber.d("OCR_DEBUG: Upload xong. URL: %s", currentImageUrl)

                // Bước 3: Gọi API
                Timber.d("OCR_DEBUG: Đang gửi request đến API...")
                var result: ReceiptResponse
                durationMs = measureTimeMillis {
                    result = repository.processReceipt(blocks)
                }
                result = normalizeReceiptResult(result)
                Timber.d("OCR_DEBUG: API trả về kết quả thành công. Type: %s", result.receiptType)

                currentResult = result
                _uiState.value = OcrUiState.Success(result)

                repository.saveScanLog(
                    userId = userId,
                    transactionId = null,
                    imageUrl = currentImageUrl,
                    status = "success",
                    durationMs = durationMs
                )
            } catch (e: Exception) {
                Timber.e(e, "OCR_DEBUG: Lỗi xảy ra trong quá trình scan")
                val msg = when {
                    e.message?.contains("timeout") == true ->
                        "Server đang khởi động, vui lòng thử lại sau 30 giây"
                    e.message?.contains("Unable to resolve host") == true ->
                        "Không có kết nối mạng"
                    else -> "Có lỗi xảy ra: ${e.message}"
                }
                _uiState.value = OcrUiState.Error(msg)
                repository.saveScanLog(
                    userId = userId,
                    transactionId = null,
                    imageUrl = currentImageUrl,
                    status = "failed",
                    errorMessage = e.message,
                    durationMs = durationMs
                )
            }
        }
    }

    fun saveSingleTransaction(
        userId: String,
        walletId: String? = null,
        categoryId: String,
        amount: Int,
        merchant: String,
        note: String,
        date: String,
        time: String? = null
    ) {
        val result = currentResult ?: return
        viewModelScope.launch {
            try {
                val resolvedWalletId = walletId?.takeIf { it.isNotBlank() }
                    ?: repository.resolveWalletId(userId)
                val resolvedCategoryId = resolveCategoryId(categoryId)
                require(amount > 0) { "Tổng tiền không hợp lệ" }
                val tx = TransactionToSave(
                    userId = userId,
                    walletId = resolvedWalletId,
                    categoryId = resolvedCategoryId,
                    amount = amount,
                    date = normalizeDateForSave(date),
                    note = note,
                    merchant = merchant,
                    imageUrl = currentImageUrl,
                    ocrRawText = result.rawText,
                    nlpRawText = result.nlpRawText,
                    nlpConfidence = result.nlpConfidence,
                    isVerified = true,
                )
                val txId = repository.saveTransaction(tx)
                lastSavedReceiptPreview = SavedReceiptPreview(
                    transactionId = txId,
                    merchant = merchant.ifBlank { result.merchantName.orEmpty() },
                    date = normalizeDateForSave(date),
                    time = time,
                    totalAmount = amount,
                    imageUrl = currentImageUrl,
                    imageUri = currentImageUri?.toString(),
                    primaryCategory = normalizeCategoryName(categoryId),
                    receiptType = result.receiptType,
                    categoryAllocations = listOf(
                        ReceiptCategoryAllocation(category = normalizeCategoryName(categoryId), amount = amount)
                    ),
                    note = note,
                    rawText = result.rawText,
                    itemCount = result.items.size
                )

                val normalizedCategoryId = normalizeCategoryName(categoryId)
                val normalizedMerchantCategory = normalizeCategoryName(result.merchantCategory)
                if (normalizedCategoryId != normalizedMerchantCategory) {
                    val predictedCategory = normalizedMerchantCategory.takeIf { it.isNotBlank() }
                        ?: "Khác"
                    repository.saveCategoryFeedback(
                        userId = userId,
                        transactionId = txId,
                        itemName = result.merchantName ?: "",
                        predictedCategory = predictedCategory,
                        correctedCategory = normalizedCategoryId,
                        confidence = result.merchantConfidence,
                        source = if (result.merchantLowConf) "fallback" else "model"
                    )
                }

                _uiState.value = OcrUiState.Saved(1)
            } catch (e: Exception) {
                _uiState.value = OcrUiState.Error("Lưu thất bại: ${e.message}")
            }
        }
    }

    fun saveMultipleTransactions(
        userId: String,
        walletId: String? = null,
        editedItems: List<LineItem>,
        totalAmountOverride: Int? = null,
        date: String,
        time: String? = null,
        merchantName: String? = null,
        note: String = ""
    ) {
        val result = currentResult ?: return
        viewModelScope.launch {
            try {
                val resolvedWalletId = walletId?.takeIf { it.isNotBlank() }
                    ?: repository.resolveWalletId(userId)
                val resolvedMerchant = merchantName?.takeIf { it.isNotBlank() }
                    ?: result.merchantName.orEmpty()
                var savedCount = 0
                val breakdown = editedItems.groupBy { item ->
                    val editedCategory = item.editedCategory
                    val baseCategory = editedCategory?.takeIf { it.isNotBlank() }
                        ?: item.category?.takeIf { it.isNotBlank() }
                    normalizeCategoryName(baseCategory)
                }
                    .mapValues { (_, items) -> items.sumOf { resolveEditedAmount(it) } }
                val resolvedTotalAmount = totalAmountOverride?.takeIf { it > 0 }
                    ?: editedItems.sumOf { resolveEditedAmount(it) }

                require(resolvedTotalAmount > 0) {
                    "Tổng tiền không hợp lệ"
                }

                val topCategoryName = breakdown.maxByOrNull { it.value }?.key ?: "Khác"
                val tx = TransactionToSave(
                    userId = userId,
                    walletId = resolvedWalletId,
                    categoryId = resolveCategoryId(topCategoryName),
                    amount = resolvedTotalAmount,
                    date = normalizeDateForSave(date),
                    note = note,
                    merchant = resolvedMerchant,
                    imageUrl = currentImageUrl,
                    ocrRawText = result.rawText,
                    ocrItems = editedItems,
                    ocrBreakdown = breakdown,
                    nlpRawText = result.nlpRawText,
                    nlpConfidence = result.nlpConfidence,
                    isVerified = true,
                )
                val txId = repository.saveTransaction(tx)
                savedCount++
                lastSavedReceiptPreview = SavedReceiptPreview(
                    transactionId = txId,
                    merchant = resolvedMerchant,
                    date = normalizeDateForSave(date),
                    time = time,
                    totalAmount = resolvedTotalAmount,
                    imageUrl = currentImageUrl,
                    imageUri = currentImageUri?.toString(),
                    primaryCategory = normalizeCategoryName(breakdown.maxByOrNull { it.value }?.key),
                    receiptType = result.receiptType,
                    categoryAllocations = breakdown.map { (category, amount) ->
                        ReceiptCategoryAllocation(category = normalizeCategoryName(category), amount = amount)
                    }.sortedByDescending { it.amount },
                    note = note,
                    rawText = result.rawText,
                    itemCount = editedItems.size
                )

                editedItems.forEach { item ->
                    val currentEditedCategory = normalizeCategoryName(item.editedCategory?.takeIf { it.isNotBlank() } ?: item.category)
                    val originalCategory = normalizeCategoryName(item.category)
                    if (currentEditedCategory != originalCategory) {
                        repository.saveCategoryFeedback(
                            userId = userId,
                            transactionId = txId,
                            itemName = item.name ?: "",
                            predictedCategory = originalCategory,
                            correctedCategory = currentEditedCategory,
                            confidence = item.confidence ?: 0f,
                            source = if (item.lowConfidence == true) "fallback" else "model"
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
        currentResult = null
        currentImageUri = null
        currentImageUrl = ""
        _uiState.value = OcrUiState.Idle
    }

    fun clearSavedPreview() {
        lastSavedReceiptPreview = null
    }

    fun updateSavedReceiptPreview(
        category: String? = null,
        isoDate: String? = null
    ) {
        val currentPreview = lastSavedReceiptPreview ?: return
        lastSavedReceiptPreview = currentPreview.copy(
            primaryCategory = category ?: currentPreview.primaryCategory,
            date = isoDate ?: currentPreview.date
        )
    }

    fun updateSavedReceiptAndPersist(
        category: String? = null,
        isoDate: String? = null,
        onResult: (Boolean, String?) -> Unit
    ) {
        val currentPreview = lastSavedReceiptPreview
        if (currentPreview == null) {
            onResult(false, "Không có giao dịch để cập nhật")
            return
        }

        val resolvedIsoDate = isoDate?.let(::normalizeDateForSave)
        val resolvedCategoryName = category
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let(::normalizeCategoryName)

        viewModelScope.launch {
            try {
                repository.updateTransactionFields(
                    transactionId = currentPreview.transactionId,
                    categoryId = resolvedCategoryName?.let(::resolveCategoryId),
                    date = resolvedIsoDate
                )
                lastSavedReceiptPreview = currentPreview.copy(
                    primaryCategory = resolvedCategoryName ?: currentPreview.primaryCategory,
                    date = resolvedIsoDate ?: currentPreview.date
                )
                onResult(true, null)
            } catch (e: Exception) {
                onResult(false, e.message)
            }
        }
    }

    fun markSaveFlowHandled() {
        if (_uiState.value is OcrUiState.Saved) {
            _uiState.value = OcrUiState.Idle
        }
    }

    fun deleteSavedReceipt(transactionId: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                repository.deleteTransaction(transactionId)
                currentResult = null
                currentImageUri = null
                currentImageUrl = ""
                lastSavedReceiptPreview = null
                _uiState.value = OcrUiState.Idle
                onResult(true, null)
            } catch (e: Exception) {
                onResult(false, e.message)
            }
        }
    }

    fun refreshCategorySuggestions() {
        viewModelScope.launch {
            val fallbackCategories = listOf(
                "Ăn uống", "Đi lại", "Sức khỏe", "Làm đẹp",
                "Mua sắm", "Học tập", "Giải trí", "Hóa đơn",
                "Nhà ở", "Du lịch", "Thể thao", "Quà tặng", "Khác"
            )

            val firestoreCategoryInfos = runCatching { repository.getSystemCategoriesWithId() }
                .getOrDefault(emptyList())

            if (firestoreCategoryInfos.isNotEmpty()) {
                categoryNameToId.clear()
                firestoreCategoryInfos.forEach { info ->
                    categoryNameToId[info.name] = info.id
                }
            }

            val firestoreCategories = firestoreCategoryInfos.map { it.name }

            val localDbCategories = runCatching { expendRepository.getDistinctCategories() }
                .getOrDefault(emptyList())

            val base = if (firestoreCategories.isNotEmpty()) firestoreCategories else fallbackCategories
            _categorySuggestions.value = (base + localDbCategories)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .sortedBy { it.lowercase() }
        }
    }

    fun shouldUseSupermarketFlow(result: ReceiptResponse): Boolean {
        val categories = resolvedBreakdown(result)
            .filterValues { it > 0 }
            .keys
        return categories.size > 1
    }

    fun resolvePreferredTotalAmount(result: ReceiptResponse, overrideAmount: Int? = null): Int {
        return overrideAmount?.takeIf { it > 0 }
            ?: normalizeReceiptResult(result).totalAmount
            ?: 0
    }

    private fun normalizeReceiptResult(result: ReceiptResponse): ReceiptResponse {
        val normalizedItems = result.items.map { item ->
            val safeCategory = normalizeCategoryName(item.editedCategory?.takeIf { it.isNotBlank() } ?: item.category)
            item.copy(
                editedCategory = safeCategory,
                editedAmount = resolveEditedAmount(item)
            )
        }

        val baseBreakdown = (result.breakdown ?: emptyMap())
            .mapKeys { (category, _) -> normalizeCategoryName(category) }
            .filterValues { it > 0 }

        val breakdownFromItems = normalizedItems
            .groupBy { item ->
                normalizeCategoryName(
                    item.editedCategory?.takeIf { it.isNotBlank() }
                        ?: item.category?.takeIf { it.isNotBlank() }
                )
            }
            .mapValues { (_, items) -> items.sumOf { resolveEditedAmount(it) } }
            .filterValues { it > 0 }

        val mergedBreakdown = if (breakdownFromItems.isNotEmpty()) breakdownFromItems else baseBreakdown
        val mergedSum = mergedBreakdown.values.sum()
        val itemSum = normalizedItems.sumOf { resolveEditedAmount(it) }
        val knownBreakdownSum = mergedKnownBreakdown(mergedBreakdown).values.sum()
        val rawTextTotal = extractTotalFromRawText((result.rawText as String?).orEmpty())
        val apiTotal = result.totalAmount ?: 0

        val normalizedTotal = chooseBestTotal(
            apiTotal = apiTotal,
            mergedSum = mergedSum,
            itemSum = itemSum,
            knownBreakdownSum = knownBreakdownSum,
            rawTextTotal = rawTextTotal
        )
        Timber.d(
            "OCR_DEBUG_TOTAL: api=%d merged=%d itemSum=%d knownBreakdown=%d rawText=%s -> chosen=%d",
            apiTotal,
            mergedSum,
            itemSum,
            knownBreakdownSum,
            rawTextTotal?.toString() ?: "null",
            normalizedTotal
        )

        val normalizedMultiCat = mergedBreakdown.count { it.value > 0 } > 1
        val safeRawText = (result.rawText as String?).orEmpty()
        val safeNlpRawText = (result.nlpRawText as String?).orEmpty()
        val normalizedMerchantCategory = normalizeCategoryName(result.merchantCategory)
        val calibratedMerchantCategory = calibrateMerchantCategory(
            currentMerchantCategory = normalizedMerchantCategory,
            merchantConfidence = result.merchantConfidence,
            merchantLowConf = result.merchantLowConf,
            breakdown = mergedBreakdown,
            items = normalizedItems
        )

        return result.copy(
            merchantCategory = calibratedMerchantCategory,
            totalAmount = normalizedTotal,
            items = normalizedItems,
            breakdown = mergedBreakdown,
            isMultiCat = normalizedMultiCat,
            rawText = safeRawText,
            nlpRawText = safeNlpRawText
        )
    }

    private fun resolvedBreakdown(result: ReceiptResponse): Map<String, Int> {
        val fromItems = result.items
            .groupBy { item ->
                normalizeCategoryName(
                    item.editedCategory?.takeIf { it.isNotBlank() }
                        ?: item.category?.takeIf { it.isNotBlank() }
                )
            }
            .mapValues { (_, items) -> items.sumOf { resolveEditedAmount(it) } }
            .filterValues { it > 0 }

        if (fromItems.isNotEmpty()) return fromItems

        return result.breakdown?.filterValues { it > 0 } ?: emptyMap()
    }

    private fun mergedKnownBreakdown(breakdown: Map<String, Int>): Map<String, Int> {
        return breakdown.filterKeys {
            normalizeKey(it) != normalizeKey("Khác") && normalizeKey(it) != normalizeKey("other")
        }
    }

    private fun calibrateMerchantCategory(
        currentMerchantCategory: String,
        merchantConfidence: Float,
        merchantLowConf: Boolean,
        breakdown: Map<String, Int>,
        items: List<LineItem>
    ): String {
        val dominant = dominantCategorySignal(breakdown, items) ?: return currentMerchantCategory
        val modelUncertain = merchantLowConf || merchantConfidence < 0.75f
        val currentIsOther = normalizeKey(currentMerchantCategory) == normalizeKey("Khác")
        val shouldOverride = dominant.ratio >= 0.8f && (modelUncertain || currentIsOther)

        if (shouldOverride && !dominant.category.equals(currentMerchantCategory, ignoreCase = true)) {
            Timber.w(
                "OCR_DEBUG_CATEGORY: override merchantCategory %s -> %s (modelConf=%.2f lowConf=%s ratio=%.2f)",
                currentMerchantCategory,
                dominant.category,
                merchantConfidence,
                merchantLowConf,
                dominant.ratio
            )
            return dominant.category
        }

        Timber.d(
            "OCR_DEBUG_CATEGORY: keep merchantCategory=%s dominant=%s ratio=%.2f modelConf=%.2f lowConf=%s",
            currentMerchantCategory,
            dominant.category,
            dominant.ratio,
            merchantConfidence,
            merchantLowConf
        )
        return currentMerchantCategory
    }

    private data class CategorySignal(
        val category: String,
        val ratio: Float
    )

    private fun dominantCategorySignal(
        breakdown: Map<String, Int>,
        items: List<LineItem>
    ): CategorySignal? {
        val source = mergedKnownBreakdown(breakdown)
        val sourceSum = source.values.sum()
        if (source.isNotEmpty() && sourceSum > 0) {
            val top = source.maxByOrNull { it.value } ?: return null
            return CategorySignal(
                category = normalizeCategoryName(top.key),
                ratio = top.value.toFloat() / sourceSum.toFloat()
            )
        }

        val groupedItems = items
            .groupBy { item ->
                normalizeCategoryName(item.editedCategory?.takeIf { it.isNotBlank() } ?: item.category)
            }
            .mapValues { (_, grouped) -> grouped.size }
        val itemCount = groupedItems.values.sum()
        if (itemCount <= 0) return null

        val top = groupedItems.maxByOrNull { it.value } ?: return null
        return CategorySignal(
            category = top.key,
            ratio = top.value.toFloat() / itemCount.toFloat()
        )
    }

    private fun chooseBestTotal(
        apiTotal: Int,
        mergedSum: Int,
        itemSum: Int,
        knownBreakdownSum: Int,
        rawTextTotal: Int?
    ): Int {
        val stableReference = listOfNotNull(
            rawTextTotal?.takeIf { it > 0 },
            knownBreakdownSum.takeIf { it > 0 },
            itemSum.takeIf { it > 0 }
        ).firstOrNull()

        val apiLooksOutlier = apiTotal > 0 && (
            apiTotal > 5_000_000 ||
                (stableReference != null && stableReference > 0 && apiTotal > stableReference * 30)
            )
        if (apiLooksOutlier) {
            Timber.w(
                "OCR_DEBUG_TOTAL: API total looks outlier api=%d stableReference=%s",
                apiTotal,
                stableReference?.toString() ?: "null"
            )
            return stableReference ?: mergedSum.takeIf { it > 0 } ?: 0
        }

        return when {
            mergedSum <= 0 -> apiTotal.takeIf { it > 0 } ?: stableReference ?: 0
            apiTotal <= 0 -> mergedSum
            abs(apiTotal - mergedSum) > max(5_000, (mergedSum * 0.35f).toInt()) -> {
                rawTextTotal?.takeIf { it > 0 }
                    ?: knownBreakdownSum.takeIf { it > 0 }
                    ?: mergedSum
            }
            else -> apiTotal
        }
    }

    private fun extractTotalFromRawText(rawText: String): Int? {
        if (rawText.isBlank()) return null
        val lines = rawText.lines()
        val nearTotalCandidates = mutableListOf<Int>()
        val formattedCandidates = mutableListOf<Int>()
        val plainCandidates = mutableListOf<Int>()

        lines.forEachIndexed { index, line ->
            val tokensOnLine = extractMoneyTokens(line)
            val valuesOnLine = tokensOnLine.map { it.value }
            formattedCandidates.addAll(tokensOnLine.filter { it.hasSeparator }.map { it.value })
            plainCandidates.addAll(tokensOnLine.filter { !it.hasSeparator }.map { it.value })

            val key = normalizeKey(line)
            if (key.contains("tong") || key.contains("total") || key.contains("thanh tien")) {
                nearTotalCandidates.addAll(valuesOnLine)
                nearTotalCandidates.addAll(
                    extractMoneyTokens(lines.getOrNull(index + 1).orEmpty()).map { it.value }
                )
            }
        }

        val fromNearTotal = nearTotalCandidates
            .filter { it in 1_000..10_000_000 }
            .maxOrNull()
        if (fromNearTotal != null) {
            Timber.d("OCR_DEBUG_TOTAL: rawText total from near total line = %d", fromNearTotal)
            return fromNearTotal
        }

        val fallbackFormatted = formattedCandidates
            .filter { it in 1_000..10_000_000 }
            .maxOrNull()
        if (fallbackFormatted != null) {
            Timber.d("OCR_DEBUG_TOTAL: rawText fallback from formatted candidate = %d", fallbackFormatted)
            return fallbackFormatted
        }

        val fallbackPlain = plainCandidates
            .filter { it in 1_000..1_000_000 }
            .maxOrNull()
        if (fallbackPlain != null) {
            Timber.d("OCR_DEBUG_TOTAL: rawText fallback from plain candidate = %d", fallbackPlain)
        }
        return fallbackPlain
    }

    private data class MoneyToken(
        val value: Int,
        val hasSeparator: Boolean
    )

    private fun extractMoneyTokens(line: String): List<MoneyToken> {
        val regex = Regex("\\b\\d{1,3}(?:[.,]\\d{3})+\\b|\\b\\d{4,8}\\b")
        return regex.findAll(line)
            .mapNotNull { match ->
                val raw = match.value
                val value = raw.replace(".", "").replace(",", "").toIntOrNull() ?: return@mapNotNull null
                MoneyToken(
                    value = value,
                    hasSeparator = raw.contains('.') || raw.contains(',')
                )
            }
            .toList()
    }

    private fun normalizeKey(value: String): String {
        val source = value.lowercase()
        val replaced = source
            .replace('đ', 'd')
            .replace('ă', 'a')
            .replace('â', 'a')
            .replace('á', 'a')
            .replace('à', 'a')
            .replace('ả', 'a')
            .replace('ã', 'a')
            .replace('ạ', 'a')
            .replace('ê', 'e')
            .replace('é', 'e')
            .replace('è', 'e')
            .replace('ẻ', 'e')
            .replace('ẽ', 'e')
            .replace('ẹ', 'e')
            .replace('ô', 'o')
            .replace('ơ', 'o')
            .replace('ó', 'o')
            .replace('ò', 'o')
            .replace('ỏ', 'o')
            .replace('õ', 'o')
            .replace('ọ', 'o')
            .replace('ư', 'u')
            .replace('ú', 'u')
            .replace('ù', 'u')
            .replace('ủ', 'u')
            .replace('ũ', 'u')
            .replace('ụ', 'u')
            .replace('í', 'i')
            .replace('ì', 'i')
            .replace('ỉ', 'i')
            .replace('ĩ', 'i')
            .replace('ị', 'i')
            .replace('ý', 'y')
            .replace('ỳ', 'y')
            .replace('ỷ', 'y')
            .replace('ỹ', 'y')
            .replace('ỵ', 'y')

        return replaced
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun resolveEditedAmount(item: LineItem): Int {
        return item.editedAmount?.takeIf { it > 0 }
            ?: item.totalPrice?.takeIf { it > 0 }
            ?: item.unitPrice?.takeIf { it > 0 }
            ?: 0
    }

    private fun normalizeDateForSave(date: String): String {
        val cleaned = date.trim()
        val slashParts = cleaned.split("/")
        return if (slashParts.size == 3) {
            val day = slashParts[0].padStart(2, '0')
            val month = slashParts[1].padStart(2, '0')
            val year = slashParts[2]
            "$year-$month-$day"
        } else {
            cleaned
        }
    }
}
