package com.proptit.mad.ui.main.auth

import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentRegisterSuccessBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class RegisterSuccessFragment : BaseFragmentNotRequireVM<FragmentRegisterSuccessBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_register_success

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener {
                findNavController().popBackStack()
            }
            btnBackToLogin.setOnSingleClickListener {
                goToLogin()
            }
        }
    }

    private fun goToLogin() {
        findNavController().navigate(
            R.id.loginFragment,
            null,
            NavOptions.Builder()
                .setPopUpTo(R.id.registerFragment, true)
                .build()
        )
    }
}
