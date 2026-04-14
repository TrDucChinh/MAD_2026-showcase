package com.proptit.mad.di

import com.proptit.mad.data.local.repository.ExpendRepositoryImpl
import com.proptit.mad.data.repository.ReceiptRepository
import com.proptit.mad.domain.repository.ExpendRepository
import com.proptit.mad.domain.repository.ReceiptDataRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindExpendRepository(
        impl: ExpendRepositoryImpl,
    ): ExpendRepository

    @Binds
    @Singleton
    abstract fun bindReceiptRepository(
        impl: ReceiptRepository,
    ): ReceiptDataRepository

}