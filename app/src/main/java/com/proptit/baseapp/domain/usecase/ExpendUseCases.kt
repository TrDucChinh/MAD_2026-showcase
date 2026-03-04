package com.proptit.baseapp.domain.usecase


import com.proptit.baseapp.data.local.entity.ExpendEntity
import com.proptit.baseapp.domain.repository.ExpendRepository
import javax.inject.Inject

class AddExpendUseCase @Inject constructor(private val repository: ExpendRepository) {
    suspend operator fun invoke(expend: ExpendEntity) = repository.insert(expend)
}

class UpdateExpendUseCase @Inject constructor(private val repository: ExpendRepository) {
    suspend operator fun invoke(expend: ExpendEntity) = repository.update(expend)
}

class DeleteExpendUseCase @Inject constructor(private val repository: ExpendRepository) {
    suspend operator fun invoke(expend: ExpendEntity) = repository.delete(expend)
}

class GetAllExpendsUseCase @Inject constructor(private val repository: ExpendRepository) {
    operator fun invoke() = repository.getAllExpends()
}

class GetExpendByIdUseCase @Inject constructor(private val repository: ExpendRepository) {
    suspend operator fun invoke(id: Int) = repository.getExpendById(id)
}

class GetExpendsByBudgetIdUseCase @Inject constructor(private val repository: ExpendRepository) {
    operator fun invoke(budgetId: Int) = repository.getExpendsByBudgetId(budgetId)
}

class ExpendUseCases @Inject constructor(
    val add: AddExpendUseCase,
    val update: UpdateExpendUseCase,
    val delete: DeleteExpendUseCase,
    val getAll: GetAllExpendsUseCase,
    val getById: GetExpendByIdUseCase,
    val getByBudgetId: GetExpendsByBudgetIdUseCase
) 