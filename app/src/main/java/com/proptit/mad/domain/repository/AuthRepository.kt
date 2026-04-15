package com.proptit.mad.domain.repository

interface AuthRepository {
    fun registerUser(
        username: String,
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )

    fun saveUserToFirestore(
        uid: String,
        username: String,
        email: String,
        fullName: String?,
        photoUrl: String,
        provider: String,
        isVerified: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )

    fun loginUser(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )

    /**
     * Đăng nhập bằng username (map username -> email qua Firestore) rồi đăng nhập Firebase Auth.
     */
    fun loginWithUsername(
        username: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )

    /**
     * Gửi email đặt lại mật khẩu qua Firebase Authentication (sendPasswordResetEmail).
     * Người dùng mở link trong hộp thư và đặt mật khẩu trên trang do Firebase cung cấp.
     */
    fun sendPasswordResetEmail(
        email: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )
}
