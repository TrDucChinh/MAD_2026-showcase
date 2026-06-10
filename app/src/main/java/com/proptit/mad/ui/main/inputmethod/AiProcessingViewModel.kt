package com.proptit.mad.ui.main.inputmethod

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.proptit.mad.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * ViewModel của [AiProcessingFragment] – màn hình loading AI xử lý.
 *
 * Lưu trữ văn bản preview để hiển thị cho user thấy văn bản đang được "xử lý".
 * Không có logic phức tạp – đây là ViewModel đơn giản nhất trong luồng Voice.
 *
 * Inject bởi Hilt, lifecycle gắn với Fragment.
 */
@HiltViewModel
class AiProcessingViewModel @Inject constructor() : BaseViewModel() {

    /**
     * Văn bản nhận diện từ [VoiceInputFragment], dùng để hiển thị preview
     * trên màn hình loading (cho user thấy hệ thống đã nhận được gì).
     */
    private val _previewText = MutableLiveData("")
    val previewText: LiveData<String> = _previewText

    /**
     * Lưu văn bản preview vào state.
     * Gọi bởi [AiProcessingFragment.setupData] với văn bản nhận từ Bundle.
     *
     * @param text văn bản nhận diện giọng nói từ [VoiceInputFragment]
     */
    fun setPreviewText(text: String) {
        _previewText.value = text
    }
}
