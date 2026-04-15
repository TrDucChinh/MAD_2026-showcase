package com.proptit.mad.data.firebase

import android.content.Context
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.proptit.mad.R
import com.proptit.mad.domain.repository.AuthRepository
import com.proptit.mad.domain.repository.WalletRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Đăng ký / đăng nhập Firebase Auth và đồng bộ hồ sơ người dùng trên Cloud Firestore.
 * Document ID = UID (không dùng auto-id).
 */
@Singleton
class AuthFirestoreRepository @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val walletRepository: WalletRepository,
) : AuthRepository {

    /**
     * Chuẩn hóa lỗi Firebase Auth (ví dụ CONFIGURATION_NOT_FOUND khi chưa bật Email/Password trên Console).
     */
    private fun mapFirebaseAuthError(e: Exception?): String {
        val ex = e as? FirebaseAuthException ?: return e?.message
            ?: appContext.getString(R.string.auth_error_generic)

        val code = ex.errorCode
        val raw = ex.message.orEmpty()
        return when {
            code == "ERROR_CONFIGURATION_NOT_FOUND" ||
                raw.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ->
                appContext.getString(R.string.auth_error_firebase_configuration)

            code == "ERROR_OPERATION_NOT_ALLOWED" ->
                appContext.getString(R.string.auth_error_firebase_operation_not_allowed)

            code == "ERROR_EMAIL_ALREADY_IN_USE" ->
                appContext.getString(R.string.auth_error_email_already_in_use)

            code == "ERROR_INVALID_EMAIL" ->
                appContext.getString(R.string.auth_error_invalid_email)

            code == "ERROR_WEAK_PASSWORD" ->
                appContext.getString(R.string.auth_error_weak_password)

            else -> ex.message ?: code
        }
    }

    /**
     * Thông báo lỗi riêng cho đăng nhập: user không tồn tại, sai mật khẩu, hoặc credential không hợp lệ.
     * Lưu ý: một số phiên bản Firebase trả [ERROR_INVALID_CREDENTIAL] cho cả email sai và mật khẩu sai
     * để hạn chế dò email — khi đó chỉ có thể báo chung "email hoặc mật khẩu không đúng".
     */
    private fun mapFirebaseLoginError(e: Exception?): String {
        if (e == null) {
            return appContext.getString(R.string.auth_error_generic)
        }

        when (e) {
            is FirebaseAuthInvalidUserException -> {
                val code = e.errorCode
                return when {
                    code == "ERROR_USER_DISABLED" ||
                        code.contains("USER_DISABLED", ignoreCase = true) ->
                        appContext.getString(R.string.auth_login_error_user_disabled)

                    else -> appContext.getString(R.string.auth_login_error_user_not_found)
                }
            }
            is FirebaseAuthInvalidCredentialsException -> {
                val code = e.errorCode
                val raw = e.message.orEmpty()
                return when {
                    code == "ERROR_WRONG_PASSWORD" ||
                        raw.contains("WRONG_PASSWORD", ignoreCase = true) ->
                        appContext.getString(R.string.auth_login_error_wrong_password)

                    code == "ERROR_INVALID_CREDENTIAL" ||
                        raw.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                        raw.contains("INVALID_CREDENTIAL", ignoreCase = true) ->
                        appContext.getString(R.string.auth_login_error_email_or_password_wrong)

                    else -> appContext.getString(R.string.auth_login_error_wrong_password)
                }
            }
        }

        val ex = e as? FirebaseAuthException ?: return e.message
            ?: appContext.getString(R.string.auth_error_generic)

        val code = ex.errorCode
        val raw = ex.message.orEmpty()
        return when {
            code == "ERROR_USER_NOT_FOUND" ||
                raw.contains("USER_NOT_FOUND", ignoreCase = true) ->
                appContext.getString(R.string.auth_login_error_user_not_found)

            code == "ERROR_USER_DISABLED" ||
                raw.contains("USER_DISABLED", ignoreCase = true) ->
                appContext.getString(R.string.auth_login_error_user_disabled)

            code == "ERROR_WRONG_PASSWORD" ||
                raw.contains("WRONG_PASSWORD", ignoreCase = true) ->
                appContext.getString(R.string.auth_login_error_wrong_password)

            code == "ERROR_INVALID_CREDENTIAL" ||
                raw.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                raw.contains("INVALID_CREDENTIAL", ignoreCase = true) ->
                appContext.getString(R.string.auth_login_error_email_or_password_wrong)

            code == "ERROR_INVALID_EMAIL" ||
                raw.contains("INVALID_EMAIL", ignoreCase = true) ->
                appContext.getString(R.string.auth_error_invalid_email)

            else -> mapFirebaseAuthError(e)
        }
    }

    /**
     * Lỗi riêng cho [sendPasswordResetEmail] (mã Firebase Auth + mạng).
     */
    private fun mapPasswordResetError(e: Exception?): String {
        if (e is FirebaseNetworkException) {
            return appContext.getString(R.string.auth_reset_error_network)
        }
        if (e == null) {
            return appContext.getString(R.string.auth_error_generic)
        }
        val ex = e as? FirebaseAuthException ?: return e.message
            ?: appContext.getString(R.string.auth_error_generic)
        val code = ex.errorCode
        val raw = ex.message.orEmpty()
        return when {
            code == "ERROR_INVALID_EMAIL" ||
                raw.contains("INVALID_EMAIL", ignoreCase = true) ->
                appContext.getString(R.string.auth_error_invalid_email)

            code == "ERROR_USER_NOT_FOUND" ||
                raw.contains("USER_NOT_FOUND", ignoreCase = true) ->
                appContext.getString(R.string.auth_login_error_user_not_found)

            code == "ERROR_TOO_MANY_REQUESTS" ||
                raw.contains("TOO_MANY_REQUESTS", ignoreCase = true) ->
                appContext.getString(R.string.auth_reset_error_too_many_requests)

            else -> mapFirebaseAuthError(e)
        }
    }

    /**
     * Đăng ký email/password (Firebase Auth) + tạo hồ sơ Firestore theo schema mới.
     *
     * - Firebase Auth vẫn dùng email/password làm định danh đăng nhập chính.
     * - `username` là unique trong Firestore (dùng collection `usernames/{username}` để đảm bảo duy nhất).
     */
    override fun registerUser(
        username: String,
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val rawUsername = username.trim()
        val normalized = normalizeUsername(rawUsername)
        if (normalized.isEmpty()) {
            onError(appContext.getString(R.string.auth_error_fill_all))
            return
        }

        reserveUsername(
            normalizedUsername = normalized,
            displayUsername = rawUsername,
            onSuccess = {
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        if (!task.isSuccessful) {
                            val err = mapFirebaseAuthError(task.exception)
                            Timber.e(task.exception, "registerUser: Firebase Auth failed")
                            // rollback username reservation (best effort)
                            releaseUsername(normalized) {}
                            onError(err)
                            return@addOnCompleteListener
                        }
                        val user = auth.currentUser
                        if (user == null) {
                            Timber.e("registerUser: currentUser null sau khi đăng ký")
                            releaseUsername(normalized) {}
                            onError("Không lấy được tài khoản sau đăng ký")
                            return@addOnCompleteListener
                        }
                        val uid = user.uid
                        val verified = user.isEmailVerified
                        finalizeUsernameReservation(
                            normalizedUsername = normalized,
                            uid = uid,
                            email = email,
                            onSuccess = {
                                saveUserToFirestore(
                                    uid = uid,
                                    username = rawUsername,
                                    email = email,
                                    fullName = null,
                                    photoUrl = "",
                                    provider = PROVIDER_EMAIL,
                                    isVerified = verified,
                                    onSuccess = {
                                        Timber.d("registerUser: Firestore user OK uid=%s, đang tạo wallet…", uid)
                                        walletRepository.createWallet(
                                            userId = uid,
                                            onSuccess = { walletId ->
                                                Timber.d("registerUser: wallet OK walletId=%s uid=%s", walletId, uid)
                                                onSuccess()
                                            },
                                            onError = { msg ->
                                                Timber.e("registerUser: tạo wallet lỗi uid=%s — %s", uid, msg)
                                                onError(msg)
                                            },
                                        )
                                    },
                                    onError = { msg ->
                                        Timber.e("registerUser: Auth OK nhưng Firestore lỗi — %s", msg)
                                        onError(msg)
                                    },
                                )
                            },
                            onError = { msg ->
                                Timber.e("registerUser: finalizeUsernameReservation failed — %s", msg)
                                onError(msg)
                            },
                        )
                    }
            },
            onError = { msg ->
                onError(msg)
            },
        )
    }

    /**
     * Ghi document `users/{uid}` — id chính là document id, không lưu field `id` riêng.
     */
    override fun saveUserToFirestore(
        uid: String,
        username: String,
        email: String,
        fullName: String?,
        photoUrl: String,
        provider: String,
        isVerified: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val data = hashMapOf<String, Any?>(
            KEY_USERNAME to username,
            KEY_EMAIL to email,
            KEY_FULL_NAME to fullName,
            KEY_PHOTO_URL to photoUrl,
            KEY_PROVIDER to provider,
            KEY_IS_VERIFIED to isVerified,
            KEY_CREATED_AT to FieldValue.serverTimestamp(),
            KEY_UPDATED_AT to FieldValue.serverTimestamp(),
        )

        firestore.collection(COLLECTION_USERS).document(uid).set(data)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    val err = task.exception?.message ?: "Lưu Firestore thất bại"
                    Timber.e(task.exception, "saveUserToFirestore: set() failed uid=%s", uid)
                    onError(err)
                    return@addOnCompleteListener
                }
                Timber.d("saveUserToFirestore: OK uid=%s", uid)
                onSuccess()
            }
    }

    /**
     * Đăng nhập → lấy UID → nếu chưa có `users/{uid}` thì tạo mới, ngược lại vào app bình thường.
     */
    override fun loginUser(
        email: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { authTask ->
                if (!authTask.isSuccessful) {
                    val err = mapFirebaseLoginError(authTask.exception)
                    Timber.e(authTask.exception, "loginUser: signIn failed")
                    onError(err)
                    return@addOnCompleteListener
                }
                val user = auth.currentUser
                if (user == null) {
                    Timber.e("loginUser: currentUser null sau đăng nhập")
                    onError("Không lấy được phiên đăng nhập")
                    return@addOnCompleteListener
                }
                ensureUserDocumentOrCreate(user, onSuccess, onError)
            }
    }

    override fun loginWithUsername(
        username: String,
        password: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val normalized = normalizeUsername(username)
        if (normalized.isEmpty()) {
            onError(appContext.getString(R.string.auth_error_fill_all))
            return
        }
        firestore.collection(COLLECTION_USERNAMES).document(normalized).get()
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    val err = task.exception?.message ?: appContext.getString(R.string.auth_error_generic)
                    Timber.e(task.exception, "loginWithUsername: get username mapping failed")
                    onError(err)
                    return@addOnCompleteListener
                }
                val snap = task.result
                val email = snap?.getString(KEY_USERNAME_EMAIL).orEmpty().trim()
                if (email.isEmpty()) {
                    onError(appContext.getString(R.string.auth_login_error_user_not_found))
                    return@addOnCompleteListener
                }
                loginUser(email = email, password = password, onSuccess = onSuccess, onError = onError)
            }
    }

    override fun sendPasswordResetEmail(
        email: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val trimmed = email.trim()
        auth.sendPasswordResetEmail(trimmed)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    val err = mapPasswordResetError(task.exception)
                    Timber.e(task.exception, "sendPasswordResetEmail failed")
                    onError(err)
                    return@addOnCompleteListener
                }
                Timber.d("sendPasswordResetEmail: OK email=%s", trimmed)
                onSuccess()
            }
    }

    private fun ensureUserDocumentOrCreate(
        user: FirebaseUser,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val uid = user.uid
        val docRef = firestore.collection(COLLECTION_USERS).document(uid)
        docRef.get()
            .addOnCompleteListener { getTask ->
                if (!getTask.isSuccessful) {
                    val err = getTask.exception?.message ?: "Không đọc được Firestore"
                    Timber.e(getTask.exception, "ensureUserDocumentOrCreate: get failed uid=%s", uid)
                    onError(err)
                    return@addOnCompleteListener
                }
                val snapshot = getTask.result
                if (snapshot != null && snapshot.exists()) {
                    Timber.d("ensureUserDocumentOrCreate: document đã tồn tại uid=%s", uid)
                    onSuccess()
                    return@addOnCompleteListener
                }

                // Chưa có hồ sơ: tạo theo schema mới.
                // Ưu tiên username = displayName cũ (nếu app cũ đã lưu username vào displayName), fallback = email prefix.
                val email = user.email.orEmpty()
                val candidate = user.displayName?.trim().takeUnless { it.isNullOrEmpty() }
                    ?: email.substringBefore("@").trim()

                ensureUsernameForUid(
                    uid = uid,
                    preferredUsername = candidate,
                    email = email,
                    onSuccess = { finalUsername ->
                        saveUserToFirestore(
                            uid = uid,
                            username = finalUsername,
                            email = email,
                            fullName = null,
                            photoUrl = user.photoUrl?.toString().orEmpty(),
                            provider = PROVIDER_EMAIL,
                            isVerified = user.isEmailVerified,
                            onSuccess = {
                                Timber.d("ensureUserDocumentOrCreate: đã tạo document mới uid=%s", uid)
                                onSuccess()
                            },
                            onError = { msg ->
                                Timber.e("ensureUserDocumentOrCreate: tạo document lỗi uid=%s — %s", uid, msg)
                                onError(msg)
                            },
                        )
                    },
                    onError = onError,
                )
            }
    }

    private fun normalizeUsername(username: String): String =
        username.trim().lowercase()

    private fun reserveUsername(
        normalizedUsername: String,
        displayUsername: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val ref = firestore.collection(COLLECTION_USERNAMES).document(normalizedUsername)
        firestore.runTransaction { tx ->
            val snap = tx.get(ref)
            if (snap.exists()) {
                throw IllegalStateException(appContext.getString(R.string.auth_error_username_taken))
            }
            val data = hashMapOf<String, Any?>(
                KEY_USERNAME_DISPLAY to displayUsername,
                KEY_USERNAME_RESERVED to true,
                KEY_USERNAME_CREATED_AT to FieldValue.serverTimestamp(),
            )
            tx.set(ref, data)
            null
        }.addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                val msg = e.message ?: appContext.getString(R.string.auth_error_generic)
                onError(msg)
            }
    }

    private fun finalizeUsernameReservation(
        normalizedUsername: String,
        uid: String,
        email: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val ref = firestore.collection(COLLECTION_USERNAMES).document(normalizedUsername)
        val updates = hashMapOf<String, Any?>(
            KEY_USERNAME_UID to uid,
            KEY_USERNAME_EMAIL to email,
            KEY_USERNAME_RESERVED to false,
            KEY_USERNAME_UPDATED_AT to FieldValue.serverTimestamp(),
        )
        ref.set(updates, com.google.firebase.firestore.SetOptions.merge())
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { e ->
                onError(e.message ?: appContext.getString(R.string.auth_error_generic))
            }
    }

    private fun releaseUsername(normalizedUsername: String, onDone: () -> Unit) {
        firestore.collection(COLLECTION_USERNAMES).document(normalizedUsername).delete()
            .addOnCompleteListener { onDone() }
    }

    private fun ensureUsernameForUid(
        uid: String,
        preferredUsername: String,
        email: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        val base = normalizeUsername(preferredUsername).ifEmpty { uid.take(8) }
        val attempts = listOf(base) + (1..5).map { "$base$it" }
        tryReserveNext(
            attempts = attempts,
            idx = 0,
            uid = uid,
            email = email,
            onSuccess = onSuccess,
            onError = onError,
        )
    }

    private fun tryReserveNext(
        attempts: List<String>,
        idx: Int,
        uid: String,
        email: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (idx >= attempts.size) {
            onError(appContext.getString(R.string.auth_error_username_taken))
            return
        }
        val normalized = attempts[idx]
        reserveUsername(
            normalizedUsername = normalized,
            displayUsername = normalized,
            onSuccess = {
                finalizeUsernameReservation(
                    normalizedUsername = normalized,
                    uid = uid,
                    email = email,
                    onSuccess = { onSuccess(normalized) },
                    onError = { msg -> onError(msg) },
                )
            },
            onError = {
                tryReserveNext(attempts, idx + 1, uid, email, onSuccess, onError)
            },
        )
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_USERNAMES = "usernames"
        const val PROVIDER_EMAIL = "email"

        private const val KEY_USERNAME = "username"
        private const val KEY_EMAIL = "email"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_PHOTO_URL = "photo_url"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_IS_VERIFIED = "is_verified"
        private const val KEY_CREATED_AT = "created_at"
        private const val KEY_UPDATED_AT = "updated_at"

        // usernames/{normalizedUsername}
        private const val KEY_USERNAME_UID = "uid"
        private const val KEY_USERNAME_EMAIL = "email"
        private const val KEY_USERNAME_DISPLAY = "display"
        private const val KEY_USERNAME_RESERVED = "reserved"
        private const val KEY_USERNAME_CREATED_AT = "created_at"
        private const val KEY_USERNAME_UPDATED_AT = "updated_at"
    }
}
