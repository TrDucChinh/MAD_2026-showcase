package com.proptit.mad.ui.setting

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentSettingBinding

import com.proptit.mad.ultis.Constants
import com.proptit.mad.ultis.getAppVerInfo
import com.proptit.mad.ultis.openShare
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.showInAppReview
import com.proptit.mad.ultis.signOutAndNavigateToLogin
import com.proptit.mad.ultis.visible


class SettingFragment : BaseFragmentNotRequireVM<FragmentSettingBinding>() {
    override val layoutId: Int
        get() = R.layout.fragment_setting

    companion object {
        fun newInstance(): SettingFragment {
            val args = Bundle()
            val fragment = SettingFragment()
            fragment.arguments = args
            return fragment
        }
    }

    @SuppressLint("SetTextI18n")
    override fun setupUI() {
        super.setupUI()
        binding?.tvVersion?.text = getAppVerInfo(context)
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnChangePassword.setOnSingleClickListener {
                findNavController().navigate(R.id.changePasswordStartFragment)
            }
            btnLogout.setOnSingleClickListener {
                AlertDialog.Builder(requireContext())
                    .setMessage(R.string.auth_logout_confirm_message)
                    .setPositiveButton(R.string.auth_logout) { _, _ -> signOutAndNavigateToLogin() }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
            btnLanguage.setOnSingleClickListener {
                findNavController().navigate(R.id.languageFragment)
            }
            btnRate.setOnSingleClickListener {
                activity.showInAppReview()
            }

            btnShare.setOnSingleClickListener {
                activity.openShare()
            }
            btnPolicy.setOnSingleClickListener {
                openWebView(Constants.PRIVACY_POLICY_LINK)
            }
            btnTerm.setOnSingleClickListener {
                openWebView(Constants.TERMS_OF_USE_LINK)
            }
            var count = 0
            btnMediation.setOnSingleClickListener {
                textviewDebugAd.visible()
            }
        }
    }


    private fun openWebView(url: String) {
        try {
            var webpage = Uri.parse(url)
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                webpage = Uri.parse("http://$url")
            }
            val intent = Intent(Intent.ACTION_VIEW, webpage)
            activity?.let {
                if (intent.resolveActivity(it.packageManager) != null) {
                    startActivity(intent)
                }
            }
        } catch (e: Exception) {
            //User does not have browser
            e.printStackTrace()
        }
    }
}