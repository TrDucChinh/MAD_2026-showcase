package com.proptit.mad.ui.widget

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.firestore.FirebaseFirestore
import com.proptit.mad.databinding.BottomSheetBudgetSelectionBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class BudgetSelectionBottomSheet : BottomSheetDialogFragment() {

    @Inject
    lateinit var firestore: FirebaseFirestore

    private var _binding: BottomSheetBudgetSelectionBinding? = null
    private val binding get() = _binding

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private val adapter = BudgetSelectionAdapter { budget ->
        onBudgetSelected?.invoke(budget)
        dismiss()
    }

    var userId: String = ""
    var categoryId: String = ""
    var dateIso: String = ""
    var onBudgetSelected: ((BudgetOption) -> Unit)? = null
    var onNoBudgetSelected: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = BottomSheetBudgetSelectionBinding.inflate(inflater, container, false)
        return binding?.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
        loadBudgets()
    }

    private fun setupUI() {
        binding?.rvBudgets?.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@BudgetSelectionBottomSheet.adapter
        }
        binding?.btnNoBudget?.setOnSingleClickListener {
            onNoBudgetSelected?.invoke()
            dismiss()
        }
    }

    private fun loadBudgets() {
        if (userId.isBlank() || categoryId.isBlank() || dateIso.isBlank()) {
            showEmpty()
            return
        }
        binding?.pbLoading?.visibility = View.VISIBLE
        scope.launch {
            try {
                val budgets = withContext(Dispatchers.IO) {
                    firestore.collection(COLLECTION_BUDGETS)
                        .whereEqualTo("user_id", userId)
                        .whereEqualTo("category_id", categoryId)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { doc ->
                            val id = doc.getString("id").orEmpty().ifBlank { doc.id }
                            val budgetName = doc.getString("budget_name").orEmpty()
                            val fromDate = doc.getString("from_date").orEmpty()
                            val toDate = doc.getString("to_date").orEmpty()
                            val amount = doc.getDouble("amount") ?: 0.0
                            val usedAmount = doc.getDouble("used_amount") ?: 0.0
                            if (fromDate.isBlank() || toDate.isBlank()) return@mapNotNull null
                            if (dateIso < fromDate || dateIso > toDate) return@mapNotNull null
                            BudgetOption(
                                id = id,
                                budgetName = budgetName,
                                fromDate = fromDate,
                                toDate = toDate,
                                amount = amount,
                                usedAmount = usedAmount
                            )
                        }
                        .sortedWith(
                            compareByDescending<BudgetOption> { it.fromDate }
                                .thenByDescending { it.toDate }
                        )
                }
                binding?.pbLoading?.visibility = View.GONE
                if (budgets.isEmpty()) {
                    showEmpty()
                } else {
                    binding?.tvEmpty?.visibility = View.GONE
                    adapter.submitList(budgets)
                }
            } catch (e: Exception) {
                binding?.pbLoading?.visibility = View.GONE
                showEmpty()
            }
        }
    }

    private fun showEmpty() {
        binding?.tvEmpty?.visibility = View.VISIBLE
        binding?.rvBudgets?.visibility = View.GONE
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private const val COLLECTION_BUDGETS = "budgets"
    }
}

data class BudgetOption(
    val id: String,
    val budgetName: String,
    val fromDate: String,
    val toDate: String,
    val amount: Double,
    val usedAmount: Double
)
