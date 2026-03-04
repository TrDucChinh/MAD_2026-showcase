package com.proptit.baseapp.common.adapter
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.LayoutRes
import androidx.databinding.DataBindingUtil
import androidx.databinding.ViewDataBinding
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

abstract class BaseListAdapterSingleType<T : HasStableId, VB : ViewDataBinding>(
    diffCallback: DiffUtil.ItemCallback<T>
) : ListAdapter<T, BaseListAdapterSingleType.BaseViewHolder<VB>>(diffCallback) {

    var onItemClick: ((item: T, position: Int) -> Unit)? = null

    init {
        setHasStableIds(true)
    }

    @get:LayoutRes
    abstract val layoutResId: Int

    /**
     * The stable ID helps the RecyclerView optimize for changes in the dataset.
     *
     * @param position The position of the item within the adapter's data set.
     * @return The id of the item at the specified position.
     */
    override fun getItemId(position: Int): Long {
        return getItem(position).stableId
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder<VB> {
        val inflater = LayoutInflater.from(parent.context)
        val binding: VB = DataBindingUtil.inflate(inflater, layoutResId, parent, false)
        val viewHolder = BaseViewHolder(binding)

        viewHolder.itemView.setOnClickListener {
            val pos = viewHolder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                onItemClick?.invoke(getItem(pos), pos)
            }
        }

        return viewHolder
    }

    override fun onBindViewHolder(holder: BaseViewHolder<VB>, position: Int) {
        val item = getItem(position)
        onBind(holder.binding, item, position)
        holder.binding.executePendingBindings()
    }

    abstract fun onBind(binding: VB, item: T, position: Int)

    class BaseViewHolder<VB : ViewDataBinding>(val binding: VB) :
        RecyclerView.ViewHolder(binding.root)

    fun clear() {
        submitList(emptyList())
    }
}
