package com.proptit.baseapp.ui.setting.language
import com.proptit.baseapp.common.BasePrefers
import com.proptit.baseapp.common.BaseViewModel
import com.proptit.baseapp.ultis.Language
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class LanguageViewModel @Inject constructor(
    private val basePrefers: BasePrefers
): BaseViewModel() {
    var chosenLanguage: Language? = null
        set(value) {
            field = value
            basePrefers.locale = value?.code ?: "en"
        }
    var groupLocales = ArrayList<LanguageItem>()
}