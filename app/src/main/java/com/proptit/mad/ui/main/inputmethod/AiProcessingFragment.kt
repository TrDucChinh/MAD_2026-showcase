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

/**
 * Fragment màn hình chờ xử lý AI sau khi ghi âm.
 *
 * ## Vai trò:
 * - Hiển thị animation "đang xử lý" trong [PROCESSING_DELAY_MS] ms
 * - Trong thời gian đó, kiểm tra xem [VoiceAmountExtractor] có tách được số tiền không
 * - Sau delay:
 *   - Không tách được số tiền → [VoiceInputErrorFragment] (ERROR_TYPE_AMOUNT)
 *   - Tách được → [RecognitionResultFragment]
 *
 * ## Lưu ý:
 * - Dùng [Handler.postDelayed] với [navigateRunnable] thay vì coroutine vì đây là
 *   UI-only delay (không có async operation thực sự)
 * - Phòng trường hợp Fragment bị detach trong khi delay → check [isAdded] và
 *   [hasNavigated] trước khi navigate
 */
@AndroidEntryPoint
class AiProcessingFragment : BaseFragment<FragmentAiProcessingBinding, AiProcessingViewModel>() {

    /** AnimatorSet cho hiệu ứng pulse của icon AI */
    private var waitingAnimator: AnimatorSet? = null

    /** Handler để delay và post navigate runnable */
    private val handler = Handler(Looper.getMainLooper())

    /** Cờ ngăn navigate hai lần (tránh crash do double navigation) */
    private var hasNavigated = false

    /** Văn bản nhận diện được, lưu local để dùng trong runnable */
    private var recognizedTextForResult: String = ""

    /**
     * Runnable được post sau [PROCESSING_DELAY_MS] ms.
     * Kiểm tra số tiền rồi điều hướng tương ứng.
     */
    private val navigateRunnable = Runnable {
        if (!isAdded || hasNavigated) return@Runnable
        val navController = findNavController()
        if (navController.currentDestination?.id != R.id.aiProcessingFragment) return@Runnable

        hasNavigated = true

        // Kiểm tra có trích xuất được số tiền từ văn bản không
        if (!VoiceAmountExtractor.hasExtractableAmount(recognizedTextForResult)) {
            // Không tách được số tiền → báo lỗi loại AMOUNT
            val bundle = android.os.Bundle().apply {
                putString(VoiceInputErrorFragment.ARG_ERROR_TYPE, VoiceInputErrorFragment.ERROR_TYPE_AMOUNT)
            }
            navController.navigate(R.id.action_aiProcessingFragment_to_voiceInputErrorFragment, bundle)
            return@Runnable
        }

        // Tách được số tiền → đến màn hình xác nhận
        val bundle = android.os.Bundle().apply {
            putString(RecognitionResultFragment.ARG_RECOGNIZED_TEXT, recognizedTextForResult)
        }
        navController.navigate(R.id.action_aiProcessingFragment_to_recognitionResultFragment, bundle)
    }

    override val layoutId: Int
        get() = R.layout.fragment_ai_processing

    override val viewModel: AiProcessingViewModel by viewModels()

    /**
     * Thiết lập dữ liệu: nhận văn bản nhận diện từ Bundle của [VoiceInputFragment]
     * và hiển thị preview cho user thấy.
     */
    override fun setupData() {
        super.setupData()
        hasNavigated = false

        val recognizedText = arguments?.getString(ARG_RECOGNIZED_TEXT).orEmpty()
        recognizedTextForResult = recognizedText
        if (recognizedText.isNotBlank()) {
            viewModel.setPreviewText(recognizedText)
        }

        // Cập nhật text preview khi ViewModel có dữ liệu
        viewModel.previewText.observe(viewLifecycleOwner) { text ->
            if (text.isNotBlank()) {
                binding?.tvProcessingPreview?.text = text
            }
        }
    }

    /**
     * Khi Fragment visible: bắt đầu animation và lên lịch navigate sau delay.
     * Dùng [onResume] thay vì [onViewCreated] để handle trường hợp Fragment quay lại.
     */
    override fun onResume() {
        super.onResume()
        startWaitingAnimation()
        if (!hasNavigated) {
            handler.removeCallbacks(navigateRunnable)
            handler.postDelayed(navigateRunnable, PROCESSING_DELAY_MS)
        }
    }

    /** Khi Fragment không còn visible → dừng animation và hủy pending runnable */
    override fun onPause() {
        stopWaitingAnimation()
        handler.removeCallbacks(navigateRunnable)
        super.onPause()
    }

    /** Dọn dẹp khi view bị destroy */
    override fun onDestroyView() {
        stopWaitingAnimation()
        handler.removeCallbacks(navigateRunnable)
        super.onDestroyView()
    }

    /**
     * Bắt đầu animation pulse (phóng to/thu nhỏ + fade) cho icon AI processing.
     * Dùng [AnimatorSet] với 3 animators chạy song song: scaleX, scaleY, alpha.
     */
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

    /** Dừng animation và reset về trạng thái ban đầu */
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
        /** Key Bundle để truyền văn bản nhận diện sang Fragment này */
        const val ARG_RECOGNIZED_TEXT = "recognizedText"

        /** Thời gian "giả lập" xử lý AI trước khi điều hướng (ms) */
        private const val PROCESSING_DELAY_MS = 1800L
    }
}
