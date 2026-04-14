package com.proptit.mad.data.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.proptit.mad.domain.model.AppTheme
import com.proptit.mad.domain.model.UserAppSettings
import com.proptit.mad.domain.repository.UserSettingsRepository
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserSettingsFirestoreRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : UserSettingsRepository {

    private fun doc(userId: String) =
        firestore.collection(COLLECTION_SETTINGS).document(userId)

    override suspend fun getOrCreateDefault(userId: String): Result<UserAppSettings> {
        return try {
            val ref = doc(userId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val parsed = snap.toUserAppSettings(userId)
                Result.success(parsed.normalizeInvalidTheme())
            } else {
                val defaults = defaultPayload(userId)
                ref.set(defaults, SetOptions.merge()).await()
                val created = ref.get().await().toUserAppSettings(userId)
                Result.success(created.normalizeInvalidTheme())
            }
        } catch (e: Exception) {
            Timber.e(e, "getOrCreateDefault failed userId=%s", userId)
            Result.failure(e)
        }
    }

    override suspend fun updatePartial(
        userId: String,
        isAutoCategory: Boolean?,
        theme: AppTheme?,
    ): Result<UserAppSettings> {
        if (isAutoCategory == null && theme == null) {
            return getOrCreateDefault(userId)
        }
        return try {
            val patch = hashMapOf<String, Any>(
                KEY_UPDATED_AT to FieldValue.serverTimestamp(),
            )
            isAutoCategory?.let { patch[KEY_IS_AUTO_CATEGORY] = it }
            theme?.let { patch[KEY_THEME] = it.toServerString() }
            val ref = doc(userId)
            ref.set(patch, SetOptions.merge()).await()
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(defaultPayload(userId), SetOptions.merge()).await()
            }
            val finalSnap = ref.get().await()
            Result.success(finalSnap.toUserAppSettings(userId).normalizeInvalidTheme())
        } catch (e: Exception) {
            Timber.e(e, "updatePartial failed userId=%s", userId)
            Result.failure(e)
        }
    }

    private fun defaultPayload(userId: String) = hashMapOf<String, Any>(
        KEY_USER_ID to userId,
        KEY_IS_AUTO_CATEGORY to DEFAULT_AUTO_CATEGORY,
        KEY_THEME to DEFAULT_THEME,
        KEY_CREATED_AT to FieldValue.serverTimestamp(),
        KEY_UPDATED_AT to FieldValue.serverTimestamp(),
    )

    private fun com.google.firebase.firestore.DocumentSnapshot.toUserAppSettings(fallbackUid: String): UserAppSettings {
        val uid = getString(KEY_USER_ID) ?: fallbackUid
        return UserAppSettings(
            userId = uid,
            isAutoCategory = getBoolean(KEY_IS_AUTO_CATEGORY) ?: DEFAULT_AUTO_CATEGORY,
            theme = AppTheme.fromServer(getString(KEY_THEME)),
            updatedAtMillis = getTimestamp(KEY_UPDATED_AT)?.toDate()?.time,
            createdAtMillis = getTimestamp(KEY_CREATED_AT)?.toDate()?.time,
        )
    }

    /** Nếu dữ liệu cũ sai schema, coi như light + giữ nguyên các field khác. */
    private fun UserAppSettings.normalizeInvalidTheme(): UserAppSettings = this

    companion object {
        const val COLLECTION_SETTINGS = "settings"

        const val KEY_USER_ID = "user_id"
        const val KEY_IS_AUTO_CATEGORY = "is_auto_category"
        const val KEY_THEME = "theme"
        const val KEY_UPDATED_AT = "updated_at"
        const val KEY_CREATED_AT = "created_at"

        /** Mặc định thực tế: bật gợi ý; theme sáng. */
        const val DEFAULT_AUTO_CATEGORY = true
        const val DEFAULT_THEME = AppTheme.SERVER_LIGHT
    }
}
