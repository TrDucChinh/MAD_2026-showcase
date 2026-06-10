package com.proptit.mad.ui.main.inputmethod

import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentRecognitionSaveSuccessBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint

/**
 * Fragment hiển thị màn hình thành công sau khi lưu giao dịch qua Voice Input.
 *
 * ## Dữ liệu hiển thị:
 * Nhận qua Bundle từ [RecognitionResultViewModel.saveTransaction]:
 * - Số tiền (đã format, ví dụ: "50.000 đ")
 * - Loại giao dịch ("Chi tiêu" / "Thu nhập")
 * - Danh mục
 * - Ngân sách (hoặc "Không chọn")
 * - Ngày
 * - Ghi chú
 *
 * ## Điều hướng:
 * - [btnCreateNew] → quay về [InputMethodFragment] để tạo giao dịch mới
 * - [btnViewTransactions] → đến màn hình danh sách giao dịch
 *
 * Không cần ViewModel vì chỉ hiển thị dữ liệu tĩnh từ Bundle.
 */
@AndroidEntryPoint
class RecognitionSaveSuccessFragment : BaseFragmentNotRequireVM<FragmentRecognitionSaveSuccessBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_recognition_save_success

    /**
     * Đọc dữ liệu tóm tắt từ Bundle và bind lên các TextView.
     * Fallback về "-" nếu giá trị rỗng.
     */
    override fun setupData() {
        super.setupData()
        binding?.apply {
            // Hiển thị từng thông tin của giao dịch vừa lưu
            tvAmountValue.text          = arguments?.getString(ARG_AMOUNT).orEmpty().ifBlank { "-" }
            tvTransactionTypeValue.text = arguments?.getString(ARG_TRANSACTION_TYPE).orEmpty().ifBlank { "-" }
            tvCategoryValue.text        = arguments?.getString(ARG_CATEGORY).orEmpty().ifBlank { "-" }
            tvBudgetValue.text          = arguments?.getString(ARG_BUDGET).orEmpty().ifBlank { "-" }
            tvDateValue.text            = arguments?.getString(ARG_DATE).orEmpty().ifBlank { "-" }
            tvNoteValue.text            = arguments?.getString(ARG_NOTE).orEmpty().ifBlank { "-" }
        }
    }

    /**
     * Thiết lập listener cho các nút điều hướng sau khi lưu thành công.
     */
    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            // Tạo giao dịch mới → quay về màn hình chọn phương thức nhập
            btnCreateNew.setOnSingleClickListener {
                findNavController().navigate(R.id.action_recognitionSaveSuccess_to_inputMethod)
            }

            // Xem danh sách giao dịch → navigate đến Transaction List
            btnViewTransactions.setOnSingleClickListener {
                findNavController().navigate(R.id.action_recognitionSaveSuccess_to_transactionList)
            }
        }
    }

    companion object {
        /** Key Bundle: số tiền đã format (ví dụ "50.000 đ") */
        const val ARG_AMOUNT = "amount"

        /** Key Bundle: loại giao dịch ("Chi tiêu" | "Thu nhập") */
        const val ARG_TRANSACTION_TYPE = "transactionType"

        /** Key Bundle: tên danh mục */
        const val ARG_CATEGORY = "category"

        /** Key Bundle: tên ngân sách hoặc "Không chọn" */
        const val ARG_BUDGET = "budget"

        /** Key Bundle: ngày giao dịch (dd/MM/yyyy) */
        const val ARG_DATE = "date"

        /** Key Bundle: ghi chú */
        const val ARG_NOTE = "note"
    }
}
