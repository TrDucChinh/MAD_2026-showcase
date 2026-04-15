package com.proptit.mad.ultis

/**
 * Kiểm tra định dạng email trước khi gọi Firebase (giảm request thừa, UX rõ ràng).
 */
object AuthEmailValidator {

    private val EMAIL_REGEX = Regex(
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$",
    )

    fun isValid(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return false
        return EMAIL_REGEX.matches(trimmed)
    }
}
