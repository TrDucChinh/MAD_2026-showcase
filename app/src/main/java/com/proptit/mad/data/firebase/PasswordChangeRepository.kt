package com.proptit.mad.data.firebase

import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.proptit.mad.BuildConfig
import com.proptit.mad.domain.repository.PasswordRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import android.content.Context
import com.proptit.mad.R

/**
 * Đổi mật khẩu: OTP lưu Firestore [COLLECTION_OTP], email gửi qua collection [COLLECTION_MAIL_QUEUE]
 * (cài Firebase Extension "Trigger Email from Firestore" hoặc Cloud Function tương đương).
 * Sau khi xác nhận OTP, cần nhập mật khẩu hiện tại để [reauthenticate] rồi [updatePassword].
 */
@Singleton
class PasswordChangeRepository @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
) : PasswordRepository {

    fun emailToDocId(email: String): String =
        email.lowercase(Locale.US).replace("@", "_at_").replace(".", "_dot_")

    /**
     * Tạo OTP 6 số, ghi Firestore + (tuỳ chọn) hàng đợi gửi mail.
     * [onDevOtp] chỉ gọi khi [BuildConfig.DEBUG] (hiển thị mã khi chưa cài Extension gửi mail).
     */
    override fun sendOtpToEmail(
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onDevOtp: ((String) -> Unit)? = null,
    ) {
        val user = auth.currentUser
        val email = user?.email?.trim()
        if (user == null || email.isNullOrEmpty()) {
            onError(appContext.getString(R.string.change_pwd_error_not_signed_in))
            return
        }

        val otp = (100000..999999).random().toString()
        val expiresAt = com.google.firebase.Timestamp(
            java.util.Date(System.currentTimeMillis() + OTP_VALID_MS),
        )

        val docId = emailToDocId(email)
        val otpPayload = hashMapOf<String, Any>(
            KEY_OTP to otp,
            KEY_EXPIRES_AT to expiresAt,
            KEY_UID to user.uid,
            KEY_VERIFIED to false,
            KEY_EMAIL to email,
            KEY_CREATED_AT to FieldValue.serverTimestamp(),
        )

        firestore.collection(COLLECTION_OTP).document(docId)
            .set(otpPayload)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    Timber.e(task.exception, "sendOtpToEmail: write otp failed")
                    onError(task.exception?.message ?: appContext.getString(R.string.change_pwd_error_generic))
                    return@addOnCompleteListener
                }

                queueEmailForExtension(email, otp)

                if (BuildConfig.DEBUG) {
                    Timber.d("DEV: OTP đổi mật khẩu = %s (email extension có thể chưa gửi)", otp)
                    onDevOtp?.invoke(otp)
                }
                onSuccess()
            }
    }

    /** Định dạnh tương thích Extension Trigger Email (subject + text trong message). */
    private fun queueEmailForExtension(toEmail: String, otp: String) {
        val body = appContext.getString(R.string.change_pwd_email_body, otp)
        val subject = appContext.getString(R.string.change_pwd_email_subject)
        val mail = hashMapOf(
            KEY_MAIL_TO to toEmail,
            KEY_MAIL_MESSAGE to hashMapOf(
                "subject" to subject,
                "text" to body,
            ),
        )
        firestore.collection(COLLECTION_MAIL_QUEUE).add(mail)
            .addOnCompleteListener { t ->
                if (!t.isSuccessful) {
                    Timber.w(t.exception, "queueEmail: gửi hàng đợi mail thất bại (cài Extension hoặc bỏ qua khi dev)")
                }
            }
    }

    override fun verifyOtp(
        email: String,
        code: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val trimmed = code.trim()
        if (trimmed.length != OTP_LENGTH) {
            onError(appContext.getString(R.string.change_pwd_error_otp_length))
            return
        }

        val docRef = firestore.collection(COLLECTION_OTP).document(emailToDocId(email))
        docRef.get()
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    onError(task.exception?.message ?: appContext.getString(R.string.change_pwd_error_generic))
                    return@addOnCompleteListener
                }
                val snap = task.result
                if (snap == null || !snap.exists()) {
                    onError(appContext.getString(R.string.change_pwd_error_no_otp))
                    return@addOnCompleteListener
                }
                val uid = auth.currentUser?.uid
                if (snap.getString(KEY_UID) != uid) {
                    onError(appContext.getString(R.string.change_pwd_error_otp_mismatch))
                    return@addOnCompleteListener
                }
                val expires = snap.getTimestamp(KEY_EXPIRES_AT)
                if (expires == null || expires.toDate().time < System.currentTimeMillis()) {
                    onError(appContext.getString(R.string.change_pwd_error_otp_expired))
                    return@addOnCompleteListener
                }
                val saved = snap.getString(KEY_OTP)
                if (saved != trimmed) {
                    onError(appContext.getString(R.string.change_pwd_error_otp_wrong))
                    return@addOnCompleteListener
                }

                docRef.update(
                    mapOf(
                        KEY_VERIFIED to true,
                        KEY_VERIFIED_AT to FieldValue.serverTimestamp(),
                    ),
                ).addOnCompleteListener { u ->
                    if (!u.isSuccessful) {
                        onError(u.exception?.message ?: appContext.getString(R.string.change_pwd_error_generic))
                        return@addOnCompleteListener
                    }
                    onSuccess()
                }
            }
    }

    /**
     * [reauthenticate] bằng mật khẩu hiện tại, kiểm tra OTP đã xác nhận, rồi [updatePassword].
     */
    override fun changePasswordAfterOtpVerified(
        email: String,
        currentPassword: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (newPassword.length < 6) {
            onError(appContext.getString(R.string.auth_error_password_short))
            return
        }

        val user = auth.currentUser
        if (user == null || user.email.isNullOrBlank()) {
            onError(appContext.getString(R.string.change_pwd_error_not_signed_in))
            return
        }

        val docRef = firestore.collection(COLLECTION_OTP).document(emailToDocId(email))
        docRef.get()
            .addOnCompleteListener { g ->
                if (!g.isSuccessful) {
                    onError(g.exception?.message ?: appContext.getString(R.string.change_pwd_error_generic))
                    return@addOnCompleteListener
                }
                val snap = g.result
                if (snap == null || !snap.exists() || snap.getBoolean(KEY_VERIFIED) != true) {
                    onError(appContext.getString(R.string.change_pwd_error_verify_otp_first))
                    return@addOnCompleteListener
                }
                val verifiedAt = snap.getTimestamp(KEY_VERIFIED_AT)
                if (verifiedAt != null &&
                    System.currentTimeMillis() - verifiedAt.toDate().time > OTP_POST_VERIFY_MS
                ) {
                    onError(appContext.getString(R.string.change_pwd_error_otp_session_expired))
                    return@addOnCompleteListener
                }

                val cred = EmailAuthProvider.getCredential(email, currentPassword)
                user.reauthenticate(cred)
                    .addOnCompleteListener { r ->
                        if (!r.isSuccessful) {
                            Timber.e(r.exception, "reauthenticate failed")
                            onError(appContext.getString(R.string.change_pwd_error_current_wrong))
                            return@addOnCompleteListener
                        }
                        user.updatePassword(newPassword)
                            .addOnCompleteListener { u ->
                                if (!u.isSuccessful) {
                                    onError(u.exception?.message ?: appContext.getString(R.string.change_pwd_error_generic))
                                    return@addOnCompleteListener
                                }
                                docRef.delete()
                                    .addOnCompleteListener { onSuccess() }
                            }
                    }
            }
    }

    /**
     * Đổi mật khẩu trực tiếp (không OTP): xác thực lại bằng mật khẩu hiện tại rồi [updatePassword].
     * Dùng từ màn Cài đặt → Đổi mật khẩu.
     */
    override fun updatePasswordWithCurrentPassword(
        currentPassword: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (newPassword.length < 6) {
            onError(appContext.getString(R.string.auth_error_password_short))
            return
        }
        val user = auth.currentUser
        val email = user?.email?.trim()
        if (user == null || email.isNullOrEmpty()) {
            onError(appContext.getString(R.string.change_pwd_error_not_signed_in))
            return
        }
        val cred = EmailAuthProvider.getCredential(email, currentPassword)
        user.reauthenticate(cred)
            .addOnCompleteListener { r ->
                if (!r.isSuccessful) {
                    Timber.e(r.exception, "updatePasswordWithCurrentPassword: reauthenticate failed")
                    onError(appContext.getString(R.string.change_pwd_error_current_wrong))
                    return@addOnCompleteListener
                }
                user.updatePassword(newPassword)
                    .addOnCompleteListener { u ->
                        if (!u.isSuccessful) {
                            onError(u.exception?.message ?: appContext.getString(R.string.change_pwd_error_generic))
                            return@addOnCompleteListener
                        }
                        onSuccess()
                    }
            }
    }

    companion object {
        private const val COLLECTION_OTP = "password_change_otps"
        private const val COLLECTION_MAIL_QUEUE = "mail"
        private const val OTP_LENGTH = 6
        private const val OTP_VALID_MS = 10 * 60 * 1000L
        private const val OTP_POST_VERIFY_MS = 15 * 60 * 1000L

        private const val KEY_OTP = "otp"
        private const val KEY_EXPIRES_AT = "expiresAt"
        private const val KEY_UID = "uid"
        private const val KEY_VERIFIED = "verified"
        private const val KEY_VERIFIED_AT = "verifiedAt"
        private const val KEY_EMAIL = "email"
        private const val KEY_CREATED_AT = "createdAt"
        private const val KEY_MAIL_TO = "to"
        private const val KEY_MAIL_MESSAGE = "message"
    }
}
