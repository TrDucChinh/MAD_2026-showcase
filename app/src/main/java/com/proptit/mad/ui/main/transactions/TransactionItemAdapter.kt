package com.proptit.mad.ui.main.transactions

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.R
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
    private val onEditClick: ((TransactionItemUi) -> Unit)? = null,
    private val onDeleteClick: ((TransactionItemUi) -> Unit)? = null,
) : ListAdapter<TransactionItemUi, TransactionItemAdapter.VH>(
    object : DiffUtil.ItemCallback<TransactionItemUi>() {
        override fun areItemsTheSame(oldItem: TransactionItemUi, newItem: TransactionItemUi) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: TransactionItemUi, newItem: TransactionItemUi) = oldItem == newItem
    },
) {

    private var openedItemId: String? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemTransactionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(
            item = getItem(position),
            isOpen = getItem(position).id == openedItemId,
            onItemClick = onItemClick,
            onEditClick = onEditClick,
            onDeleteClick = onDeleteClick,
            onRequestClose = { closeActions() }
        )
    }

    fun getItemOrNull(position: Int): TransactionItemUi? {
        return if (position in 0 until itemCount) getItem(position) else null
    }

    fun openActionsFor(itemId: String) {
        val previousId = openedItemId
        if (previousId == itemId) return
        openedItemId = itemId
        previousId?.let { oldId ->
            val oldPos = currentList.indexOfFirst { it.id == oldId }
            if (oldPos >= 0) notifyItemChanged(oldPos)
        }
        val newPos = currentList.indexOfFirst { it.id == itemId }
        if (newPos >= 0) notifyItemChanged(newPos)
    }

    fun closeActions() {
        val previousId = openedItemId ?: return
        openedItemId = null
        val oldPos = currentList.indexOfFirst { it.id == previousId }
        if (oldPos >= 0) notifyItemChanged(oldPos)
    }

    fun isActionsOpened(itemId: String): Boolean = openedItemId == itemId

    fun hasOpenedActions(): Boolean = openedItemId != null

    class VH(private val binding: ItemTransactionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(
            item: TransactionItemUi,
            isOpen: Boolean,
            onItemClick: ((TransactionItemUi) -> Unit)?,
            onEditClick: ((TransactionItemUi) -> Unit)?,
            onDeleteClick: ((TransactionItemUi) -> Unit)?,
            onRequestClose: () -> Unit,
        ) {
            binding.tvCategory.text = item.title
            binding.tvDate.text = item.dateLabel
            binding.tvAmount.text = item.amountSigned
            binding.tvPayment.text = item.paymentMethod
            binding.ivCategory.setImageResource(item.iconRes)


            if (isOpen) {
                binding.layoutActions.visibility = View.VISIBLE
                val actionWidth = binding.layoutActions.width
                    .takeIf { it > 0 }
                    ?: (binding.root.resources.displayMetrics.density * 144f).toInt()
                binding.layoutContent.translationX = -actionWidth.toFloat()
            } else {
                binding.layoutActions.visibility = View.GONE
                binding.layoutContent.translationX = 0f
            }

            binding.layoutContent.setOnClickListener {
                if (isOpen) {
                    onRequestClose()
                } else {
                    onItemClick?.invoke(item)
                }
            }
            binding.btnEdit.setOnClickListener { onEditClick?.invoke(item) }
            binding.btnDelete.setOnClickListener { onDeleteClick?.invoke(item) }
            if (item.amountSigned.getOrNull(0) == '-') {
                binding.tvAmount.setTextColor(binding.root.context.getColor(R.color.data_visual_red_1))
            }else{
                binding.tvAmount.setTextColor(binding.root.context.getColor(R.color.data_visual_green_1))
            }
        }
    }
}
