package com.proptit.mad.ui

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentExpendBinding
import com.proptit.mad.ui.main.home.LatestEntryUi
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.ultis.setOnSingleClickListener
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun RecentTransaction.toExpendUi(): LatestEntryUi {
    val dateLabel = runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val out = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        out.format(sdf.parse(date) ?: Date())
    }.getOrElse { date }
    val sign = if (type.equals("income", ignoreCase = true)) "+" else "-"
    val amountText = "$sign${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)}đ"
    return LatestEntryUi(
        id = id,
        categoryName = note.ifBlank { merchant.ifBlank { categoryId } },
        dateLabel = dateLabel,
        amountSigned = amountText,
        paymentMethod = paymentMethod.ifBlank { source },
        categoryIcon = R.drawable.ic_entry_shopping,
    )
}

internal fun RecentTransaction.isInMonth(month: Int, year: Int): Boolean {
    val parts = date.split("-")
    if (parts.size < 2) return false
    val y = parts[0].toIntOrNull() ?: return false
    val m = parts[1].toIntOrNull() ?: return false
    return y == year && m == month
}

internal fun formatVnd(amount: Int): String {
    return "${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)}đ"
}

internal fun FragmentExpendBinding.renderWeekPreview(
    displayedDate: Calendar,
    selectedDate: Calendar?,
    context: Context,
    onDateSelected: (Calendar) -> Unit,
) {
    val weekStart = (displayedDate.clone() as Calendar).apply {
        val dayOfWeek = get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (dayOfWeek + 5) % 7
        add(Calendar.DAY_OF_MONTH, -daysFromMonday)
    }
    val dayViews = listOf(tvDay1, tvDay2, tvDay3, tvDay4, tvDay5, tvDay6, tvDay7)
    dayViews.forEachIndexed { index, tv ->
        val day = (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
        val inMonth = day.get(Calendar.MONTH) == displayedDate.get(Calendar.MONTH)
        val isSelected =
            selectedDate != null &&
                day.get(Calendar.YEAR) == selectedDate.get(Calendar.YEAR) &&
                day.get(Calendar.DAY_OF_YEAR) == selectedDate.get(Calendar.DAY_OF_YEAR)
        tv.text = day.get(Calendar.DAY_OF_MONTH).toString()
        tv.setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
        tv.setBackgroundResource(if (isSelected) R.drawable.bg_add_income_date_selected else 0)
        tv.setTextColor(
            ContextCompat.getColor(
                context,
                when {
                    isSelected -> R.color.white
                    !inMonth -> R.color.home_outline
                    else -> R.color.home_text_title
                },
            ),
        )
        tv.setOnSingleClickListener {
            onDateSelected(day)
        }
    }
}
