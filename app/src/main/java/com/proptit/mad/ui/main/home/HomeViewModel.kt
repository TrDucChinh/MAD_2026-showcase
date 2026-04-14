package com.proptit.mad.ui.main.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.common.BaseViewModel
import com.proptit.mad.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val walletRepository: WalletRepository,
) : BaseViewModel() {

    private val _totalIncome = MutableLiveData(0.0)
    val totalIncome: LiveData<Double> = _totalIncome

    private val _totalSpending = MutableLiveData(0.0)
    val totalSpending: LiveData<Double> = _totalSpending

    private val _monthlySpending = MutableLiveData(0.0)
    val monthlySpending: LiveData<Double> = _monthlySpending

    init {
        loadWalletSummary()
    }

    fun loadWalletSummary() {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            showLoading()
            try {
                val wallet = walletRepository.getWalletByUserId(uid) ?: return@launch

                _totalSpending.value = wallet.totalSpending

                val now = Calendar.getInstance()
                val month = now.get(Calendar.MONTH) + 1
                val year = now.get(Calendar.YEAR)

                val income = walletRepository.getTotalIncome(wallet.id)
                val monthly = walletRepository.getMonthlySpending(wallet.id, month, year)

                _totalIncome.value = income
                _monthlySpending.value = monthly
            } finally {
                hideLoading()
            }
        }
    }
}
