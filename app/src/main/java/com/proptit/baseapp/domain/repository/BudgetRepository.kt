package com.proptit.baseapp.domain.repository

import com.proptit.baseapp.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

interface BudgetRepository {
    suspend fun insert(budget: BudgetEntity)
    suspend fun update(budget: BudgetEntity)
    suspend fun delete(budget: BudgetEntity)
    fun getAllBudgets(): Flow<List<BudgetEntity>>
    suspend fun getBudgetById(id: Int): BudgetEntity?
}