package com.proptit.mad.di

import com.proptit.mad.data.firebase.AuthFirestoreRepository
import com.proptit.mad.data.firebase.CategoryFirestoreRepository
import com.proptit.mad.data.firebase.PasswordChangeRepository
import com.proptit.mad.data.firebase.UserSettingsFirestoreRepository
import com.proptit.mad.data.firebase.WalletFirestoreRepository
import com.proptit.mad.domain.repository.AuthRepository
import com.proptit.mad.domain.repository.CategoryRepository
import com.proptit.mad.domain.repository.PasswordRepository
import com.proptit.mad.domain.repository.UserSettingsRepository
import com.proptit.mad.domain.repository.WalletRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FirebaseRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthFirestoreRepository,
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindPasswordRepository(
        impl: PasswordChangeRepository,
    ): PasswordRepository

    @Binds
    @Singleton
    abstract fun bindWalletRepository(
        impl: WalletFirestoreRepository,
    ): WalletRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(
        impl: CategoryFirestoreRepository,
    ): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindUserSettingsRepository(
        impl: UserSettingsFirestoreRepository,
    ): UserSettingsRepository
}
