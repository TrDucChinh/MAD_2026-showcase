package com.proptit.mad.ui.main.inputmethod

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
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

@AndroidEntryPoint
class VoiceInputFragment : BaseFragment<FragmentVoiceInputBinding, VoiceInputViewModel>() {

    private var speechRecognizer: SpeechRecognizer? = null
    private var speechIntent: Intent? = null
    private val waveBars = mutableListOf<View>()
    private var smoothedAmplitude = 0f

    private val idleWaveScale = 1f
    private val speechLocaleTag = "vi-VN"
    private val maxWaveScale = 2.2f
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
        initWaveBars()
        initSpeechRecognizer()
        observeUiState()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.btnCancelVoice?.setOnSingleClickListener {
            findNavController().popBackStack()
        }

        binding?.btnStartRecord?.setOnSingleClickListener {
            if (viewModel.isListening.value == true) {
                stopListening()
                navigateToAiProcessing(viewModel.recognizedText.value.orEmpty())
            } else {
                ensureAudioPermissionAndStart()
            }
        }
    }

    override fun onDestroyView() {
        resetWaveBars()
        super.onDestroyView()
        speechRecognizer?.destroy()
        speechRecognizer = null
        waveBars.clear()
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
                resetWaveBars()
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
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    updateWaveBars(rmsdB)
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
                    if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        viewModel.setStatusMessage(R.string.voice_input_no_match)
                    } else {
                        viewModel.setStatusMessage(R.string.voice_input_error)
                    }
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
                        viewModel.setStatusMessage(R.string.voice_input_no_match)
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
            viewModel.setListening(true)
            viewModel.setStatusMessage(R.string.voice_input_listening)
            recognizer.startListening(intent)
        } catch (_: Exception) {
            viewModel.setListening(false)
            viewModel.setStatusMessage(R.string.voice_input_error)
        }
    }

    private fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
            Toast.makeText(requireContext(), R.string.voice_input_error, Toast.LENGTH_SHORT).show()
        }
        resetWaveBars()
        viewModel.setListening(false)
    }

    private fun initWaveBars() {
        val container = binding?.waveContainer ?: return
        waveBars.clear()
        for (index in 0 until container.childCount) {
            val child = container.getChildAt(index)
            child.pivotY = child.layoutParams.height.toFloat()
            child.scaleY = idleWaveScale
            waveBars.add(child)
        }
    }

    private fun updateWaveBars(rmsdB: Float) {
        if (waveBars.isEmpty()) return

        // RMS on many laptops is relatively low; remap + boost so UI still reacts clearly.
        val normalized = ((rmsdB - 1f) / 7f).coerceIn(0f, 1f)
        smoothedAmplitude = (smoothedAmplitude * 0.6f) + (normalized * 0.4f)
        val boosted = (smoothedAmplitude * 1.8f).coerceIn(0f, 1f)

        waveBars.forEachIndexed { index, bar ->
            val pattern = wavePattern.getOrElse(index) { wavePattern.last() }
            val nextScale = idleWaveScale + (boosted * pattern * 1.2f)
            bar.scaleY = nextScale.coerceIn(idleWaveScale, maxWaveScale)
        }
    }

    private fun resetWaveBars() {
        smoothedAmplitude = 0f
        waveBars.forEach { it.scaleY = idleWaveScale }
    }

    private fun navigateToAiProcessing(recognizedText: String) {
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.voiceInputFragment) return

        val bundle = Bundle().apply {
            putString(AiProcessingFragment.ARG_RECOGNIZED_TEXT, recognizedText)
        }
        navController.navigate(R.id.action_voiceInputFragment_to_aiProcessingFragment, bundle)
    }
}







