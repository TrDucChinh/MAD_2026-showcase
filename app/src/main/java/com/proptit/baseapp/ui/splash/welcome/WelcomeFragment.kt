package com.proptit.baseapp.ui.splash.welcome

import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.proptit.baseapp.R
import com.proptit.baseapp.common.BasePrefers
import com.proptit.baseapp.common.fragment.BaseFragment

import com.proptit.baseapp.databinding.FragmentWelcomeBinding
import com.proptit.baseapp.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.random.Random

@AndroidEntryPoint
class WelcomeFragment : BaseFragment<FragmentWelcomeBinding, WelcomeViewModel>() {
    @Inject
    lateinit var basePrefers: BasePrefers

    override val layoutId: Int
        get() = R.layout.fragment_welcome

    override val viewModel: WelcomeViewModel by viewModels()
    private lateinit var adapter: WelcomeAdapter

    override fun setupUI() {
        super.setupUI()
        binding?.enableContinue = false
        adapter = WelcomeAdapter().apply {
            onItemClick = { item, pos ->
                viewModel.selectCategory(pos)
            }
        }

        viewModel.categoriesLiveData.observe(viewLifecycleOwner) { listCategory ->
            adapter.submitList(listCategory)
            val enableBtnContinue = listCategory.any { it.isSelected }
            binding?.enableContinue = enableBtnContinue
        }

        binding?.title?.setOnSingleClickListener {
            val random = Random.nextInt(0, 7)
            viewModel.removeAt(random)
            toast(random.toString())
        }
        binding?.rv?.adapter = adapter
        viewModel.fetchCategories()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            continueButton.setOnSingleClickListener {
                goToHome()
            }
        }
    }

    private fun goToHome() {
        basePrefers.doneWelcome = true
        findNavController().navigate(R.id.homeFragment)
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}
