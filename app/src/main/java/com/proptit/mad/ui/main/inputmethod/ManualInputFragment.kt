package com.proptit.mad.ui.main.inputmethod

import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentManualInputBinding
import com.proptit.mad.domain.model.TransactionToSave
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.domain.repository.WalletRepository
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/**
 * Nhập tay: lịch, tên giao dịch, số tiền, category (chip + thêm mới), THÊM GIAO DỊCH.
 * Lưu lên Firestore collection "transactions" và cộng counter vào wallet document.
 */
@AndroidEntryPoint
class ManualInputFragment : BaseFragmentNotRequireVM<FragmentManualInputBinding>() {

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var receiptDataRepository: ReceiptDataRepository

    @Inject
    lateinit var walletRepository: WalletRepository

    override val layoutId: Int
        get() = R.layout.fragment_manual_input

    private val cal: Calendar = Calendar.getInstance()
    private var selectedDay: Int = cal.get(Calendar.DAY_OF_MONTH)
    private var selectedCategoryChip: TextView? = null

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            etTransactionName.setText(getString(R.string.manual_demo_transaction))
            etAmount.setText(getString(R.string.manual_demo_amount))
            refreshMonthLabel()
            rebuildDateStrip()
            setupDefaultCategories()
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }

            btnMonthPrev.setOnSingleClickListener {
                cal.add(Calendar.MONTH, -1)
                clampSelectedDayToMonth()
                refreshMonthLabel()
                rebuildDateStrip()
            }
            btnMonthNext.setOnSingleClickListener {
                cal.add(Calendar.MONTH, 1)
                clampSelectedDayToMonth()
                refreshMonthLabel()
                rebuildDateStrip()
            }

            btnAddCategory.setOnSingleClickListener { openAddCategorySheet() }

            btnSubmit.setOnSingleClickListener { submitTransaction() }
        }
    }

    private fun FragmentManualInputBinding.refreshMonthLabel() {
        val month = cal.get(Calendar.MONTH) + 1
        val year = cal.get(Calendar.YEAR)
        tvMonthYear.text = getString(R.string.manual_month_year, month, year)
    }

    private fun clampSelectedDayToMonth() {
        val max = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        if (selectedDay > max) selectedDay = max
        if (selectedDay < 1) selectedDay = 1
    }

    private fun FragmentManualInputBinding.rebuildDateStrip() {
        llDateStrip.removeAllViews()
        val max = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cell = dp(40)
        val margin = dp(6)
        for (day in 1..max) {
            val tv = TextView(requireContext()).apply {
                text = day.toString()
                gravity = Gravity.CENTER
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(cell, cell).apply { setMargins(margin, margin, margin, margin) }
                background = if (day == selectedDay) {
                    requireContext().getDrawable(R.drawable.bg_manual_date_selected)
                } else {
                    requireContext().getDrawable(R.drawable.bg_manual_category_chip_unselected)
                }
                setTextColor(
                    if (day == selectedDay) requireContext().getColor(R.color.white)
                    else requireContext().getColor(R.color.home_text_title),
                )
                setOnClickListener {
                    selectedDay = day
                    rebuildDateStrip()
                }
            }
            llDateStrip.addView(tv)
        }
    }

    private fun FragmentManualInputBinding.setupDefaultCategories() {
        val eat = createCategoryChip(getString(R.string.manual_category_eat), selected = false)
        val tuition = createCategoryChip(getString(R.string.manual_category_tuition), selected = true)
        llCategoryRow.addView(eat)
        llCategoryRow.addView(tuition)
        selectedCategoryChip = tuition
    }

    private fun createCategoryChip(label: String, selected: Boolean): TextView {
        val tv = TextView(requireContext()).apply {
            text = label
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(10)
            }
            applyChipStyle(this, selected)
            setOnSingleClickListener {
                selectCategoryChip(this)
            }
        }
        return tv
    }

    private fun applyChipStyle(tv: TextView, selected: Boolean) {
        if (selected) {
            tv.setBackgroundResource(R.drawable.bg_home_savings_gradient)
            tv.setTextColor(requireContext().getColor(R.color.white))
        } else {
            tv.setBackgroundResource(R.drawable.bg_manual_category_chip_unselected)
            tv.setTextColor(requireContext().getColor(R.color.home_text_title))
        }
    }

    private fun selectCategoryChip(tv: TextView) {
        selectedCategoryChip?.let { applyChipStyle(it, false) }
        selectedCategoryChip = tv
        applyChipStyle(tv, true)
    }

    private fun FragmentManualInputBinding.openAddCategorySheet() {
        val sheet = AddCategoryBottomSheet()
        sheet.onAdd = { name, _ ->
            val chip = createCategoryChip(name, selected = false)
            llCategoryRow.addView(chip)
            selectCategoryChip(chip)
        }
        sheet.show(childFragmentManager, AddCategoryBottomSheet::class.java.simpleName)
    }

    private fun FragmentManualInputBinding.submitTransaction() {
        val uid = firebaseAuth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            return
        }

        val note = etTransactionName.text?.toString()?.trim().orEmpty()
        val amountStr = etAmount.text?.toString()?.trim().orEmpty()

        if (note.isEmpty() || amountStr.isEmpty()) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        val amount = amountStr.replace(",", "").toDoubleOrNull()
        if (amount == null || amount <= 0) {
            Toast.makeText(requireContext(), R.string.change_pwd_error_generic, Toast.LENGTH_SHORT).show()
            return
        }
        val category = selectedCategoryChip?.text?.toString().orEmpty()
        if (category.isEmpty()) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }

        cal.set(Calendar.DAY_OF_MONTH, selectedDay)
        // Date dạng "YYYY-MM-DD" để khớp với monthKeyFromDate trong ReceiptRepository
        val dateStr = "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            selectedDay,
        )
        val timeStr = "%02d:%02d".format(
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
        )

        showHideLoading(true)
        lifecycleScope.launch {
            try {
                val walletId = walletRepository.getWalletByUserId(uid)?.id.orEmpty()
                val tx = TransactionToSave(
                    userId = uid,
                    walletId = walletId,
                    categoryId = category,
                    amount = amount.toInt(),
                    type = "expense",
                    date = dateStr,
                    time = timeStr,
                    paymentMethod = "Tiền mặt",
                    note = note,
                    merchant = "",
                    source = "manual",
                    imageUrl = "",
                    ocrRawText = "",
                    isAutoCategory = false,
                    isVerified = true,
                )
                receiptDataRepository.saveTransaction(tx)
                Toast.makeText(requireContext(), R.string.manual_input_saved, Toast.LENGTH_SHORT).show()
                findNavController().popBackStack()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), e.message ?: getString(R.string.change_pwd_error_generic), Toast.LENGTH_LONG).show()
            } finally {
                showHideLoading(false)
            }
        }
    }
}
