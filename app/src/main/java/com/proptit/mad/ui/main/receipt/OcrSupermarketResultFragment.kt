package com.proptit.mad.ui.main.receipt

import android.net.Uri
import android.os.Bundle
import android.app.DatePickerDialog
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.android.material.snackbar.Snackbar
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentOcrSupermarketResultBinding
import com.proptit.mad.domain.model.LineItem
import com.proptit.mad.domain.model.OcrUiState
import com.proptit.mad.domain.model.ReceiptResponse
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@AndroidEntryPoint
class OcrSupermarketResultFragment : Fragment() {

    private var _binding: FragmentOcrSupermarketResultBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReceiptViewModel by activityViewModels()

    private var croppedImageUri: Uri? = null
    private var editedMerchant: String? = null
    private var editedDisplayDate: String? = null
    private var editedTotalAmount: Int = 0
    private var isTotalLockedByReceipt: Boolean = false
    private val editedBreakdown = linkedMapOf<String, Int>()
    private var selectedBudgetId: String? = null
    private var selectedBudgetName: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOcrSupermarketResultBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        croppedImageUri = viewModel.currentImageUriSnapshot
        setupClickListeners()
        applyWindowInsets()
        observeViewModel()
        viewModel.currentResultSnapshot?.let(::bindResultData)
    }

    private fun applyWindowInsets() {
        val headerTop = binding.layoutHeader.paddingTop
        val bottomPadding = binding.layoutBottomActions.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.layoutHeader.updatePadding(top = headerTop + systemBars.top)
            binding.layoutBottomActions.updatePadding(bottom = bottomPadding + systemBars.bottom)
            insets
        }
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener {
            closeScreen()
        }
        binding.btnCancel.setOnClickListener {
            closeScreen()
        }

        binding.tvAmount.setOnClickListener {
            showTextEditDialog(
                title = "Sửa tổng tiền",
                initialValue = editedTotalAmount.toString(),
                inputType = InputType.TYPE_CLASS_NUMBER
            ) { value ->
                val parsed = value.filter(Char::isDigit).toIntOrNull()
                if (parsed == null || parsed <= 0) {
                    showSnackbar("Tổng tiền không hợp lệ")
                    return@showTextEditDialog
                }
                editedTotalAmount = parsed
                isTotalLockedByReceipt = true
                binding.tvAmount.text = formatCurrency(editedTotalAmount)
            }
        }
        
        binding.rowMerchant.setOnClickListener {
            showTextEditDialog(
                title = "Sửa cửa hàng",
                initialValue = editedMerchant ?: binding.tvMerchant.text.toString()
            ) { value ->
                val cleanValue = value.trim()
                if (cleanValue.isBlank()) {
                    showSnackbar("Tên cửa hàng không được để trống")
                    return@showTextEditDialog
                }
                editedMerchant = cleanValue
                binding.tvMerchant.text = cleanValue
            }
        }
        binding.rowDate.setOnClickListener { showDatePickerDialog() }
        binding.rowBudget.setOnClickListener { showBudgetSelectionSheet() }
        
        binding.btnSave.setOnClickListener {
            val result = viewModel.currentResultSnapshot ?: run {
                showSnackbar("Không có kết quả OCR để lưu")
                return@setOnClickListener
            }
            val itemsToSave = buildEditedItems(result)
            viewModel.saveMultipleTransactions(
                walletId = "default_wallet",
                editedItems = itemsToSave,
                budgetId = selectedBudgetId,
                budgetName = selectedBudgetName,
                totalAmountOverride = editedTotalAmount,
                date = editedDisplayDate ?: result.date?.let(::formatDateDisplay) ?: getCurrentDateString(),
                merchantName = editedMerchant
            )
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    when (state) {
                        is OcrUiState.Success -> {
                            bindResultData(state.result)
                            setActionsEnabled(true)
                        }

                        is OcrUiState.Scanning, is OcrUiState.Processing -> setActionsEnabled(false)

                        is OcrUiState.Saved -> {
                            setActionsEnabled(true)
                            showSnackbar("Lưu thành công")
                            viewModel.resetState()
                            findNavController().popBackStack(R.id.receiptScanFragment, false)
                        }

                        is OcrUiState.Error -> {
                            setActionsEnabled(true)
                            showSnackbar(state.message)
                        }

                        else -> Unit
                    }
                }
            }
        }
    }

    private fun bindResultData(result: ReceiptResponse) {
        editedMerchant = result.merchantName?.takeIf { it.isNotBlank() } ?: "Siêu thị"
        editedDisplayDate = result.date?.let(::formatDateDisplay) ?: getCurrentDateString()
        editedBreakdown.clear()
        val itemBreakdown = result.items
            .groupBy {
                val editedCategory = runCatching { it.editedCategory }.getOrNull()
                val rawCategory = editedCategory
                    ?.takeIf { category -> !category.isNullOrBlank() }
                    ?: runCatching { it.category }.getOrNull()
                viewModel.normalizeCategoryName(rawCategory)
            }
            .mapValues { (_, items) ->
                items.sumOf { item ->
                    val candidateAmount = item.editedAmount?.takeIf { it > 0 }
                        ?: item.totalPrice?.takeIf { it > 0 }
                        ?: 0
                    candidateAmount
                }
            }
            .filterValues { it > 0 }

        val sourceBreakdown = if (itemBreakdown.isNotEmpty()) {
            itemBreakdown
        } else {
            (result.breakdown ?: emptyMap())
                .mapKeys { (category, _) -> viewModel.normalizeCategoryName(category) }
                .filterValues { it > 0 }
        }
        sourceBreakdown.toSortedMap().forEach { (category, amount) ->
            editedBreakdown[category] = amount
        }

        val breakdownSum = editedBreakdown.values.sum()
        val apiTotal = result.totalAmount ?: 0
        val apiTotalReliable = apiTotal > 0 && (
            breakdownSum <= 0 || abs(apiTotal - breakdownSum) <= max(5_000, (breakdownSum * 0.2f).toInt())
        )
        isTotalLockedByReceipt = apiTotalReliable
        editedTotalAmount = when {
            apiTotalReliable -> apiTotal
            breakdownSum > 0 -> breakdownSum
            else -> apiTotal.coerceAtLeast(0)
        }

        if (editedBreakdown.isEmpty() && editedTotalAmount > 0) {
            val fallbackCategory = viewModel.normalizeCategoryName(result.merchantCategory.takeIf { it.isNotBlank() })
            editedBreakdown[fallbackCategory] = editedTotalAmount
            isTotalLockedByReceipt = false
        }

        binding.tvMerchant.text = editedMerchant
        binding.tvDate.text = editedDisplayDate
        binding.tvAmount.text = formatCurrency(editedTotalAmount)
        updateBudgetSelectionDisplay()
        binding.tvLowConfidenceWarning.isVisible = result.merchantLowConf
        renderBreakdownRows()
    }

    private fun updateBudgetSelectionDisplay() {
        val budgetName = selectedBudgetName?.takeIf { it.isNotBlank() }
        if (budgetName != null) {
            binding.tvSelectedBudget.text = budgetName
            binding.tvSelectedBudget.setTextColor(requireContext().getColor(R.color.home_text_title))
        } else {
            binding.tvSelectedBudget.text = getString(R.string.budget_selection_tap_to_select)
            binding.tvSelectedBudget.setTextColor(requireContext().getColor(R.color.home_text_muted))
        }
    }

    private fun showBudgetSelectionSheet() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            showSnackbar(getString(R.string.auth_error_generic))
            return
        }
        val dominantCategory = resolveDominantCategoryForBudget()
        if (dominantCategory == null) {
            showSnackbar(getString(R.string.manual_input_select_category_first))
            return
        }
        val categoryId = viewModel.resolveCategoryIdForBudget(dominantCategory)
        if (categoryId.isBlank() || categoryId == dominantCategory) {
            showSnackbar(getString(R.string.manual_input_select_category_first))
            return
        }
        val dateDisplay = editedDisplayDate ?: getCurrentDateString()
        val dateIso = runCatching {
            val parts = dateDisplay.split("/")
            if (parts.size == 3) {
                "%04d-%02d-%02d".format(
                    parts[2].toInt(),
                    parts[1].toInt(),
                    parts[0].toInt()
                )
            } else {
                dateDisplay
            }
        }.getOrElse { dateDisplay }

        val sheet = com.proptit.mad.ui.widget.BudgetSelectionBottomSheet()
        sheet.userId = uid
        sheet.categoryId = categoryId
        sheet.dateIso = dateIso
        sheet.onBudgetSelected = { budget ->
            selectedBudgetId = budget.id
            selectedBudgetName = budget.budgetName
            updateBudgetSelectionDisplay()
        }
        sheet.onNoBudgetSelected = {
            selectedBudgetId = null
            selectedBudgetName = null
            updateBudgetSelectionDisplay()
        }
        sheet.show(childFragmentManager, com.proptit.mad.ui.widget.BudgetSelectionBottomSheet::class.java.simpleName)
    }

    private fun resolveDominantCategoryForBudget(): String? {
        val candidate = editedBreakdown.maxByOrNull { it.value }?.key
        if (!candidate.isNullOrBlank() && !candidate.equals("Khác", ignoreCase = true)) {
            return candidate
        }
        val result = viewModel.currentResultSnapshot
        val fallback = result?.merchantCategory?.takeIf { it.isNotBlank() }
        val normalizedFallback = viewModel.normalizeCategoryName(fallback)
        return normalizedFallback.takeIf { !it.equals("Khác", ignoreCase = true) }
    }

    private fun renderBreakdownRows() {
        binding.layoutBreakdownContainer.removeAllViews()
        editedBreakdown.forEach { (category, amount) ->
            binding.layoutBreakdownContainer.addView(createBreakdownRow(category, amount))
        }
        binding.tvTotalHint.text = "${editedBreakdown.size} danh mục được lưu chung một hóa đơn"
        if (!isTotalLockedByReceipt) {
            editedTotalAmount = editedBreakdown.values.sum()
        }
        binding.tvAmount.text = formatCurrency(editedTotalAmount)
    }

    private fun createBreakdownRow(category: String, amount: Int): View {
        val context = requireContext()
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundResource(R.drawable.bg_ocr_row_item)
            minimumHeight = dpToPx(56)
            setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dpToPx(10)
            }
        }

        val categoryView = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = mapCategoryToDisplay(category)
            setTextColor(ContextCompat.getColor(context, R.color.neutral100))
            textSize = 15f
            typeface = ResourcesCompat.getFont(context, R.font.font_semi_bold)
        }

        val amountView = TextView(context).apply {
            text = formatCurrency(amount)
            setTextColor(ContextCompat.getColor(context, R.color.home_nav_active))
            textSize = 15f
            typeface = ResourcesCompat.getFont(context, R.font.font_semi_bold)
        }

        row.addView(categoryView)
        row.addView(amountView)
        row.setOnClickListener {
            showTextEditDialog(
                title = "Sửa số tiền cho ${mapCategoryToDisplay(category)}",
                initialValue = amount.toString(),
                inputType = InputType.TYPE_CLASS_NUMBER
            ) { value ->
                val parsed = value.filter(Char::isDigit).toIntOrNull()
                if (parsed == null || parsed <= 0) {
                    showSnackbar("Số tiền không hợp lệ")
                    return@showTextEditDialog
                }
                editedBreakdown[category] = parsed
                renderBreakdownRows()
            }
        }
        return row
    }

    private fun buildEditedItems(result: ReceiptResponse): List<LineItem> {
        val sourceRows = if (editedBreakdown.isNotEmpty()) {
            editedBreakdown
        } else {
            linkedMapOf(
                (result.merchantCategory.takeIf { it.isNotBlank() } ?: "Khác") to editedTotalAmount
            )
        }

        return sourceRows
            .filterValues { it > 0 }
            .map { (category, amount) ->
            LineItem(
                name = editedMerchant ?: result.merchantName.orEmpty(),
                quantity = 1f,
                unitPrice = amount,
                totalPrice = amount,
                category = viewModel.normalizeCategoryName(category),
                confidence = 1f,
                lowConfidence = false,
                editedCategory = viewModel.normalizeCategoryName(category),
                editedAmount = amount
            )
        }
    }

    private fun showTextEditDialog(
        title: String,
        initialValue: String,
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        onSave: (String) -> Unit
    ) {
        val input = EditText(requireContext()).apply {
            setText(initialValue)
            setSelection(text.length)
            this.inputType = inputType
        }
        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setView(input)
            .setPositiveButton("Lưu") { _, _ -> onSave(input.text.toString()) }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun setActionsEnabled(enabled: Boolean) {
        binding.btnSave.isEnabled = enabled
        binding.btnBack.isEnabled = enabled
        binding.btnCancel.isEnabled = enabled
        binding.rowMerchant.isEnabled = enabled
        binding.rowDate.isEnabled = enabled
        binding.rowBudget.isEnabled = enabled
        binding.tvAmount.isEnabled = enabled
        binding.btnSave.alpha = if (enabled) 1f else 0.6f
        binding.btnBack.alpha = if (enabled) 1f else 0.6f
        binding.btnCancel.alpha = if (enabled) 1f else 0.6f
        binding.tvAmount.alpha = if (enabled) 1f else 0.6f
    }

    private fun closeScreen() {
        viewModel.resetState()
        try {
            findNavController().navigate(R.id.action_ocrSupermarketResult_to_receiptScan)
        } catch (_: Exception) {
            findNavController().popBackStack(R.id.receiptScanFragment, false)
        }
    }

    private fun showDatePickerDialog() {
        val initialDate = parseDisplayDate(editedDisplayDate ?: binding.tvDate.text.toString())
            ?: Calendar.getInstance()
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                val selectedDate = "%02d/%02d/%04d".format(dayOfMonth, month + 1, year)
                editedDisplayDate = selectedDate
                binding.tvDate.text = selectedDate
            },
            initialDate.get(Calendar.YEAR),
            initialDate.get(Calendar.MONTH),
            initialDate.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun parseDisplayDate(displayDate: String): Calendar? {
        val parts = displayDate.trim().split("/")
        if (parts.size != 3) return null
        val day = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val year = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
    }

    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun formatCurrency(amount: Int): String {
        return "${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)} đ"
    }

    private fun formatDateDisplay(isoDate: String): String {
        val parts = isoDate.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else isoDate
    }

    private fun getCurrentDateString(): String {
        val cal = Calendar.getInstance()
        val day = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val month = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val year = cal.get(Calendar.YEAR)
        return "$day/$month/$year"
    }

    private fun mapCategoryToDisplay(category: String?): String {
        return category?.trim()?.replace('_', ' ')?.takeIf { it.isNotBlank() } ?: "Khác"
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
