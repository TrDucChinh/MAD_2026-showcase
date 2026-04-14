package com.proptit.mad.ui.splash


import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.ultis.playAnimation
import com.proptit.mad.ultis.randomAnimIn
import com.proptit.mad.ultis.safeNavigate
import com.proptit.mad.R
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentSplashBinding

import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SplashFragment : BaseFragmentNotRequireVM<FragmentSplashBinding>() {

    @Inject
    lateinit var basePrefers: BasePrefers

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    override val layoutId: Int
        get() = R.layout.fragment_splash

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            imgLogo.playAnimation(randomAnimIn(), duration = 3000L, loop = true)
            root.postDelayed({
                if (firebaseAuth.currentUser != null) {
                    basePrefers.doneWelcome = true
                    findNavController().navigate(
                        R.id.homeFragment,
                        null,
                        NavOptions.Builder()
                            .setPopUpTo(R.id.splashFragment, true)
                            .build(),
                    )
                } else {
                    safeNavigate(SplashFragmentDirections.actionSplashFragmentToWelcomeFragment())
                }
            }, 1800L)
        }
    }

}
