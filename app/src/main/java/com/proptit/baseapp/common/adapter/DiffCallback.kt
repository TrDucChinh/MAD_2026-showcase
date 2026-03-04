package com.proptit.baseapp.common.adapter

import androidx.recyclerview.widget.DiffUtil

inline fun <T : HasStableId> createDiffCallback(
    crossinline areItemsTheSame: (T, T) -> Boolean = { old, new -> old.stableId == new.stableId },
    crossinline areContentsTheSame: (T, T) -> Boolean = { old, new -> old == new }
): DiffUtil.ItemCallback<T> = object : DiffUtil.ItemCallback<T>() {
    override fun areItemsTheSame(oldItem: T, newItem: T): Boolean =
        areItemsTheSame(oldItem, newItem)

    override fun areContentsTheSame(oldItem: T, newItem: T): Boolean =
        areContentsTheSame(oldItem, newItem)
}