package com.proptit.mad.ui.splash.onboard

import android.os.Bundle
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentOnboardChildBinding
import com.proptit.mad.ultis.setOnSingleClickListener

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
            root.setOnSingleClickListener {
                (parentFragment as? OnboardFragment)?.gotoNextPage()
            }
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
