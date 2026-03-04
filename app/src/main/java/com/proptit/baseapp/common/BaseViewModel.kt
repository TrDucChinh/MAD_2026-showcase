package com.proptit.baseapp.common

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart

abstract class BaseViewModel : ViewModel() {
    private var _toastMessage = MutableLiveData<String>()
    val toastMessage: LiveData<String> = _toastMessage
    private var _isLoading = MutableLiveData<Boolean>()
    var isLoading: LiveData<Boolean> = _isLoading

    fun showLoading() {
        _isLoading.value = true
    }

    fun hideLoading() {
        _isLoading.value = false
    }
    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun <T> Flow<T>.handleLoading(): Flow<T> {
        return this.onStart {
            showLoading()
        }.onCompletion {
            hideLoading()
            it?.let {
                showToast(it.message.toString())
            }
        }
    }
}