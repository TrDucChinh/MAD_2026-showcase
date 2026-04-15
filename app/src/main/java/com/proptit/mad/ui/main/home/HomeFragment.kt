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
import com.proptit.mad.ui.toExpendUi
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import java.text.NumberFormat
import java.util.Locale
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
            rvLatestEntries.isNestedScrollingEnabled = true
        }
    }

    override fun setupData() {
        super.setupData()

        viewModel.totalIncome.observe(viewLifecycleOwner) { refreshOverviewCards() }
        viewModel.totalSpending.observe(viewLifecycleOwner) { refreshOverviewCards() }
        viewModel.monthlySpending.observe(viewLifecycleOwner) { refreshOverviewCards() }

        viewModel.recentTransactions.observe(viewLifecycleOwner) { transactions ->
            latestAdapter.submitList(transactions.map { it.toExpendUi() })
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnSavings.setOnSingleClickListener {
                findNavController().navigate(R.id.action_homeFragment_to_savingFragment)
            }
            btnAlert.setOnSingleClickListener {
                findNavController().navigate(R.id.budgetAlertCenterFragment)
            }
            btnBudget.setOnSingleClickListener {
                findNavController().navigate(R.id.budgetOverviewFragment)
            }
            btnViewAllTransactions.setOnSingleClickListener {
                findNavController().navigate(R.id.action_homeFragment_to_transactionListFragment)
            }
        }
    }

    private fun refreshOverviewCards() {
        overviewAdapter.submitList(
            listOf(
                OverviewCardUi(
                    title = getString(R.string.home_total_salary),
                    amount = formatAmount(viewModel.totalIncome.value ?: 0.0),
                    isGradient = false,
                ),
                OverviewCardUi(
                    title = getString(R.string.home_total_expense),
                    amount = formatAmount(viewModel.totalSpending.value ?: 0.0),
                    isGradient = true,
                    action = OverviewCardAction.OPEN_TOTAL_EXPENSE,
                ),
                OverviewCardUi(
                    title = getString(R.string.home_monthly_budget),
                    amount = formatAmount(viewModel.monthlySpending.value ?: 0.0),
                    isGradient = false,
                ),
            )
        )
    }

    /** Format số tiền sang dạng "10,000,000đ" */
    private fun formatAmount(amount: Double): String {
        val formatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))
        return "${formatter.format(amount.toLong())}đ"
    }

}
