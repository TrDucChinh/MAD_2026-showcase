package com.proptit.mad.ui.setting

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.R
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentSettingBinding
import com.proptit.mad.ultis.bindFooterNavigation
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.syncFooterTabHighlight
import com.proptit.mad.ultis.signOutAndNavigateToLogin
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import timber.log.Timber

@AndroidEntryPoint
class SettingFragment : BaseFragmentNotRequireVM<FragmentSettingBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_setting

    private val prefs: BasePrefers
        get() = BasePrefers.getPrefsInstance()

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    companion object {
        fun newInstance(): SettingFragment {
            val args = Bundle()
            val fragment = SettingFragment()
            fragment.arguments = args
            return fragment
        }

        private const val LOCALE_VI = "vi"
        private const val LOCALE_EN = "en"
    }

    override fun onResume() {
        super.onResume()
        // Khi quay lại từ màn con (không gọi lại setupListener), vẫn giữ highlight tab Settings
        binding?.includeBottomFooter?.syncFooterTabHighlight(findNavController().currentDestination?.id)
    }

    override fun setupUI() {
        super.setupUI()
        // Đồng bộ switch với SharedPreferences (gỡ listener tạm để tránh callback khi gán checked)
        binding?.switchNotifications?.setOnCheckedChangeListener(null)
        binding?.switchDarkMode?.setOnCheckedChangeListener(null)
        binding?.switchNotifications?.isChecked = prefs.is_notification_scheduled
        binding?.switchDarkMode?.isChecked = prefs.settingsDarkMode
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            // Giữ bottom bar + điều hướng tab giống Home / Nhập chi tiêu
            includeBottomFooter.bindFooterNavigation(findNavController())

            btnBack.setOnSingleClickListener {
                findNavController().popBackStack()
            }

            // 1. Tài khoản → thông tin tài khoản
            rowMyAccount.setOnSingleClickListener {
                findNavController().navigate(R.id.accountInfoFragment)
            }

            // 2. Thông báo
            switchNotifications.setOnCheckedChangeListener { _, isChecked ->
                prefs.is_notification_scheduled = isChecked
            }

            // 3. Chế độ tối
            switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
                prefs.settingsDarkMode = isChecked
                AppCompatDelegate.setDefaultNightMode(
                    if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO,
                )
            }

            // 4. Ngôn ngữ (chỉ lưu prefs + toast theo yêu cầu)
            rowLanguage.setOnSingleClickListener {
                showLanguageDialog()
            }

            // 5. Đăng xuất
            rowLogout.setOnSingleClickListener {
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.auth_logout_confirm_message)
                    .setPositiveButton(R.string.auth_logout) { _, _ ->
                        Timber.tag("Settings").i("User confirmed logout from settings")
                        signOutAndNavigateToLogin(firebaseAuth)
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        }
    }

    private fun showLanguageDialog() {
        val labels = arrayOf(
            getString(R.string.setting_lang_display_vi),
            getString(R.string.setting_lang_display_en),
        )
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.setting_language_dialog_title)
            .setItems(labels) { _, which ->
                val code = if (which == 0) LOCALE_VI else LOCALE_EN
                prefs.locale = code
                val label = labels[which]
                Toast.makeText(
                    requireContext(),
                    getString(R.string.setting_language_saved, label),
                    Toast.LENGTH_SHORT,
                ).show()
                Timber.tag("Settings").i("Language preference saved: %s", code)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
