package com.proptit.mad.ui.widget

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.proptit.mad.R
import com.proptit.mad.databinding.DialogCustomCalendarBinding
import java.util.Calendar
import java.util.Locale

class CustomCalendarDialogFragment : DialogFragment() {

    private var _binding: DialogCustomCalendarBinding? = null
    private val binding get() = _binding!!

    private val currentMonth = Calendar.getInstance()
    private val selectedDate = Calendar.getInstance()
    var onDatePicked: ((Calendar) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_FRAME, android.R.style.Theme_Translucent_NoTitleBar)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogCustomCalendarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val dateMillis = requireArguments().getLong(ARG_DATE_MILLIS, System.currentTimeMillis())
        selectedDate.timeInMillis = dateMillis
        currentMonth.timeInMillis = dateMillis

        binding.overlayRoot.setOnClickListener { dismiss() }
        binding.cardCalendar.setOnClickListener { }
        binding.btnPrevMonth.setOnClickListener {
            currentMonth.add(Calendar.MONTH, -1)
            renderCalendar()
        }
        binding.btnNextMonth.setOnClickListener {
            currentMonth.add(Calendar.MONTH, 1)
            renderCalendar()
        }
        renderCalendar()
    }

    private fun renderCalendar() {
        binding.tvMonthYear.text = String.format(
            Locale.getDefault(),
            "Thg %02d - %d",
            currentMonth.get(Calendar.MONTH) + 1,
            currentMonth.get(Calendar.YEAR),
        )
        renderWeekdayHeaders()
        renderDaysGrid()
    }

    private fun renderWeekdayHeaders() {
        val grid = binding.gridWeekdays
        grid.removeAllViews()
        val headers = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        headers.forEachIndexed { column, text ->
            grid.addView(createCell(text, true, false), createParams(column, 0))
        }
    }

    private fun renderDaysGrid() {
        val grid = binding.gridDays
        grid.removeAllViews()

        val firstDay = currentMonth.clone() as Calendar
        firstDay.set(Calendar.DAY_OF_MONTH, 1)
        val daysFromMonday = (firstDay.get(Calendar.DAY_OF_WEEK) + 5) % 7
        firstDay.add(Calendar.DAY_OF_MONTH, -daysFromMonday)

        repeat(42) { index ->
            val cellDate = firstDay.clone() as Calendar
            cellDate.add(Calendar.DAY_OF_MONTH, index)
            val inMonth = cellDate.get(Calendar.MONTH) == currentMonth.get(Calendar.MONTH)
            val isSelected = sameDate(cellDate, selectedDate)
            val cell = createCell(cellDate.get(Calendar.DAY_OF_MONTH).toString(), false, isSelected).apply {
                setTextColor(
                    when {
                        isSelected -> requireContext().getColor(R.color.white)
                        !inMonth -> requireContext().getColor(R.color.home_outline)
                        else -> requireContext().getColor(R.color.home_text_title)
                    },
                )
                setOnClickListener {
                    selectedDate.timeInMillis = cellDate.timeInMillis
                    onDatePicked?.invoke(selectedDate.clone() as Calendar)
                    dismiss()
                }
            }
            grid.addView(cell, createParams(index % 7, index / 7))
        }
    }

    private fun createCell(text: String, isHeader: Boolean, isSelected: Boolean): TextView {
        return TextView(requireContext()).apply {
            this.text = text
            gravity = android.view.Gravity.CENTER
            textSize = if (isHeader) 12f else 14f
            setTypeface(null, if (isHeader || isSelected) Typeface.BOLD else Typeface.NORMAL)
            if (isSelected) setBackgroundResource(R.drawable.bg_add_income_date_selected)
            minHeight = dp(40)
        }
    }

    private fun createParams(col: Int, row: Int): GridLayout.LayoutParams {
        return GridLayout.LayoutParams(
            GridLayout.spec(row, 1f),
            GridLayout.spec(col, 1f),
        ).apply {
            width = 0
            height = dp(40)
        }
    }

    private fun sameDate(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_DATE_MILLIS = "arg_date_millis"

        fun newInstance(dateMillis: Long): CustomCalendarDialogFragment {
            return CustomCalendarDialogFragment().apply {
                arguments = Bundle().apply {
                    putLong(ARG_DATE_MILLIS, dateMillis)
                }
            }
        }
    }
}
