package com.proptit.baseapp.common.activity

import android.os.Bundle
import androidx.databinding.ViewDataBinding
import com.proptit.baseapp.common.BaseViewModel


abstract class BaseActivity<BD : ViewDataBinding, VM : BaseViewModel> :
    BaseActivityNotRequireVM<BD>() {

    private lateinit var viewModel: VM
    abstract fun getVM(): VM

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = getVM()
    }

    override fun setupData() {
        super.setupData()
        getVM().isLoading.observe(this) {
            if (it) {
                showLoading()
            } else {
                hiddenLoading()
            }
        }
    }

}