package com.proptit.mad.ui.main.transactions

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResultListener
import androidx.navigation.fragment.findNavController
import com.google.firebase.firestore.FirebaseFirestore
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentTransactionDetailBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransactionDetailFragment : Fragment() {

    private var binding: FragmentTransactionDetailBinding? = null
    private var transactionId: String = ""
    private var amount: Int = 0
    private var type: String = ""
    private var dateRaw: String = ""
    private var timeRaw: String = ""
    private var name: String = ""
    private var categoryId: String = ""
    private var category: String = ""
    private var budgetId: String = ""
    private var budgetName: String = ""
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
        setupEditResultListener()
        readArgs()
        bindData()
        loadBudgetNameIfNeeded()
        setupListener()
    }

    private fun readArgs() {
        val args = requireArguments()
        transactionId = args.getString(TransactionListFragment.ARG_ID).orEmpty()
        amount = args.getInt(TransactionListFragment.ARG_AMOUNT, 0)
        type = args.getString(TransactionListFragment.ARG_TYPE).orEmpty()
        dateRaw = args.getString(TransactionListFragment.ARG_DATE).orEmpty()
        timeRaw = args.getString(TransactionListFragment.ARG_TIME).orEmpty()
        name = args.getString(TransactionListFragment.ARG_NAME).orEmpty()
        categoryId = args.getString(TransactionListFragment.ARG_CATEGORY_ID).orEmpty()
        category = args.getString(TransactionListFragment.ARG_CATEGORY).orEmpty()
        budgetId = args.getString(TransactionListFragment.ARG_BUDGET_ID).orEmpty()
        budgetName = args.getString(TransactionEditFragment.ARG_BUDGET_NAME).orEmpty()
        paymentMethod = args.getString(TransactionListFragment.ARG_PAYMENT_METHOD).orEmpty()
        note = args.getString(TransactionListFragment.ARG_NOTE).orEmpty()
        merchant = args.getString(TransactionListFragment.ARG_MERCHANT).orEmpty()
        source = args.getString(TransactionListFragment.ARG_SOURCE).orEmpty()
    }

    private fun bindData() {

        val sign = if (type.equals("income", ignoreCase = true)) "+" else "-"
        val amountText = "$sign${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)} VND"

        binding?.apply {
            tvTransactionName.text = name.ifBlank { getString(R.string.transaction_default_name) }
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
            tvBudget.text = budgetName.ifBlank { getString(R.string.transaction_budget_none) }
            tvWallet.text = paymentMethod.ifBlank { getString(R.string.transaction_unknown) }
            tvMerchant.text = merchant.ifBlank { getString(R.string.transaction_unknown) }
            tvSource.text = source.ifBlank { getString(R.string.transaction_unknown) }
            tvNote.text = note.ifBlank { getString(R.string.transaction_note_empty) }
            layoutBottomActions.visibility = View.GONE
        }
    }

    private fun loadBudgetNameIfNeeded() {
        if (budgetId.isBlank() || budgetName.isNotBlank()) return
        FirebaseFirestore.getInstance()
            .collection("budgets")
            .document(budgetId)
            .get()
            .addOnSuccessListener { snapshot ->
                val resolvedName = snapshot.getString("budget_name").orEmpty().trim()
                if (resolvedName.isNotBlank()) {
                    budgetName = resolvedName
                    bindData()
                }
            }
    }

    private fun setupListener() {
        binding?.btnBack?.setOnSingleClickListener {
            findNavController().popBackStack()
        }
        binding?.btnEdit?.setOnSingleClickListener {
            findNavController().navigate(
                R.id.action_transactionDetailFragment_to_transactionEditFragment,
                bundleOf(
                    TransactionListFragment.ARG_ID to transactionId,
                    TransactionListFragment.ARG_NAME to name,
                    TransactionListFragment.ARG_AMOUNT to amount,
                    TransactionListFragment.ARG_TYPE to type,
                    TransactionListFragment.ARG_DATE to dateRaw,
                    TransactionListFragment.ARG_TIME to timeRaw,
                    TransactionListFragment.ARG_PAYMENT_METHOD to paymentMethod,
                    TransactionListFragment.ARG_CATEGORY_ID to categoryId,
                    TransactionListFragment.ARG_CATEGORY to category,
                    TransactionListFragment.ARG_BUDGET_ID to budgetId,
                    TransactionEditFragment.ARG_BUDGET_NAME to budgetName,
                    TransactionListFragment.ARG_NOTE to note,
                    TransactionListFragment.ARG_MERCHANT to merchant,
                    TransactionListFragment.ARG_SOURCE to source,
                )
            )
        }
    }

    private fun setupEditResultListener() {
        setFragmentResultListener(TransactionEditFragment.EDIT_RESULT_KEY) { _, bundle ->
            amount = bundle.getInt(TransactionListFragment.ARG_AMOUNT, amount)
            dateRaw = bundle.getString(TransactionListFragment.ARG_DATE, dateRaw).orEmpty()
            timeRaw = bundle.getString(TransactionListFragment.ARG_TIME, timeRaw).orEmpty()
            budgetId = bundle.getString(TransactionListFragment.ARG_BUDGET_ID, budgetId).orEmpty()
            budgetName = bundle.getString(TransactionEditFragment.ARG_BUDGET_NAME, budgetName).orEmpty()
            paymentMethod = bundle.getString(TransactionListFragment.ARG_PAYMENT_METHOD, paymentMethod).orEmpty()
            note = bundle.getString(TransactionListFragment.ARG_NOTE, note).orEmpty()
            merchant = bundle.getString(TransactionListFragment.ARG_MERCHANT, merchant).orEmpty()
            name = note.ifBlank { merchant.ifBlank { getString(R.string.transaction_default_name) } }
            bindData()
        }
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

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }
}
