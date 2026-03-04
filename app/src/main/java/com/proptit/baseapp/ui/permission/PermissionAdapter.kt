package com.bkplus.android.ui.permission

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.harison.core.app.ui.main.ui.permission.Permission
import com.proptit.baseapp.databinding.ItemPermissionBinding

class PermissionAdapter : RecyclerView.Adapter<PermissionAdapter.PermissionViewHolder>() {

    private val items = arrayListOf<Permission>()
    private var onClickAllow: (permission: Permission) -> Unit = {}
    private var needFocusPermission: String? = null

    fun setOnClickAllow(onClickAllow: (permission: Permission) -> Unit) {
        this.onClickAllow = onClickAllow
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateData(data: List<Permission>, needFocusPermission: String? = null) {
        this.needFocusPermission = needFocusPermission
        this.items.clear()
        this.items.addAll(data)
        notifyDataSetChanged()
    }

    fun updateItem(item: Permission) {
        notifyItemChanged(items.indexOf(items.firstOrNull { it.id == item.id }), true)
    }

    inner class PermissionViewHolder(private val binding: ItemPermissionBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Permission) {
            binding?.apply {
                icPermission.setImageResource(item.iconRes)
                tvDescription.setText(item.descriptionRes)
                tvTitle.setText(item.titleRes)
                btnAllow.isVisible = !item.isPermissionGranted(root.context)

                btnAllow.setOnClickListener {
                    onClickAllow.invoke(item)
                }

                if (item.permissions.contains(needFocusPermission)) {
//                    container.animation = AnimationUtils.loadAnimation(root.context, R.anim.flash)
                    needFocusPermission = null
                }
            }
        }

        fun updateAllowedState(item: Permission) {
            binding?.apply {
                btnAllow.isVisible = !item.isPermissionGranted(root.context)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PermissionViewHolder {
        return PermissionViewHolder(
            ItemPermissionBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
        )
    }

    override fun getItemCount() = items.size
    override fun onBindViewHolder(holder: PermissionViewHolder, position: Int) {
        items.getOrNull(position)?.let { holder.bind(it) }
    }

    override fun onBindViewHolder(
        holder: PermissionViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.getOrNull(0) != null) {
            items.getOrNull(position)?.let { holder.updateAllowedState(it) }
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }
}
