package com.proptit.mad.data.suggestion

import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.suggestion.CategorySuggestionPort
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dịch vụ gợi ý danh mục dựa trên keyword matching (rule-based đơn giản).
 *
 * ## Thuật toán:
 * 1. Normalize văn bản giao dịch (bỏ dấu, lowercase)
 * 2. Chấm điểm: tên danh mục xuất hiện trong note → +[BASE_NAME_CONTAINS] + bonus độ dài
 * 3. Áp dụng các [Rule]: keyword → tên danh mục phải chứa một trong các chuỗi cho trước → +điểm
 * 4. Xếp hạng theo điểm giảm dần, trả về tối đa [maxResults] danh mục
 * 5. Nếu không khớp gì → fallback trả về danh mục "Khác"
 *
 * ## Ví dụ:
 * - Note: "uống trà sữa" → khớp Rule("tra sua", 52, ["an", "uong", ...]) → đề xuất "Ăn uống"
 * - Note: "đổ xăng xe máy" → khớp Rule("xang", 58, ["xe", "di", ...]) → đề xuất "Di chuyển"
 *
 * Implement [CategorySuggestionPort], inject bởi Hilt (Singleton).
 */
@Singleton
class KeywordCategorySuggestionService @Inject constructor() : CategorySuggestionPort {

    /**
     * Rule gợi ý: khi note chứa [keywordInNote] thì tăng điểm cho danh mục
     * nào có tên chứa bất kỳ chuỗi nào trong [categoryNameMustContainAny].
     *
     * @property keywordInNote từ khóa tìm trong văn bản giao dịch (đã normalize)
     * @property points điểm cộng khi rule khớp
     * @property categoryNameMustContainAny danh sách chuỗi cần tìm trong tên danh mục
     */
    private data class Rule(
        val keywordInNote: String,
        val points: Int,
        val categoryNameMustContainAny: List<String>,
    )

    /**
     * Gợi ý danh sách category IDs xếp hạng từ cao đến thấp.
     *
     * @param transactionNote văn bản mô tả giao dịch
     * @param amount số tiền (không dùng trong implementation này)
     * @param categories danh sách danh mục của user từ Firestore
     * @param maxResults số lượng kết quả tối đa
     * @return danh sách category ID xếp theo điểm giảm dần
     */
    override suspend fun suggestCategoryIds(
        transactionNote: String,
        amount: Double?,
        categories: List<AppCategory>,
        maxResults: Int,
    ): List<String> {
        if (categories.isEmpty() || maxResults <= 0) return emptyList()

        val note = normalize(transactionNote)
        if (note.isBlank()) return emptyList()

        // Map: categoryId → tổng điểm
        val scores = LinkedHashMap<String, Int>()

        /** Hàm tiện ích cộng điểm vào một category ID */
        fun addScore(id: String, pts: Int) {
            scores[id] = (scores[id] ?: 0) + pts
        }

        // 1) Nếu tên danh mục xuất hiện trực tiếp trong note → điểm cao
        for (c in categories) {
            val name = normalize(c.name)
            if (name.length >= 2 && note.contains(name)) {
                addScore(c.id, BASE_NAME_CONTAINS + name.length * 2)
            }
        }

        // 2) Áp dụng các rule keyword
        for (rule in RULES) {
            if (!note.contains(rule.keywordInNote)) continue
            for (c in categories) {
                val cn = normalize(c.name)
                // Danh mục phải có tên chứa ít nhất một trong các chuỗi yêu cầu
                if (rule.categoryNameMustContainAny.any { cn.contains(it) }) {
                    addScore(c.id, rule.points)
                }
            }
        }

        // 3) Xếp hạng và lấy top results
        val ranked = scores.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .distinct()
            .take(maxResults)

        if (ranked.isNotEmpty()) return ranked

        // 4) Fallback: không khớp rule nào → tìm danh mục "Khác/Other"
        val otherId = findOtherCategoryId(categories)
        return if (otherId != null) listOf(otherId) else emptyList()
    }

    /**
     * Tìm danh mục "Khác" / "Other" / "Chung" trong danh sách của user.
     * Ưu tiên exact match ("khac", "other"), sau đó tìm partial match.
     *
     * @param categories danh sách danh mục của user
     * @return category ID nếu tìm được, null nếu không có danh mục nào phù hợp
     */
    private fun findOtherCategoryId(categories: List<AppCategory>): String? {
        var best: AppCategory? = null
        for (c in categories) {
            val n = normalize(c.name)
            when {
                n == "khac" || n == "other" -> return c.id  // Exact match → trả ngay
                n.contains("khac") && !n.contains("khac tinh") -> best = c
                n.contains("other") -> best = c
                n.contains("chung") || n.contains("con lai") || n.contains("misc") ->
                    if (best == null) best = c
            }
        }
        return best?.id
    }

    /**
     * Normalize văn bản: bỏ dấu + lowercase (dùng NFD).
     * Nhẹ hơn [TextNormalizer.normalizeForAi] vì không cần bigram.
     */
    private fun normalize(s: String): String {
        val n = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .lowercase()
        return n.trim()
    }

    companion object {
        /** Điểm cơ bản khi tên danh mục xuất hiện trực tiếp trong note */
        private const val BASE_NAME_CONTAINS = 85

        /**
         * Danh sách rules keyword → danh mục.
         * Từ khóa nào nhiều điểm hơn → độ ưu tiên cao hơn.
         */
        private val RULES: List<Rule> = listOf(
            // ─── Ăn uống ───
            Rule("com",     55, listOf("an", "uong", "do", "food", "bua", "tiec")),
            Rule("pho",     55, listOf("an", "uong", "do", "food")),
            Rule("bun",     52, listOf("an", "uong", "do")),
            Rule("tra sua", 52, listOf("an", "uong", "do")),
            Rule("ca phe",  50, listOf("an", "uong", "do")),
            Rule("banh mi", 50, listOf("an", "uong", "do")),
            Rule("lau",     48, listOf("an", "uong", "do")),
            Rule("buffet",  48, listOf("an", "uong", "do")),
            Rule("do an",   52, listOf("an", "uong", "do")),

            // ─── Di chuyển ───
            Rule("xang",    58, listOf("xe", "di", "chang", "transport", "grab", "xang")),
            Rule("dau xang",62, listOf("xe", "di", "chang", "transport")),
            Rule("grab",    55, listOf("xe", "di", "chang", "transport")),
            Rule("xe om",   50, listOf("xe", "di", "chang", "transport")),
            Rule("taxi",    50, listOf("xe", "di", "chang", "transport")),
            Rule("bus",     45, listOf("xe", "di", "chang", "transport")),
            Rule("may bay", 48, listOf("xe", "di", "chang", "bay")),

            // ─── Mua sắm ───
            Rule("mua",    40, listOf("mua", "sam", "shopping", "hang", "cua")),
            Rule("shopee", 42, listOf("mua", "sam", "shopping", "hang")),
            Rule("ao",     35, listOf("mua", "sam", "quanao", "thoi trang")),

            // ─── Hóa đơn ───
            Rule("dien",      52, listOf("dien", "hoa don", "sinh hoat", "tien ich", "bill", "hoa")),
            Rule("nuoc",      48, listOf("nuoc", "sinh hoat", "hoa don")),
            Rule("wifi",      50, listOf("internet", "mang", "wifi", "cuoc")),
            Rule("internet",  50, listOf("internet", "mang", "wifi")),
            Rule("tien nha",  55, listOf("nha", "thue", "quan ly")),

            // ─── Học tập ───
            Rule("hoc phi",   72, listOf("hoc", "tap", "truong", "education", "khoa", "phi")),
            Rule("hoc",       58, listOf("hoc", "tap", "truong", "education", "khoa")),
            Rule("khoa hoc",  58, listOf("hoc", "tap", "truong", "education")),
            Rule("sach",      48, listOf("hoc", "sach", "tai lieu", "education")),

            // ─── Giải trí ───
            Rule("phim",     45, listOf("giai tri", "xem", "film")),
            Rule("game",     45, listOf("giai tri", "choi")),
            Rule("karaoke",  45, listOf("giai tri", "hat")),

            // ─── Sức khỏe ───
            Rule("gym",  48, listOf("suc khoe", "the duc", "tap")),
            Rule("kham", 50, listOf("suc khoe", "benh", "thuoc")),

            // ─── Thu nhập ───
            Rule("luong",     65, listOf("luong", "thu nhap", "salary", "thuong", "thu")),
            Rule("thuong",    55, listOf("luong", "thuong", "thu nhap")),
            Rule("freelance", 45, listOf("thu nhap", "luong", "part")),
        )
    }
}
