package com.proptit.mad.ui.main.transactions

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.android.material.snackbar.Snackbar
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentTransactionDetailBinding
import com.proptit.mad.domain.repository.ReceiptDataRepository
import com.proptit.mad.ui.widget.BudgetSelectionBottomSheet
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class TransactionEditFragment : Fragment() {

    @Inject
    lateinit var receiptRepository: ReceiptDataRepository

    @Inject
    lateinit var auth: FirebaseAuth

    @Inject
    lateinit var firestore: FirebaseFirestore

    private var binding: FragmentTransactionDetailBinding? = null

    private var transactionId: String = ""
    private var amount: Int = 0
    private var type: String = ""
    private var dateRaw: String = ""
    private var timeRaw: String = ""
    private var categoryId: String = ""
    private var category: String = ""
    private var budgetId: String = ""
    private var budgetName: String = ""
    private var budgetSelectionChanged: Boolean = false
    private var paymentMethod: String = ""
    private var note: String = ""
    private var merchant: String = ""
    private var source: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        binding = FragmentTransactionDetailBinding.inflate(inflater, container, false)
        return binding!!.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        readArgs()
        bindData()
        setupListener()
    }

    private fun readArgs() {
        val args = requireArguments()
        transactionId = args.getString(TransactionListFragment.ARG_ID).orEmpty()
        amount = args.getInt(TransactionListFragment.ARG_AMOUNT, 0)
        type = args.getString(TransactionListFragment.ARG_TYPE).orEmpty()
        dateRaw = args.getString(TransactionListFragment.ARG_DATE).orEmpty()
        timeRaw = args.getString(TransactionListFragment.ARG_TIME).orEmpty()
        categoryId = args.getString(TransactionListFragment.ARG_CATEGORY_ID).orEmpty()
        category = args.getString(TransactionListFragment.ARG_CATEGORY).orEmpty()
        budgetId = args.getString(TransactionListFragment.ARG_BUDGET_ID).orEmpty()
        budgetName = args.getString(ARG_BUDGET_NAME).orEmpty()
        paymentMethod = args.getString(TransactionListFragment.ARG_PAYMENT_METHOD).orEmpty()
        note = args.getString(TransactionListFragment.ARG_NOTE).orEmpty()
        merchant = args.getString(TransactionListFragment.ARG_MERCHANT).orEmpty()
        source = args.getString(TransactionListFragment.ARG_SOURCE).orEmpty()

        if (budgetId.isNotBlank() && budgetName.isBlank()) {
            loadBudgetNameById(budgetId)
        }
    }

    private fun bindData() {
        val sign = if (type.equals("income", ignoreCase = true)) "+" else "-"
        val amountText = "$sign${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)} VND"
        val transactionName = note.ifBlank { merchant.ifBlank { getString(R.string.transaction_default_name) } }

        binding?.apply {
            tvTransactionName.text = transactionName
            tvAmount.text = amountText
            tvType.text = if (type.equals("income", ignoreCase = true)) {
                getString(R.string.transaction_type_income)
            } else {
                getString(R.string.transaction_type_expense)
            }
            tvDateTime.text = formatDateTime(dateRaw, timeRaw)
            tvDate.text = dateRaw.ifBlank { getString(R.string.transaction_unknown) }
            tvTime.text = timeRaw.ifBlank { getString(R.string.transaction_unknown) }
            tvCategory.text = category.ifBlank { getString(R.string.transaction_unknown) }
            tvBudget.text = budgetName.ifBlank {
                budgetId.ifBlank { getString(R.string.transaction_budget_none) }
            }
            tvWallet.text = paymentMethod.ifBlank { getString(R.string.transaction_unknown) }
            tvMerchant.text = merchant.ifBlank { getString(R.string.transaction_unknown) }
            tvSource.text = source.ifBlank { getString(R.string.transaction_unknown) }
            tvNote.text = note.ifBlank { getString(R.string.transaction_note_empty) }

            btnEdit.visibility = View.GONE
            layoutBottomActions.visibility = View.VISIBLE
        }
    }

    private fun setupListener() {
        binding?.btnBack?.setOnSingleClickListener {
            findNavController().popBackStack()
        }
        binding?.btnCancel?.setOnSingleClickListener {
            findNavController().popBackStack()
        }
        binding?.btnSave?.setOnSingleClickListener {
            saveChanges()
        }

        binding?.tvAmount?.setOnClickListener { showAmountDialog() }
        binding?.tvDate?.setOnClickListener { showDatePickerDialog() }
        binding?.tvTime?.setOnClickListener { showTimePickerDialog() }
        binding?.tvBudget?.setOnClickListener { showBudgetSelection() }
        binding?.tvWallet?.setOnClickListener { showPaymentMethodDialog() }
        binding?.tvMerchant?.setOnClickListener { showMerchantDialog() }
        binding?.tvNote?.setOnClickListener { showNoteDialog() }
    }

    private fun showBudgetSelection() {
        if (!type.equals("expense", ignoreCase = true)) {
            showSnackbar("Chỉ giao dịch chi tiêu mới gắn ngân sách")
            return
        }
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            showSnackbar(getString(R.string.auth_error_generic))
            return
        }
        if (categoryId.isBlank()) {
            showSnackbar("Giao dịch chưa có danh mục hợp lệ")
            return
        }
        val sheet = BudgetSelectionBottomSheet().apply {
            userId = uid
            categoryId = this@TransactionEditFragment.categoryId
            dateIso = dateRaw
            onBudgetSelected = { option ->
                budgetId = option.id
                budgetName = option.budgetName
                budgetSelectionChanged = true
                bindData()
            }
            onNoBudgetSelected = {
                budgetId = ""
                budgetName = ""
                budgetSelectionChanged = true
                bindData()
            }
        }
        sheet.show(childFragmentManager, BudgetSelectionBottomSheet::class.java.simpleName)
    }

    private fun loadBudgetNameById(targetBudgetId: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    firestore.collection("budgets").document(targetBudgetId).get().await()
                }
            }.onSuccess { snapshot ->
                if (snapshot.exists()) {
                    budgetName = snapshot.getString("budget_name").orEmpty()
                    bindData()
                }
            }
        }
    }

    private fun showAmountDialog() {
        showTextEditDialog(
            title = "Sửa số tiền",
            initialValue = amount.toString(),
            inputType = InputType.TYPE_CLASS_NUMBER,
        ) { value ->
            val parsed = value.filter(Char::isDigit).toIntOrNull()
            if (parsed == null || parsed <= 0) {
                showSnackbar("Số tiền không hợp lệ")
                return@showTextEditDialog
            }
            amount = parsed
            bindData()
        }
    }

    private fun showMerchantDialog() {
        showTextEditDialog(
            title = "Sửa cửa hàng/Người nhận",
            initialValue = merchant,
        ) { value ->
            merchant = value.trim()
            bindData()
        }
    }

    private fun showNoteDialog() {
        showTextEditDialog(
            title = "Sửa ghi chú",
            initialValue = note,
        ) { value ->
            note = value.trim()
            bindData()
        }
    }

    private fun showPaymentMethodDialog() {
        val methods = arrayOf("Tiền mặt", "Chuyển khoản", "Thẻ", "Ví điện tử", "Khác")
        val selectedIndex = methods.indexOfFirst { it.equals(paymentMethod, ignoreCase = true) }
        AlertDialog.Builder(requireContext())
            .setTitle("Sửa phương thức thanh toán")
            .setSingleChoiceItems(methods, selectedIndex) { dialog, which ->
                paymentMethod = methods[which]
                bindData()
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showDatePickerDialog() {
        val calendar = parseDate(dateRaw)
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                dateRaw = "%04d-%02d-%02d".format(year, month + 1, dayOfMonth)
                bindData()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    private fun showTimePickerDialog() {
        val calendar = Calendar.getInstance()
        val parts = timeRaw.split(":")
        if (parts.size == 2) {
            calendar.set(Calendar.HOUR_OF_DAY, parts[0].toIntOrNull() ?: calendar.get(Calendar.HOUR_OF_DAY))
            calendar.set(Calendar.MINUTE, parts[1].toIntOrNull() ?: calendar.get(Calendar.MINUTE))
        }
        TimePickerDialog(
            requireContext(),
            { _, hour, minute ->
                timeRaw = "%02d:%02d".format(hour, minute)
                bindData()
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            true,
        ).show()
    }

    private fun saveChanges() {
        if (transactionId.isBlank()) {
            showSnackbar("Không xác định được giao dịch")
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    receiptRepository.updateTransactionFields(
                        transactionId = transactionId,
                        categoryId = null,
                        budgetId = budgetId.takeIf { it.isNotBlank() },
                        clearBudget = budgetSelectionChanged && budgetId.isBlank(),
                        date = dateRaw,
                        time = timeRaw,
                        amount = amount,
                        merchant = merchant,
                        note = note,
                        paymentMethod = paymentMethod,
                    )
                }
            }.onSuccess {
                setFragmentResult(
                    EDIT_RESULT_KEY,
                    bundleOf(
                        TransactionListFragment.ARG_AMOUNT to amount,
                        TransactionListFragment.ARG_DATE to dateRaw,
                        TransactionListFragment.ARG_TIME to timeRaw,
                        TransactionListFragment.ARG_BUDGET_ID to budgetId,
                        ARG_BUDGET_NAME to budgetName,
                        TransactionListFragment.ARG_PAYMENT_METHOD to paymentMethod,
                        TransactionListFragment.ARG_NOTE to note,
                        TransactionListFragment.ARG_MERCHANT to merchant,
                    )
                )
                findNavController().popBackStack()
            }.onFailure {
                showSnackbar("Lưu thất bại: ${it.message.orEmpty()}")
            }
        }
    }

    private fun showTextEditDialog(
        title: String,
        initialValue: String,
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        onSave: (String) -> Unit,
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

    private fun parseDate(value: String): Calendar {
        val calendar = Calendar.getInstance()
        runCatching {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(value)
            if (date != null) {
                calendar.time = date
            }
        }
        return calendar
    }

    private fun formatDateTime(dateRaw: String, timeRaw: String): String {
        val dateText = runCatching {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            formatter.format(parser.parse(dateRaw) ?: Date())
        }.getOrElse { dateRaw.ifBlank { getString(R.string.transaction_unknown) } }
        val timeText = timeRaw.ifBlank { getString(R.string.transaction_unknown) }
        return "$dateText - $timeText"
    }

    private fun showSnackbar(message: String) {
        val root = binding?.root ?: return
        Snackbar.make(root, message, Snackbar.LENGTH_LONG).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    companion object {
        const val EDIT_RESULT_KEY = "transaction_edit_result"
        const val ARG_BUDGET_NAME = "transaction_budget_name"
    }
}
