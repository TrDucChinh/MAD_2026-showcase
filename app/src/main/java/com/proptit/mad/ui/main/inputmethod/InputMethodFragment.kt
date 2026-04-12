package com.proptit.mad.ui.main.inputmethod

import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentInputMethodBinding
import com.proptit.mad.ultis.bindFooterNavigation
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.syncFooterTabHighlight

class InputMethodFragment : BaseFragmentNotRequireVM<FragmentInputMethodBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_input_method

    override fun onResume() {
        super.onResume()
        binding?.includeBottomFooter?.syncFooterTabHighlight(findNavController().currentDestination?.id)
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener {
                findNavController().popBackStack()
            }

            cardVoiceInput.setOnSingleClickListener {
                findNavController().navigate(R.id.action_inputMethodFragment_to_voiceInputFragment)
            }

            cardManualInput.setOnSingleClickListener {
                findNavController().navigate(R.id.action_inputMethodFragment_to_manualInputFragment)
            }

            cardScanInput.setOnSingleClickListener {
                findNavController().navigate(R.id.action_inputMethodFragment_to_receiptScanFragment)
            }

            includeBottomFooter.bindFooterNavigation(findNavController())
        }
    }
}

