package com.proptit.baseapp.ui.setting

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.navigation.fragment.findNavController
import com.proptit.baseapp.R
import com.proptit.baseapp.common.fragment.BaseFragmentNotRequireVM
import com.proptit.baseapp.databinding.FragmentSettingBinding

import com.proptit.baseapp.ultis.Constants
import com.proptit.baseapp.ultis.getAppVerInfo
import com.proptit.baseapp.ultis.openShare
import com.proptit.baseapp.ultis.setOnSingleClickListener
import com.proptit.baseapp.ultis.showInAppReview
import com.proptit.baseapp.ultis.visible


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