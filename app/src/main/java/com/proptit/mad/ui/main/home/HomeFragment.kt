package com.proptit.mad.ui.main.home

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.core.mediaplayer.MediaPlayerHelper
import com.proptit.mad.databinding.FragmentHomeBinding
import com.proptit.mad.ultis.bindFooterNavigation
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.syncFooterTabHighlight
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding, HomeViewModel>() {

    @Inject
    lateinit var mediaPlayerHelper: MediaPlayerHelper

    override val layoutId: Int
        get() = R.layout.fragment_home
    override val viewModel: HomeViewModel by viewModels()

    private val overviewAdapter = OverviewCardAdapter { card ->
        if (card.action == OverviewCardAction.OPEN_TOTAL_EXPENSE) {
            findNavController().navigate(R.id.action_homeFragment_to_expendFragment)
        }
    }
    private val latestAdapter = LatestEntryAdapter()

    companion object {
        fun newInstance(): HomeFragment {
            val args = Bundle()
            val fragment = HomeFragment()
            fragment.arguments = args
            return fragment
        }

        var isShowDialogForceUpdate: Boolean? = true
    }

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            rvOverviewCards.layoutManager = LinearLayoutManager(
                requireContext(),
                RecyclerView.HORIZONTAL,
                false,
            )
            rvOverviewCards.adapter = overviewAdapter
            rvOverviewCards.setHasFixedSize(false)

            rvLatestEntries.layoutManager = LinearLayoutManager(requireContext())
            rvLatestEntries.adapter = latestAdapter
            rvLatestEntries.isNestedScrollingEnabled = false

            overviewAdapter.submitList(sampleOverviewCards())
            latestAdapter.submitList(sampleLatestEntries())
        }
    }

    override fun setupData() {
        super.setupData()
    }

    override fun onResume() {
        super.onResume()
        binding?.includeBottomFooter?.syncFooterTabHighlight(findNavController().currentDestination?.id)
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            includeBottomFooter.bindFooterNavigation(findNavController())
            btnSavings.setOnSingleClickListener { }
            btnAlert.setOnSingleClickListener { }
            btnBudget.setOnSingleClickListener { }
            btnLatestMenu.setOnSingleClickListener { }
        }
    }

    private fun sampleOverviewCards(): List<OverviewCardUi> = listOf(
        OverviewCardUi(
            title = getString(R.string.home_total_salary),
            amount = "10,000,000đ",
            isGradient = false,
        ),
        OverviewCardUi(
            title = getString(R.string.home_total_expense),
            amount = "5,050,000đ",
            isGradient = true,
            action = OverviewCardAction.OPEN_TOTAL_EXPENSE,
        ),
        OverviewCardUi(
            title = getString(R.string.home_monthly_budget),
            amount = "2,500,000đ",
            isGradient = false,
        ),
    )

    private fun sampleLatestEntries(): List<LatestEntryUi> = listOf(
        LatestEntryUi(
            categoryName = getString(R.string.home_category_food),
            dateLabel = "20 Thg 2 2024",
            amountSigned = "+200,000đ",
            paymentMethod = getString(R.string.home_payment_google_pay),
            categoryIcon = R.drawable.ic_entry_food,
        ),
        LatestEntryUi(
            categoryName = getString(R.string.home_category_transport),
            dateLabel = "13 Thg 3 2024",
            amountSigned = "-50,000đ",
            paymentMethod = getString(R.string.home_payment_cash),
            categoryIcon = R.drawable.ic_entry_transport,
        ),
        LatestEntryUi(
            categoryName = getString(R.string.home_category_shopping),
            dateLabel = "11 Thg 3 2024",
            amountSigned = "-5,000,000đ",
            paymentMethod = getString(R.string.home_payment_paytm),
            categoryIcon = R.drawable.ic_entry_shopping,
        ),
    )
}
