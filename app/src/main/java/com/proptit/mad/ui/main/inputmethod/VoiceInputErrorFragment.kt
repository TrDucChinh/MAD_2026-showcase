package com.proptit.mad.ui.main.inputmethod

import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentVoiceInputErrorBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint

/**
 * Fragment hiển thị màn hình lỗi khi nhận diện giọng nói thất bại.
 *
 * Có hai loại lỗi:
 * - [ERROR_TYPE_SPEECH]: Không nhận diện được giọng nói (micro lỗi, quá ồn, ...)
 * - [ERROR_TYPE_AMOUNT]: Nhận diện được nhưng không trích xuất được số tiền
 *
 * Mỗi loại lỗi hiển thị:
 * - Tiêu đề lỗi
 * - Mô tả lỗi
 * - 3 gợi ý cải thiện
 *
 * Các nút hành động:
 * - Đóng / Thử lại → quay về [VoiceInputFragment]
 * - Nhập thủ công → đến [ManualInputFragment]
 */
@AndroidEntryPoint
class VoiceInputErrorFragment : BaseFragmentNotRequireVM<FragmentVoiceInputErrorBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_voice_input_error

    /**
     * Đọc loại lỗi từ Bundle và cập nhật nội dung UI tương ứng.
     * Mặc định là [ERROR_TYPE_SPEECH] nếu không có argument.
     */
    override fun setupData() {
        super.setupData()
        val errorType = arguments?.getString(ARG_ERROR_TYPE).orEmpty().ifBlank { ERROR_TYPE_SPEECH }
        binding?.apply {
            tvErrorTitle.setText(R.string.voice_error_title)
            when (errorType) {
                ERROR_TYPE_AMOUNT -> {
                    // Lỗi: nhận diện được text nhưng không tìm thấy số tiền
                    tvErrorDesc.setText(R.string.voice_error_desc_amount)
                    tvErrorTipTitle.setText(R.string.voice_error_tip_title_amount)
                    tvErrorTip1.setText(R.string.voice_error_tip_amount_1) // "Hãy nói rõ số tiền"
                    tvErrorTip2.setText(R.string.voice_error_tip_amount_2) // "Ví dụ: ăn trưa 50 nghìn"
                    tvErrorTip3.setText(R.string.voice_error_tip_amount_3) // "Cần nêu đơn vị: nghìn, triệu"
                }
                else -> {
                    // Lỗi: không nhận diện được giọng nói
                    tvErrorDesc.setText(R.string.voice_error_desc_speech)
                    tvErrorTipTitle.setText(R.string.voice_error_tip_title_speech)
                    tvErrorTip1.setText(R.string.voice_error_tip_1) // "Nói rõ ràng, to hơn"
                    tvErrorTip2.setText(R.string.voice_error_tip_2) // "Di chuyển vào nơi yên tĩnh"
                    tvErrorTip3.setText(R.string.voice_error_tip_3) // "Kiểm tra micro"
                }
            }
        }
    }

    /**
     * Thiết lập các nút điều hướng:
     * - Đóng/Thử lại → pop về [VoiceInputFragment] (hoặc navigate nếu không còn trong stack)
     * - Nhập thủ công → [ManualInputFragment]
     */
    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            // Nút Đóng → quay về màn hình ghi âm
            btnClose.setOnSingleClickListener {
                val navController = findNavController()
                if (!navController.popBackStack(R.id.voiceInputFragment, false)) {
                    navController.navigate(R.id.action_voiceInputErrorFragment_to_voiceInputFragment)
                }
            }

            // Nút Thử lại → cũng quay về màn hình ghi âm
            btnRetry.setOnSingleClickListener {
                val navController = findNavController()
                if (!navController.popBackStack(R.id.voiceInputFragment, false)) {
                    navController.navigate(R.id.action_voiceInputErrorFragment_to_voiceInputFragment)
                }
            }

            // Nút Nhập thủ công → chuyển sang ManualInputFragment
            btnManualEntry.setOnSingleClickListener {
                findNavController().navigate(R.id.action_voiceInputErrorFragment_to_manualInputFragment)
            }
        }
    }

    companion object {
        /** Key để truyền loại lỗi qua Bundle */
        const val ARG_ERROR_TYPE = "errorType"

        /** Loại lỗi: không nhận diện được giọng nói */
        const val ERROR_TYPE_SPEECH = "speech"

        /** Loại lỗi: nhận diện được nhưng không tách được số tiền */
        const val ERROR_TYPE_AMOUNT = "amount"
    }
}
