package com.proptit.mad.ultis

/**
 * Chuẩn hóa username để làm document id trong `usernames/{normalized}`.
 * Chỉ cho phép chữ Latin, số và gạch dưới; độ dài 3–30 (sau khi chuẩn hóa).
 */
object UsernameNormalizer {

    private val allowed = Regex("^[a-z0-9_]{3,30}$")

    /**
     * @return chuỗi đã lowercase + trim, hoặc null nếu không hợp lệ
     */
    fun normalize(raw: String): String? {
        val s = raw.trim().lowercase()
        if (!allowed.matches(s)) return null
        return s
    }

    fun isValidFormat(raw: String): Boolean = normalize(raw) != null
}
