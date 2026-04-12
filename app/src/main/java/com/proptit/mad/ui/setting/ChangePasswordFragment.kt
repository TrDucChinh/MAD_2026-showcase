package com.proptit.mad.ui.setting

import android.view.LayoutInflater
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.data.firebase.PasswordChangeRepository
import com.proptit.mad.databinding.DialogPasswordUpdatedBinding
import com.proptit.mad.databinding.FragmentChangePasswordSettingsBinding
import com.proptit.mad.ultis.bindFooterNavigation
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.syncFooterTabHighlight
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Đổi mật khẩu từ flow Cài đặt (3 ô + CẬP NHẬT), không dùng OTP.
 */
@AndroidEntryPoint
class ChangePasswordFragment : BaseFragmentNotRequireVM<FragmentChangePasswordSettingsBinding>() {

    @Inject
    lateinit var passwordChangeRepository: PasswordChangeRepository

    override val layoutId: Int
        get() = R.layout.fragment_change_password_settings

    override fun onResume() {
        super.onResume()
        binding?.includeBottomFooter?.syncFooterTabHighlight(findNavController().currentDestination?.id)
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            includeBottomFooter.bindFooterNavigation(findNavController())

            btnBack.setOnSingleClickListener { findNavController().popBackStack() }

            btnSubmit.setOnSingleClickListener {
                val old = etOldPassword.text?.toString().orEmpty()
                val newPass = etNewPassword.text?.toString().orEmpty()
                val confirm = etConfirmPassword.text?.toString().orEmpty()
                if (old.isEmpty() || newPass.isEmpty() || confirm.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                if (newPass != confirm) {
                    Toast.makeText(requireContext(), R.string.auth_error_password_match, Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                showHideLoading(true)
                passwordChangeRepository.updatePasswordWithCurrentPassword(
                    currentPassword = old,
                    newPassword = newPass,
                    onSuccess = {
                        showHideLoading(false)
                        showPasswordUpdatedDialog()
                    },
                    onError = { msg ->
                        showHideLoading(false)
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
                    },
                )
            }
        }
    }

    /** Dialog bo góc theo mẫu: icon check + thông báo + OK. */
    private fun showPasswordUpdatedDialog() {
        val ctx = requireContext()
        val dialogBinding = DialogPasswordUpdatedBinding.inflate(LayoutInflater.from(ctx))
        val dialog = AlertDialog.Builder(ctx)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create()
        dialogBinding.btnOk.setOnSingleClickListener {
            dialog.dismiss()
            findNavController().popBackStack(R.id.accountInfoFragment, false)
        }
        dialog.show()
    }
}
