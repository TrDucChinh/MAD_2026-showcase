package com.proptit.mad.ui.main.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.databinding.ItemLatestEntryBinding

data class LatestEntryUi(
    val categoryName: String,
    val dateLabel: String,
    val amountSigned: String,
    val paymentMethod: String,
    @DrawableRes val categoryIcon: Int,
)

class LatestEntryAdapter : ListAdapter<LatestEntryUi, LatestEntryAdapter.VH>(
    object : DiffUtil.ItemCallback<LatestEntryUi>() {
        override fun areItemsTheSame(a: LatestEntryUi, b: LatestEntryUi) =
            a.categoryName == b.categoryName && a.dateLabel == b.dateLabel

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
        holder.bind(getItem(position))
    }

    class VH(private val binding: ItemLatestEntryBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: LatestEntryUi) {
            binding.tvCategory.text = item.categoryName
            binding.tvDate.text = item.dateLabel
            binding.tvAmount.text = item.amountSigned
            binding.tvPayment.text = item.paymentMethod
            binding.ivCategory.setImageResource(item.categoryIcon)
        }
    }
}
