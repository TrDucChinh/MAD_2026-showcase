package com.proptit.baseapp.ui.setting.language

import android.view.View
import com.proptit.baseapp.R
import com.proptit.baseapp.common.BasePrefers
import com.proptit.baseapp.databinding.LanguageItemBinding

import com.proptit.baseapp.ultis.Language
import com.proptit.baseapp.ultis.setOnSingleClickListener

import com.xwray.groupie.viewbinding.BindableItem
import timber.log.Timber

class LanguageItem(
    private val language: Language,
    private val onLanguageListener: OnLanguageListener,
    var defaultLocale: String? = null
) : BindableItem<LanguageItemBinding>() {

    interface OnLanguageListener {
        fun onChooseLanguage(language: Language, position: Int)
    }

    override fun getLayout(): Int = R.layout.language_item

    override fun initializeViewBinding(view: View): LanguageItemBinding =
        LanguageItemBinding.bind(view)

    override fun bind(viewBinding: LanguageItemBinding, position: Int) {
        viewBinding.languageNameTxt.text = language.name
        viewBinding.flagImg.setImageResource(language.image)

        val selectedLocate = BasePrefers.getPrefsInstance().locale
        val tmpSelected = if (defaultLocale == null) selectedLocate else defaultLocale

        Timber.tag("---${this@LanguageItem.javaClass.simpleName}").i("tmpSelected: $tmpSelected")
        Timber.tag("---${this@LanguageItem.javaClass.simpleName}").i("language: ${language.code}")

        if (tmpSelected == language.code) {
            viewBinding.checkbox.setImageResource(R.drawable.ic_seleted)
        } else {
            viewBinding.checkbox.setImageResource(R.drawable.ic_unchecked)
        }

        viewBinding.root.setOnSingleClickListener {
            onLanguageListener.onChooseLanguage(language, position)
        }
    }
}
