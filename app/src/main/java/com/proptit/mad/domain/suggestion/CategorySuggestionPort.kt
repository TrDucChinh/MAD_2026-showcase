package com.proptit.mad.domain.suggestion

import com.proptit.mad.domain.model.AppCategory

/**
 * Port (interface) trong kiến trúc Clean Architecture cho chức năng gợi ý danh mục.
 *
 * ## Mục đích:
 * Tách biệt domain logic khỏi implementation cụ thể (rule-based, ML, API).
 * [RecognitionResultViewModel] chỉ biết đến interface này, không biết implementation.
 *
 * ## Implementations hiện tại:
 * - [com.proptit.mad.data.suggestion.KeywordCategorySuggestionService]: rule-based đơn giản
 * - [com.proptit.mad.data.suggestion.HybridCategorySuggestionService]: kết hợp rule + ML offline
 *
 * DI module sẽ quyết định inject implementation nào (xem SuggestionModule).
 */
interface CategorySuggestionPort {

    /**
     * Gợi ý danh mục tốt nhất cho một giao dịch.
     * Là hàm mở rộng (extension function with default impl) gọi [suggestCategoryIds].
     *
     * @param transactionNote văn bản mô tả giao dịch (ví dụ: "ăn trưa 50k")
     * @param amount số tiền giao dịch (nullable - không phải lúc nào cũng biết)
     * @param categories danh sách danh mục của user từ Firestore
     * @return [AppCategory.id] được gợi ý hoặc null nếu không gợi ý được
     */
    suspend fun suggestCategoryId(
        transactionNote: String,
        amount: Double?,
        categories: List<AppCategory>,
    ): String? = suggestCategoryIds(transactionNote, amount, categories, maxResults = 1).firstOrNull()

    /**
     * Gợi ý danh sách danh mục được xếp hạng từ cao đến thấp.
     * Dùng để hiển thị dropdown gợi ý cho user chọn.
     *
     * @param transactionNote văn bản mô tả giao dịch
     * @param amount số tiền (nullable)
     * @param categories danh sách danh mục của user từ Firestore
     * @param maxResults số lượng kết quả tối đa trả về (mặc định 5)
     * @return danh sách [AppCategory.id] xếp theo độ ưu tiên giảm dần
     */
    suspend fun suggestCategoryIds(
        transactionNote: String,
        amount: Double?,
        categories: List<AppCategory>,
        maxResults: Int = 5,
    ): List<String>
}
