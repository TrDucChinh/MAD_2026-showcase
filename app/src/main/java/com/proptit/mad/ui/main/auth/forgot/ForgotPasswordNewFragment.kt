package com.proptit.mad.ui.main.auth.forgot

import android.widget.Toast
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentForgotPasswordNewBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class ForgotPasswordNewFragment : BaseFragmentNotRequireVM<FragmentForgotPasswordNewBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_forgot_password_new

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnUpdate.setOnSingleClickListener {
                val pass = etPassword.text?.toString().orEmpty()
                val confirm = etConfirmPassword.text?.toString().orEmpty()
                if (pass.length < 6) {
                    Toast.makeText(requireContext(), R.string.auth_error_password_short, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                if (pass != confirm) {
                    Toast.makeText(requireContext(), R.string.auth_error_password_match, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                findNavController().navigate(R.id.forgotPasswordDoneFragment)
            }
        }
    }
}
