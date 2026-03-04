package com.proptit.baseapp.ui.main.home
import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController

import com.proptit.baseapp.R
import com.proptit.baseapp.common.fragment.BaseFragment
import com.proptit.baseapp.core.mediaplayer.MediaPlayerHelper
import com.proptit.baseapp.databinding.FragmentHomeBinding
import com.proptit.baseapp.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding, HomeViewModel>() {

    @Inject
    lateinit var mediaPlayerHelper: MediaPlayerHelper

    override val layoutId: Int
        get() = R.layout.fragment_home
    override val viewModel: HomeViewModel by viewModels()

    companion object {
        fun newInstance(): HomeFragment {
            val args = Bundle()
            val fragment = HomeFragment()
            fragment.arguments = args
            return fragment
        }

        var isShowDialogForceUpdate: Boolean? = true
    }

    override fun setupUI() {
        super.setupUI()

    }

    override fun setupData() {
        super.setupData()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            buttonSetting.setOnSingleClickListener {
                findNavController().navigate(R.id.settingFragment)
            }
            btnExpend.setOnSingleClickListener {
                findNavController().navigate(R.id.expendFragment)
            }
        }
    }
}
