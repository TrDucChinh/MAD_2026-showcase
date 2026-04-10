package com.proptit.mad.ui.main.inputmethod

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.proptit.mad.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class AiProcessingViewModel @Inject constructor() : BaseViewModel() {

    private val _previewText = MutableLiveData("")
    val previewText: LiveData<String> = _previewText

    fun setPreviewText(text: String) {
        _previewText.value = text
    }
}

