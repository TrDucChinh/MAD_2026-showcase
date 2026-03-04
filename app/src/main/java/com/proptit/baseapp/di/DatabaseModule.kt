package com.proptit.baseapp.di

import android.content.Context
import com.proptit.baseapp.common.BasePrefers
import com.proptit.baseapp.data.local.RoomDB

import com.proptit.baseapp.data.local.dao.ExpendDao
import com.proptit.baseapp.data.local.dao.BudgetDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
class DatabaseModule {
    @Singleton
    @Provides
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): RoomDB {
        return RoomDB.getInstance(context)
    }

    @Singleton
    @Provides
    fun provideBasePrefers(@ApplicationContext context: Context): BasePrefers {
        return BasePrefers.initPrefs(context)
    }

    @Singleton
    @Provides
    fun provideExpendDao(roomDB: RoomDB): ExpendDao = roomDB.expendDao()


    @Singleton
    @Provides
    fun provideBudgetDao(roomDB: RoomDB): BudgetDao = roomDB.budgetDao()
}
