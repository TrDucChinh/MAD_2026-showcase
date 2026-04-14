package com.proptit.mad.domain.repository

interface AuthRepository {
    fun registerUser(
        email: String,
        password: String,
        fullName: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )

    fun saveUserToFirestore(
        uid: String,
        email: String,
        fullName: String,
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
}
