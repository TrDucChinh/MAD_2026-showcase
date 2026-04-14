package com.proptit.mad.data.local.repository

import com.proptit.mad.data.local.dao.ExpendDao
import com.proptit.mad.domain.repository.ExpendRepository


import com.proptit.mad.data.local.entity.ExpendEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ExpendRepositoryImpl @Inject constructor(
    private val dao: ExpendDao
) : ExpendRepository {
    override suspend fun insert(expend: ExpendEntity) = dao.insert(expend)
    override suspend fun update(expend: ExpendEntity) = dao.update(expend)
    override suspend fun delete(expend: ExpendEntity) = dao.delete(expend)
    override fun getAllExpends(): Flow<List<ExpendEntity>> = dao.getAllExpends()
    override suspend fun getExpendById(id: Int): ExpendEntity? = dao.getExpendById(id)
    override fun getExpendsByBudgetId(budgetId: Int): Flow<List<ExpendEntity>> = dao.getExpendsByBudgetId(budgetId)
    override suspend fun getDistinctCategories(): List<String> = dao.getDistinctCategories()
}
