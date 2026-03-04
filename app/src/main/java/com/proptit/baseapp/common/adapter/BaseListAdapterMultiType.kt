package com.proptit.baseapp.common.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.databinding.DataBindingUtil
import androidx.databinding.ViewDataBinding
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.proptit.baseapp.ultis.setOnSingleClickListener


abstract class BaseListAdapterMultiType<T : HasStableId>(
    diffCallback: DiffUtil.ItemCallback<T>
) : ListAdapter<T, BaseListAdapterMultiType.BaseViewHolder<ViewDataBinding>>(diffCallback) {

    var onItemClick: ((item: T, position: Int) -> Unit)? = null

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long {
        return getItem(position).stableId
    }

    override fun getItemViewType(position: Int): Int {
        return getItemViewTypeForItem(getItem(position), position)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): BaseViewHolder<ViewDataBinding> {
        val layoutResId = getLayoutResIdForViewType(viewType)
        val inflater = LayoutInflater.from(parent.context)
        val binding = DataBindingUtil.inflate<ViewDataBinding>(inflater, layoutResId, parent, false)
        val viewHolder = BaseViewHolder(binding).apply {
            itemView.setOnSingleClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    onItemClick?.invoke(getItem(pos), pos)
                }
            }
        }

        return viewHolder
    }

    override fun onBindViewHolder(holder: BaseViewHolder<ViewDataBinding>, position: Int) {
        val item = getItem(position)
        onBind(holder.binding, item, position, getItemViewType(position))
        holder.binding.executePendingBindings()
    }

    abstract fun getItemViewTypeForItem(item: T, position: Int): Int

    abstract fun getLayoutResIdForViewType(viewType: Int): Int

    abstract fun onBind(
        binding: ViewDataBinding,
        item: T,
        position: Int,
        viewType: Int
    )

    class BaseViewHolder<VB : ViewDataBinding>(val binding: VB) :
        RecyclerView.ViewHolder(binding.root)

    fun clear() {
        submitList(emptyList())
    }
}
