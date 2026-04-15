package com.proptit.mad.ui.main.inputmethod

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.databinding.FragmentAiProcessingBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AiProcessingFragment : BaseFragment<FragmentAiProcessingBinding, AiProcessingViewModel>() {

    private var waitingAnimator: AnimatorSet? = null
    private val handler = Handler(Looper.getMainLooper())
    private var hasNavigated = false
    private var recognizedTextForResult: String = ""

    private val navigateRunnable = Runnable {
        if (!isAdded || hasNavigated) return@Runnable
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.aiProcessingFragment) return@Runnable

        hasNavigated = true
        if (!VoiceAmountExtractor.hasExtractableAmount(recognizedTextForResult)) {
            val bundle = android.os.Bundle().apply {
                putString(VoiceInputErrorFragment.ARG_ERROR_TYPE, VoiceInputErrorFragment.ERROR_TYPE_AMOUNT)
            }
            navController.navigate(R.id.action_aiProcessingFragment_to_voiceInputErrorFragment, bundle)
            return@Runnable
        }

        val bundle = android.os.Bundle().apply {
            putString(RecognitionResultFragment.ARG_RECOGNIZED_TEXT, recognizedTextForResult)
        }
        navController.navigate(R.id.action_aiProcessingFragment_to_recognitionResultFragment, bundle)
    }

    override val layoutId: Int
        get() = R.layout.fragment_ai_processing

    override val viewModel: AiProcessingViewModel by viewModels()

    override fun setupData() {
        super.setupData()
        hasNavigated = false

        val recognizedText = arguments?.getString(ARG_RECOGNIZED_TEXT).orEmpty()
        recognizedTextForResult = recognizedText
        if (recognizedText.isNotBlank()) {
            viewModel.setPreviewText(recognizedText)
        }

        viewModel.previewText.observe(viewLifecycleOwner) { text ->
            if (text.isNotBlank()) {
                binding?.tvProcessingPreview?.text = text
            }
        }

    }

    override fun onResume() {
        super.onResume()
        startWaitingAnimation()
        if (!hasNavigated) {
            handler.removeCallbacks(navigateRunnable)
            handler.postDelayed(navigateRunnable, PROCESSING_DELAY_MS)
        }
    }

    override fun onPause() {
        stopWaitingAnimation()
        handler.removeCallbacks(navigateRunnable)
        super.onPause()
    }

    override fun onDestroyView() {
        stopWaitingAnimation()
        handler.removeCallbacks(navigateRunnable)
        super.onDestroyView()
    }

    private fun startWaitingAnimation() {
        val target = binding?.processingIconOuter ?: return
        if (waitingAnimator?.isRunning == true) return

        val scaleX = ObjectAnimator.ofFloat(target, View.SCALE_X, 1f, 1.06f, 1f).apply {
            duration = 1400L
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.RESTART
        }
        val scaleY = ObjectAnimator.ofFloat(target, View.SCALE_Y, 1f, 1.06f, 1f).apply {
            duration = 1400L
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.RESTART
        }
        val alpha = ObjectAnimator.ofFloat(target, View.ALPHA, 1f, 0.88f, 1f).apply {
            duration = 1400L
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.RESTART
        }

        waitingAnimator = AnimatorSet().apply {
            interpolator = AccelerateDecelerateInterpolator()
            playTogether(scaleX, scaleY, alpha)
            start()
        }
    }

    private fun stopWaitingAnimation() {
        waitingAnimator?.cancel()
        waitingAnimator = null
        binding?.processingIconOuter?.apply {
            scaleX = 1f
            scaleY = 1f
            alpha = 1f
        }
    }

    companion object {
        const val ARG_RECOGNIZED_TEXT = "recognizedText"
        private const val PROCESSING_DELAY_MS = 1800L
    }
}








