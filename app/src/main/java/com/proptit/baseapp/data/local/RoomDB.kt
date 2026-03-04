package com.proptit.baseapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.proptit.baseapp.data.local.dao.BudgetDao
import com.proptit.baseapp.data.local.dao.ExpendDao
import com.proptit.baseapp.data.local.entity.BudgetEntity
import com.proptit.baseapp.data.local.entity.ExpendEntity


@Database(
    entities = [ExpendEntity::class, BudgetEntity::class],
    exportSchema = false,
    version = 1
)
abstract class RoomDB : RoomDatabase() {
    companion object {
        @Volatile
        private var instance: RoomDB? = null
        fun getInstance(context: Context): RoomDB {
            return instance ?: buildDatabase(context).also { instance = it }
        }

        private fun buildDatabase(context: Context): RoomDB {
            return Room.databaseBuilder(
                context,
                RoomDB::class.java,
                "RoomDB"
            ).fallbackToDestructiveMigration().allowMainThreadQueries().build()
        }
    }

    abstract fun expendDao(): ExpendDao
    abstract fun budgetDao(): BudgetDao
}

