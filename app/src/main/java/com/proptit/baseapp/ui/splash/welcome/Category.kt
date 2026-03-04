package com.proptit.baseapp.ui.splash.welcome

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import com.proptit.baseapp.common.adapter.HasStableId


data class Category(
    val name: String? = null,
    @RawRes @DrawableRes val icon: Int? = null,
    var isSelected: Boolean = false
) : HasStableId {
    override val stableId: Long
        get() = name.hashCode().toLong()
}
