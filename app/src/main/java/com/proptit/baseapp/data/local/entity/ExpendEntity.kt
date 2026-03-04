package com.proptit.baseapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expends")
data class ExpendEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val amount: Double,
    val category: String,
    val note: String?,
    val date: Long,
    val time: String?,
    val budgetId: Int? = null
) 