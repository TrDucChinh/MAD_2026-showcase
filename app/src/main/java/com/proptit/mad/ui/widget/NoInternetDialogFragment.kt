package com.proptit.mad.ui.widget

import android.os.Bundle
import com.proptit.mad.ultis.openPickWifiSetting

import com.proptit.mad.R
import com.proptit.mad.common.dialog.BaseFullScreenDialogFragment
import com.proptit.mad.databinding.FragmentNoInternetBinding
import com.proptit.mad.ultis.setOnSingleClickListener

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
