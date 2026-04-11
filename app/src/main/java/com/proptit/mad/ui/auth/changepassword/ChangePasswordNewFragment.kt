package com.proptit.mad.ui.auth.changepassword

import android.widget.Toast
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.data.firebase.PasswordChangeRepository
import com.proptit.mad.databinding.FragmentChangePasswordNewBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ChangePasswordNewFragment : BaseFragmentNotRequireVM<FragmentChangePasswordNewBinding>() {

    @Inject
    lateinit var passwordChangeRepository: PasswordChangeRepository

    override val layoutId: Int
        get() = R.layout.fragment_change_password_new

    private val email: String
        get() = arguments?.getString(ChangePasswordStartFragment.ARG_EMAIL).orEmpty()

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnSubmit.setOnSingleClickListener {
                val current = etCurrentPassword.text?.toString().orEmpty()
                val newPass = etNewPassword.text?.toString().orEmpty()
                val confirm = etConfirmPassword.text?.toString().orEmpty()
                if (current.isEmpty() || newPass.isEmpty() || confirm.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                if (newPass != confirm) {
                    Toast.makeText(requireContext(), R.string.auth_error_password_match, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                if (email.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.change_pwd_error_not_signed_in, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                showHideLoading(true)
                passwordChangeRepository.changePasswordAfterOtpVerified(
                    email = email,
                    currentPassword = current,
                    newPassword = newPass,
                    onSuccess = {
                        showHideLoading(false)
                        Toast.makeText(requireContext(), R.string.change_pwd_success, Toast.LENGTH_SHORT).show()
                        findNavController().popBackStack(R.id.settingFragment, false)
                    },
                    onError = { msg ->
                        showHideLoading(false)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    },
                )
            }
        }
    }
}
