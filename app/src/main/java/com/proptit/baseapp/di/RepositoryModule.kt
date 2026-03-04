package com.proptit.baseapp.di

import com.proptit.baseapp.data.local.dao.ExpendDao
import com.proptit.baseapp.data.local.repository.ExpendRepositoryImpl
import com.proptit.baseapp.domain.repository.ExpendRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Singleton
    @Provides
    fun provideExpendRepository(dao: ExpendDao): ExpendRepository = ExpendRepositoryImpl(dao)

} 