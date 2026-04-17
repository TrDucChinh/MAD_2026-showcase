package com.proptit.mad.ui.main.receipt

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.bumptech.glide.Glide
import com.google.android.material.snackbar.Snackbar
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentOcrResultBinding
import com.proptit.mad.domain.model.OcrUiState
import com.proptit.mad.domain.model.ReceiptResponse
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

@AndroidEntryPoint
class OcrResultFragment : Fragment() {

    private var _binding: FragmentOcrResultBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReceiptViewModel by activityViewModels()

    private var croppedImageUri: Uri? = null
    private var editedAmount: Int? = null
    private var editedCategory: String? = null
    private var editedMerchant: String? = null
    private var editedNote: String = ""
    private var editedDisplayDate: String? = null
    private var editedDisplayTime: String? = null
    private var selectedBudgetId: String? = null
    private var selectedBudgetName: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOcrResultBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        croppedImageUri = viewModel.currentImageUriSnapshot
        setupClickListeners()
        applyWindowInsets()
        observeViewModel()
        viewModel.refreshCategorySuggestions()
        viewModel.currentResultSnapshot?.let(::bindResultData)
        bindPreviewImage()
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
        binding.btnBack.setOnClickListener { handleClose() }
        binding.btnCancel.setOnClickListener { handleClose() }

        binding.rowAmount.setOnClickListener {
            val initialValue = editedAmount?.toString()
                ?: viewModel.currentResultSnapshot?.totalAmount?.toString()
                ?: ""
            showTextEditDialog(
                title = "Sửa số tiền",
                initialValue = initialValue,
                inputType = InputType.TYPE_CLASS_NUMBER
            ) { value ->
                val parsed = value.filter(Char::isDigit).toIntOrNull()
                if (parsed == null || parsed <= 0) {
                    showSnackbar("Số tiền không hợp lệ")
                    return@showTextEditDialog
                }
                editedAmount = parsed
                binding.tvAmount.text = formatCurrency(parsed)
            }
        }

        binding.rowCategory.setOnClickListener {
            showCategorySelectionDialog()
        }

        binding.rowMerchant.setOnClickListener {
            showTextEditDialog(
                title = "Sửa cửa hàng/người nhận",
                initialValue = editedMerchant ?: binding.tvMerchant.text.toString()
            ) { value ->
                val cleanValue = value.trim()
                if (cleanValue.isBlank()) {
                    showSnackbar("Không được để trống cửa hàng/người nhận")
                    return@showTextEditDialog
                }
                editedMerchant = cleanValue
                binding.tvMerchant.text = cleanValue
            }
        }

        binding.rowDate.setOnClickListener {
            showDateTimePicker()
        }

        binding.rowNote.setOnClickListener {
            showTextEditDialog(
                title = "Thêm ghi chú",
                initialValue = editedNote
            ) { value ->
                editedNote = value.trim()
                binding.tvNote.text = editedNote.ifBlank { "Thêm ghi chú (tùy chọn)" }
            }
        }

        binding.rowBudget.setOnClickListener {
            showBudgetSelectionSheet()
        }

        binding.btnSave.setOnClickListener {
            val result = viewModel.currentResultSnapshot ?: run {
                showSnackbar("Không có dữ liệu hóa đơn để lưu")
                return@setOnClickListener
            }

            val displayDate = editedDisplayDate
                ?: result.date?.let(::formatDateDisplay)
                ?: getCurrentDateString()
            val displayTime = editedDisplayTime ?: getCurrentTimeString()
            val merchant = editedMerchant ?: result.merchantName.orEmpty()

            if (merchant.isBlank()) {
                showSnackbar("Vui lòng nhập cửa hàng/người nhận")
                return@setOnClickListener
            }

            val resolvedMerchantCategory = runCatching { result.merchantCategory }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let(viewModel::normalizeCategoryName)
                ?: "Khác"

            if (viewModel.shouldUseSupermarketFlow(result)) {
                viewModel.saveMultipleTransactions(
                    walletId = "default_wallet",
                    editedItems = result.items,
                    date = displayDate,
                    time = displayTime,
                    merchantName = merchant,
                    note = editedNote
                )
            } else {
                viewModel.saveSingleTransaction(
                    walletId = "default_wallet",
                    categoryId = viewModel.normalizeCategoryName(
                        editedCategory?.takeIf { it.isNotBlank() } ?: resolvedMerchantCategory
                    ),
                    budgetId = selectedBudgetId,
                    budgetName = selectedBudgetName,
                    amount = viewModel.resolvePreferredTotalAmount(result, editedAmount),
                    merchant = merchant,
                    note = editedNote,
                    date = displayDate,
                    time = displayTime
                )
            }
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

                        is OcrUiState.Scanning, is OcrUiState.Processing -> {
                            setActionsEnabled(false)
                        }

                        is OcrUiState.Saved -> {
                            setActionsEnabled(true)
                            val savedTxId = state.transactionId
                            if (!savedTxId.isNullOrBlank()) {
                                showSnackbar("Đã lưu Firestore: transactions/$savedTxId")
                            }
                            viewModel.markSaveFlowHandled()
                            findNavController().navigate(R.id.action_ocrResult_to_saveSuccess)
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

    private fun bindPreviewImage() {
        if (croppedImageUri == null) return
        Glide.with(requireContext())
            .load(croppedImageUri)
            .centerCrop()
            .into(binding.ivReceiptPreview)
    }

    private fun bindResultData(result: ReceiptResponse) {
        val savedPreview = viewModel.lastSavedReceiptPreviewSnapshot
        editedAmount = viewModel.resolvePreferredTotalAmount(result, savedPreview?.totalAmount)
        val apiCategory = runCatching { result.merchantCategory }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        editedCategory = viewModel.normalizeCategoryName(
            savedPreview?.primaryCategory?.takeIf { it.isNotBlank() } ?: apiCategory
        )
        editedMerchant = savedPreview?.merchant ?: result.merchantName?.takeIf { it.isNotBlank() }
        editedNote = savedPreview?.note.orEmpty()
        editedDisplayDate = savedPreview?.date?.let(::formatDateDisplay)
            ?: result.date?.let(::formatDateDisplay)
            ?: getCurrentDateString()
        editedDisplayTime = savedPreview?.time ?: getCurrentTimeString()
        selectedBudgetId = savedPreview?.budgetId
        selectedBudgetName = savedPreview?.budgetName

        binding.tvAmount.text = editedAmount?.let(::formatCurrency) ?: "0 đ"
        binding.tvCategory.text = mapCategoryToDisplay(viewModel.normalizeCategoryName(editedCategory))
        binding.tvMerchant.text = editedMerchant ?: "Cửa hàng chưa xác định"
        binding.tvDate.text = editedDisplayDate
        binding.tvNote.text = editedNote.ifBlank { "Thêm ghi chú (tùy chọn)" }
        updateBudgetSelectionDisplay()
        binding.tvLowConfidenceWarning.isVisible = result.merchantLowConf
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
        val category = viewModel.normalizeCategoryName(editedCategory)
        if (category.isBlank() || category == "Khác") {
            showSnackbar(getString(R.string.manual_input_select_category_first))
            return
        }
        val categoryId = viewModel.resolveCategoryIdForBudget(category)
        if (categoryId.isBlank() || categoryId == category) {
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

    private fun showCategorySelectionDialog() {
        val categories = viewModel.categorySuggestions.value
            .ifEmpty { listOf("Khác") }
        val selectedIndex = categories.indexOfFirst {
            it.equals(viewModel.normalizeCategoryName(editedCategory).orEmpty(), ignoreCase = true) ||
                it.equals(binding.tvCategory.text.toString(), ignoreCase = true)
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Chọn danh mục")
            .setSingleChoiceItems(categories.toTypedArray(), selectedIndex) { dialog, which ->
                editedCategory = categories[which]
                binding.tvCategory.text = categories[which]
                dialog.dismiss()
            }
            .setNeutralButton("Nhập tay") { _, _ ->
                showTextEditDialog(
                    title = "Nhập danh mục",
                    initialValue = editedCategory ?: ""
                ) { value ->
                    val cleanValue = value.trim()
                    if (cleanValue.isBlank()) {
                        showSnackbar("Danh mục không được để trống")
                        return@showTextEditDialog
                    }
                        editedCategory = viewModel.normalizeCategoryName(cleanValue)
                        binding.tvCategory.text = mapCategoryToDisplay(editedCategory)
                }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun showDateTimePicker() {
        val calendar = createCalendarFromCurrentSelection()
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                calendar.set(Calendar.YEAR, year)
                calendar.set(Calendar.MONTH, month)
                calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                TimePickerDialog(
                    requireContext(),
                    { _, hourOfDay, minute ->
                        calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                        calendar.set(Calendar.MINUTE, minute)
                        editedDisplayDate = formatCalendarDate(calendar)
                        editedDisplayTime = formatCalendarTime(calendar)
                        binding.tvDate.text = editedDisplayDate
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    true
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun createCalendarFromCurrentSelection(): Calendar {
        val calendar = Calendar.getInstance()
        val dateParts = editedDisplayDate?.split("/") ?: emptyList()
        val timeParts = editedDisplayTime?.split(":") ?: emptyList()

        if (dateParts.size == 3) {
            calendar.set(Calendar.DAY_OF_MONTH, dateParts[0].toIntOrNull() ?: calendar.get(Calendar.DAY_OF_MONTH))
            calendar.set(Calendar.MONTH, (dateParts[1].toIntOrNull() ?: 1) - 1)
            calendar.set(Calendar.YEAR, dateParts[2].toIntOrNull() ?: calendar.get(Calendar.YEAR))
        }

        if (timeParts.size == 2) {
            calendar.set(Calendar.HOUR_OF_DAY, timeParts[0].toIntOrNull() ?: calendar.get(Calendar.HOUR_OF_DAY))
            calendar.set(Calendar.MINUTE, timeParts[1].toIntOrNull() ?: calendar.get(Calendar.MINUTE))
        }

        return calendar
    }

    private fun handleClose() {
        viewModel.resetState()
        try {
            findNavController().navigate(R.id.action_ocrResult_to_receiptScan)
        } catch (_: Exception) {
            findNavController().popBackStack(R.id.receiptScanFragment, false)
        }
    }

    private fun setActionsEnabled(enabled: Boolean) {
        binding.btnSave.isEnabled = enabled
        binding.btnBack.isEnabled = enabled
        binding.btnCancel.isEnabled = enabled
        binding.rowAmount.isEnabled = enabled
        binding.rowCategory.isEnabled = enabled
        binding.rowMerchant.isEnabled = enabled
        binding.rowDate.isEnabled = enabled
        binding.rowNote.isEnabled = enabled
        binding.rowBudget.isEnabled = enabled
        binding.btnSave.alpha = if (enabled) 1f else 0.6f
        binding.btnCancel.alpha = if (enabled) 1f else 0.6f
    }

    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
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
            .setPositiveButton("Lưu") { _, _ ->
                onSave(input.text.toString())
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun formatCurrency(amount: Int): String {
        return "${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)} đ"
    }

    private fun formatDateDisplay(isoDate: String): String {
        val cleanValue = isoDate.substringBefore(" ")
        val parts = cleanValue.split("-")
        return if (parts.size == 3) {
            "${parts[2]}/${parts[1]}/${parts[0]}"
        } else {
            isoDate
        }
    }

    private fun formatCalendarDate(calendar: Calendar): String {
        val day = calendar.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val month = (calendar.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val year = calendar.get(Calendar.YEAR)
        return "$day/$month/$year"
    }

    private fun formatCalendarTime(calendar: Calendar): String {
        val hour = calendar.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
        val minute = calendar.get(Calendar.MINUTE).toString().padStart(2, '0')
        return "$hour:$minute"
    }

    private fun getCurrentDateString(): String = formatCalendarDate(Calendar.getInstance())

    private fun getCurrentTimeString(): String = formatCalendarTime(Calendar.getInstance())

    private fun mapCategoryToDisplay(category: String?): String {
        return category?.trim()?.replace('_', ' ')?.takeIf { it.isNotBlank() } ?: "Khác"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
