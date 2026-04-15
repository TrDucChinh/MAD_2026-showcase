package com.proptit.mad.ui.main.inputmethod

import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentVoiceInputErrorBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class VoiceInputErrorFragment : BaseFragmentNotRequireVM<FragmentVoiceInputErrorBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_voice_input_error

    override fun setupData() {
        super.setupData()
        val errorType = arguments?.getString(ARG_ERROR_TYPE).orEmpty().ifBlank { ERROR_TYPE_SPEECH }
        binding?.apply {
            tvErrorTitle.setText(R.string.voice_error_title)
            when (errorType) {
                ERROR_TYPE_AMOUNT -> {
                    tvErrorDesc.setText(R.string.voice_error_desc_amount)
                    tvErrorTipTitle.setText(R.string.voice_error_tip_title_amount)
                    tvErrorTip1.setText(R.string.voice_error_tip_amount_1)
                    tvErrorTip2.setText(R.string.voice_error_tip_amount_2)
                    tvErrorTip3.setText(R.string.voice_error_tip_amount_3)
                }

                else -> {
                    tvErrorDesc.setText(R.string.voice_error_desc_speech)
                    tvErrorTipTitle.setText(R.string.voice_error_tip_title_speech)
                    tvErrorTip1.setText(R.string.voice_error_tip_1)
                    tvErrorTip2.setText(R.string.voice_error_tip_2)
                    tvErrorTip3.setText(R.string.voice_error_tip_3)
                }
            }
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnClose.setOnSingleClickListener {
                val navController = findNavController()
                if (!navController.popBackStack(R.id.voiceInputFragment, false)) {
                    navController.navigate(R.id.action_voiceInputErrorFragment_to_voiceInputFragment)
                }
            }
            btnRetry.setOnSingleClickListener {
                val navController = findNavController()
                if (!navController.popBackStack(R.id.voiceInputFragment, false)) {
                    navController.navigate(R.id.action_voiceInputErrorFragment_to_voiceInputFragment)
                }
            }
            btnManualEntry.setOnSingleClickListener {
                findNavController().navigate(R.id.action_voiceInputErrorFragment_to_manualInputFragment)
            }
        }
    }

    companion object {
        const val ARG_ERROR_TYPE = "errorType"
        const val ERROR_TYPE_SPEECH = "speech"
        const val ERROR_TYPE_AMOUNT = "amount"
    }
}




