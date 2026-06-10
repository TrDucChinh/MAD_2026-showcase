package com.proptit.mad.ui.main.inputmethod

import java.text.Normalizer
import java.util.Locale

/**
 * Bộ phân loại danh mục chi tiêu bằng từ khóa (rule-based, offline).
 *
 * ## Vai trò:
 * Gợi ý danh mục cục bộ dựa trên keyword matching có trọng số.
 * Dùng làm fallback khi [com.proptit.mad.data.suggestion.KeywordCategorySuggestionService]
 * không có dữ liệu hoặc trong các context không có Hilt inject.
 *
 * ## Thuật toán:
 * 1. Normalize văn bản (bỏ dấu, lowercase)
 * 2. Với mỗi danh mục trong [rules], tính tổng điểm của các keyword khớp
 * 3. Xếp hạng danh mục theo điểm giảm dần
 * 4. Trả [CategoryPrediction] với best + top candidates
 *
 * ## Danh mục hỗ trợ:
 * An uống | Di chuyển | Mua sắm | Hóa đơn | Giải trí
 *
 * Dùng như class (không phải object) để dễ test và mock.
 */
class RuleBasedCategoryClassifier {

    /**
     * Bộ quy tắc: từ khóa + trọng số cho mỗi danh mục.
     * Key: tên danh mục hiển thị
     * Value: danh sách [KeywordRule]
     */
    private val rules: Map<String, List<KeywordRule>> = mapOf(

        // ─── Ăn uống ───────────────────────────────────────────────
        "An uong" to listOf(
            KeywordRule("an",      1),   // "ăn" – chung, điểm thấp
            KeywordRule("an trua", 3),   // "ăn trưa" – rất đặc trưng
            KeywordRule("an toi",  3),   // "ăn tối"
            KeywordRule("com",     2),   // cơm
            KeywordRule("pho",     2),   // phở
            KeywordRule("bun",     2),   // bún
            KeywordRule("mi",      1),   // mì
            KeywordRule("cafe",    2),   // cafe
            KeywordRule("ca phe",  2),   // cà phê
            KeywordRule("tra sua", 3),   // trà sữa – đặc trưng
            KeywordRule("uong",    1),   // uống
            KeywordRule("do an",   2),   // đồ ăn
            KeywordRule("quan an", 3),   // quán ăn
        ),

        // ─── Di chuyển ─────────────────────────────────────────────
        "Di chuyen" to listOf(
            KeywordRule("grab",    3),
            KeywordRule("taxi",    3),
            KeywordRule("xe om",   3),
            KeywordRule("gojek",   3),
            KeywordRule("be",      2),   // Bé (app đặt xe)
            KeywordRule("xang",    3),   // xăng
            KeywordRule("do xang", 4),   // đổ xăng – rất đặc trưng
            KeywordRule("gui xe",  3),   // gửi xe
            KeywordRule("parking", 2),
            KeywordRule("xe buyt", 3),   // xe buýt
            KeywordRule("ve xe",   3),   // vé xe
            KeywordRule("di lai",  2),   // di lại
        ),

        // ─── Mua sắm ───────────────────────────────────────────────
        "Mua sam" to listOf(
            KeywordRule("mua",      1),  // mua – chung
            KeywordRule("shopping", 3),
            KeywordRule("shop",     2),
            KeywordRule("sieu thi", 3),  // siêu thị
            KeywordRule("tap hoa",  2),  // tạp hóa
            KeywordRule("quan ao",  3),  // quần áo
            KeywordRule("giay",     2),  // giày
            KeywordRule("my pham",  2),  // mỹ phẩm
            KeywordRule("tiki",     3),
            KeywordRule("shopee",   3),
            KeywordRule("lazada",   3),
        ),

        // ─── Hóa đơn / Sinh hoạt ───────────────────────────────────
        "Hoa don" to listOf(
            KeywordRule("hoa don",  4),  // hóa đơn – rất đặc trưng
            KeywordRule("tien dien",4),  // tiền điện
            KeywordRule("tien nuoc",4),  // tiền nước
            KeywordRule("internet", 3),
            KeywordRule("wifi",     3),
            KeywordRule("dien thoai",2), // điện thoại
            KeywordRule("cuoc",     2),  // cước
            KeywordRule("thue nha", 4),  // thuê nhà
            KeywordRule("tien nha", 4),  // tiền nhà
            KeywordRule("hoc phi",  3),  // học phí
        ),

        // ─── Giải trí ──────────────────────────────────────────────
        "Giai tri" to listOf(
            KeywordRule("giai tri", 4),  // giải trí
            KeywordRule("xem phim", 4),  // xem phim
            KeywordRule("rap phim", 3),  // rạp phim
            KeywordRule("karaoke",  4),
            KeywordRule("game",     3),
            KeywordRule("du lich",  3),  // du lịch
            KeywordRule("ca nhac",  3),  // ca nhạc
            KeywordRule("bida",     3),
            KeywordRule("the thao", 2),  // thể thao
        ),
    )

    /**
     * Phân loại văn bản giao dịch thành danh mục phù hợp nhất.
     *
     * @param rawText văn bản mô tả giao dịch (có dấu tiếng Việt)
     * @return [CategoryPrediction] với danh mục tốt nhất và top candidates
     */
    fun classify(rawText: String): CategoryPrediction {
        val text = normalize(rawText)

        if (text.isBlank()) {
            return CategoryPrediction(
                bestCategory = DEFAULT_CATEGORY,
                candidates = listOf(DEFAULT_CATEGORY)
            )
        }

        // Tính điểm cho mỗi danh mục
        val scores = linkedMapOf<String, Int>()
        for ((category, categoryRules) in rules) {
            val score = categoryRules.sumOf { rule ->
                if (containsKeyword(text, rule.keyword)) rule.weight else 0
            }
            scores[category] = score
        }

        // Xếp hạng: điểm cao trước, bằng nhau thì theo thứ tự alphabet
        val sortedCandidates = scores
            .toList()
            .sortedWith(
                compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first }
            )
            .filter { it.second > 0 }
            .map { it.first }

        val best = sortedCandidates.firstOrNull() ?: DEFAULT_CATEGORY
        val topCandidates = if (sortedCandidates.isEmpty()) {
            listOf(DEFAULT_CATEGORY)
        } else {
            sortedCandidates.take(MAX_CANDIDATES)
        }

        return CategoryPrediction(bestCategory = best, candidates = topCandidates)
    }

    /**
     * Normalize văn bản: lowercase + bỏ dấu + giữ chỉ a-z0-9 + chuẩn hóa spaces.
     *
     * @param text văn bản thô
     * @return văn bản đã chuẩn hóa
     */
    private fun normalize(text: String): String {
        val lower = text.lowercase(Locale.getDefault()).trim()
        val noAccent = Normalizer.normalize(lower, Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        return noAccent.replace("[^a-z0-9\\s]".toRegex(), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    /**
     * Kiểm tra keyword có xuất hiện như từ độc lập trong text không (word boundary).
     *
     * @param text văn bản đã normalize
     * @param keyword từ khóa cần tìm (đã normalize)
     * @return true nếu keyword xuất hiện ở ranh giới từ
     */
    private fun containsKeyword(text: String, keyword: String): Boolean {
        val escaped = Regex.escape(keyword)
        val pattern = Regex("(^|\\s)$escaped(\\s|$)")
        return pattern.containsMatchIn(text)
    }

    /**
     * Rule đơn: từ khóa + trọng số.
     *
     * @property keyword từ khóa cần tìm trong văn bản (lowercase, không dấu)
     * @property weight điểm cộng khi từ khóa khớp (1 = chung, 4 = rất đặc trưng)
     */
    private data class KeywordRule(
        val keyword: String,
        val weight: Int,
    )

    companion object {
        /** Số lượng candidates tối đa trả về */
        private const val MAX_CANDIDATES = 3

        /** Danh mục mặc định khi không khớp rule nào */
        const val DEFAULT_CATEGORY = "Khac"
    }
}

/**
 * Kết quả phân loại danh mục.
 *
 * @property bestCategory danh mục gợi ý tốt nhất
 * @property candidates danh sách tối đa [RuleBasedCategoryClassifier.MAX_CANDIDATES] danh mục gợi ý
 */
data class CategoryPrediction(
    val bestCategory: String,
    val candidates: List<String>,
)
