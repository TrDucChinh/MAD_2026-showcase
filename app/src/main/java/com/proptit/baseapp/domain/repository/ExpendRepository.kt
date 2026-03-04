package com.proptit.baseapp.domain.repository


import com.proptit.baseapp.data.local.entity.ExpendEntity
import kotlinx.coroutines.flow.Flow

interface ExpendRepository {
    suspend fun insert(expend: ExpendEntity)
    suspend fun update(expend: ExpendEntity)
    suspend fun delete(expend: ExpendEntity)
    fun getAllExpends(): Flow<List<ExpendEntity>>
    suspend fun getExpendById(id: Int): ExpendEntity?
    fun getExpendsByBudgetId(budgetId: Int): Flow<List<ExpendEntity>>
}