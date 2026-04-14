package com.proptit.mad.domain.suggestion

import com.proptit.mad.domain.model.AppCategory

/**
 * Cổng gợi ý danh mục (AI hoặc heuristic). Implement thật có thể gọi HTTP API / Vertex AI.
 */
interface CategorySuggestionPort {

    /**
     * @return [AppCategory.id] được gợi ý tốt nhất, hoặc null.
     */
    suspend fun suggestCategoryId(
        transactionNote: String,
        amount: Double?,
        categories: List<AppCategory>,
    ): String? = suggestCategoryIds(transactionNote, amount, categories, maxResults = 1).firstOrNull()

    /**
     * Danh sách id danh mục gợi ý (ưu tiên từ cao xuống thấp), tối đa [maxResults].
     */
    suspend fun suggestCategoryIds(
        transactionNote: String,
        amount: Double?,
        categories: List<AppCategory>,
        maxResults: Int = 5,
    ): List<String>
}
