package com.proptit.mad.data.suggestion

import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.suggestion.CategorySuggestionPort
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gợi ý theo điểm (từ khóa + tên danh mục).
 * Nếu không khớp gì → gợi ý danh mục **Khác** (tìm theo tên trong [categories]).
 */
@Singleton
class KeywordCategorySuggestionService @Inject constructor() : CategorySuggestionPort {

    private data class Rule(
        val keywordInNote: String,
        val points: Int,
        val categoryNameMustContainAny: List<String>,
    )

    override suspend fun suggestCategoryIds(
        transactionNote: String,
        amount: Double?,
        categories: List<AppCategory>,
        maxResults: Int,
    ): List<String> {
        if (categories.isEmpty() || maxResults <= 0) return emptyList()
        val note = normalize(transactionNote)
        if (note.isBlank()) return emptyList()

        val scores = LinkedHashMap<String, Int>()
        fun addScore(id: String, pts: Int) {
            scores[id] = (scores[id] ?: 0) + pts
        }

        for (c in categories) {
            val name = normalize(c.name)
            if (name.length >= 2 && note.contains(name)) {
                addScore(c.id, BASE_NAME_CONTAINS + name.length * 2)
            }
        }

        for (rule in RULES) {
            if (!note.contains(rule.keywordInNote)) continue
            for (c in categories) {
                val cn = normalize(c.name)
                if (rule.categoryNameMustContainAny.any { cn.contains(it) }) {
                    addScore(c.id, rule.points)
                }
            }
        }

        val ranked = scores.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .distinct()
            .take(maxResults)

        if (ranked.isNotEmpty()) return ranked

        // Không khớp từ khóa / danh mục → gợi ý "Khác"
        val otherId = findOtherCategoryId(categories)
        return if (otherId != null) listOf(otherId) else emptyList()
    }

    /** Tìm danh mục Kiểu Khác / Other / Chung trong danh sách user. */
    private fun findOtherCategoryId(categories: List<AppCategory>): String? {
        var best: AppCategory? = null
        for (c in categories) {
            val n = normalize(c.name)
            when {
                n == "khac" || n == "other" -> return c.id
                n.contains("khac") && !n.contains("khac tinh") -> best = c
                n.contains("other") -> best = c
                n.contains("chung") || n.contains("con lai") || n.contains("misc") -> if (best == null) best = c
            }
        }
        return best?.id
    }

    private fun normalize(s: String): String {
        val n = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .lowercase()
        return n.trim()
    }

    companion object {
        private const val BASE_NAME_CONTAINS = 85

        private val RULES: List<Rule> = listOf(
            Rule("com", 55, listOf("an", "uong", "do", "food", "bua", "tiec")),
            Rule("pho", 55, listOf("an", "uong", "do", "food")),
            Rule("bun", 52, listOf("an", "uong", "do")),
            Rule("tra sua", 52, listOf("an", "uong", "do")),
            Rule("ca phe", 50, listOf("an", "uong", "do")),
            Rule("banh mi", 50, listOf("an", "uong", "do")),
            Rule("lau", 48, listOf("an", "uong", "do")),
            Rule("buffet", 48, listOf("an", "uong", "do")),
            Rule("do an", 52, listOf("an", "uong", "do")),
            Rule("xang", 58, listOf("xe", "di", "chang", "transport", "grab", "xang")),
            Rule("dau xang", 62, listOf("xe", "di", "chang", "transport")),
            Rule("grab", 55, listOf("xe", "di", "chang", "transport")),
            Rule("xe om", 50, listOf("xe", "di", "chang", "transport")),
            Rule("taxi", 50, listOf("xe", "di", "chang", "transport")),
            Rule("bus", 45, listOf("xe", "di", "chang", "transport")),
            Rule("may bay", 48, listOf("xe", "di", "chang", "bay")),
            Rule("mua", 40, listOf("mua", "sam", "shopping", "hang", "cua")),
            Rule("shopee", 42, listOf("mua", "sam", "shopping", "hang")),
            Rule("ao", 35, listOf("mua", "sam", "quanao", "thoi trang")),
            Rule("dien", 52, listOf("dien", "hoa don", "sinh hoat", "tien ich", "bill", "hoa")),
            Rule("nuoc", 48, listOf("nuoc", "sinh hoat", "hoa don")),
            Rule("wifi", 50, listOf("internet", "mang", "wifi", "cuoc")),
            Rule("internet", 50, listOf("internet", "mang", "wifi")),
            Rule("tien nha", 55, listOf("nha", "thue", "quan ly")),
            Rule("hoc phi", 72, listOf("hoc", "tap", "truong", "education", "khoa", "phi")),
            Rule("hoc", 58, listOf("hoc", "tap", "truong", "education", "khoa")),
            Rule("khoa hoc", 58, listOf("hoc", "tap", "truong", "education")),
            Rule("sach", 48, listOf("hoc", "sach", "tai lieu", "education")),
            Rule("phim", 45, listOf("giai tri", "xem", "film")),
            Rule("game", 45, listOf("giai tri", "choi")),
            Rule("karaoke", 45, listOf("giai tri", "hat")),
            Rule("gym", 48, listOf("suc khoe", "the duc", "tap")),
            Rule("kham", 50, listOf("suc khoe", "benh", "thuoc")),
            Rule("luong", 65, listOf("luong", "thu nhap", "salary", "thuong", "thu")),
            Rule("thuong", 55, listOf("luong", "thuong", "thu nhap")),
            Rule("freelance", 45, listOf("thu nhap", "luong", "part")),
        )
    }
}
