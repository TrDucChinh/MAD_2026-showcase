package com.proptit.baseapp.ui.splash.onboard

import android.os.Bundle
import com.proptit.baseapp.R
import com.proptit.baseapp.common.fragment.BaseFragmentNotRequireVM
import com.proptit.baseapp.databinding.FragmentOnboardChildBinding

import dagger.hilt.android.AndroidEntryPoint


@AndroidEntryPoint
class OnboardChildFragment : BaseFragmentNotRequireVM<FragmentOnboardChildBinding>() {

    private var isReloadAds = false
    private var position: Int? = null

    companion object {
        private const val POSITION = "POSITION"
        private const val IMAGE_ONBOARD = "IMAGE_ONBOARD"
        private const val TITLE_ONBOARD = "TITLE_ONBOARD"
        private const val CONTENT_ONBOARD = "CONTENT_ONBOARD"
        fun newInstance(position: Int, image: Int, title: Int, content: Int): OnboardChildFragment {
            val args = Bundle()
            args.putInt(POSITION, position)
            args.putInt(IMAGE_ONBOARD, image)
            args.putInt(TITLE_ONBOARD, title)
            args.putInt(CONTENT_ONBOARD, content)
            val fragment = OnboardChildFragment()
            fragment.arguments = args
            return fragment
        }
    }

    override val layoutId: Int
        get() = R.layout.fragment_onboard_child

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            imageOnboard.setImageResource(arguments?.getInt(IMAGE_ONBOARD) ?: R.drawable.ob1)
            textTitle.text = getString(arguments?.getInt(TITLE_ONBOARD) ?: R.string.ob1_title)
            textContent.text =
                getString(arguments?.getInt(CONTENT_ONBOARD) ?: R.string.ob1_title)
        }
    }


    override fun onPause() {
        super.onPause()
        isReloadAds = position == arguments?.get(POSITION)
    }

    override fun onResume() {
        super.onResume()
        position = arguments?.get(POSITION) as Int

    }



}
