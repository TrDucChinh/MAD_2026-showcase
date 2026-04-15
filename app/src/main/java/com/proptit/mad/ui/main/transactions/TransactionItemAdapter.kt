package com.proptit.mad.ui.main.transactions

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.databinding.ItemTransactionBinding

data class TransactionItemUi(
    val id: String,
    val title: String,
    val dateLabel: String,
    val amountSigned: String,
    val paymentMethod: String,
    @DrawableRes val iconRes: Int,
)

class TransactionItemAdapter(
    private val onItemClick: ((TransactionItemUi) -> Unit)? = null,
) : ListAdapter<TransactionItemUi, TransactionItemAdapter.VH>(
    object : DiffUtil.ItemCallback<TransactionItemUi>() {
        override fun areItemsTheSame(oldItem: TransactionItemUi, newItem: TransactionItemUi) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: TransactionItemUi, newItem: TransactionItemUi) = oldItem == newItem
    },
) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemTransactionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position), onItemClick)
    }

    class VH(private val binding: ItemTransactionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TransactionItemUi, onItemClick: ((TransactionItemUi) -> Unit)?) {
            binding.tvCategory.text = item.title
            binding.tvDate.text = item.dateLabel
            binding.tvAmount.text = item.amountSigned
            binding.tvPayment.text = item.paymentMethod
            binding.ivCategory.setImageResource(item.iconRes)
            binding.root.setOnClickListener { onItemClick?.invoke(item) }
        }
    }
}
