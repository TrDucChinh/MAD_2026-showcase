package com.proptit.mad.ui.main.auth.forgot

import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentForgotPasswordDoneBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class ForgotPasswordDoneFragment : BaseFragmentNotRequireVM<FragmentForgotPasswordDoneBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_forgot_password_done

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { goToLogin() }
            btnBackLogin.setOnSingleClickListener { goToLogin() }
        }
    }

    private fun goToLogin() {
        val nav = findNavController()
        if (!nav.popBackStack(R.id.loginFragment, false)) {
            nav.navigate(R.id.loginFragment)
        }
    }
}
