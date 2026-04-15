package com.proptit.mad.ui.main.inputmethod

import android.content.Context
import android.graphics.Rect
import android.text.Editable
import android.text.TextWatcher
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.datepicker.MaterialDatePicker
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.databinding.FragmentRecognitionResultBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@AndroidEntryPoint
class RecognitionResultFragment : BaseFragment<FragmentRecognitionResultBinding, RecognitionResultViewModel>() {

    override val layoutId: Int
        get() = R.layout.fragment_recognition_result

    override val viewModel: RecognitionResultViewModel by viewModels()

    private var isFormattingAmount = false
    private var selectedBudgetId: String? = null
    private var selectedBudgetName: String? = null
    private var currentTransactionType: String = TYPE_EXPENSE

    override fun setupData() {
        super.setupData()

        val recognizedText = arguments?.getString(ARG_RECOGNIZED_TEXT).orEmpty()
        viewModel.bindRecognizedText(recognizedText)

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            binding?.apply {
                tvRecognizedQuote.text = if (state.recognizedText.isNotBlank()) {
                    getString(R.string.recognition_result_quote_template, state.recognizedText)
                } else {
                    getString(R.string.recognition_result_quote_template, getString(R.string.ai_processing_preview_default))
                }
                val formattedAmount = formatAmountForDisplay(state.amount)
                if (etAmount.text?.toString() != formattedAmount) {
                    etAmount.setText(formattedAmount)
                    etAmount.setSelection(amountCursorPosition(formattedAmount))
                }
                currentTransactionType = state.transactionType
                tvTransactionType.text = transactionTypeLabel(state.transactionType)
                etCategory.setText(state.category, false)
                etDate.setText(state.date)
                etNote.setText(state.note)
            }
            setupCategoryDropdown(state.suggestedCategories)
        }

        viewModel.categoryActionResult.observe(viewLifecycleOwner) { result ->
            when (result) {
                is CategoryActionResult.Success -> {
                    viewModel.clearCategoryActionResult()
                    Toast.makeText(requireContext(), getString(R.string.recognition_result_add_category_success, result.name), Toast.LENGTH_SHORT).show()
                    binding?.etCategory?.showDropDown()
                }

                is CategoryActionResult.Error -> {
                    viewModel.clearCategoryActionResult()
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show()
                }

                null -> Unit
            }
        }

        viewModel.saveResult.observe(viewLifecycleOwner) { result ->
            when (result) {
                is SaveResult.Success -> {
                    val summary = result.summary
                    viewModel.clearSaveResult()

                    val bundle = android.os.Bundle().apply {
                        putString(RecognitionSaveSuccessFragment.ARG_AMOUNT, summary.amount)
                        putString(RecognitionSaveSuccessFragment.ARG_TRANSACTION_TYPE, summary.transactionType)
                        putString(RecognitionSaveSuccessFragment.ARG_CATEGORY, summary.category)
                        putString(RecognitionSaveSuccessFragment.ARG_BUDGET, summary.budget)
                        putString(RecognitionSaveSuccessFragment.ARG_DATE, summary.date)
                        putString(RecognitionSaveSuccessFragment.ARG_NOTE, summary.note)
                    }
                    findNavController().navigate(R.id.action_recognitionResult_to_saveSuccess, bundle)
                }
                is SaveResult.Error -> {
                    viewModel.clearSaveResult()
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_LONG).show()
                }
                null -> Unit
            }
        }

        setupKeyboardAwareScroll()
        setupDismissKeyboardOnOutsideTap()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener {
                val navController = findNavController()
                if (!navController.popBackStack(R.id.voiceInputFragment, false)) {
                    navController.popBackStack()
                }
            }
            btnCancel.setOnSingleClickListener {
                findNavController().popBackStack(R.id.inputMethodFragment, false)
            }
            btnSave.setOnSingleClickListener {
                viewModel.saveTransaction(
                    amountStr = etAmount.text?.toString().orEmpty(),
                    category = etCategory.text?.toString().orEmpty(),
                    dateDisplay = etDate.text?.toString().orEmpty(),
                    note = etNote.text?.toString().orEmpty(),
                    transactionTypeDisplay = tvTransactionType.text?.toString().orEmpty(),
                    budgetName = selectedBudgetName,
                    budgetId = selectedBudgetId,
                )
            }

            etDate.setOnSingleClickListener { showDatePicker() }
            ivDatePicker.setOnSingleClickListener { showDatePicker() }

            ivCategoryDropdown.setOnSingleClickListener {
                etCategory.showDropDown()
            }

            cardTransactionType.setOnSingleClickListener { showTransactionTypeDialog() }
            ivTransactionTypeDropdown.setOnSingleClickListener { showTransactionTypeDialog() }
            btnAddCategory.setOnSingleClickListener { openAddCategorySheet() }

            cardBudgetSelection.setOnSingleClickListener { showBudgetSelectionSheet() }

            etAmount.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

                override fun afterTextChanged(s: Editable?) {
                    if (isFormattingAmount) return
                    val raw = s?.toString().orEmpty()
                    val formatted = formatAmountForDisplay(raw)
                    if (raw == formatted) return

                    isFormattingAmount = true
                    etAmount.setText(formatted)
                    etAmount.setSelection(amountCursorPosition(formatted))
                    isFormattingAmount = false
                }
            })

            etCategory.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (before != count) {
                        resetBudgetSelectionUi()
                    }
                }

                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
    }

    private fun formatAmountForDisplay(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isBlank()) return ""

        val reversed = digits.reversed()
        return reversed.chunked(3).joinToString(",").reversed()
    }

    private fun amountCursorPosition(formatted: String): Int {
        if (formatted.isBlank()) return 0
        return formatted.length
    }

    private fun setupCategoryDropdown(suggestedCategories: List<String>) {
        val context = context ?: return
        val orderedCategories = suggestedCategories
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        val dropdownAdapter = ArrayAdapter(
            context,
            android.R.layout.simple_dropdown_item_1line,
            orderedCategories,
        )

        binding?.etCategory?.apply {
            threshold = 0
            setAdapter(dropdownAdapter)
            setOnClickListener { showDropDown() }
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) showDropDown()
            }
        }
    }

    private fun showTransactionTypeDialog() {
        val dialog = CategoryTypeDialogFragment().apply {
            selectedType = transactionTypeLabel(currentTransactionType)
            onTypeSelected = { selectedTypeLabel ->
                val selectedTypeKey = transactionTypeKey(selectedTypeLabel)
                currentTransactionType = selectedTypeKey
                binding?.tvTransactionType?.text = selectedTypeLabel
                binding?.etCategory?.setText("", false)
                resetBudgetSelectionUi()
                viewModel.onTransactionTypeChanged(selectedTypeKey)
            }
        }
        dialog.show(childFragmentManager)
    }

    private fun openAddCategorySheet() {
        val sheet = AddCategoryBottomSheet().apply {
            defaultTypeLabel = transactionTypeLabel(currentTransactionType)
            onAdd = { name, type ->
                if (name.isBlank()) {
                    Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
                } else {
                    currentTransactionType = type
                    binding?.tvTransactionType?.text = transactionTypeLabel(type)
                    resetBudgetSelectionUi()
                    viewModel.addCategory(name, type)
                }
            }
        }
        sheet.show(childFragmentManager, AddCategoryBottomSheet::class.java.simpleName)
    }

    private fun transactionTypeLabel(type: String): String {
        return if (type == TYPE_INCOME) {
            getString(R.string.add_category_type_income)
        } else {
            getString(R.string.add_category_type_expense)
        }
    }

    private fun transactionTypeKey(label: String): String {
        return if (label == getString(R.string.add_category_type_income)) TYPE_INCOME else TYPE_EXPENSE
    }

    private fun resetBudgetSelectionUi() {
        selectedBudgetId = null
        selectedBudgetName = null
        binding?.tvSelectedBudget?.text = getString(R.string.budget_selection_tap_to_select)
        binding?.tvSelectedBudget?.setTextColor(requireContext().getColor(R.color.home_text_muted))
    }

    private fun showDatePicker() {
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        val currentText = binding?.etDate?.text?.toString().orEmpty()
        val initialSelection = runCatching { format.parse(currentText)?.time }
            .getOrNull()
            ?: MaterialDatePicker.todayInUtcMilliseconds()

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(getString(R.string.recognition_result_date))
            .setTheme(R.style.ThemeOverlay_MAD_MaterialDatePicker)
            .setSelection(initialSelection)
            .build()

        picker.addOnPositiveButtonClickListener { selection ->
            binding?.etDate?.setText(format.format(Date(selection)))
        }

        picker.show(childFragmentManager, "recognition_date_picker")
    }

    private fun showBudgetSelectionSheet() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            return
        }
        val category = binding?.etCategory?.text?.toString().orEmpty()
        if (category.isBlank()) {
            Toast.makeText(requireContext(), R.string.manual_input_select_category_first, Toast.LENGTH_SHORT).show()
            return
        }

        // Budget sheet needs Firestore category_id, not display name.
        val categoryId = viewModel.resolveCategoryIdForBudget(category)
        if (categoryId.isBlank() || categoryId == category) {
            Toast.makeText(requireContext(), R.string.manual_input_select_category_first, Toast.LENGTH_SHORT).show()
            return
        }

        val dateDisplay = binding?.etDate?.text?.toString().orEmpty()
        val dateIso = runCatching {
            val sdfIn = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            val sdfOut = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            sdfOut.format(sdfIn.parse(dateDisplay)!!)
        }.getOrElse { dateDisplay }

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

    private fun setupKeyboardAwareScroll() {
        val rootView = binding?.root ?: return

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, insets ->
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            binding?.contentScroll?.setPadding(
                0,
                0,
                0,
                imeBottom + 16.dp(),
            )
            insets
        }

        listOf(binding?.etAmount, binding?.etNote).forEach { field ->
            field?.setOnFocusChangeListener { view, hasFocus ->
                if (hasFocus) {
                    scrollFieldAboveKeyboard(view)
                }
            }
        }

        ViewCompat.requestApplyInsets(rootView)
    }

    private fun setupDismissKeyboardOnOutsideTap() {
        val rootView = binding?.root ?: return
        rootView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                val focusedView = activity?.currentFocus
                if (focusedView != null && isTouchOutsideView(focusedView, event.rawX.toInt(), event.rawY.toInt())) {
                    hideKeyboardAndClearFocus(focusedView)
                }
            } else if (event.action == MotionEvent.ACTION_UP) {
                rootView.performClick()
            }
            false
        }
    }

    private fun isTouchOutsideView(view: View, x: Int, y: Int): Boolean {
        val rect = Rect()
        view.getGlobalVisibleRect(rect)
        return !rect.contains(x, y)
    }

    private fun hideKeyboardAndClearFocus(focusedView: View) {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(focusedView.windowToken, 0)
        focusedView.clearFocus()
    }

    private fun scrollFieldAboveKeyboard(view: View) {
        val scrollView = binding?.contentScroll ?: return
        val scrollContent = scrollView.getChildAt(0) ?: return

        scrollView.post {
            val targetTop = view.topRelativeTo(scrollContent)
            scrollView.smoothScrollTo(0, (targetTop - 28.dp()).coerceAtLeast(0))
        }
    }

    private fun View.topRelativeTo(parent: View): Int {
        var current: View? = this
        var totalTop = 0
        while (current != null && current !== parent) {
            totalTop += current.top
            current = current.parent as? View
        }
        return totalTop
    }

    private fun Int.dp(): Int = (this * resources.displayMetrics.density).toInt()

    companion object {
        const val ARG_RECOGNIZED_TEXT = "recognizedText"
    }
}


