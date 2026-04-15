package com.proptit.mad.ui.main.saving

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SavingSharedViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val categoryRepository: CategoryRepository,
) : ViewModel() {

    private val categoryCache = mutableMapOf<String, List<AppCategory>>()

    fun currentUid(): String = firebaseAuth.currentUser?.uid.orEmpty()

    suspend fun getCategories(type: String, forceRefresh: Boolean = false): List<AppCategory> {
        val uid = currentUid()
        if (uid.isBlank()) return emptyList()
        val key = "${uid}_$type"
        if (!forceRefresh) {
            categoryCache[key]?.let { return it }
        }
        val categories = categoryRepository.getCategoriesForUser(uid, type = type)
        categoryCache[key] = categories
        return categories
    }

    suspend fun createCategory(name: String, type: String): AppCategory? {
        val uid = currentUid()
        if (uid.isBlank()) return null
        val created = categoryRepository.createCategory(uid, name, type) ?: return null
        val key = "${uid}_$type"
        categoryCache[key] = (categoryCache[key].orEmpty() + created)
        return created
    }
}
