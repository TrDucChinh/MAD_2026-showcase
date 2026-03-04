package com.proptit.baseapp.ui.splash


import com.proptit.baseapp.ui.widget.ProgressBarAnimation
import com.proptit.baseapp.ultis.getAppVerInfo
import com.proptit.baseapp.ultis.playAnimation
import com.proptit.baseapp.ultis.randomAnimIn
import com.proptit.baseapp.R
import com.proptit.baseapp.common.fragment.BaseFragmentNotRequireVM
import com.proptit.baseapp.databinding.FragmentSplashBinding

import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SplashFragment : BaseFragmentNotRequireVM<FragmentSplashBinding>() {


    override val layoutId: Int
        get() = R.layout.fragment_splash

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            val anim = ProgressBarAnimation(
                progressBar,
                1f,
                100f
            )
            anim.duration = 4000L
            progressBar.startAnimation(anim)
            tvVersion.text = getAppVerInfo(context)
            imgLogo.playAnimation(randomAnimIn(), duration = 3000L, loop = true)
        }
    }

}
