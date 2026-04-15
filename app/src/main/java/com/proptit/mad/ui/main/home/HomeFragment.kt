package com.proptit.mad.ui.main.home

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.core.mediaplayer.MediaPlayerHelper
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.databinding.FragmentHomeBinding
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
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
    private var categoriesById: Map<String, AppCategory> = emptyMap()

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
        viewModel.categories.observe(viewLifecycleOwner) { categories ->
            categoriesById = categories.associateBy { it.id }
            latestAdapter.submitList(viewModel.recentTransactions.value.orEmpty().map { it.toUi(categoriesById) })
        }

        viewModel.recentTransactions.observe(viewLifecycleOwner) { transactions ->
            latestAdapter.submitList(transactions.map { it.toUi(categoriesById) })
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
            btnLatestMenu.setOnSingleClickListener { }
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

    /** Chuyển domain model → UI model cho adapter */
    private fun RecentTransaction.toUi(categories: Map<String, AppCategory>): LatestEntryUi {
        val sign = if (type == "income") "+" else "-"
        val amountStr = "$sign${formatAmount(amount.toDouble())}"

        // "YYYY-MM-DD" → "dd Thg MM YYYY"
        val dateLabel = runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val out = SimpleDateFormat("dd 'Thg' MM yyyy", Locale.getDefault())
            out.format(sdf.parse(date) ?: Date())
        }.getOrElse { date }

        val matchedCategory = categories[categoryId]
            ?: categories.values.firstOrNull { it.name.equals(categoryId, ignoreCase = true) }
        val displayName = merchant.ifBlank {
            matchedCategory?.name ?: categoryId.ifBlank { note }
        }
        val icon = categoryToIcon(matchedCategory?.icon ?: matchedCategory?.name ?: categoryId)

        return LatestEntryUi(
            id            = id,
            categoryName  = displayName,
            dateLabel     = dateLabel,
            amountSigned  = amountStr,
            paymentMethod = paymentMethod.ifBlank { source },
            categoryIcon  = icon,
        )
    }

    /** Map category name → icon drawable (fallback ic_entry_shopping) */
    private fun categoryToIcon(category: String): Int {
        val key = category.trim().lowercase(Locale.getDefault())
        return when {
            key.contains("ăn") || key.contains("an uong") || key.contains("food") || key.contains("restaurant") ->
                R.drawable.ic_entry_food
            key.contains("đi lại") || key.contains("di lai") || key.contains("transport") || key.contains("car") ->
                R.drawable.ic_entry_transport
            else -> R.drawable.ic_entry_shopping
        }
    }
}
