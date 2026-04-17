package com.proptit.mad.ui.main.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.common.BaseViewModel
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.domain.repository.CategoryRepository
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val categoryRepository: CategoryRepository,
    private val walletRepository: WalletRepository,
    private val receiptRepository: ReceiptDataRepository,
) : BaseViewModel() {
    private var observeJob: Job? = null

    private val _totalIncome = MutableLiveData(0.0)
    val totalIncome: LiveData<Double> = _totalIncome

    private val _totalSpending = MutableLiveData(0.0)
    val totalSpending: LiveData<Double> = _totalSpending

    private val _monthlySpending = MutableLiveData(0.0)
    val monthlySpending: LiveData<Double> = _monthlySpending

    private val _recentTransactions = MutableLiveData<List<RecentTransaction>>(emptyList())
    val recentTransactions: LiveData<List<RecentTransaction>> = _recentTransactions

    private val _categories = MutableLiveData<List<AppCategory>>(emptyList())
    val categories: LiveData<List<AppCategory>> = _categories

    private val _deleteResult = MutableLiveData<Result<Unit>?>(null)
    val deleteResult: LiveData<Result<Unit>?> = _deleteResult

    init {
        observeWalletSummary()
        loadCategories()
    }

    fun loadWalletSummary() {
        observeWalletSummary()
    }

    private fun observeWalletSummary() {
        val uid = auth.currentUser?.uid ?: return
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            walletRepository.observeHomeWalletSnapshot(uid, limit = 10).collectLatest { snapshot ->
                _totalIncome.value = snapshot.totalIncome
                _totalSpending.value = snapshot.totalSpending
                _monthlySpending.value = snapshot.monthlySpending
                _recentTransactions.value = snapshot.recentTransactions
            }
        }
    }

    private fun loadCategories() {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            _categories.value = categoryRepository.getCategoriesForUser(uid)
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            runCatching {
                receiptRepository.deleteTransaction(transactionId)
            }.onSuccess {
                _deleteResult.value = Result.success(Unit)
            }.onFailure { throwable ->
                _deleteResult.value = Result.failure(throwable)
            }
        }
    }

    fun clearDeleteResult() {
        _deleteResult.value = null
    }
}
