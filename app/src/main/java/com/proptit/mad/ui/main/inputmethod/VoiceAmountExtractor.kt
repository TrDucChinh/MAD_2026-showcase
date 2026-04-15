package com.proptit.mad.ui.main.inputmethod

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale

object VoiceAmountExtractor {

    fun parseAmountDigits(text: String): String {
        val normalized = normalizeAmountText(text)

        if (shouldPreferCompositeParsing(normalized)) {
            parseVietnameseAmount(normalized)?.let { return it.toString() }
            parseNumericAmount(normalized)?.let { return it.toString() }
        } else {
            parseNumericAmount(normalized)?.let { return it.toString() }
            parseVietnameseAmount(normalized)?.let { return it.toString() }
        }

        return "0"
    }

    private fun shouldPreferCompositeParsing(normalizedText: String): Boolean {
        val tokens = normalizedText.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false

        val numericTokenCount = tokens.count { token ->
            token.any { it.isDigit() }
        }

        val hasAmountKeyword = tokens.any { token ->
            token in setOf("trieu", "nghin", "ngan", "ty", "ruoi", "dong", "k", "muoi", "chuc", "tram", "lit")
        }

        return hasAmountKeyword || numericTokenCount > 1
    }

    fun hasExtractableAmount(text: String): Boolean {
        return parseAmountDigits(text).toLongOrNull()?.let { it > 0L } == true
    }

    private fun parseVietnameseAmount(normalizedText: String): Long? {
        if (normalizedText.isBlank()) return null

        val numberWords = mapOf(
            "khong" to 0L,
            "mot" to 1L,
            "mots" to 1L,
            "m" to 1L,
            "hai" to 2L,
            "ba" to 3L,
            "bon" to 4L,
            "tu" to 4L,
            "nam" to 5L,
            "lam" to 5L,
            "sau" to 6L,
            "bay" to 7L,
            "tam" to 8L,
            "chin" to 9L,
        )

        var total = 0L
        var current = 0L
        var pending: Long? = null
        var hasAmountSignal = false
        var lastLargeUnit = 0L
        var hasExplicitLargeUnit = false
        var hasHundredAndHalfPattern = false

        fun pushStandaloneNumeric(parsed: Long?) {
            if (parsed == null) return
            hasAmountSignal = true

            val prev = pending
            val shouldMergeAsTail = prev != null && current == 0L && prev >= 1_000L && parsed < 1_000L
            if (shouldMergeAsTail) {
                current += prev
            }

            pending = parsed
        }

        val tokens = normalizedText.split(" ").filter { it.isNotBlank() }
        for (token in tokens) {
            when {
                Regex("^\\d{1,3}([.,]\\d{3})+$").matches(token) -> {
                    pushStandaloneNumeric(parseFlexibleNumber(token)?.setScale(0, RoundingMode.HALF_UP)?.toLong())
                }

                token.all { it.isDigit() } -> {
                    pushStandaloneNumeric(token.toLongOrNull())
                }

                token in numberWords -> {
                    pending = numberWords[token]
                    hasAmountSignal = true
                }

                token == "tram" -> {
                    hasAmountSignal = true
                    val value = pending ?: 1L
                    current += value * 100L
                    pending = null
                }

                token == "muoi" || token == "chuc" -> {
                    hasAmountSignal = true
                    val value = pending ?: 1L
                    current += value * 10L
                    pending = null
                }

                token == "nghin" || token == "ngan" || token == "k" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000L
                    current = 0L
                    pending = null
                    lastLargeUnit = 1_000L
                    hasExplicitLargeUnit = true
                }

                token == "lit" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 100_000L
                    current = 0L
                    pending = null
                    lastLargeUnit = 100_000L
                    hasExplicitLargeUnit = true
                }

                token == "trieu" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000_000L
                    current = 0L
                    pending = null
                    lastLargeUnit = 1_000_000L
                    hasExplicitLargeUnit = true
                }

                token == "ty" -> {
                    hasAmountSignal = true
                    val value = (current + (pending ?: 0L)).takeIf { it > 0L } ?: 1L
                    total += value * 1_000_000_000L
                    current = 0L
                    pending = null
                    lastLargeUnit = 1_000_000_000L
                    hasExplicitLargeUnit = true
                }

                token == "linh" || token == "le" || token == "va" || token == "dong" -> {
                    hasAmountSignal = hasAmountSignal || total > 0L || current > 0L || pending != null
                }

                token == "ruoi" -> {
                    hasAmountSignal = true
                    if (lastLargeUnit > 1L) {
                        total += lastLargeUnit / 2L
                    } else if (current >= 100L) {
                        // Colloquial money speech: "ba tram ruoi" => 350 (often 350 nghin).
                        current += 50L
                        hasHundredAndHalfPattern = true
                    }
                }
            }
        }

        total += current + (pending ?: 0L)
        if (!hasExplicitLargeUnit && hasHundredAndHalfPattern && total in 100L..999L) {
            total *= 1_000L
        }
        return total.takeIf { hasAmountSignal && it > 0L }
    }

    private fun parseNumericAmount(normalizedText: String): Long? {
        val numberToken = Regex("(\\d+[\\d.,]*)").find(normalizedText)?.value ?: return null
        val number = parseFlexibleNumber(numberToken) ?: return null

        val multiplier = when {
            Regex("\\bty\\b").containsMatchIn(normalizedText) -> BigDecimal("1000000000")
            Regex("\\btrieu\\b").containsMatchIn(normalizedText) -> BigDecimal("1000000")
            Regex("\\blit\\b").containsMatchIn(normalizedText) -> BigDecimal("100000")
            Regex("\\b(nghin|ngan|k)\\b").containsMatchIn(normalizedText) -> BigDecimal("1000")
            else -> BigDecimal.ONE
        }

        var amount = number.multiply(multiplier)
        if (Regex("\\bruoi\\b").containsMatchIn(normalizedText) && multiplier > BigDecimal.ONE) {
            amount = amount.add(multiplier.divide(BigDecimal("2"), 0, RoundingMode.HALF_UP))
        }

        return amount.setScale(0, RoundingMode.HALF_UP).toLong()
    }

    private fun parseFlexibleNumber(rawToken: String): BigDecimal? {
        val token = rawToken.trim()
        if (token.isBlank()) return null

        if (Regex("^\\d{1,3}([.,]\\d{3})+$").matches(token)) {
            return token.replace("[.,]".toRegex(), "").toBigDecimalOrNull()
        }

        val hasComma = token.contains(',')
        val hasDot = token.contains('.')
        val normalized = when {
            hasComma && hasDot -> {
                val decimalSep = if (token.lastIndexOf(',') > token.lastIndexOf('.')) ',' else '.'
                val thousandsSep = if (decimalSep == ',') '.' else ','
                token.replace(thousandsSep.toString(), "").replace(decimalSep, '.')
            }

            hasComma || hasDot -> {
                val sep = if (hasComma) ',' else '.'
                val parts = token.split(sep)
                if (parts.size == 2 && parts[1].length in 1..2) {
                    token.replace(sep, '.')
                } else {
                    token.replace(sep.toString(), "")
                }
            }

            else -> token
        }

        return normalized.toBigDecimalOrNull()
    }

    private fun normalizeAmountText(rawText: String): String {
        val noAccent = Normalizer.normalize(rawText.lowercase(Locale.getDefault()), Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
        return noAccent
            .replace("([0-9])([a-z])".toRegex(), "$1 $2")
            .replace("([a-z])([0-9])".toRegex(), "$1 $2")
            .replace("[^a-z0-9.,\\s]".toRegex(), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }
}




