package com.proptit.mad.data.firebase

import android.content.Context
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
     * Đăng ký email/password → lưu [saveUserToFirestore] với document id = uid.
     */
    override fun registerUser(
        email: String,
        password: String,
        fullName: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    val err = mapFirebaseAuthError(task.exception)
                    Timber.e(task.exception, "registerUser: Firebase Auth failed")
                    onError(err)
                    return@addOnCompleteListener
                }
                val user = auth.currentUser
                if (user == null) {
                    Timber.e("registerUser: currentUser null sau khi đăng ký")
                    onError("Không lấy được tài khoản sau đăng ký")
                    return@addOnCompleteListener
                }
                val uid = user.uid
                val verified = user.isEmailVerified
                saveUserToFirestore(
                    uid = uid,
                    email = email,
                    fullName = fullName,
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
            }
    }

    /**
     * Ghi document `users/{uid}` — id chính là document id, không lưu field `id` riêng.
     */
    override fun saveUserToFirestore(
        uid: String,
        email: String,
        fullName: String,
        photoUrl: String,
        provider: String,
        isVerified: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val data = hashMapOf<String, Any>(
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
                // Chưa có hồ sơ: tạo từ thông tin FirebaseUser (email/password thường không có photo URL)
                val email = user.email.orEmpty()
                val fullName = user.displayName.orEmpty()
                saveUserToFirestore(
                    uid = uid,
                    email = email,
                    fullName = fullName,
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
            }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        const val PROVIDER_EMAIL = "email"

        private const val KEY_EMAIL = "email"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_PHOTO_URL = "photo_url"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_IS_VERIFIED = "is_verified"
        private const val KEY_CREATED_AT = "created_at"
        private const val KEY_UPDATED_AT = "updated_at"
    }
}
