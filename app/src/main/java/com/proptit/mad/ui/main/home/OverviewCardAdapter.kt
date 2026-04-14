package com.proptit.mad.ui.main.home

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.proptit.mad.R
import com.proptit.mad.databinding.ItemOverviewSummaryCardBinding

data class OverviewCardUi(
    val title: String,
    val amount: String,
    val isGradient: Boolean,
    val action: OverviewCardAction = OverviewCardAction.NONE,
)

enum class OverviewCardAction {
    NONE,
    OPEN_TOTAL_EXPENSE,
}

class OverviewCardAdapter(
    private val onCardClick: (OverviewCardUi) -> Unit = {},
) : ListAdapter<OverviewCardUi, OverviewCardAdapter.VH>(
    object : DiffUtil.ItemCallback<OverviewCardUi>() {
        override fun areItemsTheSame(a: OverviewCardUi, b: OverviewCardUi) =
            a.title == b.title && a.isGradient == b.isGradient

        override fun areContentsTheSame(a: OverviewCardUi, b: OverviewCardUi) = a == b
    },
) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val itemBinding = ItemOverviewSummaryCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return VH(itemBinding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position), onCardClick)
    }

    class VH(
        private val itemBinding: ItemOverviewSummaryCardBinding,
    ) : RecyclerView.ViewHolder(itemBinding.root) {

        private val card: MaterialCardView get() = itemView as MaterialCardView

        fun bind(item: OverviewCardUi, onCardClick: (OverviewCardUi) -> Unit) {
            itemBinding.tvCardLabel.text = item.title
            itemBinding.tvCardAmount.text = item.amount
            itemView.setOnClickListener { onCardClick(item) }
            val ctx = itemView.context
            if (item.isGradient) {
                card.setBackgroundResource(R.drawable.bg_home_gradient_blue)
                card.cardElevation = 4f
                val white = Color.WHITE
                itemBinding.tvCardLabel.setTextColor(white)
                itemBinding.tvCardAmount.setTextColor(white)
                itemBinding.ivWalletIcon.setColorFilter(white)
            } else {
                card.setBackgroundResource(R.drawable.bg_home_card_white)
                card.cardElevation = 2f
                val titleC = ContextCompat.getColor(ctx, R.color.home_text_title)
                val muted = ContextCompat.getColor(ctx, R.color.home_text_muted)
                itemBinding.tvCardLabel.setTextColor(muted)
                itemBinding.tvCardAmount.setTextColor(titleC)
                itemBinding.ivWalletIcon.setColorFilter(titleC)
            }
        }
    }
}
