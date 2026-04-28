package com.proptit.mad.ui.main.home

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.core.mediaplayer.MediaPlayerHelper
import com.proptit.mad.databinding.FragmentHomeBinding
import com.proptit.mad.domain.model.AppCategory
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.ui.main.transactions.TransactionItemAdapter
import com.proptit.mad.ui.main.transactions.TransactionItemUi
import com.proptit.mad.ui.main.transactions.TransactionListFragment
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding, HomeViewModel>() {

    @Inject
    lateinit var mediaPlayerHelper: MediaPlayerHelper

    override val layoutId: Int
        get() = R.layout.fragment_home
    override val viewModel: HomeViewModel by viewModels()

    private val overviewAdapter = OverviewCardAdapter { card ->
        if (card.action == OverviewCardAction.OPEN_TOTAL_EXPENSE) {
            findNavController().navigate(R.id.action_homeFragment_to_expendFragment)
        }
    }
    private val latestAdapter: TransactionItemAdapter = TransactionItemAdapter(
        onItemClick = { item ->
            val tx = recentTransactionMap[item.id] ?: return@TransactionItemAdapter
            openTransactionDetail(tx)
        },
        onEditClick = { item ->
            val tx = recentTransactionMap[item.id] ?: return@TransactionItemAdapter
            closeLatestActions()
            openTransactionDetail(tx)
        },
        onDeleteClick = { item ->
            closeLatestActions()
            showDeleteConfirmDialog(item.id)
        }
    )
    private var recentTransactionMap: Map<String, RecentTransaction> = emptyMap()
    private var categoriesMap: Map<String, AppCategory> = emptyMap()

    companion object {
        fun newInstance(): HomeFragment {
            val args = Bundle()
            val fragment = HomeFragment()
            fragment.arguments = args
            return fragment
        }

        var isShowDialogForceUpdate: Boolean? = true
    }

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            rvOverviewCards.layoutManager = LinearLayoutManager(
                requireContext(),
                RecyclerView.HORIZONTAL,
                false,
            )
            rvOverviewCards.adapter = overviewAdapter
            rvOverviewCards.setHasFixedSize(false)

            rvLatestEntries.layoutManager = LinearLayoutManager(requireContext())
            rvLatestEntries.adapter = latestAdapter
            rvLatestEntries.isNestedScrollingEnabled = true
            attachSwipeGesture()
        }
    }

    override fun setupData() {
        super.setupData()

        viewModel.totalIncome.observe(viewLifecycleOwner) { refreshOverviewCards() }
        viewModel.totalSpending.observe(viewLifecycleOwner) { refreshOverviewCards() }
        viewModel.monthlySpending.observe(viewLifecycleOwner) { refreshOverviewCards() }
        viewModel.categories.observe(viewLifecycleOwner) {
            categoriesMap = it.associateBy { category -> category.id.trim().lowercase() }
        }

        viewModel.recentTransactions.observe(viewLifecycleOwner) { transactions ->
            recentTransactionMap = transactions.associateBy { it.id }
            val mapped = transactions.map { it.toItemUi(categoriesMap) }
            if (latestAdapter.hasOpenedActions() && mapped.none { latestAdapter.isActionsOpened(it.id) }) {
                latestAdapter.closeActions()
            }
            latestAdapter.submitList(mapped)
        }
        viewModel.deleteResult.observe(viewLifecycleOwner) { result ->
            result ?: return@observe
            if (result.isSuccess) {
                showSnackbar("Đã xóa giao dịch")
            } else {
                showSnackbar("Xóa thất bại: ${result.exceptionOrNull()?.message.orEmpty()}")
            }
            viewModel.clearDeleteResult()
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnSavings.setOnSingleClickListener {
                findNavController().navigate(R.id.action_homeFragment_to_savingFragment)
            }
            btnAlert.setOnSingleClickListener {
                findNavController().navigate(R.id.budgetAlertCenterFragment)
            }
            btnBudget.setOnSingleClickListener {
                findNavController().navigate(R.id.budgetOverviewFragment)
            }
            btnViewAllTransactions.setOnSingleClickListener {
                latestAdapter.closeActions()
                findNavController().navigate(R.id.action_homeFragment_to_transactionListFragment)
            }
        }
    }

    private fun attachSwipeGesture() {
        val callback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder,
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val item = latestAdapter.getItemOrNull(position)
                if (item == null) {
                    latestAdapter.notifyItemChanged(position)
                    return
                }
                when (direction) {
                    ItemTouchHelper.LEFT -> latestAdapter.openActionsFor(item.id)
                    ItemTouchHelper.RIGHT -> latestAdapter.closeActions()
                }
                latestAdapter.notifyItemChanged(position)
            }

            override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder): Float = 0.28f
            override fun getSwipeEscapeVelocity(defaultValue: Float): Float = defaultValue * 1.5f
            override fun getSwipeVelocityThreshold(defaultValue: Float): Float = defaultValue * 1.5f
        }
        ItemTouchHelper(callback).attachToRecyclerView(binding?.rvLatestEntries)
    }

    private fun refreshOverviewCards() {
        overviewAdapter.submitList(
            listOf(
                OverviewCardUi(
                    title = getString(R.string.home_total_salary),
                    amount = formatAmount(viewModel.totalIncome.value ?: 0.0),
                    isGradient = false,
                ),
                OverviewCardUi(
                    title = getString(R.string.home_total_expense),
                    amount = formatAmount(viewModel.totalSpending.value ?: 0.0),
                    isGradient = true,
                    action = OverviewCardAction.OPEN_TOTAL_EXPENSE,
                ),
                OverviewCardUi(
                    title = getString(R.string.home_monthly_budget),
                    amount = formatAmount(viewModel.monthlySpending.value ?: 0.0),
                    isGradient = false,
                ),
            )
        )
    }

    private fun openTransactionDetail(transaction: RecentTransaction) {
        findNavController().navigate(
            R.id.transactionDetailFragment,
            bundleOf(
                TransactionListFragment.ARG_ID to transaction.id,
                TransactionListFragment.ARG_NAME to transaction.resolveTransactionName(),
                TransactionListFragment.ARG_AMOUNT to transaction.amount,
                TransactionListFragment.ARG_TYPE to transaction.type,
                TransactionListFragment.ARG_DATE to transaction.date,
                TransactionListFragment.ARG_TIME to transaction.time,
                TransactionListFragment.ARG_PAYMENT_METHOD to transaction.paymentMethod,
                TransactionListFragment.ARG_CATEGORY_ID to transaction.categoryId,
                TransactionListFragment.ARG_CATEGORY to categoriesMap[transaction.categoryId.trim().lowercase()]?.name.orEmpty(),
                TransactionListFragment.ARG_BUDGET_ID to transaction.budgetId,
                TransactionListFragment.ARG_NOTE to transaction.note,
                TransactionListFragment.ARG_MERCHANT to transaction.merchant,
                TransactionListFragment.ARG_SOURCE to transaction.source,
            ),
        )
    }

    private fun showDeleteConfirmDialog(transactionId: String) {
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa giao dịch")
            .setMessage("Bạn có chắc muốn xóa giao dịch này không?")
            .setPositiveButton("Xóa") { _, _ ->
                viewModel.deleteTransaction(transactionId)
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun closeLatestActions() {
        binding?.rvLatestEntries?.post {
            latestAdapter.closeActions()
        } ?: latestAdapter.closeActions()
    }

    private fun showSnackbar(message: String) {
        val root = binding?.root ?: return
        Snackbar.make(root, message, Snackbar.LENGTH_LONG).show()
    }

    private fun RecentTransaction.resolveTransactionName(): String {
        return note.ifBlank { merchant.ifBlank { "Giao dịch" } }
    }

    private fun RecentTransaction.toItemUi(categoryLookup: Map<String, AppCategory>): TransactionItemUi {
        val dateLabel = runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val out = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            out.format(sdf.parse(date) ?: Date())
        }.getOrElse { date }
        val sign = if (type.equals("income", ignoreCase = true)) "+" else "-"
        val amountText = "$sign${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)} VND"
        val payment = paymentMethod.ifBlank { source.ifBlank { "N/A" } }
        return TransactionItemUi(
            id = id,
            title = resolveTransactionName(),
            dateLabel = dateLabel,
            amountSigned = amountText,
            paymentMethod = payment,
            iconRes = if (type.equals("income", ignoreCase = true)) {
                R.drawable.ic_entry_shopping
            } else {
                R.drawable.ic_entry_food
            }
        )
    }

    /** Format số tiền sang dạng "10,000,000đ" */
    private fun formatAmount(amount: Double): String {
        val formatter = NumberFormat.getNumberInstance(Locale("vi", "VN"))
        return "${formatter.format(amount.toLong())}đ"
    }

}
