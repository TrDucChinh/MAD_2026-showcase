package com.proptit.mad.ui.main.saving

import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentAddIncomeBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import java.text.SimpleDateFormat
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
            chipSalary.setOnSingleClickListener { selectCategoryChip(isRewards = false) }
            chipRewards.setOnSingleClickListener { selectCategoryChip(isRewards = true) }
            btnSubmit.setOnSingleClickListener {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.add_income_saved_date, formatSelectedDate()),
                    Toast.LENGTH_SHORT,
                ).show()
                findNavController().popBackStack()
            }
        }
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

    private fun refreshMonthLabel() {
        binding?.tvMonthYear?.text = SimpleDateFormat("MMMM - yyyy", Locale.ENGLISH).format(selectedDate.time)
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
        return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(selectedDate.time)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()
    }
}
