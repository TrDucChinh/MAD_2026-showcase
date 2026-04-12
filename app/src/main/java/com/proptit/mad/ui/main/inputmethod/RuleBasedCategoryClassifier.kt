package com.proptit.mad.ui.main.inputmethod

import java.text.Normalizer
import java.util.Locale

/**
 * Lightweight Vietnamese keyword classifier for expense category suggestion.
 */
class RuleBasedCategoryClassifier {

    private val rules: Map<String, List<KeywordRule>> = mapOf(
        "An uong" to listOf(
            KeywordRule("an", 1),
            KeywordRule("an trua", 3),
            KeywordRule("an toi", 3),
            KeywordRule("com", 2),
            KeywordRule("pho", 2),
            KeywordRule("bun", 2),
            KeywordRule("mi", 1),
            KeywordRule("cafe", 2),
            KeywordRule("ca phe", 2),
            KeywordRule("tra sua", 3),
            KeywordRule("uong", 1),
            KeywordRule("do an", 2),
            KeywordRule("quan an", 3),
        ),
        "Di chuyen" to listOf(
            KeywordRule("grab", 3),
            KeywordRule("taxi", 3),
            KeywordRule("xe om", 3),
            KeywordRule("gojek", 3),
            KeywordRule("be", 2),
            KeywordRule("xang", 3),
            KeywordRule("do xang", 4),
            KeywordRule("gui xe", 3),
            KeywordRule("parking", 2),
            KeywordRule("xe buyt", 3),
            KeywordRule("ve xe", 3),
            KeywordRule("di lai", 2),
        ),
        "Mua sam" to listOf(
            KeywordRule("mua", 1),
            KeywordRule("shopping", 3),
            KeywordRule("shop", 2),
            KeywordRule("sieu thi", 3),
            KeywordRule("tap hoa", 2),
            KeywordRule("quan ao", 3),
            KeywordRule("giay", 2),
            KeywordRule("my pham", 2),
            KeywordRule("tiki", 3),
            KeywordRule("shopee", 3),
            KeywordRule("lazada", 3),
        ),
        "Hoa don" to listOf(
            KeywordRule("hoa don", 4),
            KeywordRule("tien dien", 4),
            KeywordRule("tien nuoc", 4),
            KeywordRule("internet", 3),
            KeywordRule("wifi", 3),
            KeywordRule("dien thoai", 2),
            KeywordRule("cuoc", 2),
            KeywordRule("thue nha", 4),
            KeywordRule("tien nha", 4),
            KeywordRule("hoc phi", 3),
        ),
        "Giai tri" to listOf(
            KeywordRule("giai tri", 4),
            KeywordRule("xem phim", 4),
            KeywordRule("rap phim", 3),
            KeywordRule("karaoke", 4),
            KeywordRule("game", 3),
            KeywordRule("du lich", 3),
            KeywordRule("ca nhac", 3),
            KeywordRule("bida", 3),
            KeywordRule("the thao", 2),
        ),
    )

    fun classify(rawText: String): CategoryPrediction {
        val text = normalize(rawText)
        if (text.isBlank()) {
            return CategoryPrediction(bestCategory = DEFAULT_CATEGORY, candidates = listOf(DEFAULT_CATEGORY))
        }

        val scores = linkedMapOf<String, Int>()
        for ((category, categoryRules) in rules) {
            val score = categoryRules.sumOf { rule ->
                if (containsKeyword(text, rule.keyword)) rule.weight else 0
            }
            scores[category] = score
        }

        val sortedCandidates = scores
            .toList()
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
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

    private fun normalize(text: String): String {
        val lower = text.lowercase(Locale.getDefault()).trim()
        val noAccent = Normalizer.normalize(lower, Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        return noAccent.replace("[^a-z0-9\\s]".toRegex(), " ").replace("\\s+".toRegex(), " ").trim()
    }

    private fun containsKeyword(text: String, keyword: String): Boolean {
        val escaped = Regex.escape(keyword)
        val pattern = Regex("(^|\\s)$escaped(\\s|$)")
        return pattern.containsMatchIn(text)
    }

    private data class KeywordRule(
        val keyword: String,
        val weight: Int,
    )

    companion object {
        private const val MAX_CANDIDATES = 3
        const val DEFAULT_CATEGORY = "Khac"
    }
}

data class CategoryPrediction(
    val bestCategory: String,
    val candidates: List<String>,
)

