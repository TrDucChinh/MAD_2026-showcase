package com.proptit.mad.ui.main.saving

import android.view.View
import androidx.fragment.app.activityViewModels
import androidx.core.os.bundleOf
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentBudgetOverviewBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BudgetOverviewFragment : BaseFragmentNotRequireVM<FragmentBudgetOverviewBinding>() {
    private val sharedViewModel: SavingSharedViewModel by activityViewModels()

    @Inject
    lateinit var firestore: FirebaseFirestore

    override val layoutId: Int = R.layout.fragment_budget_overview

    private val adapter = BudgetOverviewAdapter { budget ->
        findNavController().navigate(
            R.id.addBudgetFragment,
            bundleOf(AddBudgetFragment.ARG_BUDGET_ID to budget.id),
        )
    }
    private var budgetListener: ListenerRegistration? = null
    private var transactionListener: ListenerRegistration? = null
    private var budgetDocs: List<BudgetRaw> = emptyList()
    private var transactions: List<TransactionRaw> = emptyList()
    private var categoryNames: Map<String, String> = emptyMap()

    override fun setupUI() {
        super.setupUI()
        binding?.rvBudgets?.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@BudgetOverviewFragment.adapter
        }
        loadCategoryNames()
        observeBudgets()
        observeTransactions()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.btnAddBudget?.setOnSingleClickListener {
            findNavController().navigate(R.id.addBudgetFragment)
        }
    }

    private fun loadCategoryNames() {
        val uid = sharedViewModel.currentUid()
        if (uid.isBlank()) return
        lifecycleScope.launch {
            val categories = sharedViewModel.getCategories(type = "expense")
            categoryNames = categories.associate { it.id to it.name }
            render()
        }
    }

    private fun observeBudgets() {
        val uid = sharedViewModel.currentUid()
        if (uid.isBlank()) return
        budgetListener?.remove()
        budgetListener = firestore.collection(COLLECTION_BUDGETS)
            .whereEqualTo("user_id", uid)
            .addSnapshotListener { snapshot, _ ->
                budgetDocs = snapshot?.documents?.mapNotNull { doc ->
                    val id = doc.getString("id").orEmpty().ifBlank { doc.id }
                    val budgetName = doc.getString("budget_name").orEmpty()
                    val categoryId = doc.getString("category_id").orEmpty()
                    val amount = doc.getDouble("amount") ?: 0.0
                    val usedAmount = doc.getDouble("used_amount")
                    val fromDate = doc.getString("from_date").orEmpty()
                    val toDate = doc.getString("to_date").orEmpty()
                    if (id.isBlank() || categoryId.isBlank() || amount <= 0.0) return@mapNotNull null
                    BudgetRaw(id, budgetName, categoryId, amount, usedAmount, fromDate, toDate)
                }.orEmpty()
                render()
            }
    }

    private fun observeTransactions() {
        val uid = sharedViewModel.currentUid()
        if (uid.isBlank()) return
        transactionListener?.remove()
        transactionListener = firestore.collection(COLLECTION_TRANSACTIONS)
            .whereEqualTo("user_id", uid)
            .whereEqualTo("type", "expense")
            .addSnapshotListener { snapshot, _ ->
                transactions = snapshot?.documents?.mapNotNull { doc ->
                    val categoryId = doc.getString("category_id").orEmpty()
                    val date = doc.getString("date").orEmpty()
                    val amount = doc.getLong("amount")?.toDouble() ?: doc.getDouble("amount") ?: 0.0
                    if (categoryId.isBlank() || date.isBlank() || amount <= 0.0) return@mapNotNull null
                    TransactionRaw(categoryId, date, amount)
                }.orEmpty()
                render()
            }
    }

    private fun render() {
        val items = budgetDocs.map { budget ->
            val used = budget.usedAmount ?: transactions
                .asSequence()
                .filter { it.categoryId == budget.categoryId }
                .filter { it.date >= budget.fromDate && it.date <= budget.toDate }
                .sumOf { it.amount }
            val categoryName = categoryNames[budget.categoryId].orEmpty().ifBlank { budget.categoryId }
            val budgetDisplayName = budget.budgetName.ifBlank { getString(R.string.home_budget) }
            val displayName = "$budgetDisplayName ($categoryName)"
            BudgetOverviewUi(
                id = budget.id,
                categoryName = displayName,
                period = "${budget.fromDate.toDisplayDate()} - ${budget.toDate.toDisplayDate()}",
                usedAmount = used,
                totalAmount = budget.amount,
            )
        }.sortedByDescending { it.period }
        binding?.tvEmpty?.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        adapter.submitList(items)
    }

    private fun String.toDisplayDate(): String {
        val parts = split("-")
        if (parts.size != 3) return this
        return "${parts[2]}/${parts[1]}/${parts[0]}"
    }

    override fun onDestroyView() {
        budgetListener?.remove()
        transactionListener?.remove()
        budgetListener = null
        transactionListener = null
        super.onDestroyView()
    }

    private data class BudgetRaw(
        val id: String,
        val budgetName: String,
        val categoryId: String,
        val amount: Double,
        val usedAmount: Double?,
        val fromDate: String,
        val toDate: String,
    )

    private data class TransactionRaw(
        val categoryId: String,
        val date: String,
        val amount: Double,
    )

    private companion object {
        const val COLLECTION_BUDGETS = "budgets"
        const val COLLECTION_TRANSACTIONS = "transactions"
    }
}
