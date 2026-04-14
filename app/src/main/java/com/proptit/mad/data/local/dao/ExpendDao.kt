package com.proptit.mad.data.local.dao

import androidx.room.*
import com.proptit.mad.data.local.entity.ExpendEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpendDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expend: ExpendEntity)

    @Update
    suspend fun update(expend: ExpendEntity)

    @Delete
    suspend fun delete(expend: ExpendEntity)

    @Query("SELECT * FROM expends ORDER BY date DESC, time DESC")
    fun getAllExpends(): Flow<List<ExpendEntity>>

    @Query("SELECT * FROM expends WHERE id = :id")
    suspend fun getExpendById(id: Int): ExpendEntity?

    @Query("SELECT * FROM expends WHERE budgetId = :budgetId")
    fun getExpendsByBudgetId(budgetId: Int): Flow<List<ExpendEntity>>

    @Query(
        "SELECT DISTINCT TRIM(category) FROM expends " +
            "WHERE category IS NOT NULL AND TRIM(category) != '' " +
            "ORDER BY category COLLATE NOCASE"
    )
    suspend fun getDistinctCategories(): List<String>
}
