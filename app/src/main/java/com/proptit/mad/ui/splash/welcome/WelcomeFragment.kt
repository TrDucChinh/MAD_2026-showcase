package com.proptit.mad.ui.splash.welcome

import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment

import com.proptit.mad.databinding.FragmentWelcomeBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class WelcomeFragment : BaseFragment<FragmentWelcomeBinding, WelcomeViewModel>() {

    override val layoutId: Int
        get() = R.layout.fragment_welcome

    override val viewModel: WelcomeViewModel by viewModels()

    override fun setupUI() {
        super.setupUI()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnNotYet.setOnSingleClickListener {
                findNavController().navigate(R.id.registerFragment)
            }
            btnHasAccount.setOnSingleClickListener {
                findNavController().navigate(R.id.loginFragment)
            }
        }
    }
}
