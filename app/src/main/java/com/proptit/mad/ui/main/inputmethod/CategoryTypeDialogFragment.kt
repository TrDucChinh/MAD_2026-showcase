package com.proptit.mad.ui.main.inputmethod

import com.proptit.mad.R
import com.proptit.mad.common.dialog.BaseDialogFragment
import com.proptit.mad.databinding.DialogCategoryTypeBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class CategoryTypeDialogFragment : BaseDialogFragment<DialogCategoryTypeBinding>() {

    override val layoutId: Int
        get() = R.layout.dialog_category_type

    var selectedType: String = ""
    var onTypeSelected: ((String) -> Unit)? = null

    override fun setupUI() {
        super.setupUI()
        updateSelectionUi()
    }

    override fun setupListener() {
        super.setupListener()
        binding.rowIncome.setOnSingleClickListener {
            onTypeSelected?.invoke(getString(R.string.add_category_type_income))
            dismiss()
        }
        binding.rowExpense.setOnSingleClickListener {
            onTypeSelected?.invoke(getString(R.string.add_category_type_expense))
            dismiss()
        }
    }

    private fun updateSelectionUi() {
        val isExpense = selectedType == getString(R.string.add_category_type_expense)
        binding.tvIncome.setTextColor(
            requireContext().getColor(
                if (isExpense) R.color.home_text_title else R.color.home_nav_active,
            ),
        )
        binding.tvExpense.setTextColor(
            requireContext().getColor(
                if (isExpense) R.color.home_nav_active else R.color.home_text_title,
            ),
        )
        binding.ivSelectedExpense.visibility = if (isExpense) android.view.View.VISIBLE else android.view.View.GONE
        binding.ivSelectedIncome.visibility = if (isExpense) android.view.View.GONE else android.view.View.VISIBLE
    }
}
