package com.proptit.mad.ui.splash.welcome

import android.util.Log
import androidx.core.view.isVisible
import com.proptit.mad.R
import com.proptit.mad.common.adapter.BaseListAdapterSingleType
import com.proptit.mad.common.adapter.createDiffCallback
import com.proptit.mad.databinding.ItemRecyclerWelcomeBinding
import com.proptit.mad.ultis.loadImage


class WelcomeAdapter : BaseListAdapterSingleType<Category, ItemRecyclerWelcomeBinding>(
    createDiffCallback(
        areContentsTheSame = { old, new -> old.isSelected == new.isSelected }
    )
) {

    override val layoutResId: Int
        get() = R.layout.item_recycler_welcome


    override fun onBind(
        binding: ItemRecyclerWelcomeBinding,
        item: Category,
        position: Int
    ) {
        Log.d("-----onBind:", " $position")
        binding.apply {
            image.loadImage(item.icon)
            name.text = item.name
            selectedView.isVisible = item.isSelected
            checkbox.setImageResource(if (item.isSelected) R.drawable.ic_welcome_checkbox_checked else R.drawable.ic_welcome_checkbox_unchecked)
            container.clipToOutline = true
        }
    }
}
