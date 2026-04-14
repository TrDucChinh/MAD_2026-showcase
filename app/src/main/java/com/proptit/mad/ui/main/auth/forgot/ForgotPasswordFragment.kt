package com.proptit.mad.ui.main.auth.forgot

import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentForgotPasswordBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class ForgotPasswordFragment : BaseFragmentNotRequireVM<FragmentForgotPasswordBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_forgot_password

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnSubmit.setOnSingleClickListener {
                val email = etEmail.text?.toString().orEmpty().trim()
                if (email.isEmpty() || !email.contains("@")) {
                    Toast.makeText(requireContext(), R.string.auth_error_email, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                findNavController().navigate(
                    R.id.forgotPasswordOtpFragment,
                    bundleOf(ARG_EMAIL to email)
                )
            }
        }
    }

    companion object {
        const val ARG_EMAIL = "email"
    }
}
