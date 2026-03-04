package com.proptit.mad.ui.splash.firstlanguage

import android.annotation.SuppressLint
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.ui.setting.language.LanguageItem
import com.proptit.mad.ultis.safeNavigate
import com.proptit.mad.R
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.ultis.ContextUtils
import com.proptit.mad.ultis.Language
import com.proptit.mad.ultis.MyContextWrapper
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.databinding.FragmentFirstLanguageBinding
import com.proptit.mad.ui.setting.language.LanguageViewModel
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.visible
import com.xwray.groupie.GroupAdapter
import com.xwray.groupie.GroupieViewHolder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class FirstLanguage2Fragment : BaseFragment<FragmentFirstLanguageBinding, LanguageViewModel>(),
    LanguageItem.OnLanguageListener {

    @Inject
    lateinit var basePrefers: BasePrefers

    override val layoutId: Int
        get() = R.layout.fragment_first_language



    private val args: FirstLanguage2FragmentArgs by navArgs()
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
            confirmLanguage.visible()
            languageSettingRcv.apply {
                setHasFixedSize(false)
                requireContext {
                    layoutManager = LinearLayoutManager(it, RecyclerView.VERTICAL, false)
                }
                adapter = groupLanguage
                val layoutManager2 = this.layoutManager as LinearLayoutManager
                layoutManager2.scrollToPositionWithOffset(args.positionRcv, args.offset)
            }
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.confirmLanguage.setOnSingleClickListener {
            val newLocale =
                viewModel.chosenLanguage?.code ?: args.language
            basePrefers.locale =
                newLocale
            val wrapContext = context?.let { it1 ->
                MyContextWrapper.wrap(
                    it1, newLocale
                )
            }
            resources.updateConfiguration(
                wrapContext?.resources?.configuration, wrapContext?.resources?.displayMetrics
            )
            gotoOnboard()
        }
    }

    private fun gotoOnboard() {
        basePrefers.newUser = false
        safeNavigate(FirstLanguage2FragmentDirections.actionFirstLanguage2FragmentToOnboardFragment())
    }

    private fun initLanguage() {
        locales = ContextUtils.getLocalesListFirst(resources)
        locales.forEach {
            viewModel.groupLocales.add(LanguageItem(it, this, args.language))
        }
        groupLanguage.addAll(viewModel.groupLocales)
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onChooseLanguage(language: Language, position: Int) {
        viewModel.chosenLanguage = language
        groupLanguage.notifyDataSetChanged()
    }




}