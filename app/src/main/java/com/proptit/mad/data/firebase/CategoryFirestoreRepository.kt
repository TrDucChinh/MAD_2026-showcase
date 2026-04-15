package com.proptit.mad.data.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.proptit.mad.data.firebase.WalletFirestoreRepository.Companion.KEY_ID
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.repository.CategoryRepository
import kotlinx.coroutines.tasks.await
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryFirestoreRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : CategoryRepository {

    override suspend fun getCategoriesForUser(userId: String, type: String?): List<AppCategory> {
        return try {
            val docs = firestore.collection(COLLECTION_CATEGORIES)
                .get()
                .await()
                .documents

            docs.mapNotNull { doc ->
                // Category identity should always follow Firestore document id,
                // because transactions store category_id referencing this doc id.
                val id = doc.id
                val name = doc.getString(KEY_NAME).orEmpty().trim()
                if (name.isBlank()) return@mapNotNull null

                val categoryType = doc.getString(KEY_TYPE).orEmpty().ifBlank { "expense" }
                val ownerId = doc.getString(KEY_USER_ID).orEmpty()

                val isSystemCategory = ownerId.equals(SYSTEM_USER_ID, ignoreCase = true)
                val isUserCategory = ownerId == userId
                if (!isSystemCategory && !isUserCategory) return@mapNotNull null
                if (!type.isNullOrBlank() && !categoryType.equals(type, ignoreCase = true)) {
                    return@mapNotNull null
                }

                AppCategory(
                    id = id,
                    name = name,
                    type = categoryType,
                    icon = doc.getString(KEY_ICON).orEmpty(),
                    color = doc.getString(KEY_COLOR).orEmpty(),
                    userId = ownerId,
                )
            }.sortedBy { it.name.lowercase() }
        } catch (e: Exception) {
            Timber.e(e, "getCategoriesForUser: failed userId=%s type=%s", userId, type ?: "all")
            emptyList()
        }
    }

    override suspend fun createCategory(userId: String, name: String, type: String): AppCategory? {
        return try {
            val docRef = firestore.collection(COLLECTION_CATEGORIES).document()
            val now = Timestamp.now()
            val category = AppCategory(
                id = docRef.id,
                name = name.trim(),
                type = type.ifBlank { "expense" },
                icon = DEFAULT_ICON,
                color = DEFAULT_COLOR,
                userId = userId,
            )

            val data = hashMapOf(
                KEY_ID to category.id,
                KEY_NAME to category.name,
                KEY_TYPE to category.type,
                KEY_ICON to category.icon,
                KEY_COLOR to category.color,
                KEY_USER_ID to category.userId,
                KEY_CREATED_AT to now,
                KEY_UPDATED_AT to now,
            )

            docRef.set(data).await()
            category
        } catch (e: Exception) {
            Timber.e(e, "createCategory: failed name=%s type=%s", name, type)
            null
        }
    }

    private companion object {
        private const val COLLECTION_CATEGORIES = "categories"
        private const val KEY_NAME = "name"
        private const val KEY_TYPE = "type"
        private const val KEY_ICON = "icon"
        private const val KEY_COLOR = "color"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_CREATED_AT = "created_at"
        private const val KEY_UPDATED_AT = "updated_at"
        private const val DEFAULT_ICON = "shopping"
        private const val DEFAULT_COLOR = "#3F8CFF"
        private const val SYSTEM_USER_ID = "system"
    }
}
