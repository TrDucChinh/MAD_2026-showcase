package com.proptit.mad.ui.auth.changepassword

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
import com.proptit.mad.data.firebase.PasswordChangeRepository
import com.proptit.mad.databinding.FragmentChangePasswordOtpBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ChangePasswordOtpFragment : BaseFragmentNotRequireVM<FragmentChangePasswordOtpBinding>() {

    @Inject
    lateinit var passwordChangeRepository: PasswordChangeRepository

    override val layoutId: Int
        get() = R.layout.fragment_change_password_otp

    private val email: String
        get() = arguments?.getString(ChangePasswordStartFragment.ARG_EMAIL).orEmpty()

    private lateinit var otpViews: List<EditText>

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            tvBody.text = getString(R.string.change_pwd_otp_body, email)
            otpViews = listOf(otp1, otp2, otp3, otp4, otp5, otp6)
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
                    } else {
                        false
                    }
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
                if (email.isEmpty()) return@setOnSingleClickListener
                showHideLoading(true)
                passwordChangeRepository.sendOtpToEmail(
                    onSuccess = {
                        showHideLoading(false)
                        Toast.makeText(requireContext(), R.string.change_pwd_otp_sent, Toast.LENGTH_SHORT).show()
                    },
                    onError = { msg ->
                        showHideLoading(false)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    },
                    onDevOtp = { otp ->
                        if (com.proptit.mad.BuildConfig.DEBUG) {
                            Toast.makeText(
                                requireContext(),
                                getString(R.string.change_pwd_dev_otp_hint, otp),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    },
                )
            }
            btnVerify.setOnSingleClickListener {
                val code = otpViews.joinToString("") { it.text?.toString().orEmpty() }
                if (code.length != 6) {
                    Toast.makeText(requireContext(), R.string.change_pwd_error_otp_length, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                showHideLoading(true)
                passwordChangeRepository.verifyOtp(
                    email = email,
                    code = code,
                    onSuccess = {
                        showHideLoading(false)
                        findNavController().navigate(
                            R.id.changePasswordNewFragment,
                            bundleOf(ChangePasswordStartFragment.ARG_EMAIL to email),
                        )
                    },
                    onError = { msg ->
                        showHideLoading(false)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    },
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
