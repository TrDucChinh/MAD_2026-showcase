package com.proptit.mad.ui.main.auth.forgot

import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentForgotPasswordOtpBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class ForgotPasswordOtpFragment : BaseFragmentNotRequireVM<FragmentForgotPasswordOtpBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_forgot_password_otp

    private val email: String
        get() = arguments?.getString(ForgotPasswordFragment.ARG_EMAIL).orEmpty()

    private lateinit var otpViews: List<EditText>

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            tvBody.text = getString(R.string.forgot_otp_body, email)
            otpViews = listOf(otp1, otp2, otp3, otp4, otp5)
            otpViews.forEachIndexed { index, edit ->
                edit.addTextChangedListener(OtpWatcher(index))
                edit.setOnKeyListener { _, keyCode, event ->
                    if (keyCode == KeyEvent.KEYCODE_DEL && event.action == KeyEvent.ACTION_DOWN) {
                        if (edit.text.isNullOrEmpty() && index > 0) {
                            otpViews[index - 1].apply {
                                requestFocus()
                                setText("")
                            }
                            return@setOnKeyListener true
                        }
                    }
                    false
                }
                edit.setOnEditorActionListener { _, actionId, _ ->
                    if (actionId == EditorInfo.IME_ACTION_NEXT && index < otpViews.lastIndex) {
                        otpViews[index + 1].requestFocus()
                        true
                    } else false
                }
            }
            otp1.requestFocus()
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            tvResend.setOnSingleClickListener {
                Toast.makeText(requireContext(), R.string.forgot_otp_resent_toast, Toast.LENGTH_SHORT).show()
            }
            btnVerify.setOnSingleClickListener {
                val code = otpViews.joinToString("") { it.text?.toString().orEmpty() }
                if (code.length != 5) {
                    Toast.makeText(requireContext(), R.string.forgot_error_otp, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                findNavController().navigate(
                    R.id.forgotPasswordResetIntroFragment,
                    bundleOf(ForgotPasswordFragment.ARG_EMAIL to email)
                )
            }
        }
    }

    private inner class OtpWatcher(private val index: Int) : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            val text = s?.toString().orEmpty()
            if (text.length == 1 && index < otpViews.lastIndex) {
                otpViews[index + 1].requestFocus()
            }
        }
    }
}
