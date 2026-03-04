package com.proptit.mad.ui.setting.language
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.common.BaseViewModel
import com.proptit.mad.ultis.Language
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