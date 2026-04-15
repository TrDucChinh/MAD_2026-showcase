package com.proptit.mad.ui.main.transactions

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.widget.doAfterTextChanged
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.proptit.mad.R
import com.proptit.mad.databinding.FragmentTransactionListBinding
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.ui.main.home.LatestEntryAdapter
import com.proptit.mad.ui.main.home.LatestEntryUi
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@AndroidEntryPoint
class TransactionListFragment : Fragment() {

    private var binding: FragmentTransactionListBinding? = null
    private val viewModel: TransactionListViewModel by viewModels()

    private val adapter = LatestEntryAdapter { item ->
        val transaction = transactionMap[item.id] ?: return@LatestEntryAdapter
        findNavController().navigate(
            R.id.action_transactionListFragment_to_transactionDetailFragment,
            bundleOf(
                ARG_ID to transaction.id,
                ARG_NAME to transaction.resolveTransactionName(),
                ARG_AMOUNT to transaction.amount,
                ARG_TYPE to transaction.type,
                ARG_DATE to transaction.date,
                ARG_TIME to transaction.time,
                ARG_PAYMENT_METHOD to transaction.paymentMethod,
                ARG_CATEGORY to categoriesMap[transaction.categoryId.trim().lowercase()]?.name.orEmpty(),
                ARG_NOTE to transaction.note,
                ARG_MERCHANT to transaction.merchant,
                ARG_SOURCE to transaction.source,
            ),
        )
    }
    private var categoriesMap: Map<String, AppCategory> = emptyMap()
    private var transactionMap: Map<String, RecentTransaction> = emptyMap()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        binding = FragmentTransactionListBinding.inflate(inflater, container, false)
        return binding!!.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUi()
        setupData()
        setupListener()
    }

    private fun setupUi() {
        binding?.rvTransactions?.layoutManager = LinearLayoutManager(requireContext())
        binding?.rvTransactions?.adapter = adapter
        binding?.layoutFilterPanel?.visibility = View.GONE
        setupEmptyOptions()
    }

    private fun setupData() {
        viewModel.filteredTransactions.observe(viewLifecycleOwner) { transactions ->
            transactionMap = transactions.associateBy { it.id }
            val mapped = transactions.map { it.toEntryUi(categoriesMap) }
            adapter.submitList(mapped)
            binding?.tvEmpty?.visibility = if (mapped.isEmpty()) View.VISIBLE else View.GONE
        }
        viewModel.categoriesMap.observe(viewLifecycleOwner) {
            categoriesMap = it
            val latest = viewModel.filteredTransactions.value.orEmpty().map { tx -> tx.toEntryUi(categoriesMap) }
            adapter.submitList(latest)
        }
        viewModel.timeOptions.observe(viewLifecycleOwner) { updateDropdown(binding?.dropdownTime, it) }
        viewModel.categoryOptions.observe(viewLifecycleOwner) { updateDropdown(binding?.dropdownCategory, it) }
        viewModel.walletOptions.observe(viewLifecycleOwner) { updateDropdown(binding?.dropdownWallet, it) }
        viewModel.typeOptions.observe(viewLifecycleOwner) { updateDropdown(binding?.dropdownType, it) }
    }

    private fun setupListener() {
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnFilter.setOnSingleClickListener {
                val next = if (layoutFilterPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                layoutFilterPanel.visibility = next
            }
            edtSearch.doAfterTextChanged {
                viewModel.updateSearchKeyword(it?.toString().orEmpty())
            }
            btnApplyFilter.setOnSingleClickListener {
                viewModel.updateFilter(
                    time = dropdownTime.text?.toString().orEmpty(),
                    category = dropdownCategory.text?.toString().orEmpty(),
                    wallet = dropdownWallet.text?.toString().orEmpty(),
                    type = dropdownType.text?.toString().orEmpty(),
                )
            }
        }
    }

    private fun setupEmptyOptions() {
        val defaultOption = listOf(TransactionListViewModel.OPTION_ALL)
        updateDropdown(binding?.dropdownTime, defaultOption)
        updateDropdown(binding?.dropdownCategory, defaultOption)
        updateDropdown(binding?.dropdownWallet, defaultOption)
        updateDropdown(binding?.dropdownType, defaultOption)
    }

    private fun updateDropdown(view: com.google.android.material.textfield.MaterialAutoCompleteTextView?, options: List<String>) {
        val inputView = view ?: return
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, options)
        inputView.setAdapter(adapter)
        val current = inputView.text?.toString().orEmpty()
        if (!options.contains(current)) {
            inputView.setText(options.firstOrNull().orEmpty(), false)
        }
    }

    private fun RecentTransaction.toEntryUi(categoryLookup: Map<String, AppCategory>): LatestEntryUi {
        val dateLabel = runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val out = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            out.format(sdf.parse(date) ?: Date())
        }.getOrElse { date }
        val sign = if (type.equals("income", ignoreCase = true)) "+" else "-"
        val amountText = "$sign${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)} VND"
        val transactionName = resolveTransactionName()
        val payment = paymentMethod.ifBlank { source.ifBlank { "N/A" } }
        return LatestEntryUi(
            id = id,
            categoryName = transactionName,
            dateLabel = dateLabel,
            amountSigned = amountText,
            paymentMethod = payment,
            categoryIcon = if (type.equals("income", ignoreCase = true)) {
                R.drawable.ic_entry_shopping
            } else {
                R.drawable.ic_entry_food
            },
        )
    }

    private fun RecentTransaction.resolveTransactionName(): String {
        return note.ifBlank { merchant.ifBlank { "Giao dịch" } }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    companion object {
        const val ARG_ID = "transaction_id"
        const val ARG_NAME = "transaction_name"
        const val ARG_AMOUNT = "transaction_amount"
        const val ARG_TYPE = "transaction_type"
        const val ARG_DATE = "transaction_date"
        const val ARG_TIME = "transaction_time"
        const val ARG_PAYMENT_METHOD = "transaction_payment_method"
        const val ARG_CATEGORY = "transaction_category"
        const val ARG_NOTE = "transaction_note"
        const val ARG_MERCHANT = "transaction_merchant"
        const val ARG_SOURCE = "transaction_source"
    }
}
