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
            rvLatestEntries.isNestedScrollingEnabled = false

            latestAdapter.submitList(sampleLatestEntries())
        }
    }

    override fun setupData() {
        super.setupData()

        // Observe tổng thu nhập
        viewModel.totalIncome.observe(viewLifecycleOwner) { income ->
            refreshOverviewCards(
                income = income,
                totalSpending = viewModel.totalSpending.value ?: 0.0,
                monthlySpending = viewModel.monthlySpending.value ?: 0.0,
            )
        }

        // Observe tổng chi tiêu (từ wallet)
        viewModel.totalSpending.observe(viewLifecycleOwner) { spending ->
            refreshOverviewCards(
                income = viewModel.totalIncome.value ?: 0.0,
                totalSpending = spending,
                monthlySpending = viewModel.monthlySpending.value ?: 0.0,
            )
        }

        // Observe chi tiêu tháng
        viewModel.monthlySpending.observe(viewLifecycleOwner) { monthly ->
            refreshOverviewCards(
                income = viewModel.totalIncome.value ?: 0.0,
                totalSpending = viewModel.totalSpending.value ?: 0.0,
                monthlySpending = monthly,
            )
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnSavings.setOnSingleClickListener {
                findNavController().navigate(R.id.action_homeFragment_to_savingFragment)
            }
            btnAlert.setOnSingleClickListener { }
            btnBudget.setOnSingleClickListener {
                findNavController().navigate(R.id.action_homeFragment_to_addBudgetFragment)
            }
            btnLatestMenu.setOnSingleClickListener { }
        }
    }

    private fun refreshOverviewCards(
        income: Double,
        totalSpending: Double,
        monthlySpending: Double,
    ) {
        overviewAdapter.submitList(
            listOf(
                OverviewCardUi(
                    title = getString(R.string.home_total_salary),
                    amount = formatAmount(income),
                    isGradient = false,
                ),
                OverviewCardUi(
                    title = getString(R.string.home_total_expense),
                    amount = formatAmount(totalSpending),
                    isGradient = true,
                    action = OverviewCardAction.OPEN_TOTAL_EXPENSE,
                ),
                OverviewCardUi(
                    title = getString(R.string.home_monthly_budget),
                    amount = formatAmount(monthlySpending),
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
