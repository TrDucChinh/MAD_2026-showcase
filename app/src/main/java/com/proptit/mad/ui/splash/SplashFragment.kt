package com.proptit.mad.ui.splash


import com.proptit.mad.ui.widget.ProgressBarAnimation
import com.proptit.mad.ultis.getAppVerInfo
import com.proptit.mad.ultis.playAnimation
import com.proptit.mad.ultis.randomAnimIn
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentSplashBinding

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
