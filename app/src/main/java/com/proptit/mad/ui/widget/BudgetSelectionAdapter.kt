package com.proptit.mad.ui.widget

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.databinding.ItemBudgetSelectionBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import java.text.NumberFormat
import java.util.Locale

class BudgetSelectionAdapter(
    private val onItemClick: (BudgetOption) -> Unit
) : RecyclerView.Adapter<BudgetSelectionAdapter.VH>() {

    private val items = mutableListOf<BudgetOption>()
    private val currencyFormatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))

    fun submitList(newItems: List<BudgetOption>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val inflater = LayoutInflater.from(parent.context)
        return VH(ItemBudgetSelectionBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class VH(
        private val binding: ItemBudgetSelectionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: BudgetOption) {
            val displayName = item.budgetName.ifBlank { "Ngân sách" }
            val period = "${item.fromDate.toDisplayDate()} - ${item.toDate.toDisplayDate()}"
            val usedText = currencyFormatter.format(item.usedAmount.toLong())
            val totalText = currencyFormatter.format(item.amount.toLong())
            val percent = if (item.amount > 0) {
                ((item.usedAmount / item.amount) * 100).toInt().coerceAtLeast(0)
            } else 0

            binding.tvBudgetName.text = displayName
            binding.tvBudgetPeriod.text = period
            binding.tvBudgetUsage.text = "$usedText / $totalText đ"
            binding.tvBudgetPercent.text = "$percent%"
            binding.progressBudget.progress = percent.coerceAtMost(100)

            binding.root.setOnSingleClickListener { onItemClick(item) }
        }

        private fun String.toDisplayDate(): String {
            val parts = split("-")
            if (parts.size != 3) return this
            return "${parts[2]}/${parts[1]}/${parts[0]}"
        }
    }
}
