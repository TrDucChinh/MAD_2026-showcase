package com.proptit.mad.data.suggestion

import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.suggestion.CategorySuggestionPort
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hybrid AI:
 * 1) Preprocess (normalize tiếng Việt, bỏ dấu)
 * 2) Feedback override (nếu user từng sửa)
 * 3) Rule-based semantic layer (keyword/phrase)
 * 4) ML nhỏ (TF-IDF + Logistic Regression)
 * 5) Map nhãn chuẩn (FOOD/TRANSPORT/...) -> AppCategory.id trong Firestore
 */
@Singleton
class HybridCategorySuggestionService @Inject constructor(
    private val feedbackStore: CategoryFeedbackStore,
    private val mlModel: TfidfLogRegModel,
) : CategorySuggestionPort {

    override suspend fun suggestCategoryIds(
        transactionNote: String,
        amount: Double?,
        categories: List<AppCategory>,
        maxResults: Int,
    ): List<String> {
        if (categories.isEmpty() || maxResults <= 0) return emptyList()
        val normalized = TextNormalizer.normalizeForAi(transactionNote)
        if (normalized.isBlank()) return emptyList()

        // 0) feedback override
        feedbackStore.getOverrideCategoryId(transactionNote)?.let { overridden ->
            if (categories.any { it.id == overridden }) return listOf(overridden)
        }

        // 1) rule scores on canonical labels
        val ruleScores = CanonicalRuleEngine.score(normalized)

        // 2) ML proba on canonical labels
        val mlProba = mlModel.predictProba(transactionNote) // tự normalize/tokenize trong model

        // 3) combine: score = rulePts + (mlProb * 100)
        val combined = LinkedHashMap<String, Double>()
        for (label in CanonicalLabel.entries) {
            val r = ruleScores[label.id] ?: 0.0
            val p = mlProba[label.id] ?: 0.0
            combined[label.id] = r + p * 100.0
        }

        // 4) rank canonical labels
        val rankedLabels = combined.entries
            .sortedByDescending { it.value }
            .map { it.key }
            .distinct()

        // 5) map labels -> real AppCategory.id
        val rankedCategoryIds = ArrayList<String>(maxResults)
        for (labelId in rankedLabels) {
            val mapped = CategoryMapper.mapCanonicalLabelToCategoryId(
                canonicalLabelId = labelId,
                categories = categories,
            ) ?: continue
            if (!rankedCategoryIds.contains(mapped)) rankedCategoryIds.add(mapped)
            if (rankedCategoryIds.size >= maxResults) break
        }

        if (rankedCategoryIds.isNotEmpty()) return rankedCategoryIds

        // fallback: OTHER
        return CategoryMapper.findOtherCategoryId(categories)?.let { listOf(it) } ?: emptyList()
    }
}

internal enum class CanonicalLabel(val id: String) {
    FOOD("FOOD"),
    TRANSPORT("TRANSPORT"),
    SHOPPING("SHOPPING"),
    PET("PET"),
    BILLS("BILLS"),
    HEALTH("HEALTH"),
    ENTERTAINMENT("ENTERTAINMENT"),
    EDUCATION("EDUCATION"),
    INCOME("INCOME"),
    OTHER("OTHER");
}

/**
 * Layer rule-based: dictionary keyword/phrase -> label score.
 * Dùng normalized text (không dấu).
 */
internal object CanonicalRuleEngine {
    private data class Rule(val phrase: String, val label: CanonicalLabel, val points: Double)

    private val rules: List<Rule> = listOf(
        // PET — trọng tâm yêu cầu
        Rule("meo", CanonicalLabel.PET, 90.0),
        Rule("cho", CanonicalLabel.PET, 70.0), // "cho" có thể là động từ, nên điểm thấp hơn, sẽ được củng cố bằng rule khác
        Rule("thu cung", CanonicalLabel.PET, 95.0),
        Rule("cat", CanonicalLabel.PET, 80.0),
        Rule("dog", CanonicalLabel.PET, 80.0),
        Rule("pate", CanonicalLabel.PET, 85.0),
        Rule("cat_ve", CanonicalLabel.PET, 65.0),
        Rule("ve_sinh", CanonicalLabel.PET, 35.0),
        Rule("cat_ve_sinh", CanonicalLabel.PET, 95.0),
        Rule("cat_meo", CanonicalLabel.PET, 95.0),
        Rule("thuc_an", CanonicalLabel.PET, 45.0),
        Rule("thuc_an_thu", CanonicalLabel.PET, 75.0),
        Rule("tiem_phong", CanonicalLabel.PET, 45.0), // có thể cả HEALTH; sẽ phân giải bằng từ kèm "cho/meo"
        Rule("bac_si_thu", CanonicalLabel.PET, 95.0),
        Rule("thu_y", CanonicalLabel.PET, 95.0),

        // FOOD
        Rule("an", CanonicalLabel.FOOD, 55.0),
        Rule("uong", CanonicalLabel.FOOD, 55.0),
        Rule("pho", CanonicalLabel.FOOD, 85.0),
        Rule("bun", CanonicalLabel.FOOD, 70.0),
        Rule("com", CanonicalLabel.FOOD, 70.0),
        Rule("tra_sua", CanonicalLabel.FOOD, 85.0),
        Rule("ca_phe", CanonicalLabel.FOOD, 75.0),
        Rule("do_an", CanonicalLabel.FOOD, 65.0),

        // TRANSPORT
        Rule("xang", CanonicalLabel.TRANSPORT, 90.0),
        Rule("do_xang", CanonicalLabel.TRANSPORT, 95.0),
        Rule("grab", CanonicalLabel.TRANSPORT, 85.0),
        Rule("taxi", CanonicalLabel.TRANSPORT, 80.0),
        Rule("bus", CanonicalLabel.TRANSPORT, 70.0),
        Rule("xe", CanonicalLabel.TRANSPORT, 35.0),

        // SHOPPING
        Rule("mua", CanonicalLabel.SHOPPING, 40.0),
        Rule("quan_ao", CanonicalLabel.SHOPPING, 90.0),
        Rule("shopee", CanonicalLabel.SHOPPING, 80.0),
        Rule("lazada", CanonicalLabel.SHOPPING, 75.0),

        // BILLS
        Rule("tien_dien", CanonicalLabel.BILLS, 95.0),
        Rule("dong_tien_dien", CanonicalLabel.BILLS, 99.0),
        Rule("hoa_don", CanonicalLabel.BILLS, 60.0),
        Rule("tien_nuoc", CanonicalLabel.BILLS, 90.0),
        Rule("wifi", CanonicalLabel.BILLS, 75.0),
        Rule("internet", CanonicalLabel.BILLS, 75.0),
        Rule("tien_nha", CanonicalLabel.BILLS, 85.0),

        // HEALTH
        Rule("kham", CanonicalLabel.HEALTH, 80.0),
        Rule("thuoc", CanonicalLabel.HEALTH, 85.0),
        Rule("vien_phi", CanonicalLabel.HEALTH, 90.0),
        Rule("tiem", CanonicalLabel.HEALTH, 70.0),

        // ENTERTAINMENT
        Rule("phim", CanonicalLabel.ENTERTAINMENT, 75.0),
        Rule("game", CanonicalLabel.ENTERTAINMENT, 75.0),
        Rule("karaoke", CanonicalLabel.ENTERTAINMENT, 75.0),

        // EDUCATION
        Rule("hoc_phi", CanonicalLabel.EDUCATION, 95.0),
        Rule("hoc", CanonicalLabel.EDUCATION, 55.0),
        Rule("khoa_hoc", CanonicalLabel.EDUCATION, 85.0),
        Rule("sach", CanonicalLabel.EDUCATION, 65.0),

        // INCOME
        Rule("luong", CanonicalLabel.INCOME, 95.0),
        Rule("thuong", CanonicalLabel.INCOME, 90.0),
        Rule("nhan", CanonicalLabel.INCOME, 70.0),
        Rule("nhan duoc", CanonicalLabel.INCOME, 80.0),
        Rule("bonus", CanonicalLabel.INCOME, 80.0),
        Rule("hoan tien", CanonicalLabel.INCOME, 88.0),
        Rule("hoa hong", CanonicalLabel.INCOME, 85.0),
        Rule("phu cap", CanonicalLabel.INCOME, 80.0),
        Rule("chuyen khoan", CanonicalLabel.INCOME, 60.0),
    )

    fun score(normalizedText: String): Map<String, Double> {
        if (normalizedText.isBlank()) return emptyMap()
        val tokens = TextNormalizer.tokenizeUniBi(normalizedText)
        if (tokens.isEmpty()) return emptyMap()
        val tokenSet = tokens.toHashSet()
        val scores = LinkedHashMap<String, Double>()
        fun add(label: CanonicalLabel, pts: Double) {
            scores[label.id] = (scores[label.id] ?: 0.0) + pts
        }

        for (r in rules) {
            if (tokenSet.contains(r.phrase)) add(r.label, r.points)
        }

        // Heuristic: nếu có "tiem_phong" + (meo|cho|thu_y) → PET nhiều hơn HEALTH
        val hasPetHint = tokenSet.contains("meo") || tokenSet.contains("cat") || tokenSet.contains("dog") ||
            tokenSet.contains("thu_y") || tokenSet.contains("thu") && tokenSet.contains("y")
        if (tokenSet.contains("tiem_phong") && hasPetHint) {
            add(CanonicalLabel.PET, 40.0)
            add(CanonicalLabel.HEALTH, -10.0)
        }

        // Nếu rule không bắt được gì, cho OTHER 1 điểm để không rỗng
        if (scores.isEmpty()) add(CanonicalLabel.OTHER, 1.0)

        return scores
    }
}

/**
 * Map nhãn chuẩn -> danh mục thực tế của user (AppCategory) bằng rule dựa trên tên.
 */
internal object CategoryMapper {
    private val labelKeywords: Map<String, List<String>> = mapOf(
        "FOOD" to listOf("an", "uong", "do an", "an uong", "food", "bua"),
        "TRANSPORT" to listOf("di lai", "xe", "xang", "grab", "taxi", "transport", "phuong tien"),
        "SHOPPING" to listOf("mua sam", "shopping", "quan ao", "thoi trang", "mua"),
        "PET" to listOf("thu cung", "meo", "cho", "pet", "thu y"),
        "BILLS" to listOf("hoa don", "dien", "nuoc", "internet", "wifi", "tien ich", "bill", "tien nha"),
        "HEALTH" to listOf("suc khoe", "y te", "kham", "thuoc", "benh", "health"),
        "ENTERTAINMENT" to listOf("giai tri", "phim", "game", "karaoke", "entertainment"),
        "EDUCATION" to listOf("hoc", "hoc phi", "giao duc", "truong", "education", "sach"),
        "INCOME" to listOf("thu nhap", "luong", "thuong", "nhan", "nhan duoc", "bonus", "hoan tien", "hoa hong", "phu cap", "chuyen khoan"),
        "OTHER" to listOf("khac", "other", "chung", "misc", "con lai"),
    )

    fun mapCanonicalLabelToCategoryId(canonicalLabelId: String, categories: List<AppCategory>): String? {
        val keys = labelKeywords[canonicalLabelId].orEmpty()
        if (keys.isEmpty()) return null

        var bestId: String? = null
        var bestScore = Double.NEGATIVE_INFINITY
        for (c in categories) {
            val name = TextNormalizer.normalizeForAi(c.name)
            if (name.isBlank()) continue
            var score = 0.0
            for (k in keys) {
                val nk = TextNormalizer.normalizeForAi(k)
                if (nk.isNotBlank() && name.contains(nk)) score += 10.0 + nk.length
            }
            // nương theo exact match (vd "thu cung", "an uong")
            if (keys.any { TextNormalizer.normalizeForAi(it) == name }) score += 50.0
            if (score > bestScore) {
                bestScore = score
                bestId = c.id
            }
        }
        return bestId
    }

    fun findOtherCategoryId(categories: List<AppCategory>): String? {
        // reuse logic của service cũ (đơn giản + ổn)
        var best: AppCategory? = null
        for (c in categories) {
            val n = TextNormalizer.normalizeForAi(c.name)
            when {
                n == "khac" || n == "other" -> return c.id
                n.contains("khac") && !n.contains("khac tinh") -> best = c
                n.contains("other") -> best = c
                n.contains("chung") || n.contains("con lai") || n.contains("misc") -> if (best == null) best = c
            }
        }
        return best?.id
    }
}

