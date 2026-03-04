package com.proptit.mad.ui.splash


import com.proptit.mad.ultis.playAnimation
import com.proptit.mad.ultis.randomAnimIn
import com.proptit.mad.ultis.safeNavigate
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
            imgLogo.playAnimation(randomAnimIn(), duration = 3000L, loop = true)
            root.postDelayed({
                safeNavigate(SplashFragmentDirections.actionSplashFragmentToOnboardFragment())
            }, 1800L)
        }
    }

}
