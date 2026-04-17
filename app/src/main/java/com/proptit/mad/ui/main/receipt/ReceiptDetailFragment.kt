package com.proptit.mad.ui.main.receipt

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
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
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.bumptech.glide.Glide
import com.google.android.material.snackbar.Snackbar
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentReceiptDetailBinding
import com.proptit.mad.domain.model.SavedReceiptPreview
import dagger.hilt.android.AndroidEntryPoint
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

@AndroidEntryPoint
class ReceiptDetailFragment : Fragment() {

    private var _binding: FragmentReceiptDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReceiptViewModel by activityViewModels()
    private var currentPreview: SavedReceiptPreview? = null
    private var draftPreview: SavedReceiptPreview? = null
    private var isEditMode: Boolean = false
    private val paymentMethodOptions = arrayOf("Tiền mặt", "Chuyển khoản", "Thẻ", "Ví điện tử", "Khác")

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReceiptDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val preview = viewModel.lastSavedReceiptPreviewSnapshot
        if (preview == null) {
            findNavController().navigateUp()
            return
        }
        currentPreview = preview
        viewModel.refreshCategorySuggestions()
        applyWindowInsets()
        setupFieldEditClickListeners()

        binding.btnBack.setOnClickListener { closeScreen() }
        binding.btnShare.setOnClickListener {
            currentPreview?.let(::shareReceipt)
        }
        binding.btnEdit.setOnClickListener {
            if (isEditMode) {
                saveDraftChanges()
            } else {
                enterEditMode()
            }
        }
        binding.btnDelete.setOnClickListener {
            if (isEditMode) {
                showSnackbar("Đang ở chế độ chỉnh sửa. Bấm Lưu chỉnh sửa hoặc Hủy")
            } else {
                showDeleteConfirmDialog()
            }
        }
        binding.btnCancel.setOnClickListener {
            if (isEditMode) {
                discardDraftChanges()
            } else {
                closeScreen()
            }
        }
        bindPreview(preview)
        refreshActionButtons()
    }

    private fun applyWindowInsets() {
        val headerTop = binding.layoutHeader.paddingTop
        val bottomActionsBottom = binding.layoutBottomActions.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.layoutHeader.updatePadding(top = headerTop + systemBars.top)
            binding.layoutBottomActions.updatePadding(bottom = bottomActionsBottom + systemBars.bottom)
            insets
        }
    }

    private fun bindPreview(preview: SavedReceiptPreview) {
        val imageSource = preview.imageUri?.let(Uri::parse) ?: preview.imageUrl
        Glide.with(requireContext())
            .load(imageSource)
            .centerCrop()
            .into(binding.ivReceiptPreview)

        binding.tvAmount.text = formatCurrency(preview.totalAmount)
        binding.tvSummaryDate.text = buildDateTimeText(preview.date, preview.time)
        binding.tvMerchant.text = preview.merchant.ifBlank { "Không rõ cửa hàng" }
        binding.tvCategory.text = mapCategoryToDisplay(preview.primaryCategory)
        binding.tvBudget.text = preview.budgetName?.takeIf { it.isNotBlank() } ?: getString(R.string.budget_selection_tap_to_select)
        binding.tvDate.text = buildDateTimeText(preview.date, preview.time, detailMode = true)
        binding.tvPaymentMethod.text = preview.paymentMethod
        binding.tvNote.text = preview.note.ifBlank { "Không có ghi chú" }
    }

    private fun refreshActionButtons() {
        if (isEditMode) {
            binding.btnEdit.text = "Lưu chỉnh sửa"
            binding.btnDelete.visibility = View.GONE
            binding.btnCancel.visibility = View.VISIBLE
            binding.btnShare.isEnabled = false
            binding.btnShare.alpha = 0.5f
        } else {
            binding.btnEdit.text = "Chỉnh sửa"
            binding.btnDelete.visibility = View.VISIBLE
            binding.btnDelete.text = "Xóa"
            binding.btnCancel.visibility = View.GONE
            binding.btnShare.isEnabled = true
            binding.btnShare.alpha = 1f
        }
    }

    private fun enterEditMode() {
        val preview = currentPreview ?: return
        draftPreview = preview.copy()
        isEditMode = true
        refreshActionButtons()
        showSnackbar("Đang ở chế độ chỉnh sửa. Chạm trực tiếp vào từng trường để sửa")
    }

    private fun setupFieldEditClickListeners() {
        binding.tvAmount.setOnClickListener {
            if (!isEditMode) return@setOnClickListener
            showAmountEditDialog()
        }
        binding.tvMerchant.setOnClickListener {
            if (!isEditMode) return@setOnClickListener
            showMerchantEditDialog()
        }
        binding.tvCategory.setOnClickListener {
            if (!isEditMode) return@setOnClickListener
            showCategorySelectionDialog()
        }
        binding.tvBudget.setOnClickListener {
            if (!isEditMode) return@setOnClickListener
            showBudgetSelectionSheet()
        }
        binding.tvDate.setOnClickListener {
            if (!isEditMode) return@setOnClickListener
            showDateTimePickerDialog()
        }
        binding.tvSummaryDate.setOnClickListener {
            if (!isEditMode) return@setOnClickListener
            showDateTimePickerDialog()
        }
        binding.tvPaymentMethod.setOnClickListener {
            if (!isEditMode) return@setOnClickListener
            showPaymentMethodDialog()
        }
        binding.tvNote.setOnClickListener {
            if (!isEditMode) return@setOnClickListener
            showNoteEditDialog()
        }
    }

    private fun discardDraftChanges() {
        val preview = currentPreview ?: return
        draftPreview = null
        isEditMode = false
        bindPreview(preview)
        refreshActionButtons()
        showSnackbar("Đã hủy thay đổi")
    }

    private fun saveDraftChanges() {
        val original = currentPreview ?: return
        val draft = draftPreview ?: return
        val budgetChanged = original.budgetId != draft.budgetId

        val hasChanges = draft != original
        if (!hasChanges) {
            isEditMode = false
            draftPreview = null
            refreshActionButtons()
            showSnackbar("Không có thay đổi để lưu")
            return
        }

        viewModel.updateSavedReceiptAndPersist(
            category = draft.primaryCategory,
            budgetId = if (budgetChanged) draft.budgetId else original.budgetId,
            budgetName = if (budgetChanged) draft.budgetName else original.budgetName,
            budgetSelectionChanged = budgetChanged,
            isoDate = draft.date,
            time = draft.time,
            amount = draft.totalAmount,
            merchant = draft.merchant,
            note = draft.note,
            paymentMethod = draft.paymentMethod
        ) { success, error ->
            if (success) {
                currentPreview = draft
                draftPreview = null
                isEditMode = false
                bindPreview(draft)
                refreshActionButtons()
                showSnackbar("Đã lưu thay đổi")
            } else {
                showSnackbar("Lưu thất bại: ${error ?: "Không rõ lỗi"}")
            }
        }
    }

    private fun showBudgetSelectionSheet() {
        val preview = draftPreview ?: return
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            showSnackbar(getString(R.string.auth_error_generic))
            return
        }

        val category = viewModel.normalizeCategoryName(preview.primaryCategory)
        val categoryId = viewModel.resolveCategoryIdForBudget(category)
        if (categoryId.isBlank() || categoryId == category) {
            showSnackbar(getString(R.string.manual_input_select_category_first))
            return
        }

        val sheet = com.proptit.mad.ui.widget.BudgetSelectionBottomSheet()
        sheet.userId = uid
        sheet.categoryId = categoryId
        sheet.dateIso = preview.date
        sheet.onBudgetSelected = { budget ->
            val updated = preview.copy(
                budgetId = budget.id,
                budgetName = budget.budgetName
            )
            draftPreview = updated
            bindPreview(updated)
            showSnackbar("Đã cập nhật tạm ngân sách")
        }
        sheet.onNoBudgetSelected = {
            val updated = preview.copy(
                budgetId = null,
                budgetName = null
            )
            draftPreview = updated
            bindPreview(updated)
            showSnackbar("Đã bỏ chọn ngân sách")
        }
        sheet.show(childFragmentManager, com.proptit.mad.ui.widget.BudgetSelectionBottomSheet::class.java.simpleName)
    }

    private fun showAmountEditDialog() {
        val preview = draftPreview ?: return
        showTextEditDialog(
            title = "Sửa số tiền",
            initialValue = preview.totalAmount.toString(),
            inputType = InputType.TYPE_CLASS_NUMBER
        ) { value ->
            val parsedAmount = value.filter(Char::isDigit).toIntOrNull()
            if (parsedAmount == null || parsedAmount <= 0) {
                showSnackbar("Số tiền không hợp lệ")
                return@showTextEditDialog
            }
            val updated = preview.copy(totalAmount = parsedAmount)
            draftPreview = updated
            bindPreview(updated)
            showSnackbar("Đã cập nhật tạm số tiền")
        }
    }

    private fun showMerchantEditDialog() {
        val preview = draftPreview ?: return
        showTextEditDialog(
            title = "Sửa cửa hàng/Người nhận",
            initialValue = preview.merchant
        ) { value ->
            val merchant = value.trim()
            if (merchant.isBlank()) {
                showSnackbar("Cửa hàng/Người nhận không được để trống")
                return@showTextEditDialog
            }
            val updated = preview.copy(merchant = merchant)
            draftPreview = updated
            bindPreview(updated)
            showSnackbar("Đã cập nhật tạm cửa hàng")
        }
    }

    private fun showCategorySelectionDialog() {
        val preview = draftPreview ?: return
        val categories = viewModel.categorySuggestions.value.ifEmpty {
            listOf(
                "Thực phẩm & Đồ uống",
                "Mua sắm",
                "Di chuyển",
                "Sức khỏe",
                "Giải trí",
                "Tiện ích",
                "Giáo dục",
                "Khác"
            )
        }
        val selectedIndex = categories.indexOfFirst {
            it.equals(preview.primaryCategory, ignoreCase = true)
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Chọn danh mục")
            .setSingleChoiceItems(categories.toTypedArray(), selectedIndex) { dialog, which ->
                val selectedCategory = categories[which]
                val updated = preview.copy(primaryCategory = selectedCategory)
                draftPreview = updated
                bindPreview(updated)
                showSnackbar("Đã cập nhật tạm danh mục")
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showDateTimePickerDialog() {
        val preview = draftPreview ?: return
        val calendar = parseIsoDate(preview.date)
        val timeParts = preview.time?.split(":") ?: emptyList()
        if (timeParts.size == 2) {
            calendar.set(Calendar.HOUR_OF_DAY, timeParts[0].toIntOrNull() ?: calendar.get(Calendar.HOUR_OF_DAY))
            calendar.set(Calendar.MINUTE, timeParts[1].toIntOrNull() ?: calendar.get(Calendar.MINUTE))
        }

        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    requireContext(),
                    { _, hourOfDay, minute ->
                        val isoDate = "%04d-%02d-%02d".format(year, month + 1, dayOfMonth)
                        val formattedTime = "%02d:%02d".format(hourOfDay, minute)
                        val updated = preview.copy(date = isoDate, time = formattedTime)
                        draftPreview = updated
                        bindPreview(updated)
                        showSnackbar("Đã cập nhật tạm ngày giao dịch")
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

    private fun showPaymentMethodDialog() {
        val preview = draftPreview ?: return
        val selectedIndex = paymentMethodOptions.indexOfFirst {
            it.equals(preview.paymentMethod, ignoreCase = true)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Sửa phương thức thanh toán")
            .setSingleChoiceItems(paymentMethodOptions, selectedIndex) { dialog, which ->
                val selectedMethod = paymentMethodOptions[which]
                val updated = preview.copy(paymentMethod = selectedMethod)
                draftPreview = updated
                bindPreview(updated)
                showSnackbar("Đã cập nhật tạm phương thức thanh toán")
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showNoteEditDialog() {
        val preview = draftPreview ?: return
        showTextEditDialog(
            title = "Sửa ghi chú",
            initialValue = preview.note
        ) { value ->
            val note = value.trim()
            val updated = preview.copy(note = note)
            draftPreview = updated
            bindPreview(updated)
            showSnackbar("Đã cập nhật tạm ghi chú")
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
            .setPositiveButton("Lưu") { _, _ ->
                onSave(input.text.toString())
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showDeleteConfirmDialog() {
        val preview = currentPreview ?: return
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa giao dịch")
            .setMessage("Bạn có chắc muốn xóa hóa đơn này không?")
            .setPositiveButton("Xóa") { _, _ ->
                viewModel.deleteSavedReceipt(preview.transactionId) { success, error ->
                    if (success) {
                        showSnackbar("Đã xóa giao dịch")
                        closeScreen()
                    } else {
                        showSnackbar("Xóa thất bại: ${error ?: "Không rõ lỗi"}")
                    }
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun parseIsoDate(isoDate: String): Calendar {
        val calendar = Calendar.getInstance()
        val parts = isoDate.split("-")
        if (parts.size == 3) {
            val year = parts[0].toIntOrNull()
            val month = parts[1].toIntOrNull()
            val day = parts[2].toIntOrNull()
            if (year != null && month != null && day != null) {
                calendar.set(Calendar.YEAR, year)
                calendar.set(Calendar.MONTH, month - 1)
                calendar.set(Calendar.DAY_OF_MONTH, day)
            }
        }
        return calendar
    }

    private fun formatCurrency(amount: Int): String {
        return "${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)} đ"
    }

    private fun buildDateTimeText(isoDate: String, time: String?, detailMode: Boolean = false): String {
        val parts = isoDate.split("-")
        val formattedDate = if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else isoDate
        val formattedTime = time?.takeIf { it.isNotBlank() } ?: "14:30"
        return if (detailMode) {
            "$formattedDate lúc $formattedTime"
        } else {
            "$formattedDate • $formattedTime"
        }
    }

    private fun mapCategoryToDisplay(category: String): String {
        return when (category.lowercase()) {
            "food", "an uong", "ăn uống", "thực phẩm & đồ uống", "thuc pham & do uong" -> "Thực phẩm & Đồ uống"
            "shopping", "mua sam", "mua sắm" -> "Mua sắm"
            "transport", "di chuyen", "di chuyển" -> "Di chuyển"
            "health", "suc khoe", "sức khỏe" -> "Sức khỏe"
            "entertainment", "giai tri", "giải trí" -> "Giải trí"
            "utilities", "tien ich", "tiện ích" -> "Tiện ích"
            "education", "giao duc", "giáo dục" -> "Giáo dục"
            "khac", "khác", "other" -> "Khác"
            else -> category
        }
    }

    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun shareReceipt(preview: SavedReceiptPreview) {
        val shareText = buildString {
            append("Chi tiết giao dịch\n")
            append("Số tiền: ${formatCurrency(preview.totalAmount)}\n")
            append("Cửa hàng: ${preview.merchant}\n")
            append("Danh mục: ${mapCategoryToDisplay(preview.primaryCategory)}\n")
            append("Ngân sách: ${preview.budgetName?.takeIf { it.isNotBlank() } ?: "Không chọn"}\n")
            append("Ngày: ${buildDateTimeText(preview.date, preview.time, detailMode = true)}")
        }
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                },
                "Chia sẻ giao dịch"
            )
        )
    }

    private fun closeScreen() {
        if (isEditMode) {
            discardDraftChanges()
            return
        }
        try {
            findNavController().navigate(R.id.action_receiptDetail_to_receiptScan)
        } catch (_: Exception) {
            findNavController().popBackStack(R.id.receiptScanFragment, false)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
