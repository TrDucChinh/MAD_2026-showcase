package com.proptit.mad.ui.main.auth

import android.widget.Toast
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentLoginBinding
import com.proptit.mad.domain.repository.AuthRepository
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class LoginFragment : BaseFragmentNotRequireVM<FragmentLoginBinding>() {

    @Inject
    lateinit var basePrefers: BasePrefers

    @Inject
    lateinit var authFirestoreRepository: AuthRepository

    override val layoutId: Int
        get() = R.layout.fragment_login

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnLogin.setOnSingleClickListener {
                val identifier = etEmail.text?.toString().orEmpty().trim()
                val pass = etPassword.text?.toString().orEmpty()
                if (identifier.isEmpty() || pass.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                showHideLoading(true)
                val isEmail = identifier.contains("@")
                if (isEmail) {
                    authFirestoreRepository.loginUser(
                        email = identifier,
                        password = pass,
                        onSuccess = {
                            showHideLoading(false)
                            Toast.makeText(requireContext(), R.string.auth_login_success, Toast.LENGTH_SHORT).show()
                            goToHome()
                        },
                        onError = { message ->
                            showHideLoading(false)
                            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                        },
                    )
                } else {
                    authFirestoreRepository.loginWithUsername(
                        username = identifier,
                        password = pass,
                        onSuccess = {
                            showHideLoading(false)
                            Toast.makeText(requireContext(), R.string.auth_login_success, Toast.LENGTH_SHORT).show()
                            goToHome()
                        },
                        onError = { message ->
                            showHideLoading(false)
                            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                        },
                    )
                }
            }
            tvRegisterLink.setOnSingleClickListener {
                findNavController().navigate(
                    R.id.registerFragment,
                    null,
                    NavOptions.Builder()
                        .setPopUpTo(R.id.loginFragment, true)
                        .build()
                )
            }
            tvForgotPassword.setOnSingleClickListener {
                findNavController().navigate(R.id.forgotPasswordFragment)
            }
        }
    }

    private fun goToHome() {
        basePrefers.doneWelcome = true
        findNavController().navigate(
            R.id.homeFragment,
            null,
            NavOptions.Builder()
                .setPopUpTo(R.id.welcomeFragment, true)
                .build()
        )
    }
}
