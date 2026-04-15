package com.proptit.mad.data.suggestion

import java.text.Normalizer
import java.util.Locale

/**
 * Chuẩn hóa text tiếng Việt để dùng chung cho rule-based + ML:
 * - lowercase
 * - remove accent (có dấu → không dấu)
 * - bỏ ký tự thừa, chuẩn hóa khoảng trắng
 */
internal object TextNormalizer {
    fun normalizeForAi(raw: String): String {
        if (raw.isBlank()) return ""
        val trimmed = raw.trim()
        val noAccent = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
        val lowered = noAccent.lowercase(Locale.getDefault())
        // giữ chữ + số, đổi phần còn lại thành space
        val cleaned = lowered.replace("[^a-z0-9]+".toRegex(), " ")
        return cleaned.replace("\\s+".toRegex(), " ").trim()
    }

    /** Tokenize đơn giản: unigram + bigram để bắt cụm 2 từ như "cat ve sinh". */
    fun tokenizeUniBi(text: String): List<String> {
        val t = normalizeForAi(text)
        if (t.isBlank()) return emptyList()
        val toks = t.split(' ').filter { it.isNotBlank() }
        if (toks.isEmpty()) return emptyList()
        val out = ArrayList<String>(toks.size * 2)
        out.addAll(toks)
        for (i in 0 until toks.size - 1) {
            out.add(toks[i] + "_" + toks[i + 1])
        }
        return out
    }
}

