package com.proptit.baseapp.ui.splash.firstlanguage

import android.annotation.SuppressLint
import android.view.View
import androidx.fragment.app.viewModels
import androidx.navigation.NavOptions
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView


import com.proptit.baseapp.ui.setting.language.LanguageItem

import com.proptit.baseapp.R
import com.proptit.baseapp.common.BasePrefers
import com.proptit.baseapp.common.fragment.BaseFragment
import com.proptit.baseapp.databinding.FragmentFirstLanguageBinding
import com.proptit.baseapp.ui.setting.language.LanguageViewModel
import com.proptit.baseapp.ultis.ContextUtils
import com.proptit.baseapp.ultis.Language
import com.proptit.baseapp.ultis.findNavControllerSafely
import com.xwray.groupie.GroupAdapter
import com.xwray.groupie.GroupieViewHolder
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class FirstLanguageFragment : BaseFragment<FragmentFirstLanguageBinding, LanguageViewModel>(),
    LanguageItem.OnLanguageListener {

    @Inject
    lateinit var basePrefers: BasePrefers

    override val layoutId: Int
        get() = R.layout.fragment_first_language

    private lateinit var groupLanguage: GroupAdapter<GroupieViewHolder>
    private lateinit var locales: ArrayList<Language>

    override val viewModel: LanguageViewModel by viewModels()
    private var canReloadAd = false

    override fun setupData() {
        super.setupData()
        groupLanguage = GroupAdapter()
        groupLanguage.clear()
        viewModel.groupLocales.clear()
        initLanguage()
    }

    override fun onStart() {
        super.onStart()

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

    private fun initLanguage() {
        locales = ContextUtils.getLocalesListFirst(resources)
        locales.forEach {
            viewModel.groupLocales.add(LanguageItem(it, this, "abcdefg"))
        }
        groupLanguage.addAll(viewModel.groupLocales)
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onChooseLanguage(language: Language, position: Int) {
        viewModel.chosenLanguage = language
        groupLanguage.notifyDataSetChanged()
        val navOptions = NavOptions.Builder()
            .setEnterAnim(0)
            .setExitAnim(0)
            .setPopEnterAnim(0)
            .setPopExitAnim(0)
            .setPopUpTo(R.id.firstLanguageFragment, true)
            .build()

        val layoutManager = binding?.languageSettingRcv?.layoutManager as LinearLayoutManager
        val firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition()

        val offsetView = binding?.languageSettingRcv?.getChildAt(0)
        val scrollOffsetY = if (offsetView != null) offsetView.top else 0

        findNavControllerSafely()?.navigate(
            FirstLanguageFragmentDirections.Companion.actionFirstLanguageFragmentToFirstLanguage2Fragment(
                language.code,
                firstVisibleItemPosition,
                scrollOffsetY
            ), navOptions
        )
    }


}