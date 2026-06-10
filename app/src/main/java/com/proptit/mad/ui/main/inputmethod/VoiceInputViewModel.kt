package com.proptit.mad.ui.main.inputmethod

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.proptit.mad.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * ViewModel quản lý trạng thái UI của màn hình ghi âm giọng nói [VoiceInputFragment].
 *
 * Không chứa business logic – chỉ lưu state đơn giản:
 * - Đang lắng nghe hay không
 * - Văn bản đã nhận diện được (partial hoặc final)
 * - Thông điệp trạng thái hiển thị cho user
 *
 * Inject bởi Hilt, lifecycle gắn với Fragment.
 */
@HiltViewModel
class VoiceInputViewModel @Inject constructor() : BaseViewModel() {

    // ──────────────────────── State ─────────────────────────

    /**
     * Trạng thái đang ghi âm.
     * - `true`: SpeechRecognizer đang lắng nghe
     * - `false`: idle hoặc đã dừng
     */
    private val _isListening = MutableLiveData(false)
    val isListening: LiveData<Boolean> = _isListening

    /**
     * Văn bản nhận diện được (partial hoặc final).
     * Cập nhật realtime từ [RecognitionListener.onPartialResults] và [RecognitionListener.onResults].
     */
    private val _recognizedText = MutableLiveData("")
    val recognizedText: LiveData<String> = _recognizedText

    /**
     * String resource ID của thông điệp trạng thái hiển thị trên màn hình.
     * Ví dụ: R.string.voice_input_listening, R.string.voice_input_processing
     */
    private val _statusMessage = MutableLiveData<Int>()
    val statusMessage: LiveData<Int> = _statusMessage

    // ──────────────────────── Actions ─────────────────────────

    /**
     * Cập nhật trạng thái đang lắng nghe.
     * @param isListening true nếu đang ghi âm, false nếu đã dừng
     */
    fun setListening(isListening: Boolean) {
        _isListening.value = isListening
    }

    /**
     * Lưu văn bản nhận diện được từ SpeechRecognizer.
     * @param text chuỗi văn bản (có thể là partial)
     */
    fun setRecognizedText(text: String) {
        _recognizedText.value = text
    }

    /**
     * Cập nhật thông điệp trạng thái.
     * @param messageRes String resource ID cần hiển thị
     */
    fun setStatusMessage(messageRes: Int) {
        _statusMessage.value = messageRes
    }

    /**
     * Đặt lại toàn bộ state về trạng thái idle ban đầu.
     * Gọi trong [VoiceInputFragment.setupData] để đảm bảo màn hình sạch khi re-enter.
     */
    fun resetForIdleState() {
        _isListening.value = false
        _recognizedText.value = ""
        _statusMessage.value = com.proptit.mad.R.string.voice_input_desc
    }
}
