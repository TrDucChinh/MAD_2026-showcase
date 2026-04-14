package com.proptit.mad.ui.setting

import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.R
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentSettingBinding
import com.proptit.mad.domain.model.AppTheme
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.signOutAndNavigateToLogin
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class SettingFragment : BaseFragmentNotRequireVM<FragmentSettingBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_setting

    private val prefs: BasePrefers
        get() = BasePrefers.getPrefsInstance()

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    private val viewModel: SettingViewModel by viewModels()

    /** Tránh gọi Firebase khi đang gán switch từ ViewModel. */
    private var suppressSwitchCallbacks = false

    companion object {
        fun newInstance(): SettingFragment {
            val fragment = SettingFragment()
            fragment.arguments = android.os.Bundle()
            return fragment
        }

        private const val LOCALE_VI = "vi"
        private const val LOCALE_EN = "en"
    }

    override fun setupUI() {
        super.setupUI()
        // Trước khi Firestore trả về: theme & thông báo theo bộ nhớ cục bộ (offline / lần mở app trước).
        binding?.apply {
            switchNotifications.isChecked = prefs.is_notification_scheduled
            switchDarkMode.isChecked = prefs.settingsDarkMode
        }
        bindViewModel()
        viewModel.loadSettings()
    }

    private fun bindViewModel() {
        viewModel.state.observe(viewLifecycleOwner) { st ->
            binding?.loadingOverlay?.visibility =
                if (st.loading) android.view.View.VISIBLE else android.view.View.GONE
            st.settings?.let { applySettingsToSwitches(it) }
        }
        viewModel.successEvent.observe(viewLifecycleOwner) { ev ->
            if (ev == SettingViewModel.SUCCESS_SAVED) {
                Toast.makeText(
                    requireContext(),
                    R.string.settings_saved_firestore,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        viewModel.errorEvent.observe(viewLifecycleOwner) { msg ->
            val text = when (msg) {
                SettingViewModel.ERROR_NOT_SIGNED_IN ->
                    getString(R.string.auth_error_generic)

                SettingViewModel.ERROR_LOAD ->
                    getString(R.string.settings_error_load)

                SettingViewModel.ERROR_SAVE ->
                    getString(R.string.settings_error_save)

                else -> msg
            }
            Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
        }
    }

    private fun applySettingsToSwitches(settings: com.proptit.mad.domain.model.UserAppSettings) {
        binding?.apply {
            suppressSwitchCallbacks = true
            switchAutoCategory.isChecked = settings.isAutoCategory
            switchDarkMode.isChecked = settings.theme == AppTheme.DARK
            suppressSwitchCallbacks = false
            // Thông báo local (không Firestore) — giữ hành vi cũ
            switchNotifications.isChecked = prefs.is_notification_scheduled
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener {
                findNavController().popBackStack()
            }

            rowMyAccount.setOnSingleClickListener {
                findNavController().navigate(R.id.accountInfoFragment)
            }

            switchNotifications.setOnCheckedChangeListener { _, isChecked ->
                if (suppressSwitchCallbacks) return@setOnCheckedChangeListener
                prefs.is_notification_scheduled = isChecked
            }

            switchAutoCategory.setOnCheckedChangeListener { _, isChecked ->
                if (suppressSwitchCallbacks) return@setOnCheckedChangeListener
                viewModel.onAutoCategoryToggled(isChecked)
            }

            switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
                if (suppressSwitchCallbacks) return@setOnCheckedChangeListener
                // Áp dụng cục bộ ngay để UX mượt; nếu lưu Firestore lỗi ViewModel revert + applier
                prefs.settingsDarkMode = isChecked
                AppCompatDelegate.setDefaultNightMode(
                    if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO,
                )
                viewModel.onDarkModeToggled(isChecked)
            }

            rowLanguage.setOnSingleClickListener {
                showLanguageDialog()
            }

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
