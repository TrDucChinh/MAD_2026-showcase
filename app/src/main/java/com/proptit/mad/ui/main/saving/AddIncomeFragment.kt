package com.proptit.mad.ui.main.saving

import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentAddIncomeBinding
import com.proptit.mad.ui.main.inputmethod.AddCategoryBottomSheet
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ui.widget.AddSuccessDialogFragment
import java.util.Calendar
import java.util.Locale

class AddIncomeFragment : BaseFragmentNotRequireVM<FragmentAddIncomeBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_add_income

    private val selectedDate = Calendar.getInstance()

    override fun setupUI() {
        super.setupUI()
        refreshMonthLabel()
        rebuildWeekStrip()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnMonthPrev.setOnSingleClickListener {
                selectedDate.add(Calendar.MONTH, -1)
                refreshMonthLabel()
                rebuildWeekStrip()
            }
            btnMonthNext.setOnSingleClickListener {
                selectedDate.add(Calendar.MONTH, 1)
                refreshMonthLabel()
                rebuildWeekStrip()
            }
            btnAddCategory.setOnSingleClickListener { showAddCategorySheet() }
            chipSalary.setOnSingleClickListener { selectCategoryChip(isRewards = false) }
            chipRewards.setOnSingleClickListener { selectCategoryChip(isRewards = true) }
            btnSubmit.setOnSingleClickListener {
                showSuccessPopup()
            }
        }
    }

    private fun showSuccessPopup() {
        val dialog = AddSuccessDialogFragment()
        dialog.onContinue = {
            Toast.makeText(
                requireContext(),
                getString(R.string.add_income_saved_date, formatSelectedDate()),
                Toast.LENGTH_SHORT,
            ).show()
            findNavController().popBackStack()
        }
        dialog.show(parentFragmentManager)
    }

    private fun showAddCategorySheet() {
        val sheet = AddCategoryBottomSheet()
        sheet.defaultTypeLabel = getString(R.string.add_category_type_income)
        sheet.onAdd = { name, _ ->
            val chip = createCategoryChip(name)
            binding?.llCategoryRow?.addView(chip)
            selectDynamicChip(chip)
        }
        sheet.show(childFragmentManager, AddCategoryBottomSheet::class.java.simpleName)
    }

    private fun selectCategoryChip(isRewards: Boolean) {
        binding?.apply {
            if (isRewards) {
                chipRewards.setBackgroundResource(R.drawable.bg_home_savings_gradient)
                chipRewards.setTextColor(requireContext().getColor(R.color.white))
                chipSalary.setBackgroundResource(R.drawable.bg_manual_category_chip_unselected)
                chipSalary.setTextColor(requireContext().getColor(R.color.home_text_title))
            } else {
                chipSalary.setBackgroundResource(R.drawable.bg_home_savings_gradient)
                chipSalary.setTextColor(requireContext().getColor(R.color.white))
                chipRewards.setBackgroundResource(R.drawable.bg_manual_category_chip_unselected)
                chipRewards.setTextColor(requireContext().getColor(R.color.home_text_title))
            }
        }
    }

    private fun createCategoryChip(label: String): TextView {
        return TextView(requireContext()).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(56),
            ).apply {
                marginEnd = dp(12)
            }
            setPadding(dp(20), 0, dp(20), 0)
            setBackgroundResource(R.drawable.bg_manual_category_chip_unselected)
            setTextColor(requireContext().getColor(R.color.home_text_title))
            setOnSingleClickListener { selectDynamicChip(this) }
        }
    }

    private fun selectDynamicChip(selected: TextView) {
        binding?.apply {
            val count = llCategoryRow.childCount
            for (index in 0 until count) {
                val view = llCategoryRow.getChildAt(index)
                if (view is TextView && view.id != R.id.btn_add_category) {
                    view.setBackgroundResource(R.drawable.bg_manual_category_chip_unselected)
                    view.setTextColor(requireContext().getColor(R.color.home_text_title))
                }
            }
            selected.setBackgroundResource(R.drawable.bg_home_savings_gradient)
            selected.setTextColor(requireContext().getColor(R.color.white))
        }
    }

    private fun refreshMonthLabel() {
        val month = selectedDate.get(Calendar.MONTH) + 1
        val year = selectedDate.get(Calendar.YEAR)
        binding?.tvMonthYear?.text = getString(R.string.manual_month_year, month, year)
    }

    private fun rebuildWeekStrip() {
        val strip = binding?.llDateStrip ?: return
        strip.removeAllViews()

        val firstOfWeek = selectedDate.clone() as Calendar
        val selectedDow = firstOfWeek.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (selectedDow + 5) % 7
        firstOfWeek.add(Calendar.DAY_OF_MONTH, -daysFromMonday)

        val cellSize = dp(40)
        for (index in 0..6) {
            val day = firstOfWeek.clone() as Calendar
            day.add(Calendar.DAY_OF_MONTH, index)
            strip.addView(createDateCell(day, cellSize))
        }
    }

    private fun createDateCell(day: Calendar, cellSize: Int): TextView {
        val isSelected = sameDay(day, selectedDate)
        val isOtherMonth = day.get(Calendar.MONTH) != selectedDate.get(Calendar.MONTH)

        return TextView(requireContext()).apply {
            text = day.get(Calendar.DAY_OF_MONTH).toString()
            gravity = Gravity.CENTER
            textSize = 14f
            setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, cellSize, 1f)
            background = if (isSelected) {
                requireContext().getDrawable(R.drawable.bg_add_income_date_selected)
            } else {
                null
            }
            setTextColor(
                when {
                    isSelected -> requireContext().getColor(R.color.white)
                    isOtherMonth -> requireContext().getColor(R.color.home_outline)
                    else -> requireContext().getColor(R.color.home_text_title)
                },
            )
            setOnSingleClickListener {
                selectedDate.timeInMillis = day.timeInMillis
                refreshMonthLabel()
                rebuildWeekStrip()
            }
        }
    }

    private fun sameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    private fun formatSelectedDate(): String {
        return String.format(
            Locale.getDefault(),
            "%02d/%02d/%04d",
            selectedDate.get(Calendar.DAY_OF_MONTH),
            selectedDate.get(Calendar.MONTH) + 1,
            selectedDate.get(Calendar.YEAR),
        )
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()
    }
}
