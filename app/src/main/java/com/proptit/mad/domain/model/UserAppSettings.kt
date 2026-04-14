package com.proptit.mad.domain.model

/**
 * Cấu hình hệ thống theo user, đồng bộ với Firestore collection `settings/{userId}`.
 */
data class UserAppSettings(
    val userId: String,
    val isAutoCategory: Boolean,
    val theme: AppTheme,
    /** Millis từ Firestore [com.google.firebase.Timestamp], null nếu thiếu field. */
    val updatedAtMillis: Long? = null,
    val createdAtMillis: Long? = null,
)

enum class AppTheme {
    LIGHT,
    DARK,
    ;

    companion object {
        const val SERVER_LIGHT = "light"
        const val SERVER_DARK = "dark"

        fun fromServer(value: String?): AppTheme = when (value?.lowercase()) {
            SERVER_DARK -> DARK
            else -> LIGHT
        }

        fun fromDarkSwitch(isDark: Boolean): AppTheme = if (isDark) DARK else LIGHT
    }

    fun toServerString(): String = when (this) {
        LIGHT -> SERVER_LIGHT
        DARK -> SERVER_DARK
    }
}
