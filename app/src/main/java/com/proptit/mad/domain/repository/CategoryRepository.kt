package com.proptit.mad.domain.repository

import com.proptit.mad.domain.model.AppCategory

interface CategoryRepository {
    suspend fun getCategoriesForUser(userId: String, type: String? = null): List<AppCategory>

    suspend fun createCategory(userId: String, name: String, type: String): AppCategory?
}
