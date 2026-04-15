package com.proptit.mad.ui.main.inputmethod

import java.text.Normalizer
import java.util.Locale

object TransactionTypeRuleBasedClassifier {

    enum class TransactionType {
        EXPENSE,
        INCOME,
    }

    fun classify(rawText: String): TransactionType {
        val text = normalize(rawText)
        if (text.isBlank()) return TransactionType.EXPENSE

        var expenseScore = 0
        var incomeScore = 0

        EXPENSE_KEYWORDS.forEach { keyword ->
            if (containsWord(text, keyword)) expenseScore += keywordWeight(keyword)
        }
        INCOME_KEYWORDS.forEach { keyword ->
            if (containsWord(text, keyword)) incomeScore += keywordWeight(keyword)
        }

        return when {
            incomeScore > expenseScore -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }
    }

    private fun normalize(text: String): String {
        val lower = text.lowercase(Locale.getDefault()).trim()
        return Normalizer.normalize(lower, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .replace("[^a-z0-9\\s]".toRegex(), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    private fun containsWord(text: String, keyword: String): Boolean {
        val escaped = Regex.escape(keyword)
        return Regex("(^|\\s)$escaped(\\s|$)").containsMatchIn(text)
    }

    private fun keywordWeight(keyword: String): Int {
        return when (keyword) {
            "thuong", "nhan", "luong", "thu nhap", "hoan tien", "bonus", "hoa hong" -> 4
            "mua", "dong", "thanh toan", "tra", "dong hoc", "nop", "chi" -> 3
            else -> 2
        }
    }

    private val EXPENSE_KEYWORDS = listOf(
        "mua",
        "dong",
        "thanh toan",
        "tra",
        "dong hoc",
        "nop",
        "chi",
        "an",
        "uong",
        "xang",
        "grab",
        "taxi",
        "sua",
        "sua tam",
        "dau goi",
        "hoc phi",
    )

    private val INCOME_KEYWORDS = listOf(
        "thuong",
        "nhan",
        "luong",
        "thu nhap",
        "hoan tien",
        "bonus",
        "hoa hong",
        "chuyen khoan",
        "kiem",
        "lai",
        "phu cap",
    )
}

