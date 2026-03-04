package com.proptit.mad.di

import com.proptit.mad.data.local.dao.ExpendDao
import com.proptit.mad.data.local.repository.ExpendRepositoryImpl
import com.proptit.mad.domain.repository.ExpendRepository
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