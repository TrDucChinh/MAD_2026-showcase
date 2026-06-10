package com.proptit.mad.data.suggestion

import java.text.Normalizer
import java.util.Locale

/**
 * Tiện ích chuẩn hóa văn bản tiếng Việt cho pipeline AI.
 *
 * ## Các bước chuẩn hóa:
 * 1. Lowercase
 * 2. Bỏ dấu tiếng Việt (NFD decomposition + remove combining marks)
 * 3. Xóa ký tự không phải chữ-số
 * 4. Chuẩn hóa khoảng trắng
 *
 * ## Ví dụ:
 * - "Ăn trưa 50k" → "an trua 50k"
 * - "Mua sắm Shopee!!" → "mua sam shopee"
 *
 * Dùng chung cho cả [KeywordCategorySuggestionService] và [HybridCategorySuggestionService].
 * Internal object – không expose ra ngoài package.
 */
internal object TextNormalizer {

    /**
     * Chuẩn hóa văn bản để dùng trong rule-based và ML matching.
     *
     * @param raw văn bản thô (có thể có dấu tiếng Việt, ký tự đặc biệt)
     * @return văn bản đã chuẩn hóa (lowercase, không dấu, chỉ chữ-số-khoảng trắng)
     */
    fun normalizeForAi(raw: String): String {
        if (raw.isBlank()) return ""
        val trimmed = raw.trim()

        // Bước 1: NFD decomposition → tách ký tự gốc và dấu thành hai code point riêng
        val noAccent = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")  // Bước 2: Xóa combining diacritical marks

        // Bước 3+4: Lowercase, giữ chữ-số, chuẩn hóa khoảng trắng
        val lowered = noAccent.lowercase(Locale.getDefault())
        val cleaned = lowered.replace("[^a-z0-9]+".toRegex(), " ")
        return cleaned.replace("\\s+".toRegex(), " ").trim()
    }

    /**
     * Tokenize văn bản thành unigram + bigram để bắt được cụm 2 từ.
     *
     * ## Ví dụ:
     * - Input: "an trua pho"
     * - Unigrams: ["an", "trua", "pho"]
     * - Bigrams: ["an_trua", "trua_pho"]
     * - Output: ["an", "trua", "pho", "an_trua", "trua_pho"]
     *
     * Bigram giúp bắt được cụm như "cat_ve_sinh", "tra_sua", "do_xang"
     * mà unigram đơn lẻ không phân biệt được.
     *
     * @param text văn bản thô (sẽ tự normalize trước)
     * @return danh sách token unigram và bigram
     */
    fun tokenizeUniBi(text: String): List<String> {
        val t = normalizeForAi(text)
        if (t.isBlank()) return emptyList()

        val toks = t.split(' ').filter { it.isNotBlank() }
        if (toks.isEmpty()) return emptyList()

        val out = ArrayList<String>(toks.size * 2)
        out.addAll(toks)  // Thêm tất cả unigram

        // Tạo bigram: "tok[i]_tok[i+1]"
        for (i in 0 until toks.size - 1) {
            out.add(toks[i] + "_" + toks[i + 1])
        }
        return out
    }
}
