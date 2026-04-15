package com.proptit.mad.ui.main.auth.forgot

import android.view.View
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentForgotPasswordBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ForgotPasswordFragment : BaseFragmentNotRequireVM<FragmentForgotPasswordBinding>() {

    private val viewModel: ForgotPasswordViewModel by viewModels()

    override val layoutId: Int
        get() = R.layout.fragment_forgot_password

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnSubmit.setOnSingleClickListener {
                viewModel.sendResetLink(
                    email = etEmail.text?.toString().orEmpty(),
                    successMessageForSnackbar = getString(R.string.forgot_reset_success_snackbar),
                )
            }
        }
    }

    override fun setupData() {
        super.setupData()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding?.apply {
                        showHideLoading(state.isLoading)

                        when {
                            state.isLoading -> {
                                btnSubmit.text = getString(R.string.forgot_submit_sending)
                            }
                            state.cooldownSecondsRemaining > 0 -> {
                                btnSubmit.text = getString(
                                    R.string.forgot_cooldown_button,
                                    state.cooldownSecondsRemaining,
                                )
                            }
                            else -> {
                                btnSubmit.text = getString(R.string.forgot_submit)
                            }
                        }

                        val canSend = !state.isLoading && state.cooldownSecondsRemaining == 0
                        btnSubmit.isEnabled = canSend

                        tvSuccess.visibility =
                            if (state.showSuccessBanner) View.VISIBLE else View.GONE

                        when (state.userError) {
                            ForgotPasswordUserError.INVALID_EMAIL -> {
                                Snackbar.make(
                                    root,
                                    R.string.auth_error_invalid_email,
                                    Snackbar.LENGTH_SHORT,
                                ).show()
                                viewModel.acknowledgeUserError()
                            }
                            null -> Unit
                        }

                        val msg = state.transientMessage
                        if (msg != null) {
                            val length =
                                if (state.transientIsError) Snackbar.LENGTH_LONG else Snackbar.LENGTH_SHORT
                            Snackbar.make(root, msg, length).show()
                            viewModel.acknowledgeTransientMessage()
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ARG_EMAIL = "email"
    }
}
