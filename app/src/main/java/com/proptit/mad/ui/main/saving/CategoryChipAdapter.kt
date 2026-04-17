package com.proptit.mad.ui.main.saving

import android.view.Gravity
import android.view.ViewGroup
import android.widget.TextView
import android.text.TextUtils
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.R
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.ultis.setOnSingleClickListener

class CategoryChipAdapter(
    private val onCategoryClick: (AppCategory) -> Unit,
) : RecyclerView.Adapter<CategoryChipAdapter.VH>() {
    private var items: List<AppCategory> = emptyList()
    var selectedCategoryId: String? = null
        private set

    fun submitCategories(categories: List<AppCategory>, selectFirst: Boolean = false) {
        items = categories
        if (selectFirst && selectedCategoryId == null) {
            selectedCategoryId = categories.firstOrNull()?.id
        }
        notifyDataSetChanged()
    }

    fun addCategory(category: AppCategory) {
        items = items + category
        selectedCategoryId = category.id
        notifyDataSetChanged()
    }

    fun selectCategoryById(categoryId: String?) {
        if (categoryId.isNullOrBlank()) return
        val exists = items.any { it.id == categoryId }
        if (!exists) return
        selectedCategoryId = categoryId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val chip = TextView(parent.context).apply {
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(56),
            ).apply { marginEnd = dp(12) }
            setPadding(dp(20), 0, dp(20), 0)
            gravity = Gravity.CENTER
            isSingleLine = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            minWidth = dp(72)
            maxWidth = dp(170)
            textSize = 14f
        }
        return VH(chip)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val selected = item.id == selectedCategoryId
        holder.bind(item, selected)
    }

    override fun getItemCount(): Int = items.size

    inner class VH(private val chip: TextView) : RecyclerView.ViewHolder(chip) {
        fun bind(item: AppCategory, selected: Boolean) {
            chip.text = item.name
            chip.setBackgroundResource(
                if (selected) R.drawable.bg_home_savings_gradient
                else R.drawable.bg_manual_category_chip_unselected,
            )
            chip.setTextColor(
                chip.context.getColor(
                    if (selected) R.color.white else R.color.home_text_title,
                ),
            )
            chip.setOnSingleClickListener {
                selectedCategoryId = item.id
                notifyDataSetChanged()
                onCategoryClick(item)
            }
        }
    }

    private fun android.view.View.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
