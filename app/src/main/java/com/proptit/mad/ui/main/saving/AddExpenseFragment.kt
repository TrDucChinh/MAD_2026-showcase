package com.proptit.mad.ui.main.saving

import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentAddExpenseBinding
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.model.TransactionToSave
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.domain.repository.WalletRepository
import com.proptit.mad.ui.main.inputmethod.AddCategoryBottomSheet
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.enableThousandsSeparator
import com.proptit.mad.ui.widget.AddSuccessDialogFragment
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class AddExpenseFragment : BaseFragmentNotRequireVM<FragmentAddExpenseBinding>() {
    private val sharedViewModel: SavingSharedViewModel by activityViewModels()
    @Inject
    lateinit var receiptDataRepository: ReceiptDataRepository
    @Inject
    lateinit var walletRepository: WalletRepository
    override val layoutId: Int get() = R.layout.fragment_add_expense
    private var selectedDate: Calendar? = Calendar.getInstance()
    private val displayedMonth = Calendar.getInstance()
    private val categoryAdapter = CategoryChipAdapter { }
    private var selectedBudgetId: String? = null
    private var selectedBudgetName: String? = null

    override fun setupUI() {
        super.setupUI()
        binding?.rvCategory?.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = categoryAdapter
            setHasFixedSize(false)
        }
        binding?.etAmount?.enableThousandsSeparator()
        refreshMonthLabel()
        rebuildWeekStrip()
        loadCategoriesFromFirestore()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnMonthPrev.setOnSingleClickListener {
                displayedMonth.add(Calendar.DAY_OF_MONTH, -7)
                refreshMonthLabel()
                rebuildWeekStrip()
            }
            btnMonthNext.setOnSingleClickListener {
                displayedMonth.add(Calendar.DAY_OF_MONTH, 7)
                refreshMonthLabel()
                rebuildWeekStrip()
            }
            btnAddCategory.setOnSingleClickListener { showAddCategorySheet() }
            cardBudgetSelection.setOnSingleClickListener { showBudgetSelectionSheet() }
            btnSubmit.setOnSingleClickListener {
                saveExpense()
            }
        }
    }

    private fun showSuccessPopup() {
        val dialog = AddSuccessDialogFragment()
        dialog.onContinue = {
            Toast.makeText(requireContext(), getString(R.string.add_expense_saved_date, formatSelectedDate()), Toast.LENGTH_SHORT).show()
            findNavController().popBackStack()
        }
        dialog.show(parentFragmentManager)
    }

    private fun showAddCategorySheet() {
        val sheet = AddCategoryBottomSheet()
        sheet.defaultTypeLabel = getString(R.string.add_category_type_expense)
        sheet.onAdd = { name, type ->
            val uid = sharedViewModel.currentUid()
            if (uid.isBlank()) {
                Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            } else {
                lifecycleScope.launch {
                    val created = sharedViewModel.createCategory(name, type)
                    if (created == null) {
                        Toast.makeText(requireContext(), R.string.change_pwd_error_generic, Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    categoryAdapter.addCategory(created)
                }
            }
        }
        sheet.show(childFragmentManager, AddCategoryBottomSheet::class.java.simpleName)
    }

    private fun showBudgetSelectionSheet() {
        val uid = sharedViewModel.currentUid()
        if (uid.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            return
        }
        val categoryId = categoryAdapter.selectedCategoryId.orEmpty()
        if (categoryId.isBlank()) {
            Toast.makeText(requireContext(), R.string.manual_input_select_category_first, Toast.LENGTH_SHORT).show()
            return
        }
        val effectiveDate = selectedDate ?: Calendar.getInstance()
        val dateIso = "%04d-%02d-%02d".format(
            effectiveDate.get(Calendar.YEAR),
            effectiveDate.get(Calendar.MONTH) + 1,
            effectiveDate.get(Calendar.DAY_OF_MONTH)
        )
        val sheet = com.proptit.mad.ui.widget.BudgetSelectionBottomSheet()
        sheet.userId = uid
        sheet.categoryId = categoryId
        sheet.dateIso = dateIso
        sheet.onBudgetSelected = { budget ->
            selectedBudgetId = budget.id
            selectedBudgetName = budget.budgetName
            binding?.tvSelectedBudget?.text = budget.budgetName.ifBlank { "Ngân sách" }
            binding?.tvSelectedBudget?.setTextColor(requireContext().getColor(R.color.home_text_title))
        }
        sheet.onNoBudgetSelected = {
            selectedBudgetId = null
            selectedBudgetName = null
            binding?.tvSelectedBudget?.text = getString(R.string.budget_selection_tap_to_select)
            binding?.tvSelectedBudget?.setTextColor(requireContext().getColor(R.color.home_text_muted))
        }
        sheet.show(childFragmentManager, com.proptit.mad.ui.widget.BudgetSelectionBottomSheet::class.java.simpleName)
    }

    private fun loadCategoriesFromFirestore() {
        val uid = sharedViewModel.currentUid()
        if (uid.isBlank()) return
        lifecycleScope.launch {
            val categories = sharedViewModel.getCategories(type = "expense")
            categoryAdapter.submitCategories(categories, selectFirst = true)
        }
    }

    private fun saveExpense() {
        val uid = sharedViewModel.currentUid()
        if (uid.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            return
        }
        val categoryId = categoryAdapter.selectedCategoryId.orEmpty()
        if (categoryId.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        val title = binding?.etExpenseTitle?.text?.toString()?.trim().orEmpty()
        val amount = binding?.etAmount?.text?.toString()?.trim()?.replace(",", "")?.toIntOrNull()
        if (title.isBlank() || amount == null || amount <= 0) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        val effectiveDate = selectedDate ?: Calendar.getInstance()
        val dateIso = "%04d-%02d-%02d".format(effectiveDate.get(Calendar.YEAR), effectiveDate.get(Calendar.MONTH) + 1, effectiveDate.get(Calendar.DAY_OF_MONTH))
        val time = "%02d:%02d".format(effectiveDate.get(Calendar.HOUR_OF_DAY), effectiveDate.get(Calendar.MINUTE))

        showHideLoading(true)
        lifecycleScope.launch {
            try {
                val walletId = walletRepository.getWalletByUserId(uid)?.id.orEmpty()
                val budgetId = selectedBudgetId ?: receiptDataRepository.resolveBudgetId(
                    userId = uid,
                    categoryId = categoryId,
                    dateIso = dateIso,
                )
                receiptDataRepository.saveTransaction(
                    TransactionToSave(
                        userId = uid,
                        walletId = walletId,
                        categoryId = categoryId,
                        budgetId = budgetId,
                        amount = amount,
                        type = "expense",
                        date = dateIso,
                        time = time,
                        note = title,
                        merchant = "",
                        source = "manual",
                        imageUrl = "",
                        ocrRawText = "",
                        isAutoCategory = false,
                        isVerified = true,
                    ),
                )
                showSuccessPopup()
            } catch (e: Exception) {
                Toast.makeText(requireContext(), e.message ?: getString(R.string.change_pwd_error_generic), Toast.LENGTH_SHORT).show()
            } finally {
                showHideLoading(false)
            }
        }
    }

    private fun refreshMonthLabel() {
        val month = displayedMonth.get(Calendar.MONTH) + 1
        val year = displayedMonth.get(Calendar.YEAR)
        binding?.tvMonthYear?.text = getString(R.string.manual_month_year, month, year)
    }

    private fun rebuildWeekStrip() {
        val strip = binding?.llDateStrip ?: return
        strip.removeAllViews()

        val firstOfWeek = displayedMonth.clone() as Calendar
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
        val isSelected = selectedDate?.let { sameDay(day, it) } == true
        val isOtherMonth = day.get(Calendar.MONTH) != displayedMonth.get(Calendar.MONTH)
        return TextView(requireContext()).apply {
            text = day.get(Calendar.DAY_OF_MONTH).toString()
            gravity = Gravity.CENTER
            textSize = 14f
            setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, cellSize, 1f)
            background = if (isSelected) requireContext().getDrawable(R.drawable.bg_add_income_date_selected) else null
            setTextColor(
                when {
                    isSelected -> requireContext().getColor(R.color.white)
                    isOtherMonth -> requireContext().getColor(R.color.home_outline)
                    else -> requireContext().getColor(R.color.home_text_title)
                },
            )
            setOnSingleClickListener {
                selectedDate = (day.clone() as Calendar)
                displayedMonth.set(Calendar.YEAR, day.get(Calendar.YEAR))
                displayedMonth.set(Calendar.MONTH, day.get(Calendar.MONTH))
                displayedMonth.set(Calendar.DAY_OF_MONTH, day.get(Calendar.DAY_OF_MONTH))
                refreshMonthLabel()
                rebuildWeekStrip()
            }
        }
    }

    private fun sameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    private fun formatSelectedDate(): String {
        val effectiveDate = selectedDate ?: Calendar.getInstance()
        return String.format(Locale.getDefault(), "%02d/%02d/%04d", effectiveDate.get(Calendar.DAY_OF_MONTH), effectiveDate.get(Calendar.MONTH) + 1, effectiveDate.get(Calendar.YEAR))
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
    }
}
