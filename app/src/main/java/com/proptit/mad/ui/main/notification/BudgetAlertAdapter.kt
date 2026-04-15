package com.proptit.mad.ui.main.notification

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.databinding.ItemBudgetAlertBinding
import com.proptit.mad.ultis.setOnSingleClickListener

data class BudgetAlertUi(
    val id: String,
    val title: String,
    val message: String,
    val percent: Int,
    val createdAt: Long,
    val isRead: Boolean,
)

class BudgetAlertAdapter(
    private val onClick: (BudgetAlertUi) -> Unit,
) : RecyclerView.Adapter<BudgetAlertAdapter.VH>() {

    private val items = mutableListOf<BudgetAlertUi>()

    fun submitList(newItems: List<BudgetAlertUi>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val inflater = LayoutInflater.from(parent.context)
        return VH(ItemBudgetAlertBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class VH(private val binding: ItemBudgetAlertBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: BudgetAlertUi) {
            binding.tvAlertTitle.text = item.title
            binding.tvAlertMessage.text = item.message
            binding.tvAlertPercent.text = "${item.percent}%"
            binding.viewUnreadDot.visibility = if (item.isRead) android.view.View.GONE else android.view.View.VISIBLE
            binding.root.setOnSingleClickListener { onClick(item) }
        }
    }
}
