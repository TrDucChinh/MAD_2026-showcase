package com.proptit.mad.ui.main.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.databinding.ItemLatestEntryBinding

data class LatestEntryUi(
    val id: String,
    val categoryName: String,
    val dateLabel: String,
    val amountSigned: String,
    val paymentMethod: String,
    @DrawableRes val categoryIcon: Int,
)

class LatestEntryAdapter(
    private val onItemClick: ((LatestEntryUi) -> Unit)? = null,
    private val onItemLongClick: ((LatestEntryUi) -> Unit)? = null,
) : ListAdapter<LatestEntryUi, LatestEntryAdapter.VH>(
    object : DiffUtil.ItemCallback<LatestEntryUi>() {
        override fun areItemsTheSame(a: LatestEntryUi, b: LatestEntryUi) = a.id == b.id
        override fun areContentsTheSame(a: LatestEntryUi, b: LatestEntryUi) = a == b
    },
) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemLatestEntryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position), onItemClick, onItemLongClick)
    }

    class VH(private val binding: ItemLatestEntryBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(
            item: LatestEntryUi,
            onItemClick: ((LatestEntryUi) -> Unit)?,
            onItemLongClick: ((LatestEntryUi) -> Unit)?,
        ) {
            binding.tvCategory.text = item.categoryName
            binding.tvDate.text = item.dateLabel
            binding.tvAmount.text = item.amountSigned
            binding.tvPayment.text = item.paymentMethod
            binding.ivCategory.setImageResource(item.categoryIcon)
            binding.root.setOnClickListener { onItemClick?.invoke(item) }
            binding.root.setOnLongClickListener {
                onItemLongClick?.invoke(item)
                onItemLongClick != null
            }
        }
    }
}
