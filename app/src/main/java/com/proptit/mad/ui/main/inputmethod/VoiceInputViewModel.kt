package com.proptit.mad.ui.main.inputmethod

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.proptit.mad.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class VoiceInputViewModel @Inject constructor() : BaseViewModel() {

	private val _isListening = MutableLiveData(false)
	val isListening: LiveData<Boolean> = _isListening

	private val _recognizedText = MutableLiveData("")
	val recognizedText: LiveData<String> = _recognizedText

	private val _statusMessage = MutableLiveData<Int>()
	val statusMessage: LiveData<Int> = _statusMessage

	fun setListening(isListening: Boolean) {
		_isListening.value = isListening
	}

	fun setRecognizedText(text: String) {
		_recognizedText.value = text
	}

	fun setStatusMessage(messageRes: Int) {
		_statusMessage.value = messageRes
	}

	fun resetForIdleState() {
		_isListening.value = false
		_recognizedText.value = ""
		_statusMessage.value = com.proptit.mad.R.string.voice_input_desc
	}
}


