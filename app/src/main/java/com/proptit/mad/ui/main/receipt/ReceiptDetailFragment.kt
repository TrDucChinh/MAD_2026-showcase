package com.proptit.mad.ui.main.receipt

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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

        binding.btnBack.setOnClickListener { closeScreen() }
        binding.btnCancel.setOnClickListener { closeScreen() }
        binding.btnShare.setOnClickListener {
            currentPreview?.let(::shareReceipt)
        }
        binding.btnEdit.setOnClickListener {
            showEditOptionsDialog()
        }
        binding.btnDelete.setOnClickListener {
            showDeleteConfirmDialog()
        }
        bindPreview(preview)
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
        binding.tvDate.text = buildDateTimeText(preview.date, preview.time, detailMode = true)
        binding.tvPaymentMethod.text = "Tiền mặt"
        binding.tvNote.text = preview.note.ifBlank { "Không có ghi chú" }
    }

    private fun showEditOptionsDialog() {
        val options = arrayOf("Sửa danh mục", "Sửa ngày giao dịch")
        AlertDialog.Builder(requireContext())
            .setTitle("Chỉnh sửa chi tiết")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showCategorySelectionDialog()
                    1 -> showDatePickerDialog()
                }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun showCategorySelectionDialog() {
        val preview = currentPreview ?: return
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
                viewModel.updateSavedReceiptAndPersist(category = selectedCategory) { success, error ->
                    if (success) {
                        currentPreview = preview.copy(primaryCategory = selectedCategory)
                        binding.tvCategory.text = mapCategoryToDisplay(selectedCategory)
                        showSnackbar("Đã cập nhật danh mục")
                        dialog.dismiss()
                    } else {
                        showSnackbar("Cập nhật thất bại: ${error ?: "Không rõ lỗi"}")
                    }
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showDatePickerDialog() {
        val preview = currentPreview ?: return
        val calendar = parseIsoDate(preview.date)

        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                val isoDate = "%04d-%02d-%02d".format(year, month + 1, dayOfMonth)
                viewModel.updateSavedReceiptAndPersist(isoDate = isoDate) { success, error ->
                    if (success) {
                        currentPreview = preview.copy(date = isoDate)
                        binding.tvSummaryDate.text = buildDateTimeText(isoDate, preview.time)
                        binding.tvDate.text = buildDateTimeText(isoDate, preview.time, detailMode = true)
                        showSnackbar("Đã cập nhật ngày giao dịch")
                    } else {
                        showSnackbar("Cập nhật thất bại: ${error ?: "Không rõ lỗi"}")
                    }
                }
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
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
