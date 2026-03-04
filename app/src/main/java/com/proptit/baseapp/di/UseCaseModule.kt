package com.bkplus.android.di

import com.proptit.baseapp.domain.repository.BudgetRepository
import com.proptit.baseapp.domain.repository.ExpendRepository
import com.proptit.baseapp.domain.usecase.AddBudgetUseCase
import com.proptit.baseapp.domain.usecase.AddExpendUseCase
import com.proptit.baseapp.domain.usecase.BudgetUseCases
import com.proptit.baseapp.domain.usecase.DeleteBudgetUseCase
import com.proptit.baseapp.domain.usecase.DeleteExpendUseCase
import com.proptit.baseapp.domain.usecase.ExpendUseCases
import com.proptit.baseapp.domain.usecase.GetAllBudgetsUseCase
import com.proptit.baseapp.domain.usecase.GetAllExpendsUseCase
import com.proptit.baseapp.domain.usecase.GetBudgetByIdUseCase
import com.proptit.baseapp.domain.usecase.GetExpendByIdUseCase
import com.proptit.baseapp.domain.usecase.GetExpendsByBudgetIdUseCase
import com.proptit.baseapp.domain.usecase.UpdateBudgetUseCase
import com.proptit.baseapp.domain.usecase.UpdateExpendUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object UseCaseModule {

    @Singleton
    @Provides
    fun provideExpendUseCases(repository: ExpendRepository): ExpendUseCases =
        ExpendUseCases(
            add = AddExpendUseCase(repository),
            update = UpdateExpendUseCase(repository),
            delete = DeleteExpendUseCase(repository),
            getAll = GetAllExpendsUseCase(repository),
            getById = GetExpendByIdUseCase(repository),
            getByBudgetId = GetExpendsByBudgetIdUseCase(repository)
        )

    @Singleton
    @Provides
    fun provideBudgetUseCase(repository: BudgetRepository): BudgetUseCases =
        BudgetUseCases(
            add = AddBudgetUseCase(repository),
            update = UpdateBudgetUseCase(repository),
            delete = DeleteBudgetUseCase(repository),
            getAll = GetAllBudgetsUseCase(repository),
            getById = GetBudgetByIdUseCase(repository)
        )
} 