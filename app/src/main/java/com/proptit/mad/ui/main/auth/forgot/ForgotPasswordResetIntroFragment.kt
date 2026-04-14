package com.proptit.mad.ui.main.auth.forgot

import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentForgotPasswordResetIntroBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class ForgotPasswordResetIntroFragment : BaseFragmentNotRequireVM<FragmentForgotPasswordResetIntroBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_forgot_password_reset_intro

    private val email: String
        get() = arguments?.getString(ForgotPasswordFragment.ARG_EMAIL).orEmpty()

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnConfirm.setOnSingleClickListener {
                findNavController().navigate(
                    R.id.forgotPasswordNewFragment,
                    bundleOf(ForgotPasswordFragment.ARG_EMAIL to email)
                )
            }
        }
    }
}
