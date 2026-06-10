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

/**
 * Fragment ghi âm giọng nói để nhập giao dịch.
 *
 * ## Luồng hoạt động:
 * 1. User nhấn nút mic → xin quyền RECORD_AUDIO (nếu chưa có)
 * 2. [SpeechRecognizer] nhận âm thanh, locale vi-VN
 * 3. Cập nhật animation sóng âm theo biên độ RMS realtime
 * 4. Khi có kết quả → điều hướng đến [AiProcessingFragment]
 * 5. Khi lỗi → điều hướng đến [VoiceInputErrorFragment]
 *
 * Được inject bởi Hilt, dùng [VoiceInputViewModel] để quản lý state.
 */
@AndroidEntryPoint
class VoiceInputFragment : BaseFragment<FragmentVoiceInputBinding, VoiceInputViewModel>() {

    // ──────────────────────── Properties ─────────────────────────

    /** Đối tượng nhận diện giọng nói của Android */
    private var speechRecognizer: SpeechRecognizer? = null

    /** Intent cấu hình cho SpeechRecognizer (locale, timeout, v.v.) */
    private var speechIntent: Intent? = null

    /** Danh sách các View dọc (bar) tạo nên hiệu ứng sóng âm */
    private val waveBars = mutableListOf<View>()

    /** Chiều cao gốc (idle) của từng bar, dùng để reset */
    private val waveBarBaseHeights = mutableListOf<Int>()

    /** Biên độ đã làm mượt (exponential moving average) */
    private var smoothedAmplitude = 0f

    /** Biên độ đích từ RMS mới nhất */
    private var targetAmplitude = 0f

    /** Số frame chưa nhận RMS mới (dùng để fade out animation khi im lặng) */
    private var rmsStaleFrames = 0

    /** ValueAnimator vòng lặp cập nhật chiều cao sóng âm */
    private var waveAnimator: ValueAnimator? = null

    // ──────────────────────── Constants ─────────────────────────

    /** Scale mặc định khi chưa ghi âm */
    private val idleWaveScale = 1f

    /** Locale tiếng Việt cho SpeechRecognizer */
    private val speechLocaleTag = "vi-VN"

    /** Scale tối đa của sóng âm khi nói to */
    private val maxWaveScale = 2.85f

    /** Biên độ tối thiểu khi đang lắng nghe (tránh bar bằng phẳng hoàn toàn) */
    private val minListeningAmplitude = 0.28f

    /** Chiều cao idle mặc định của bar (dp) */
    private val idleBarHeightDp = 44

    /** Chiều cao tối thiểu bar khi đang ghi âm (dp) */
    private val minBarHeightDp = 28

    /**
     * Pattern hình dạng sóng: mỗi phần tử là hệ số scale cho bar tương ứng.
     * Tạo dạng hình chuông – bar giữa cao hơn hai bên.
     */
    private val wavePattern = floatArrayOf(
        0.55f, 0.75f, 0.95f, 1.15f, 1.35f, 1.5f, 1.75f,
        1.5f, 1.35f, 1.15f, 0.95f, 0.75f, 0.55f
    )

    // ──────────────────────── Permission Launcher ─────────────────────────

    /**
     * Launcher xin quyền RECORD_AUDIO.
     * - Nếu được cấp → bắt đầu ghi âm ngay
     * - Nếu từ chối → hiện thông báo
     */
    private val requestAudioPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListening()
        } else {
            viewModel.setStatusMessage(R.string.voice_input_permission_denied)
        }
    }

    // ──────────────────────── BaseFragment overrides ─────────────────────────

    override val layoutId: Int
        get() = R.layout.fragment_voice_input

    override val viewModel: VoiceInputViewModel by viewModels()

    /**
     * Khởi tạo dữ liệu ban đầu khi Fragment được tạo.
     * Reset về trạng thái idle, tạo wave bars, SpeechRecognizer.
     */
    override fun setupData() {
        super.setupData()
        viewModel.resetForIdleState()
        initWaveBars()
        initSpeechRecognizer()
        observeUiState()
    }

    /**
     * Khi Fragment mất focus (chuyển app, incoming call, v.v.)
     * → Hủy recognition đang chạy để tránh callback lỗi thời.
     */
    override fun onPause() {
        runCatching { speechRecognizer?.cancel() }
        viewModel.setListening(false)
        stopWaveAnimator()
        resetWaveBars()
        super.onPause()
    }

    /**
     * Thiết lập listener cho các button trong layout.
     */
    override fun setupListener() {
        super.setupListener()

        // Nút Hủy → quay lại màn hình trước
        binding?.btnCancelVoice?.setOnSingleClickListener {
            findNavController().popBackStack()
        }

        // Nút Mic (Start/Stop)
        binding?.btnStartRecord?.setOnSingleClickListener {
            if (viewModel.isListening.value == true) {
                // Đang ghi → dừng lại
                stopListening()
                val recognizedText = viewModel.recognizedText.value.orEmpty()
                if (recognizedText.isBlank()) {
                    // Không nhận diện được gì → màn hình lỗi
                    navigateToVoiceInputError(VoiceInputErrorFragment.ERROR_TYPE_SPEECH)
                } else {
                    // Có text → chuyển sang AI processing
                    navigateToAiProcessing(recognizedText)
                }
            } else {
                // Chưa ghi → bắt đầu (kiểm tra quyền trước)
                ensureAudioPermissionAndStart()
            }
        }
    }

    /**
     * Dọn dẹp tài nguyên khi Fragment bị huỷ view để tránh memory leak.
     */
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

    // ──────────────────────── UI State Observer ─────────────────────────

    /**
     * Quan sát LiveData từ ViewModel để cập nhật UI tương ứng.
     * - [VoiceInputViewModel.isListening]: đổi icon/text nút mic, toggle animation
     * - [VoiceInputViewModel.recognizedText]: hiển thị text đang nhận diện
     * - [VoiceInputViewModel.statusMessage]: hiển thị trạng thái (string res)
     */
    private fun observeUiState() {
        viewModel.isListening.observe(viewLifecycleOwner) { isListening ->
            // Cập nhật text, icon, background của nút mic
            binding?.btnStartRecord?.apply {
                setText(if (isListening) R.string.voice_input_action_stop else R.string.voice_input_action)
                setIconResource(if (isListening) R.drawable.ic_voice_stop else R.drawable.ic_input_microphone)
                setBackgroundResource(
                    if (isListening) R.drawable.bg_voice_recording_button
                    else R.drawable.bg_voice_primary_gradient
                )
            }

            // Cập nhật nền container sóng âm
            binding?.waveContainer?.setBackgroundResource(
                if (isListening) R.drawable.bg_voice_wave_card else android.R.color.transparent
            )

            // Toggle animation sóng âm
            if (!isListening) {
                stopWaveAnimator()
                resetWaveBars()
            } else {
                startWaveAnimator()
            }
        }

        // Hiển thị text partial (kết quả tạm thời từ SpeechRecognizer)
        viewModel.recognizedText.observe(viewLifecycleOwner) { text ->
            if (text.isNotBlank()) {
                binding?.tvVoiceDesc?.text = text
            }
        }

        // Hiển thị status message (string resource ID)
        viewModel.statusMessage.observe(viewLifecycleOwner) { messageRes ->
            binding?.tvVoiceDesc?.setText(messageRes)
        }
    }

    // ──────────────────────── SpeechRecognizer Setup ─────────────────────────

    /**
     * Khởi tạo [SpeechRecognizer] với [RecognitionListener] và cấu hình [speechIntent].
     *
     * Cấu hình Intent:
     * - Locale: vi-VN
     * - Max results: 3
     * - Partial results: true (nhận kết quả tạm thời realtime)
     * - Silence timeout: 1800ms
     */
    private fun initSpeechRecognizer() {
        val context = context ?: return

        // Kiểm tra thiết bị có hỗ trợ nhận diện giọng nói không
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            viewModel.setStatusMessage(R.string.voice_input_not_supported)
            return
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {

                /** Máy đã sẵn sàng lắng nghe */
                override fun onReadyForSpeech(params: Bundle?) {
                    viewModel.setListening(true)
                    viewModel.setStatusMessage(R.string.voice_input_listening)
                    startWaveAnimator()
                }

                /** Người dùng bắt đầu nói (callback phụ, không dùng) */
                override fun onBeginningOfSpeech() = Unit

                /**
                 * Nhận RMS amplitude realtime → cập nhật animation sóng âm.
                 * @param rmsdB giá trị RMS dạng dB, thường trong khoảng -2..10
                 */
                override fun onRmsChanged(rmsdB: Float) {
                    ingestRms(rmsdB)
                }

                /** Buffer âm thanh thô (không dùng) */
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                /** Người dùng ngừng nói → đặt trạng thái "đang xử lý" */
                override fun onEndOfSpeech() {
                    viewModel.setListening(false)
                    viewModel.setStatusMessage(R.string.voice_input_processing)
                    resetWaveBars()
                }

                /** Lỗi nhận diện → chuyển sang màn hình lỗi */
                override fun onError(error: Int) {
                    viewModel.setListening(false)
                    resetWaveBars()
                    navigateToVoiceInputError(VoiceInputErrorFragment.ERROR_TYPE_SPEECH)
                }

                /**
                 * Kết quả cuối cùng từ SpeechRecognizer.
                 * Lấy text đầu tiên trong danh sách kết quả → navigate.
                 */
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

                /**
                 * Kết quả tạm thời (partial) → hiển thị realtime để user thấy đang nhận diện.
                 */
                override fun onPartialResults(partialResults: Bundle?) {
                    val partialText = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()

                    if (partialText.isNotBlank()) {
                        viewModel.setRecognizedText(partialText)
                    }
                }

                /** Event không xác định (không dùng) */
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }

        // Cấu hình Intent gửi lệnh nhận diện
        speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, speechLocaleTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // Khoảng lặng 1.8s thì tự kết thúc
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
        }
    }

    // ──────────────────────── Permission & Start/Stop ─────────────────────────

    /**
     * Kiểm tra quyền RECORD_AUDIO trước khi ghi âm.
     * - Đã có quyền → gọi [startListening] ngay
     * - Chưa có → launch [requestAudioPermission] launcher
     */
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

    /**
     * Bắt đầu ghi âm:
     * 1. Reset text và bars
     * 2. Cập nhật state sang "đang lắng nghe"
     * 3. Gọi [SpeechRecognizer.startListening]
     */
    private fun startListening() {
        val intent = speechIntent
        val recognizer = speechRecognizer

        if (intent == null || recognizer == null) {
            viewModel.setStatusMessage(R.string.voice_input_not_supported)
            return
        }

        try {
            recognizer.cancel()            // Hủy bất kỳ session cũ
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

    /**
     * Dừng ghi âm thủ công (user nhấn nút Stop).
     * SpeechRecognizer sẽ xử lý những gì đã thu và trả kết quả qua [RecognitionListener.onResults].
     */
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

    // ──────────────────────── Wave Animation ─────────────────────────

    /**
     * Đọc các View con trong [waveContainer] và lưu vào [waveBars], [waveBarBaseHeights].
     * Đặt chiều cao ban đầu = [idleBarHeightDp] dp.
     */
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

    /**
     * Nhận RMS dB từ SpeechRecognizer và chuyển thành biên độ chuẩn hóa [0..1].
     *
     * Công thức: normalized = (rmsdB + 2) / 12, clamp [0,1]
     * Sau đó boosted * 1.45 để tăng độ nhạy.
     * Dùng "peak hold" với decay 0.6 để animation mượt hơn.
     *
     * @param rmsdB giá trị RMS từ SpeechRecognizer (thường -2..10 dB)
     */
    private fun ingestRms(rmsdB: Float) {
        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        val boosted = (normalized * 1.45f).coerceIn(0f, 1f)
        // Giữ peak hiện tại, decay 40% mỗi frame nếu nhỏ hơn
        targetAmplitude = maxOf(targetAmplitude * 0.6f, boosted)
        rmsStaleFrames = 0
    }

    /**
     * Khởi động ValueAnimator chạy vô hạn (42ms/frame ≈ 24fps).
     * Mỗi frame: làm mượt biên độ bằng EMA, sau đó cập nhật chiều cao bar.
     */
    private fun startWaveAnimator() {
        if (waveAnimator != null || waveBars.isEmpty()) return

        waveAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 42L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                if (viewModel.isListening.value != true) return@addUpdateListener

                // Exponential Moving Average (EMA) với attack nhanh hơn decay
                val attack = if (targetAmplitude > smoothedAmplitude) 0.48f else 0.2f
                smoothedAmplitude += (targetAmplitude - smoothedAmplitude) * attack

                // Đếm frame không nhận RMS mới, decay target để tránh "đông cứng"
                rmsStaleFrames += 1
                targetAmplitude *= if (rmsStaleFrames < 3) 0.95f else 0.82f

                val baseAmplitude = (smoothedAmplitude + minListeningAmplitude).coerceIn(0f, 1f)
                updateWaveBars(baseAmplitude)
            }
            start()
        }
    }

    /** Dừng ValueAnimator sóng âm */
    private fun stopWaveAnimator() {
        waveAnimator?.cancel()
        waveAnimator = null
    }

    /**
     * Cập nhật chiều cao mỗi bar theo biên độ hiện tại và pattern hình sóng.
     *
     * @param baseAmplitude biên độ đã làm mượt [0..1]
     */
    private fun updateWaveBars(baseAmplitude: Float) {
        if (waveBars.isEmpty()) return

        val minHeight = dpToPx(minBarHeightDp)

        waveBars.forEachIndexed { index, bar ->
            // Lấy hệ số từ pattern hình chuông
            val pattern = wavePattern.getOrElse(index) { wavePattern.last() }

            // Bar ở giữa được boost thêm một chút (centerBoost)
            val normalizedIndex = if (waveBars.size <= 1) 0f
            else index.toFloat() / (waveBars.size - 1).toFloat()
            val centerBoost = 1f + (1f - abs(0.5f - normalizedIndex) * 2f) * 0.22f

            val nextScale = 0.95f + (baseAmplitude * pattern * centerBoost * 1.22f)
            val baseHeight = waveBarBaseHeights.getOrElse(index) { dpToPx(idleBarHeightDp) }
            val targetHeight = (baseHeight * nextScale.coerceIn(0.65f, maxWaveScale))
                .toInt()
                .coerceAtLeast(minHeight)

            // Chỉ update layout nếu thực sự thay đổi (tránh invalidate thừa)
            val params = bar.layoutParams
            if (params.height != targetHeight) {
                params.height = targetHeight
                bar.layoutParams = params
            }
        }
    }

    /**
     * Đặt lại tất cả bar về trạng thái idle (chiều cao gốc, scaleY = 1).
     * Cũng reset biến biên độ về 0.
     */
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

    // ──────────────────────── Helpers ─────────────────────────

    /** Chuyển dp sang pixel theo mật độ màn hình hiện tại */
    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt().coerceAtLeast(1)

    /**
     * Điều hướng đến [AiProcessingFragment] với văn bản nhận diện được.
     * Kiểm tra destination trước để tránh navigate kép.
     *
     * @param recognizedText văn bản tiếng Việt từ SpeechRecognizer
     */
    private fun navigateToAiProcessing(recognizedText: String) {
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.voiceInputFragment) return

        val bundle = Bundle().apply {
            putString(AiProcessingFragment.ARG_RECOGNIZED_TEXT, recognizedText)
        }
        navController.navigate(R.id.action_voiceInputFragment_to_aiProcessingFragment, bundle)
    }

    /**
     * Điều hướng đến [VoiceInputErrorFragment] với loại lỗi.
     *
     * @param errorType [VoiceInputErrorFragment.ERROR_TYPE_SPEECH] hoặc
     *                  [VoiceInputErrorFragment.ERROR_TYPE_AMOUNT]
     */
    private fun navigateToVoiceInputError(errorType: String) {
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.voiceInputFragment) return
        val bundle = Bundle().apply {
            putString(VoiceInputErrorFragment.ARG_ERROR_TYPE, errorType)
        }
        navController.navigate(R.id.action_voiceInputFragment_to_voiceInputErrorFragment, bundle)
    }
}
