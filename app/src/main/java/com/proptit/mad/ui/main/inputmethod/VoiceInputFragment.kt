package com.proptit.mad.ui.main.inputmethod

import android.Manifest
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.databinding.FragmentVoiceInputBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlin.math.abs

@AndroidEntryPoint
class VoiceInputFragment : BaseFragment<FragmentVoiceInputBinding, VoiceInputViewModel>() {

    private var speechRecognizer: SpeechRecognizer? = null
    private var speechIntent: Intent? = null
    private val waveBars = mutableListOf<View>()
    private val waveBarBaseHeights = mutableListOf<Int>()
    private var smoothedAmplitude = 0f
    private var targetAmplitude = 0f
    private var rmsStaleFrames = 0
    private var waveAnimator: ValueAnimator? = null

    private val idleWaveScale = 1f
    private val speechLocaleTag = "vi-VN"
    private val maxWaveScale = 2.85f
    private val minListeningAmplitude = 0.28f
    private val idleBarHeightDp = 44
    private val minBarHeightDp = 28
    private val wavePattern = floatArrayOf(
        0.55f, 0.75f, 0.95f, 1.15f, 1.35f, 1.5f, 1.75f,
        1.5f, 1.35f, 1.15f, 0.95f, 0.75f, 0.55f
    )

    private val requestAudioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListening()
        } else {
            viewModel.setStatusMessage(R.string.voice_input_permission_denied)
        }
    }

    override val layoutId: Int
        get() = R.layout.fragment_voice_input

    override val viewModel: VoiceInputViewModel by viewModels()

    override fun setupData() {
        super.setupData()
        viewModel.resetForIdleState()
        initWaveBars()
        initSpeechRecognizer()
        observeUiState()
    }

    override fun onPause() {
        // Cancel active recognition when screen is not foreground to avoid stale callbacks.
        runCatching { speechRecognizer?.cancel() }
        viewModel.setListening(false)
        stopWaveAnimator()
        resetWaveBars()
        super.onPause()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.btnCancelVoice?.setOnSingleClickListener {
            findNavController().popBackStack()
        }

        binding?.btnStartRecord?.setOnSingleClickListener {
            if (viewModel.isListening.value == true) {
                stopListening()
                val recognizedText = viewModel.recognizedText.value.orEmpty()
                if (recognizedText.isBlank()) {
                    navigateToVoiceInputError(VoiceInputErrorFragment.ERROR_TYPE_SPEECH)
                } else {
                    navigateToAiProcessing(recognizedText)
                }
            } else {
                ensureAudioPermissionAndStart()
            }
        }
    }

    override fun onDestroyView() {
        stopWaveAnimator()
        resetWaveBars()
        runCatching { speechRecognizer?.cancel() }
        super.onDestroyView()
        speechRecognizer?.destroy()
        speechRecognizer = null
        waveBars.clear()
        waveBarBaseHeights.clear()
    }

    private fun observeUiState() {
        viewModel.isListening.observe(viewLifecycleOwner) { isListening ->
            binding?.btnStartRecord?.apply {
                setText(if (isListening) R.string.voice_input_action_stop else R.string.voice_input_action)
                setIconResource(if (isListening) R.drawable.ic_voice_stop else R.drawable.ic_input_microphone)
                setBackgroundResource(
                    if (isListening) R.drawable.bg_voice_recording_button
                    else R.drawable.bg_voice_primary_gradient
                )
            }

            binding?.waveContainer?.setBackgroundResource(
                if (isListening) R.drawable.bg_voice_wave_card else android.R.color.transparent
            )

            if (!isListening) {
                stopWaveAnimator()
                resetWaveBars()
            } else {
                startWaveAnimator()
            }
        }

        viewModel.recognizedText.observe(viewLifecycleOwner) { text ->
            if (text.isNotBlank()) {
                binding?.tvVoiceDesc?.text = text
            }
        }

        viewModel.statusMessage.observe(viewLifecycleOwner) { messageRes ->
            binding?.tvVoiceDesc?.setText(messageRes)
        }
    }

    private fun initSpeechRecognizer() {
        val context = context ?: return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            viewModel.setStatusMessage(R.string.voice_input_not_supported)
            return
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    viewModel.setListening(true)
                    viewModel.setStatusMessage(R.string.voice_input_listening)
                    startWaveAnimator()
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    ingestRms(rmsdB)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    viewModel.setListening(false)
                    viewModel.setStatusMessage(R.string.voice_input_processing)
                    resetWaveBars()
                }

                override fun onError(error: Int) {
                    viewModel.setListening(false)
                    resetWaveBars()
                    navigateToVoiceInputError(VoiceInputErrorFragment.ERROR_TYPE_SPEECH)
                }

                override fun onResults(results: Bundle?) {
                    viewModel.setListening(false)
                    resetWaveBars()
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()

                    if (text.isNotBlank()) {
                        viewModel.setRecognizedText(text)
                        navigateToAiProcessing(text)
                    } else {
                        navigateToVoiceInputError(VoiceInputErrorFragment.ERROR_TYPE_SPEECH)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partialText = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()

                    if (partialText.isNotBlank()) {
                        viewModel.setRecognizedText(partialText)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }

        speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
        }
    }

    private fun ensureAudioPermissionAndStart() {
        val context = context ?: return
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            startListening()
        } else {
            requestAudioPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startListening() {
        val intent = speechIntent
        val recognizer = speechRecognizer

        if (intent == null || recognizer == null) {
            viewModel.setStatusMessage(R.string.voice_input_not_supported)
            return
        }

        try {
            recognizer.cancel()
            resetWaveBars()
            viewModel.setRecognizedText("")
            viewModel.setListening(true)
            viewModel.setStatusMessage(R.string.voice_input_listening)
            startWaveAnimator()
            recognizer.startListening(intent)
        } catch (_: Exception) {
            viewModel.setListening(false)
            stopWaveAnimator()
            navigateToVoiceInputError(VoiceInputErrorFragment.ERROR_TYPE_SPEECH)
        }
    }

    private fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
            Toast.makeText(requireContext(), R.string.voice_input_error, Toast.LENGTH_SHORT).show()
        }
        stopWaveAnimator()
        resetWaveBars()
        viewModel.setListening(false)
    }

    private fun initWaveBars() {
        val container = binding?.waveContainer ?: return
        container.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        container.clipChildren = false
        container.clipToPadding = false
        waveBars.clear()
        waveBarBaseHeights.clear()
        val idleHeight = dpToPx(idleBarHeightDp)
        for (index in 0 until container.childCount) {
            val child = container.getChildAt(index)
            val params = child.layoutParams
            params.height = idleHeight
            child.layoutParams = params
            child.pivotY = idleHeight.toFloat()
            child.scaleY = idleWaveScale
            waveBars.add(child)
            waveBarBaseHeights.add(idleHeight)
        }
    }

    private fun ingestRms(rmsdB: Float) {
        // Calibrated for SpeechRecognizer RMS on laptops (often around -2..10).
        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        val boosted = (normalized * 1.45f).coerceIn(0f, 1f)
        targetAmplitude = maxOf(targetAmplitude * 0.6f, boosted)
        rmsStaleFrames = 0
    }

    private fun startWaveAnimator() {
        if (waveAnimator != null || waveBars.isEmpty()) return

        waveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 42L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                if (viewModel.isListening.value != true) return@addUpdateListener

                val attack = if (targetAmplitude > smoothedAmplitude) 0.48f else 0.2f
                smoothedAmplitude += (targetAmplitude - smoothedAmplitude) * attack
                rmsStaleFrames += 1
                targetAmplitude *= if (rmsStaleFrames < 3) 0.95f else 0.82f

                val baseAmplitude = (smoothedAmplitude + minListeningAmplitude).coerceIn(0f, 1f)
                updateWaveBars(baseAmplitude)
            }
            start()
        }
    }

    private fun stopWaveAnimator() {
        waveAnimator?.cancel()
        waveAnimator = null
    }

    private fun updateWaveBars(baseAmplitude: Float) {
        if (waveBars.isEmpty()) return

        val minHeight = dpToPx(minBarHeightDp)

        waveBars.forEachIndexed { index, bar ->
            val pattern = wavePattern.getOrElse(index) { wavePattern.last() }
            val normalizedIndex = if (waveBars.size <= 1) 0f else index.toFloat() / (waveBars.size - 1).toFloat()
            val centerBoost = 1f + (1f - abs(0.5f - normalizedIndex) * 2f) * 0.22f
            val nextScale = 0.95f + (baseAmplitude * pattern * centerBoost * 1.22f)
            val baseHeight = waveBarBaseHeights.getOrElse(index) { dpToPx(idleBarHeightDp) }
            val targetHeight = (baseHeight * nextScale.coerceIn(0.65f, maxWaveScale)).toInt().coerceAtLeast(minHeight)

            val params = bar.layoutParams
            if (params.height != targetHeight) {
                params.height = targetHeight
                bar.layoutParams = params
            }
        }
    }

    private fun resetWaveBars() {
        smoothedAmplitude = 0f
        targetAmplitude = 0f
        rmsStaleFrames = 0
        val idleHeight = dpToPx(idleBarHeightDp)
        waveBars.forEachIndexed { index, bar ->
            bar.scaleY = idleWaveScale
            val params = bar.layoutParams
            params.height = waveBarBaseHeights.getOrElse(index) { idleHeight }
            bar.layoutParams = params
        }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    private fun navigateToAiProcessing(recognizedText: String) {
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.voiceInputFragment) return

        val bundle = Bundle().apply {
            putString(AiProcessingFragment.ARG_RECOGNIZED_TEXT, recognizedText)
        }
        navController.navigate(R.id.action_voiceInputFragment_to_aiProcessingFragment, bundle)
    }

    private fun navigateToVoiceInputError(errorType: String) {
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.voiceInputFragment) return
        val bundle = Bundle().apply {
            putString(VoiceInputErrorFragment.ARG_ERROR_TYPE, errorType)
        }
        navController.navigate(R.id.action_voiceInputFragment_to_voiceInputErrorFragment, bundle)
    }
}







