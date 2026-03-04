package com.bkplus.android.di

import com.proptit.mad.domain.repository.BudgetRepository
import com.proptit.mad.domain.repository.ExpendRepository
import com.proptit.mad.domain.usecase.AddBudgetUseCase
import com.proptit.mad.domain.usecase.AddExpendUseCase
import com.proptit.mad.domain.usecase.BudgetUseCases
import com.proptit.mad.domain.usecase.DeleteBudgetUseCase
import com.proptit.mad.domain.usecase.DeleteExpendUseCase
import com.proptit.mad.domain.usecase.ExpendUseCases
import com.proptit.mad.domain.usecase.GetAllBudgetsUseCase
import com.proptit.mad.domain.usecase.GetAllExpendsUseCase
import com.proptit.mad.domain.usecase.GetBudgetByIdUseCase
import com.proptit.mad.domain.usecase.GetExpendByIdUseCase
import com.proptit.mad.domain.usecase.GetExpendsByBudgetIdUseCase
import com.proptit.mad.domain.usecase.UpdateBudgetUseCase
import com.proptit.mad.domain.usecase.UpdateExpendUseCase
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