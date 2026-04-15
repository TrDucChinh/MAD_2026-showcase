package com.proptit.mad.ui.main.transactions

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentTransactionDetailBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TransactionDetailFragment : Fragment() {

    private var binding: FragmentTransactionDetailBinding? = null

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
        bindData()
        setupListener()
    }

    private fun bindData() {
        val args = requireArguments()
        val amount = args.getInt(TransactionListFragment.ARG_AMOUNT, 0)
        val type = args.getString(TransactionListFragment.ARG_TYPE).orEmpty()
        val dateRaw = args.getString(TransactionListFragment.ARG_DATE).orEmpty()
        val timeRaw = args.getString(TransactionListFragment.ARG_TIME).orEmpty()
        val name = args.getString(TransactionListFragment.ARG_NAME).orEmpty()
        val category = args.getString(TransactionListFragment.ARG_CATEGORY).orEmpty()
        val paymentMethod = args.getString(TransactionListFragment.ARG_PAYMENT_METHOD).orEmpty()
        val note = args.getString(TransactionListFragment.ARG_NOTE).orEmpty()
        val merchant = args.getString(TransactionListFragment.ARG_MERCHANT).orEmpty()
        val source = args.getString(TransactionListFragment.ARG_SOURCE).orEmpty()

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
            tvWallet.text = paymentMethod.ifBlank { getString(R.string.transaction_unknown) }
            tvMerchant.text = merchant.ifBlank { getString(R.string.transaction_unknown) }
            tvSource.text = source.ifBlank { getString(R.string.transaction_unknown) }
            tvNote.text = note.ifBlank { getString(R.string.transaction_note_empty) }
        }
    }

    private fun setupListener() {
        binding?.btnBack?.setOnSingleClickListener {
            findNavController().popBackStack()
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
