package com.proptit.mad.di

import com.proptit.mad.data.firebase.AuthFirestoreRepository
import com.proptit.mad.data.firebase.PasswordChangeRepository
import com.proptit.mad.domain.repository.AuthRepository
import com.proptit.mad.domain.repository.PasswordRepository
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
}
