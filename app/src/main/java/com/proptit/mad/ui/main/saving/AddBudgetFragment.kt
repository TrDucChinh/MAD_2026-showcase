package com.proptit.mad.ui.main.saving

import android.util.TypedValue
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentAddBudgetBinding
import com.proptit.mad.ui.main.inputmethod.AddCategoryBottomSheet
import com.proptit.mad.ui.widget.AddSuccessDialogFragment
import com.proptit.mad.ui.widget.CustomCalendarDialogFragment
import com.proptit.mad.ultis.setOnSingleClickListener
import java.util.Calendar
import java.util.Locale

class AddBudgetFragment : BaseFragmentNotRequireVM<FragmentAddBudgetBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_add_budget

    private val fromDate = Calendar.getInstance()
    private val toDate = Calendar.getInstance()

    override fun setupUI() {
        super.setupUI()
        bindDateLabels()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            chipHealth.setOnSingleClickListener { selectCategoryChip(chipHealth) }
            chipGrocery.setOnSingleClickListener { selectCategoryChip(chipGrocery) }
            btnAddCategory.setOnSingleClickListener { showAddCategorySheet() }
            layoutFromDate.setOnSingleClickListener { showCustomDatePicker(fromDate) { bindDateLabels() } }
            layoutToDate.setOnSingleClickListener { showCustomDatePicker(toDate) { bindDateLabels() } }
            btnSubmit.setOnSingleClickListener { showSuccessPopup() }
        }
    }

    private fun bindDateLabels() {
        binding?.tvFromDate?.text = formatDate(fromDate)
        binding?.tvToDate?.text = formatDate(toDate)
    }

    private fun showCustomDatePicker(target: Calendar, onPicked: () -> Unit) {
        val dialog = CustomCalendarDialogFragment.newInstance(target.timeInMillis)
        dialog.onDatePicked = { picked ->
            target.timeInMillis = picked.timeInMillis
            onPicked.invoke()
        }
        dialog.show(parentFragmentManager, CustomCalendarDialogFragment::class.java.simpleName)
    }

    private fun showAddCategorySheet() {
        val sheet = AddCategoryBottomSheet()
        sheet.defaultTypeLabel = getString(R.string.add_category_type_expense)
        sheet.onAdd = { name, _ ->
            val chip = createCategoryChip(name)
            binding?.llCategoryRow?.addView(chip)
            selectCategoryChip(chip)
        }
        sheet.show(childFragmentManager, AddCategoryBottomSheet::class.java.simpleName)
    }

    private fun showSuccessPopup() {
        val dialog = AddSuccessDialogFragment()
        dialog.onContinue = { findNavController().popBackStack() }
        dialog.show(parentFragmentManager)
    }

    private fun createCategoryChip(label: String): TextView {
        return TextView(requireContext()).apply {
            text = label
            textSize = 14f
            gravity = android.view.Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(56),
            ).apply { marginEnd = dp(12) }
            setPadding(dp(20), 0, dp(20), 0)
            setBackgroundResource(R.drawable.bg_manual_category_chip_unselected)
            setTextColor(requireContext().getColor(R.color.home_text_title))
            setOnSingleClickListener { selectCategoryChip(this) }
        }
    }

    private fun selectCategoryChip(selected: TextView) {
        val row = binding?.llCategoryRow ?: return
        for (index in 0 until row.childCount) {
            val view = row.getChildAt(index)
            if (view is TextView) {
                view.setBackgroundResource(R.drawable.bg_manual_category_chip_unselected)
                view.setTextColor(requireContext().getColor(R.color.home_text_title))
            }
        }
        selected.setBackgroundResource(R.drawable.bg_home_savings_gradient)
        selected.setTextColor(requireContext().getColor(R.color.white))
    }

    private fun formatDate(calendar: Calendar): String {
        return String.format(
            Locale.getDefault(),
            "%02d/%02d/%04d",
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.YEAR),
        )
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()
}
