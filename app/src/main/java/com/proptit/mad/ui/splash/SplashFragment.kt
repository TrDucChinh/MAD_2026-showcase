package com.proptit.mad.ui.splash

import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.R
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentSplashBinding
import com.proptit.mad.ultis.playAnimation
import com.proptit.mad.ultis.randomAnimIn
import com.proptit.mad.ultis.safeNavigate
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
            root.postDelayed({ navigate() }, 1800L)
        }
    }

    private fun navigate() {
        when {
            // Old user đã đăng nhập → thẳng Home
            firebaseAuth.currentUser != null -> {
                basePrefers.doneOnboard = true
                basePrefers.doneWelcome = true
                safeNavigate(SplashFragmentDirections.actionSplashFragmentToHomeFragment())
            }

            // New user chưa xem Onboard → Onboard
            !basePrefers.doneOnboard -> {
                safeNavigate(SplashFragmentDirections.actionSplashFragmentToOnboardFragment())
            }

            // Old user đã xem Onboard nhưng chưa login → Login
            else -> {
                safeNavigate(SplashFragmentDirections.actionSplashFragmentToLoginFragment())
            }
        }
    }
}
