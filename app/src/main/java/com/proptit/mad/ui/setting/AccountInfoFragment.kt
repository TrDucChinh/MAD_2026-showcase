package com.proptit.mad.ui.setting

import android.widget.Toast
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentAccountInfoBinding
import com.proptit.mad.ultis.bindFooterNavigation
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.syncFooterTabHighlight
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Thông tin tài khoản (Tài khoản của tôi): avatar, tên, email, SĐT, Cập nhật, Đổi mật khẩu.
 */
@AndroidEntryPoint
class AccountInfoFragment : BaseFragmentNotRequireVM<FragmentAccountInfoBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_account_info

    @Inject
    lateinit var auth: FirebaseAuth

    override fun onResume() {
        super.onResume()
        binding?.includeBottomFooter?.syncFooterTabHighlight(findNavController().currentDestination?.id)
    }

    override fun setupUI() {
        super.setupUI()
        val user = auth.currentUser
        if (user == null) {
            Toast.makeText(requireContext(), R.string.change_pwd_error_not_signed_in, Toast.LENGTH_LONG).show()
            findNavController().popBackStack()
            return
        }
        binding?.apply {
            val name = user?.displayName?.trim().orEmpty().ifEmpty { getString(R.string.account_display_name_hint) }
            val email = user?.email.orEmpty()
            val phone = user?.phoneNumber.orEmpty()

            tvDisplayName.text = name
            tvEmailHeader.text = email.ifEmpty { getString(R.string.account_email_hint) }
            etName.setText(user?.displayName.orEmpty())
            etEmail.setText(email)
            etPhone.setText(phone)
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            includeBottomFooter.bindFooterNavigation(findNavController())

            btnBack.setOnSingleClickListener { findNavController().popBackStack() }

            btnEditAvatar.setOnSingleClickListener {
                Toast.makeText(requireContext(), R.string.loading, Toast.LENGTH_SHORT).show()
            }

            btnUpdate.setOnSingleClickListener {
                val u = auth.currentUser
                if (u == null) {
                    Toast.makeText(requireContext(), R.string.change_pwd_error_not_signed_in, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                val newName = etName.text?.toString()?.trim().orEmpty()
                if (newName.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                showHideLoading(true)
                val request = UserProfileChangeRequest.Builder()
                    .setDisplayName(newName)
                    .build()
                u.updateProfile(request)
                    .addOnCompleteListener { task ->
                        showHideLoading(false)
                        if (task.isSuccessful) {
                            tvDisplayName.text = newName
                            Toast.makeText(requireContext(), R.string.account_update_success, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(
                                requireContext(),
                                task.exception?.message ?: getString(R.string.change_pwd_error_generic),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
            }

            rowChangePassword.setOnSingleClickListener {
                findNavController().navigate(R.id.settingsChangePasswordFragment)
            }
        }
    }
}
