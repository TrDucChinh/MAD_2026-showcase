package com.proptit.mad.ui.main.inputmethod

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale

/**
 * Bộ trích xuất số tiền từ văn bản tiếng Việt (NLP cục bộ, không cần API).
 *
 * ## Hỗ trợ:
 * - Số chữ thuần: "hai trăm năm mươi nghìn" → 250000
 * - Số và chữ kết hợp: "2 triệu rưỡi" → 2500000
 * - Số thập phân / phân tách hàng nghìn: "1.500.000", "1,5 triệu"
 * - Từ lóng: "k" (nghìn), "lít" (100 nghìn)
 * - Số nửa: "rưỡi" → thêm nửa đơn vị trước đó
 *
 * ## Chiến lược parse:
 * 1. Chuẩn hóa văn bản (bỏ dấu, lowercase, tách digit-letter)
 * 2. Nếu có từ khóa đơn vị (triệu, nghìn, ...) → ưu tiên [parseVietnameseAmount]
 * 3. Ngược lại → ưu tiên [parseNumericAmount]
 * 4. Fallback sang chiến lược còn lại
 *
 * Là object Kotlin (singleton), không cần inject.
 */
object VoiceAmountExtractor {

    /**
     * Trích xuất số tiền từ văn bản nhận diện giọng nói.
     *
     * @param text văn bản thô từ SpeechRecognizer (có dấu tiếng Việt)
     * @return chuỗi số nguyên (ví dụ "250000"), hoặc "0" nếu không tách được
     */
    fun parseAmountDigits(text: String): String {
        val normalized = normalizeAmountText(text)

        return if (shouldPreferCompositeParsing(normalized)) {
            // Ưu tiên parse tiếng Việt phức hợp (có từ đơn vị)
            parseVietnameseAmount(normalized)?.let { return it.toString() }
            parseNumericAmount(normalized)?.let { return it.toString() }
            "0"
        } else {
            // Ưu tiên parse số thông thường
            parseNumericAmount(normalized)?.let { return it.toString() }
            parseVietnameseAmount(normalized)?.let { return it.toString() }
            "0"
        }
    }

    /**
     * Quyết định xem có nên ưu tiên parse kiểu tiếng Việt phức hợp không.
     * Điều kiện: có từ khóa đơn vị tiền (triệu, nghìn, k, ...) HOẶC có nhiều hơn 1 token số.
     *
     * @param normalizedText văn bản đã chuẩn hóa
     */
    private fun shouldPreferCompositeParsing(normalizedText: String): Boolean {
        val tokens = normalizedText.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false

        val numericTokenCount = tokens.count { token -> token.any { it.isDigit() } }

        val hasAmountKeyword = tokens.any { token ->
            token in setOf("trieu", "nghin", "ngan", "ty", "ruoi", "dong", "k", "muoi", "chuc", "tram", "lit")
        }

        return hasAmountKeyword || numericTokenCount > 1
    }

    /**
     * Kiểm tra văn bản có chứa số tiền tách được > 0 không.
     * Dùng ở [AiProcessingFragment] để quyết định có điều hướng tiếp hay không.
     *
     * @param text văn bản thô
     * @return true nếu tách được số tiền dương
     */
    fun hasExtractableAmount(text: String): Boolean {
        return parseAmountDigits(text).toLongOrNull()?.let { it > 0L } == true
    }

    /**
     * Parser tiếng Việt token-based.
     *
     * Duyệt từng token theo thứ tự, xử lý:
     * - Từ số: một, hai, ba, ... chín
     * - Đơn vị nhân: mươi/chục (×10), trăm (×100)
     * - Đơn vị lớn: nghìn/ngàn/k (×1000), lít (×100000), triệu (×1000000), tỷ (×1e9)
     * - Rưỡi: cộng thêm nửa đơn vị trước đó
     * - Số nguyên thuần: "500", "1500000"
     *
     * @param normalizedText văn bản không dấu, lowercase
     * @return số tiền Long hoặc null nếu không parse được
     */
    private fun parseVietnameseAmount(normalizedText: String): Long? {
        if (normalizedText.isBlank()) return null

        // Bảng ánh xạ từ chữ → số
        val numberWords = mapOf(
            "khong" to 0L, "mot" to 1L, "mots" to 1L, "m" to 1L,
            "hai" to 2L, "ba" to 3L, "bon" to 4L, "tu" to 4L,
            "nam" to 5L, "lam" to 5L, "sau" to 6L, "bay" to 7L,
            "tam" to 8L, "chin" to 9L,
        )

        var total = 0L          // Tổng đã xử lý (ví dụ: 2,000,000 sau khi gặp "triệu")
        var current = 0L        // Giá trị đang xây dựng (chưa gặp đơn vị lớn)
        var pending: Long? = null  // Số cuối cùng chưa xử lý
        var hasAmountSignal = false
        var lastLargeUnit = 0L
        var hasExplicitLargeUnit = false
        var hasHundredAndHalfPattern = false  // Dùng cho "ba trăm rưỡi" → 350.000

        /**
         * Xử lý token số thuần (chữ số hoặc số có dấu phân cách).
         * Xử lý trường hợp ghép đuôi: "2 triệu 500" → tổng 2.500.000
         */
        fun pushStandaloneNumeric(parsed: Long?) {
            if (parsed == null) return
            hasAmountSignal = true
            val prev = pending
            val shouldMergeAsTail = prev != null && current == 0L && prev >= 1_000L && parsed < 1_000L
            if (shouldMergeAsTail) current += prev
            pending = parsed
        }

        val tokens = normalizedText.split(" ").filter { it.isNotBlank() }
        for (token in tokens) {
            when {
                // Số có dấu phân cách hàng nghìn: "1.500.000", "1,500,000"
                Regex("^\\d{1,3}([.,]\\d{3})+$").matches(token) -> {
                    pushStandaloneNumeric(parseFlexibleNumber(token)?.setScale(0, RoundingMode.HALF_UP)?.toLong())
                }

                // Số nguyên thuần: "500", "2000"
                token.all { it.isDigit() } -> {
                    pushStandaloneNumeric(token.toLongOrNull())
                }

                // Từ số tiếng Việt: "hai", "năm", ...
                token in numberWords -> {
                    pending = numberWords[token]
                    hasAmountSignal = true
                }

                // "trăm" → nhân pending với 100
                token == "tram" -> {
                    hasAmountSignal = true
                    val value = pending ?: 1L
                    current += value * 100L
                    pending = null
                }

                // "mươi" / "chục" → nhân pending với 10
                token == "muoi" || token == "chuc" -> {
                    hasAmountSignal = true
                    val value = pending ?: 1L
                    current += value * 10L
                    pending = null
                }

                // "nghìn" / "ngàn" / "k" → đơn vị ×1000
                token == "nghin" || token == "ngan" || token == "k" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000L
                    current = 0L; pending = null
                    lastLargeUnit = 1_000L; hasExplicitLargeUnit = true
                }

                // "lít" → đơn vị ×100.000 (100k) - từ lóng miền Nam
                token == "lit" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 100_000L
                    current = 0L; pending = null
                    lastLargeUnit = 100_000L; hasExplicitLargeUnit = true
                }

                // "triệu" → đơn vị ×1.000.000
                token == "trieu" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000_000L
                    current = 0L; pending = null
                    lastLargeUnit = 1_000_000L; hasExplicitLargeUnit = true
                }

                // "tỷ" → đơn vị ×1.000.000.000
                token == "ty" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000_000_000L
                    current = 0L; pending = null
                    lastLargeUnit = 1_000_000_000L; hasExplicitLargeUnit = true
                }

                // Từ nối không ảnh hưởng giá trị: "linh", "lẻ", "và", "đồng"
                token == "linh" || token == "le" || token == "va" || token == "dong" -> {
                    hasAmountSignal = hasAmountSignal || total > 0L || current > 0L || pending != null
                }

                // "rưỡi" → cộng thêm nửa đơn vị lớn trước đó
                token == "ruoi" -> {
                    hasAmountSignal = true
                    if (lastLargeUnit > 1L) {
                        total += lastLargeUnit / 2L
                    } else if (current >= 100L) {
                        // "ba trăm rưỡi" → 350 (sau đó nhân 1000 nếu cần)
                        current += 50L
                        hasHundredAndHalfPattern = true
                    }
                }
            }
        }

        total += current + (pending ?: 0L)

        // Xử lý "ba trăm rưỡi" = 350 nghìn (không có đơn vị lớn tường minh)
        if (!hasExplicitLargeUnit && hasHundredAndHalfPattern && total in 100L..999L) {
            total *= 1_000L
        }

        return total.takeIf { hasAmountSignal && it > 0L }
    }

    /**
     * Parser số thông thường: tìm cụm số đầu tiên trong text, sau đó nhân với đơn vị
     * nếu có từ khóa đơn vị ở đâu đó trong câu.
     *
     * Ví dụ: "khoảng 1.5 triệu" → 1500000
     *
     * @param normalizedText văn bản đã chuẩn hóa
     * @return số tiền Long hoặc null
     */
    private fun parseNumericAmount(normalizedText: String): Long? {
        val numberToken = Regex("(\\d+[\\d.,]*)").find(normalizedText)?.value ?: return null
        val number = parseFlexibleNumber(numberToken) ?: return null

        // Xác định đơn vị nhân
        val multiplier = when {
            Regex("\\bty\\b").containsMatchIn(normalizedText)     -> BigDecimal("1000000000")
            Regex("\\btrieu\\b").containsMatchIn(normalizedText)  -> BigDecimal("1000000")
            Regex("\\blit\\b").containsMatchIn(normalizedText)    -> BigDecimal("100000")
            Regex("\\b(nghin|ngan|k)\\b").containsMatchIn(normalizedText) -> BigDecimal("1000")
            else -> BigDecimal.ONE
        }

        var amount = number.multiply(multiplier)

        // Xử lý "rưỡi" khi có đơn vị: "1 triệu rưỡi" → 1.500.000
        if (Regex("\\bruoi\\b").containsMatchIn(normalizedText) && multiplier > BigDecimal.ONE) {
            amount = amount.add(multiplier.divide(BigDecimal("2"), 0, RoundingMode.HALF_UP))
        }

        return amount.setScale(0, RoundingMode.HALF_UP).toLong()
    }

    /**
     * Parse một token số linh hoạt:
     * - "1.500.000" → 1500000 (dấu chấm là phân tách nghìn)
     * - "1,5" → 1.5 (dấu phẩy là thập phân)
     * - "1.5" → 1.5 hoặc 15 tuỳ ngữ cảnh
     *
     * @param rawToken chuỗi số thô
     * @return BigDecimal hoặc null nếu không parse được
     */
    private fun parseFlexibleNumber(rawToken: String): BigDecimal? {
        val token = rawToken.trim()
        if (token.isBlank()) return null

        // "1.500.000" hoặc "1,500,000" → xóa dấu phân cách, giữ nguyên
        if (Regex("^\\d{1,3}([.,]\\d{3})+$").matches(token)) {
            return token.replace("[.,]".toRegex(), "").toBigDecimalOrNull()
        }

        val hasComma = token.contains(',')
        val hasDot = token.contains('.')

        val normalized = when {
            hasComma && hasDot -> {
                // Cả hai dấu → dấu xuất hiện sau cùng là thập phân
                val decimalSep = if (token.lastIndexOf(',') > token.lastIndexOf('.')) ',' else '.'
                val thousandsSep = if (decimalSep == ',') '.' else ','
                token.replace(thousandsSep.toString(), "").replace(decimalSep, '.')
            }
            hasComma || hasDot -> {
                val sep = if (hasComma) ',' else '.'
                val parts = token.split(sep)
                if (parts.size == 2 && parts[1].length in 1..2) {
                    // "1,5" hoặc "1.5" → decimal
                    token.replace(sep, '.')
                } else {
                    // "1.500" → thousands separator
                    token.replace(sep.toString(), "")
                }
            }
            else -> token
        }

        return normalized.toBigDecimalOrNull()
    }

    /**
     * Chuẩn hóa văn bản đầu vào để parse:
     * 1. Lowercase
     * 2. Bỏ dấu (NFD normalization)
     * 3. Tách digit-letter liền nhau: "2triệu" → "2 triệu"
     * 4. Xóa ký tự đặc biệt, chuẩn hóa khoảng trắng
     *
     * @param rawText văn bản thô
     * @return văn bản đã chuẩn hóa
     */
    private fun normalizeAmountText(rawText: String): String {
        val noAccent = Normalizer.normalize(rawText.lowercase(Locale.getDefault()), Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
        return noAccent
            .replace("([0-9])([a-z])".toRegex(), "$1 $2")   // "2triệu" → "2 trieu"
            .replace("([a-z])([0-9])".toRegex(), "$1 $2")   // "k500" → "k 500"
            .replace("[^a-z0-9.,\\s]".toRegex(), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }
}
