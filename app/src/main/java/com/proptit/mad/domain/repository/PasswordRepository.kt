package com.proptit.mad.domain.repository

interface PasswordRepository {
    fun sendOtpToEmail(
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onDevOtp: ((String) -> Unit)? = null,
    )

    fun verifyOtp(
        email: String,
        code: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )

    fun changePasswordAfterOtpVerified(
        email: String,
        currentPassword: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )

    fun updatePasswordWithCurrentPassword(
        currentPassword: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )
}
