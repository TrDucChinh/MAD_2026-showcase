package com.proptit.baseapp.ui.widget

import android.os.Bundle
import com.proptit.baseapp.ultis.openPickWifiSetting

import com.proptit.baseapp.R
import com.proptit.baseapp.common.dialog.BaseFullScreenDialogFragment
import com.proptit.baseapp.databinding.FragmentNoInternetBinding
import com.proptit.baseapp.ultis.setOnSingleClickListener

class NoInternetDialogFragment : BaseFullScreenDialogFragment<FragmentNoInternetBinding>() {
    companion object {
        fun newInstance(): NoInternetDialogFragment {
            val args = Bundle()
            val fragment = NoInternetDialogFragment()
            fragment.arguments = args
            return fragment
        }
    }

    override val layoutId: Int
        get() = R.layout.fragment_no_internet

    override fun setupListener() {
        super.setupListener()
        binding.btnConnect.setOnSingleClickListener {
            activity.openPickWifiSetting()
        }
    }
}
