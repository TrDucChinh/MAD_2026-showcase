package com.proptit.mad.ui

import androidx.navigation.fragment.findNavController
import androidx.lifecycle.lifecycleScope
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.proptit.mad.domain.usecase.ExpendUseCases
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.data.local.entity.ExpendEntity
import com.proptit.mad.databinding.FragmentExpendBinding
import com.proptit.mad.ui.main.home.LatestEntryAdapter
import com.proptit.mad.ui.main.home.LatestEntryUi
import com.proptit.mad.ui.widget.ExpenseCategoryChartView
import com.proptit.mad.ultis.bindFooterNavigation
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.syncFooterTabHighlight

import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import javax.inject.Inject

@AndroidEntryPoint
class ExpendFragment : BaseFragmentNotRequireVM<FragmentExpendBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_expend

    @Inject
    lateinit var expendUseCases: ExpendUseCases

    private val latestAdapter = LatestEntryAdapter()
    private var selectedTab: ExpendTab = ExpendTab.SPENDS

    override fun setupUI() {
        super.setupUI()
        setupRecyclerView()
        setupStaticData()
        observeExpendsForFutureSync()
        renderTab()
    }

    private fun setupRecyclerView() {
        binding?.rvExpends?.layoutManager = LinearLayoutManager(requireContext())
        binding?.rvExpends?.adapter = latestAdapter
        binding?.rvExpends?.isNestedScrollingEnabled = false
    }

    override fun onResume() {
        super.onResume()
        binding?.includeBottomFooter?.syncFooterTabHighlight(findNavController().currentDestination?.id)
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            includeBottomFooter.bindFooterNavigation(findNavController())
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnPrevMonth.setOnSingleClickListener { }
            btnNextMonth.setOnSingleClickListener { }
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
                    if (isSpends) R.color.home_text_title else R.color.home_tab_unselected,
                ),
            )
            tvTabCategories.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (isSpends) R.color.home_tab_unselected else R.color.home_text_title,
                ),
            )
            vIndicatorSpends.visibility = if (isSpends) android.view.View.VISIBLE else android.view.View.GONE
            vIndicatorCategories.visibility = if (isSpends) android.view.View.GONE else android.view.View.VISIBLE
            layoutCategoriesChart.visibility =
                if (isSpends) android.view.View.GONE else android.view.View.VISIBLE
        }
    }

    private fun setupStaticData() {
        latestAdapter.submitList(
            listOf(
                LatestEntryUi(
                    categoryName = "Ăn uống",
                    dateLabel = "20 Thg 2 2024",
                    amountSigned = "+50,000đ",
                    paymentMethod = "Google Pay",
                    categoryIcon = R.drawable.ic_entry_food,
                ),
                LatestEntryUi(
                    categoryName = "Uber",
                    dateLabel = "13 Thg 3 2024",
                    amountSigned = "-50,000đ",
                    paymentMethod = "Tiền mặt",
                    categoryIcon = R.drawable.ic_entry_transport,
                ),
                LatestEntryUi(
                    categoryName = "Mua sắm",
                    dateLabel = "11 Thg 3 2024",
                    amountSigned = "-5,000,000đ",
                    paymentMethod = "Ví Paytm",
                    categoryIcon = R.drawable.ic_entry_shopping,
                ),
            ),
        )
    }

    @Suppress("unused")
    private fun observeExpendsForFutureSync() {
        lifecycleScope.launch {
            expendUseCases.getAll().collect { expends: List<ExpendEntity> ->
                bindCategoryChart(expends)
            }
        }
    }

    private fun bindCategoryChart(expends: List<ExpendEntity>) {
        val palette = listOf(
            ContextCompat.getColor(requireContext(), R.color.home_blue_gradient_end),
            0xFF57A4F2.toInt(),
            0xFFA0CCF8.toInt(),
        )
        val defaults = listOf(
            ChartSlice("Ăn uống", 60f, palette[0]),
            ChartSlice("Nhà ở", 10f, palette[1]),
            ChartSlice("Mua sắm", 30f, palette[2]),
        )
        val slices = buildSlicesFromData(expends, palette).ifEmpty { defaults }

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

    private fun buildSlicesFromData(expends: List<ExpendEntity>, palette: List<Int>): List<ChartSlice> {
        if (expends.isEmpty()) return emptyList()
        val grouped = expends
            .groupBy { normalizeCategory(it.category) }
            .mapValues { entry -> entry.value.sumOf { abs(it.amount) } }
            .filterValues { it > 0.0 }
            .toList()
            .sortedByDescending { it.second }
            .take(3)
        val total = grouped.sumOf { it.second }
        if (grouped.isEmpty() || total <= 0.0) return emptyList()
        return grouped.mapIndexed { index, (name, value) ->
            ChartSlice(
                name = name,
                percent = ((value / total) * 100.0).toFloat(),
                color = palette[index % palette.size],
            )
        }
    }

    private fun bindLegend(slices: List<ChartSlice>) {
        val labels = listOf(binding?.tvLegend1, binding?.tvLegend2, binding?.tvLegend3)
        labels.forEachIndexed { index, textView ->
            val slice = slices.getOrNull(index)
            if (slice == null) {
                textView?.text = "-"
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