package com.proptit.mad.data.local.repository

import com.proptit.mad.data.local.dao.BudgetDao

import com.proptit.mad.domain.repository.BudgetRepository
import com.proptit.mad.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class BudgetRepositoryImpl @Inject constructor(
    private val dao: BudgetDao
) : BudgetRepository {
    override suspend fun insert(budget: BudgetEntity) = dao.insert(budget)
    override suspend fun update(budget: BudgetEntity) = dao.update(budget)
    override suspend fun delete(budget: BudgetEntity) = dao.delete(budget)
    override fun getAllBudgets(): Flow<List<BudgetEntity>> = dao.getAllBudgets()
    override suspend fun getBudgetById(id: Int): BudgetEntity? = dao.getBudgetById(id)
}