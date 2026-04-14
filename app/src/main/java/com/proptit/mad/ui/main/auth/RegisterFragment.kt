package com.proptit.mad.ui.main.auth

import android.widget.Toast
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.data.firebase.AuthFirestoreRepository
import com.proptit.mad.databinding.FragmentRegisterBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class RegisterFragment : BaseFragmentNotRequireVM<FragmentRegisterBinding>() {

    @Inject
    lateinit var authFirestoreRepository: AuthFirestoreRepository

    override val layoutId: Int
        get() = R.layout.fragment_register

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnRegister.setOnSingleClickListener {
                if (!validate()) return@setOnSingleClickListener

                // Lấy dữ liệu từ EditText (DataBinding: binding.etEmail, …)
                val email = etEmail.text?.toString().orEmpty().trim()
                val fullName = etUsername.text?.toString().orEmpty().trim()
                val password = etPassword.text?.toString().orEmpty()

                showHideLoading(true)
                authFirestoreRepository.registerUser(
                    email = email,
                    password = password,
                    fullName = fullName,
                    onSuccess = {
                        showHideLoading(false)
                        Toast.makeText(requireContext(), R.string.auth_register_success, Toast.LENGTH_SHORT).show()
                        findNavController().navigate(R.id.registerSuccessFragment)
                    },
                    onError = { message ->
                        showHideLoading(false)
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                    },
                )
            }
            tvLoginLink.setOnSingleClickListener {
                findNavController().navigate(
                    R.id.loginFragment,
                    null,
                    NavOptions.Builder()
                        .setPopUpTo(R.id.registerFragment, true)
                        .build()
                )
            }
        }
    }

    private fun validate(): Boolean {
        val email = binding?.etEmail?.text?.toString().orEmpty().trim()
        val fullName = binding?.etUsername?.text?.toString().orEmpty().trim()
        val pass = binding?.etPassword?.text?.toString().orEmpty()
        val confirm = binding?.etConfirmPassword?.text?.toString().orEmpty()
        // Validate cơ bản: email / họ tên / mật khẩu không được rỗng
        if (email.isEmpty()) {
            toast(R.string.auth_error_fill_all)
            return false
        }
        if (fullName.isEmpty()) {
            toast(R.string.auth_error_full_name_empty)
            return false
        }
        if (pass.isEmpty() || confirm.isEmpty()) {
            toast(R.string.auth_error_fill_all)
            return false
        }
        if (!email.contains("@")) {
            toast(R.string.auth_error_email)
            return false
        }
        if (pass.length < 6) {
            toast(R.string.auth_error_password_short)
            return false
        }
        if (pass != confirm) {
            toast(R.string.auth_error_password_match)
            return false
        }
        return true
    }

    private fun toast(msg: Int) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}
