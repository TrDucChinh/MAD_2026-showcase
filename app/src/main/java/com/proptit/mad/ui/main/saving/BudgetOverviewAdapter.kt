package com.proptit.mad.ui.main.saving

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.R
import com.proptit.mad.databinding.ItemBudgetOverviewBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import java.text.NumberFormat
import java.util.Locale

data class BudgetOverviewUi(
    val id: String,
    val categoryName: String,
    val period: String,
    val usedAmount: Double,
    val totalAmount: Double,
)

class BudgetOverviewAdapter(
    private val onItemClick: (BudgetOverviewUi) -> Unit,
) : RecyclerView.Adapter<BudgetOverviewAdapter.VH>() {

    private val items = mutableListOf<BudgetOverviewUi>()
    private val currencyFormatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))

    fun submitList(newItems: List<BudgetOverviewUi>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val inflater = LayoutInflater.from(parent.context)
        return VH(ItemBudgetOverviewBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class VH(
        private val binding: ItemBudgetOverviewBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: BudgetOverviewUi) {
            val ratio = if (item.totalAmount <= 0) 0.0 else item.usedAmount / item.totalAmount
            val percent = (ratio * 100).toInt().coerceAtLeast(0)
            val progress = percent.coerceAtMost(100)
            val usedText = currencyFormatter.format(item.usedAmount.toLong())
            val totalText = currencyFormatter.format(item.totalAmount.toLong())
            val isExceeded = percent >= 100
            binding.tvBudgetCategory.text = item.categoryName
            binding.tvBudgetPeriod.text = item.period
            binding.tvBudgetUsage.text = "Sử dụng ${usedText}d / ${totalText}d"
            binding.tvBudgetPercent.text = "${percent}%"
            binding.tvBudgetPercent.setTextColor(
                ContextCompat.getColor(
                    binding.root.context,
                    if (isExceeded) R.color.secondaryDangerC else R.color.home_nav_active,
                ),
            )
            binding.progressBudget.progressTintList = ContextCompat.getColorStateList(
                binding.root.context,
                if (isExceeded) R.color.secondaryDangerC else R.color.home_nav_active,
            )
            binding.progressBudget.progress = progress
            binding.root.setOnSingleClickListener { onItemClick(item) }
        }
    }
}
