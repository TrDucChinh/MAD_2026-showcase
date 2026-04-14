package com.proptit.mad.ui.auth.changepassword

import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.BuildConfig
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentChangePasswordStartBinding
import com.proptit.mad.domain.repository.PasswordRepository
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ChangePasswordStartFragment : BaseFragmentNotRequireVM<FragmentChangePasswordStartBinding>() {

    @Inject
    lateinit var passwordChangeRepository: PasswordRepository

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    override val layoutId: Int
        get() = R.layout.fragment_change_password_start

    override fun setupUI() {
        super.setupUI()
        val email = firebaseAuth.currentUser?.email.orEmpty()
        binding?.tvEmail?.text = email
        if (email.isEmpty()) {
            Toast.makeText(requireContext(), R.string.change_pwd_error_not_signed_in, Toast.LENGTH_LONG).show()
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnSendOtp.setOnSingleClickListener {
                val email = firebaseAuth.currentUser?.email?.trim().orEmpty()
                if (email.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.change_pwd_error_not_signed_in, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                showHideLoading(true)
                passwordChangeRepository.sendOtpToEmail(
                    onSuccess = {
                        showHideLoading(false)
                        Toast.makeText(requireContext(), R.string.change_pwd_otp_sent, Toast.LENGTH_LONG).show()
                        findNavController().navigate(
                            R.id.changePasswordOtpFragment,
                            bundleOf(ARG_EMAIL to email),
                        )
                    },
                    onError = { msg ->
                        showHideLoading(false)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    },
                    onDevOtp = { otp ->
                        if (BuildConfig.DEBUG) {
                            Toast.makeText(
                                requireContext(),
                                getString(R.string.change_pwd_dev_otp_hint, otp),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    },
                )
            }
        }
    }

    companion object {
        const val ARG_EMAIL = "email"
    }
}
