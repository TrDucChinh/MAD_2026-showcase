package com.proptit.mad.ui

import androidx.navigation.fragment.findNavController
import androidx.lifecycle.lifecycleScope
import androidx.core.content.ContextCompat
import android.graphics.Color
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentExpendBinding
import com.proptit.mad.domain.repository.CategoryRepository
import com.proptit.mad.domain.repository.WalletRepository
import com.proptit.mad.ui.main.home.LatestEntryAdapter
import com.proptit.mad.ui.main.home.LatestEntryUi
import com.proptit.mad.ui.widget.ExpenseCategoryChartView
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToInt
import javax.inject.Inject

@AndroidEntryPoint
class ExpendFragment : BaseFragmentNotRequireVM<FragmentExpendBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_expend

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var categoryRepository: CategoryRepository

    @Inject
    lateinit var walletRepository: WalletRepository

    private val latestAdapter = LatestEntryAdapter()
    private var selectedTab: ExpendTab = ExpendTab.SPENDS
    private var categoriesLookup: Map<String, AppCategory> = emptyMap()
    private val selectedMonth = Calendar.getInstance()
    private var selectedDate: Calendar? = Calendar.getInstance()
    private var allExpenseTransactions: List<RecentTransaction> = emptyList()

    override fun setupUI() {
        super.setupUI()
        setupRecyclerView()
        loadCategories()
        observeExpenseTransactions()
        updateMonthUi()
        renderTab()
    }

    private fun setupRecyclerView() {
        binding?.rvExpends?.layoutManager = LinearLayoutManager(requireContext())
        binding?.rvExpends?.adapter = latestAdapter
        binding?.rvExpends?.isNestedScrollingEnabled = false
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnPrevMonth.setOnSingleClickListener {
                selectedMonth.add(Calendar.DAY_OF_MONTH, -7)
                updateMonthUi()
                renderMonthlyData()
            }
            btnNextMonth.setOnSingleClickListener {
                selectedMonth.add(Calendar.DAY_OF_MONTH, 7)
                updateMonthUi()
                renderMonthlyData()
            }
            tvTabSpends.setOnSingleClickListener {
                selectedTab = ExpendTab.SPENDS
                renderTab()
            }
            tvTabCategories.setOnSingleClickListener {
                selectedTab = ExpendTab.CATEGORIES
                renderTab()
            }
        }
    }

    private fun renderTab() {
        binding?.apply {
            val isSpends = selectedTab == ExpendTab.SPENDS
            tvTabSpends.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (isSpends) R.color.home_nav_active else R.color.home_tab_unselected,
                ),
            )
            tvTabCategories.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (isSpends) R.color.home_tab_unselected else R.color.home_nav_active,
                ),
            )
            vIndicatorSpends.visibility = android.view.View.VISIBLE
            vIndicatorCategories.visibility = android.view.View.VISIBLE
            vIndicatorSpends.setBackgroundColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (isSpends) R.color.home_nav_active else R.color.home_tab_unselected,
                ),
            )
            vIndicatorCategories.setBackgroundColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (isSpends) R.color.home_tab_unselected else R.color.home_nav_active,
                ),
            )
            layoutCategoriesChart.visibility =
                if (isSpends) android.view.View.GONE else android.view.View.VISIBLE
        }
    }

    private fun observeExpenseTransactions() {
        val uid = firebaseAuth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return
        lifecycleScope.launch {
            walletRepository.observeRecentTransactionsByType(uid, type = "expense", limit = 30).collect { list ->
                allExpenseTransactions = list
                renderMonthlyData()
            }
        }
    }

    private fun renderMonthlyData() {
        val month = selectedMonth.get(Calendar.MONTH) + 1
        val year = selectedMonth.get(Calendar.YEAR)
        val monthly = allExpenseTransactions.filter { it.isInMonth(month, year) }
        latestAdapter.submitList(monthly.map { it.toExpendUi() })
        bindCategoryChart(monthly)
        binding?.tvTotalMonthAmount?.text = formatVnd(monthly.sumOf { it.amount })
    }

    private fun bindCategoryChart(transactions: List<RecentTransaction>) {
        val fallbackPalette = listOf(
            ContextCompat.getColor(requireContext(), R.color.home_blue_gradient_end),
            0xFF57A4F2.toInt(),
            0xFFA0CCF8.toInt(),
        )
        val slices = buildSlicesFromData(transactions, fallbackPalette)

        binding?.viewCategoryChart?.setSegments(
            slices.map {
                ExpenseCategoryChartView.Segment(
                    percent = it.percent,
                    color = it.color,
                    label = "${it.percent.roundToInt()}%",
                )
            },
        )

        bindLegend(slices)
    }

    private fun buildSlicesFromData(transactions: List<RecentTransaction>, palette: List<Int>): List<ChartSlice> {
        if (transactions.isEmpty()) return emptyList()
        val grouped = transactions
            .groupBy { normalizeCategory(it.categoryId) }
            .mapValues { entry -> entry.value.sumOf { it.amount.toDouble() } }
            .filterValues { it > 0.0 }
            .toList()
            .sortedByDescending { it.second }
        val total = grouped.sumOf { it.second }
        if (grouped.isEmpty() || total <= 0.0) return emptyList()
        return grouped.take(3).mapIndexed { index, (name, value) ->
            ChartSlice(
                name = resolveCategoryDisplayName(name),
                percent = ((value / total) * 100.0).toFloat(),
                color = resolveCategoryColor(name, palette[index % palette.size]),
            )
        }
    }

    private fun loadCategories() {
        val uid = firebaseAuth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return
        lifecycleScope.launch {
            val categories = categoryRepository.getCategoriesForUser(uid)
            categoriesLookup = categories.flatMap { category ->
                listOf(
                    rawKey(category.id) to category,
                    normalizeKey(category.id) to category,
                    rawKey(category.name) to category,
                    normalizeKey(category.name) to category,
                )
            }.toMap()
            renderMonthlyData()
        }
    }

    private fun bindLegend(slices: List<ChartSlice>) {
        val labels = listOf(binding?.tvLegend1, binding?.tvLegend2, binding?.tvLegend3)
        labels.forEachIndexed { index, textView ->
            val slice = slices.getOrNull(index)
            if (slice == null) {
                textView?.text = ""
                textView?.setTextColor(ContextCompat.getColor(requireContext(), R.color.home_tab_unselected))
            } else {
                textView?.text = "${slice.name} ${slice.percent.roundToInt()}%"
                textView?.setTextColor(slice.color)
            }
        }
    }

    private fun normalizeCategory(raw: String): String {
        val value = raw.trim()
        return if (value.isEmpty()) "Khác" else value
    }

    private fun resolveCategoryDisplayName(raw: String): String {
        categoriesLookup[rawKey(raw)]?.name?.let { return it }
        categoriesLookup[normalizeKey(raw)]?.name?.let { return it }

        val normalized = normalizeKey(raw).removePrefix("cat ")
        return when (normalized) {
            "travel", "du lich" -> "Du lịch"
            "food", "an uong", "fnb" -> "Ăn uống"
            "shopping", "mua sam" -> "Mua sắm"
            "transport", "di lai", "di chuyen" -> "Đi lại"
            "housing", "nha o" -> "Nhà ở"
            "health", "suc khoe" -> "Sức khỏe"
            "entertainment", "giai tri" -> "Giải trí"
            "utilities", "hoa don", "tien ich" -> "Hóa đơn"
            "other", "others", "khac" -> "Khác"
            else -> raw.replace("_", " ").removePrefix("CAT ").trim()
        }
    }

    private fun resolveCategoryColor(raw: String, fallback: Int): Int {
        val colorHex = categoriesLookup[normalizeKey(raw)]?.color.orEmpty()
        return runCatching { Color.parseColor(colorHex) }.getOrElse { fallback }
    }

    private fun normalizeKey(input: String): String {
        return input.trim().lowercase().replace("_", " ")
    }

    private fun rawKey(input: String): String {
        return input.trim().lowercase()
    }

    private fun updateMonthUi() {
        val month = selectedMonth.get(Calendar.MONTH) + 1
        val year = selectedMonth.get(Calendar.YEAR)
        binding?.tvMonthYear?.text = getString(R.string.manual_month_year, month, year)
        binding?.renderWeekPreview(selectedMonth, selectedDate, requireContext()) { day ->
            selectedDate = (day.clone() as Calendar)
            selectedMonth.set(Calendar.YEAR, day.get(Calendar.YEAR))
            selectedMonth.set(Calendar.MONTH, day.get(Calendar.MONTH))
            selectedMonth.set(Calendar.DAY_OF_MONTH, day.get(Calendar.DAY_OF_MONTH))
            updateMonthUi()
            renderMonthlyData()
        }
    }

    private enum class ExpendTab {
        SPENDS,
        CATEGORIES,
    }

    private data class ChartSlice(
        val name: String,
        val percent: Float,
        val color: Int,
    )
}