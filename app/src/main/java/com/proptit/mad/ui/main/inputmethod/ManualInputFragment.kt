package com.proptit.mad.ui.main.inputmethod

import android.graphics.Typeface
import android.text.TextUtils
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.flexbox.FlexboxLayout
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentManualInputBinding
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.model.TransactionToSave
import com.proptit.mad.domain.repository.CategoryRepository
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.domain.repository.WalletRepository
import com.proptit.mad.domain.suggestion.CategorySuggestionPort
import com.proptit.mad.domain.usecase.settings.GetOrCreateUserSettingsUseCase
import com.proptit.mad.data.suggestion.CategoryFeedbackStore
import com.proptit.mad.ultis.enableThousandsSeparator
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@AndroidEntryPoint
class ManualInputFragment : BaseFragmentNotRequireVM<FragmentManualInputBinding>() {
    @Inject
    lateinit var firebaseAuth: FirebaseAuth
    @Inject
    lateinit var receiptDataRepository: ReceiptDataRepository
    @Inject
    lateinit var walletRepository: WalletRepository
    @Inject
    lateinit var categoryRepository: CategoryRepository
    @Inject
    lateinit var getOrCreateUserSettings: GetOrCreateUserSettingsUseCase
    @Inject
    lateinit var categorySuggestionPort: CategorySuggestionPort
    @Inject
    lateinit var categoryFeedbackStore: CategoryFeedbackStore

    override val layoutId: Int get() = R.layout.fragment_manual_input
    private val cal: Calendar = Calendar.getInstance()
    private var selectedDay: Int = cal.get(Calendar.DAY_OF_MONTH)
    private var selectedCategoryChip: TextView? = null
    private var selectedCategoryId: String = ""
    private var loadedCategories: List<AppCategory> = emptyList()
    private var selectedTransactionType: String = "expense"
    private var selectedBudgetId: String? = null
    private var selectedBudgetName: String? = null

    /** Chỉ khi Firestore `is_auto_category == true` mới hiện khung gợi ý. Mặc định tắt cho đến khi tải xong. */
    private var isAutoCategoryEnabled: Boolean = false

    private var aiSuggestedCategoryId: String? = null
    private var suggestJob: Job? = null

    private fun dp(v: Int): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            etTransactionName.setText(getString(R.string.manual_demo_transaction))
            etAmount.setText(getString(R.string.manual_demo_amount))
            etAmount.enableThousandsSeparator()
            updateTransactionTypeLabel()
            refreshMonthLabel()
            rebuildDateStrip()
            cardAiSuggestions.visibility = View.GONE
        }
        loadCategoriesFromFirestore(forceRefresh = true)
    }

    override fun onResume() {
        super.onResume()
        val uid = firebaseAuth.currentUser?.uid ?: return
        lifecycleScope.launch {
            getOrCreateUserSettings(uid).onSuccess { isAutoCategoryEnabled = it.isAutoCategory }
            if (!isAutoCategoryEnabled) {
                hideAiSuggestionCard()
            } else {
                scheduleProcessDescriptionForAi()
            }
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
            cardTransactionType.setOnSingleClickListener { showTransactionTypeDialog() }
            tvTransactionType.setOnSingleClickListener { showTransactionTypeDialog() }
            ivTransactionTypeDropdown.setOnSingleClickListener { showTransactionTypeDialog() }
            btnAddCategory.setOnSingleClickListener { openAddCategorySheet() }
            cardBudgetSelection.setOnSingleClickListener {
                if (selectedTransactionType != "expense") {
                    Toast.makeText(requireContext(), "Ngân sách chỉ áp dụng cho giao dịch chi tiêu", Toast.LENGTH_SHORT).show()
                    return@setOnSingleClickListener
                }
                showBudgetSelectionSheet()
            }
            btnSubmit.setOnSingleClickListener { submitTransaction() }
            setupAutoCategorySuggestionWatcher()
        }
    }

    private fun FragmentManualInputBinding.updateTransactionTypeLabel() {
        tvTransactionType.text = if (selectedTransactionType == "income") {
            getString(R.string.transaction_type_income)
        } else {
            getString(R.string.transaction_type_expense)
        }
    }

    private fun showTransactionTypeDialog() {
        val sheet = CategoryTypeDialogFragment()
        sheet.selectedType = if (selectedTransactionType == "income") {
            getString(R.string.add_category_type_income)
        } else {
            getString(R.string.add_category_type_expense)
        }
        sheet.onTypeSelected = { selectedLabel ->
            val nextType = if (selectedLabel == getString(R.string.add_category_type_income)) "income" else "expense"
            if (nextType != selectedTransactionType) {
                selectedTransactionType = nextType
                binding?.apply {
                    updateTransactionTypeLabel()
                    clearSelectedBudget()
                }
                loadCategoriesFromFirestore(forceRefresh = true)
            }
        }
        sheet.show(parentFragmentManager)
    }

    private fun FragmentManualInputBinding.setupAutoCategorySuggestionWatcher() {
        etTransactionName.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                scheduleProcessDescriptionForAi()
            }
        })
    }

    private fun scheduleProcessDescriptionForAi() {
        suggestJob?.cancel()
        val b = binding ?: return

        // Tắt trong Cài đặt: ẩn hẳn khung — giao diện như ban đầu
        if (!isAutoCategoryEnabled) {
            hideAiSuggestionCard()
            return
        }

        b.tvAiSectionSubtitle.setText(R.string.manual_ai_suggestions_subtitle)
        if (loadedCategories.isEmpty()) {
            b.cardAiSuggestions.visibility = View.GONE
            return
        }

        val text = b.etTransactionName.text?.toString()?.trim().orEmpty()
        if (text.length < 2) {
            hideAiSuggestionCard()
            aiSuggestedCategoryId = null
            return
        }

        b.cardAiSuggestions.visibility = View.VISIBLE
        b.pbAiSuggesting.visibility = View.VISIBLE
        b.flexAiSuggestionChips.removeAllViews()
        b.tvAiEmpty.visibility = View.GONE

        suggestJob = lifecycleScope.launch {
            delay(450)
            val amountStr = b.etAmount.text?.toString()?.trim().orEmpty()
            val amount = amountStr.replace(",", "").toDoubleOrNull()
            runCatching {
                val ids = categorySuggestionPort.suggestCategoryIds(
                    text,
                    amount,
                    loadedCategories,
                    maxResults = 5,
                )
                b.pbAiSuggesting.visibility = View.GONE
                if (ids.isEmpty()) {
                    b.tvAiEmpty.setText(R.string.manual_ai_suggestions_need_other_category)
                    b.tvAiEmpty.visibility = View.VISIBLE
                    aiSuggestedCategoryId = null
                    return@launch
                }
                b.tvAiEmpty.visibility = View.GONE
                for (id in ids) {
                    val cat = loadedCategories.find { it.id == id } ?: continue
                    val chip = createAiSuggestionChip(cat.name, id)
                    val lp = FlexboxLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    lp.flexShrink = 0f
                    lp.setMargins(0, dp(6), dp(8), 0)
                    chip.layoutParams = lp
                    b.flexAiSuggestionChips.addView(chip)
                }
                aiSuggestedCategoryId = ids.first()
                b.selectCategoryChipById(ids.first())
            }.onFailure {
                b.pbAiSuggesting.visibility = View.GONE
                b.tvAiEmpty.setText(R.string.manual_ai_suggestions_need_other_category)
                b.tvAiEmpty.visibility = View.VISIBLE
                aiSuggestedCategoryId = null
            }
        }
    }

    private fun hideAiSuggestionCard() {
        binding?.apply {
            cardAiSuggestions.visibility = View.GONE
            pbAiSuggesting.visibility = View.GONE
            flexAiSuggestionChips.removeAllViews()
            tvAiEmpty.visibility = View.GONE
        }
    }

    private fun createAiSuggestionChip(label: String, categoryId: String): TextView =
        TextView(requireContext()).apply {
            text = label
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            isSingleLine = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            minWidth = dp(72)
            maxWidth = dp(170)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setBackgroundResource(R.drawable.bg_manual_category_chip_unselected)
            setTextColor(requireContext().getColor(R.color.home_nav_active))
            setOnSingleClickListener {
                aiSuggestedCategoryId = categoryId
                binding?.selectCategoryChipById(categoryId)
            }
        }

    private fun FragmentManualInputBinding.selectCategoryChipById(categoryId: String) {
        val row = llCategoryRow ?: return
        for (i in 0 until row.childCount) {
            val v = row.getChildAt(i)
            if (v is TextView && v.tag == categoryId) {
                selectCategoryChip(v)
                return
            }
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

    private fun createCategoryChip(category: AppCategory, selected: Boolean): TextView =
        TextView(requireContext()).apply {
            text = category.name
            tag = category.id
            isSingleLine = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            minWidth = dp(72)
            maxWidth = dp(170)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(10)
            }
            applyChipStyle(this, selected)
            setOnSingleClickListener { selectCategoryChip(this) }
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
        val tagId = (tv.tag as? String).orEmpty()
        if (tagId.isNotEmpty() && tagId != aiSuggestedCategoryId) {
            aiSuggestedCategoryId = null
        }
        selectedCategoryChip?.let { applyChipStyle(it, false) }
        selectedCategoryChip = tv
        applyChipStyle(tv, true)
        selectedCategoryId = tagId
    }

    private fun FragmentManualInputBinding.openAddCategorySheet() {
        val sheet = AddCategoryBottomSheet()
        sheet.defaultTypeLabel = if (selectedTransactionType == "income") {
            getString(R.string.add_category_type_income)
        } else {
            getString(R.string.add_category_type_expense)
        }
        sheet.onAdd = { name, type ->
            val uid = firebaseAuth.currentUser?.uid.orEmpty()
            if (uid.isBlank()) {
                Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            } else {
                lifecycleScope.launch {
                    val created = categoryRepository.createCategory(uid, name, selectedTransactionType)
                    if (created == null) {
                        Toast.makeText(requireContext(), R.string.change_pwd_error_generic, Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    loadedCategories = loadedCategories + created
                    createCategoryChip(created, selected = false).also {
                        llCategoryRow.addView(it)
                        selectCategoryChip(it)
                    }
                    scheduleProcessDescriptionForAi()
                }
            }
        }
        sheet.show(childFragmentManager, AddCategoryBottomSheet::class.java.simpleName)
    }

    private fun showBudgetSelectionSheet() {
        val uid = firebaseAuth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedCategoryId.isBlank()) {
            Toast.makeText(requireContext(), R.string.manual_input_select_category_first, Toast.LENGTH_SHORT).show()
            return
        }
        cal.set(Calendar.DAY_OF_MONTH, selectedDay)
        val dateIso = "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            selectedDay,
        )
        val sheet = com.proptit.mad.ui.widget.BudgetSelectionBottomSheet()
        sheet.userId = uid
        sheet.categoryId = selectedCategoryId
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

    private fun FragmentManualInputBinding.clearSelectedBudget() {
        selectedBudgetId = null
        selectedBudgetName = null
        tvSelectedBudget.text = getString(R.string.budget_selection_tap_to_select)
        tvSelectedBudget.setTextColor(requireContext().getColor(R.color.home_text_muted))
    }

    private fun loadCategoriesFromFirestore(forceRefresh: Boolean = false) {
        val uid = firebaseAuth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return
        lifecycleScope.launch {
            getOrCreateUserSettings(uid)
                .onSuccess { isAutoCategoryEnabled = it.isAutoCategory }
                .onFailure {
                    isAutoCategoryEnabled = false
                }
            val categories = categoryRepository.getCategoriesForUser(uid, type = selectedTransactionType)
            loadedCategories = categories
            val addButton = binding?.btnAddCategory
            binding?.llCategoryRow?.removeAllViews()
            addButton?.let { binding?.llCategoryRow?.addView(it) }
            selectedCategoryChip = null
            selectedCategoryId = ""
            aiSuggestedCategoryId = null
            if (categories.isEmpty()) {
                hideAiSuggestionCard()
                return@launch
            }
            categories.forEachIndexed { index, category ->
                val chip = createCategoryChip(category, selected = index == 0)
                binding?.llCategoryRow?.addView(chip)
                if (index == 0) {
                    selectedCategoryChip = chip
                    selectedCategoryId = category.id
                }
            }
            if (!isAutoCategoryEnabled) {
                binding?.cardAiSuggestions?.visibility = View.GONE
            } else {
                scheduleProcessDescriptionForAi()
            }
        }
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
        val category = selectedCategoryId.ifBlank { selectedCategoryChip?.text?.toString().orEmpty() }
        if (category.isEmpty()) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        cal.set(Calendar.DAY_OF_MONTH, selectedDay)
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
                val budgetId = selectedBudgetId
                val usedAiSuggestion = isAutoCategoryEnabled &&
                    aiSuggestedCategoryId != null &&
                    selectedCategoryId == aiSuggestedCategoryId

        // Feedback: user override AI → ghi lại để lần sau gợi ý đúng hơn (offline)
        val userOverrodeAi = isAutoCategoryEnabled &&
            aiSuggestedCategoryId != null &&
            selectedCategoryId.isNotBlank() &&
            selectedCategoryId != aiSuggestedCategoryId
        if (userOverrodeAi) {
            runCatching {
                categoryFeedbackStore.recordCorrection(note, selectedCategoryId)
            }
        }
                val tx = TransactionToSave(
                    userId = uid,
                    walletId = walletId,
                    categoryId = category,
                    budgetId = if (selectedTransactionType == "expense") budgetId else null,
                    amount = amount.toInt(),
                    type = selectedTransactionType,
                    date = dateStr,
                    time = timeStr,
                    paymentMethod = "Tiền mặt",
                    note = note,
                    merchant = "",
                    source = "manual",
                    imageUrl = "",
                    ocrRawText = "",
                    isAutoCategory = usedAiSuggestion,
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
