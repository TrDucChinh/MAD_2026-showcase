package com.proptit.mad.ui.setting.language

import android.annotation.SuppressLint
import android.content.Intent
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.R
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentLanguageBinding
import com.proptit.mad.ultis.Constants
import com.proptit.mad.ultis.ContextUtils
import com.proptit.mad.ultis.Language
import com.proptit.mad.ultis.setOnSingleClickListener
import com.xwray.groupie.GroupAdapter
import com.xwray.groupie.GroupieViewHolder

class LanguageFragment : BaseFragmentNotRequireVM<FragmentLanguageBinding>(), LanguageItem.OnLanguageListener {

    override val layoutId: Int
        get() = R.layout.fragment_language

    private lateinit var groupLanguage: GroupAdapter<GroupieViewHolder>
    private lateinit var locales: ArrayList<Language>

    private val languageViewModel: LanguageViewModel by viewModels()

    override fun setupData() {
        super.setupData()
        groupLanguage = GroupAdapter()
        groupLanguage.clear()
        initLanguage()
    }

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            languageSettingRcv.apply {
                setHasFixedSize(false)
                requireContext {
                    layoutManager = LinearLayoutManager(it, RecyclerView.VERTICAL, false)
                }
                adapter = groupLanguage
            }
        }
    }

    override fun setupListener() {
        super.setupListener()

        binding?.confirmLanguage.setOnSingleClickListener {
            val newLocale = languageViewModel.chosenLanguage?.code
            val locale = BasePrefers.getPrefsInstance().locale
            if (locale != newLocale) {
                BasePrefers.getPrefsInstance().locale = newLocale ?: Constants.en
            }
            refreshLayout()
        }

        binding?.backBtn.setOnSingleClickListener {
            findNavController().navigateUp()
        }
    }

    private fun initLanguage() {
        locales = ContextUtils.getLocalesListFirst(resources)
        languageViewModel.groupLocales.addAll(locales.map {
            LanguageItem(it, this, BasePrefers.getPrefsInstance().locale)
        })
        languageViewModel.chosenLanguage = locales.firstOrNull { language ->
            language.code == BasePrefers.getPrefsInstance().locale
        }
        groupLanguage.addAll(languageViewModel.groupLocales)
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onChooseLanguage(language: Language, position: Int) {
        languageViewModel.chosenLanguage = language
        groupLanguage.notifyDataSetChanged()
    }

    private fun refreshLayout() {
        val intent = activity?.intent
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        intent?.let { startActivity(it) }
    }
}