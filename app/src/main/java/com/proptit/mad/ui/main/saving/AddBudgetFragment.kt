package com.proptit.mad.ui.main.saving

import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentAddBudgetBinding
import com.proptit.mad.ui.main.inputmethod.AddCategoryBottomSheet
import com.proptit.mad.ui.widget.AddSuccessDialogFragment
import com.proptit.mad.ui.widget.CustomCalendarDialogFragment
import com.proptit.mad.ultis.enableThousandsSeparator
import com.proptit.mad.ultis.setOnSingleClickListener
import androidx.recyclerview.widget.LinearLayoutManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class AddBudgetFragment : BaseFragmentNotRequireVM<FragmentAddBudgetBinding>() {
    private val sharedViewModel: SavingSharedViewModel by activityViewModels()

    @Inject
    lateinit var firestore: FirebaseFirestore

    override val layoutId: Int
        get() = R.layout.fragment_add_budget

    private val fromDate = Calendar.getInstance()
    private val toDate = Calendar.getInstance()
    private val categoryAdapter = CategoryChipAdapter { }
    private var editingBudgetId: String? = null
    private var editingCreatedAt: Timestamp? = null
    private var editingUsedAmount: Double? = null
    private var pendingCategoryId: String? = null

    override fun setupUI() {
        super.setupUI()
        editingBudgetId = arguments?.getString(ARG_BUDGET_ID)
        bindDateLabels()
        binding?.rvCategory?.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = categoryAdapter
            setHasFixedSize(false)
        }
        binding?.etAmount?.enableThousandsSeparator()
        if (editingBudgetId != null) {
            binding?.tvTitle?.text = getString(R.string.add_budget_edit_title)
            binding?.btnSubmit?.text = getString(R.string.add_budget_update_submit)
            loadBudgetForEdit()
        }
        loadCategoriesFromFirestore()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener { findNavController().popBackStack() }
            btnAddCategory.setOnSingleClickListener { showAddCategorySheet() }
            layoutFromDate.setOnSingleClickListener { showCustomDatePicker(fromDate) { bindDateLabels() } }
            layoutToDate.setOnSingleClickListener { showCustomDatePicker(toDate) { bindDateLabels() } }
            btnSubmit.setOnSingleClickListener { saveBudget() }
        }
    }

    private fun bindDateLabels() {
        binding?.tvFromDate?.text = formatDate(fromDate)
        binding?.tvToDate?.text = formatDate(toDate)
    }

    private fun showCustomDatePicker(target: Calendar, onPicked: () -> Unit) {
        val dialog = CustomCalendarDialogFragment.newInstance(target.timeInMillis)
        dialog.onDatePicked = { picked ->
            target.timeInMillis = picked.timeInMillis
            onPicked.invoke()
        }
        dialog.show(parentFragmentManager, CustomCalendarDialogFragment::class.java.simpleName)
    }

    private fun showAddCategorySheet() {
        val sheet = AddCategoryBottomSheet()
        sheet.defaultTypeLabel = getString(R.string.add_category_type_expense)
        sheet.onAdd = { name, type ->
            val uid = sharedViewModel.currentUid()
            if (uid.isBlank()) {
                Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            } else {
                lifecycleScope.launch {
                    val created = sharedViewModel.createCategory(name, type)
                    if (created == null) {
                        Toast.makeText(requireContext(), R.string.change_pwd_error_generic, Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    categoryAdapter.addCategory(created)
                }
            }
        }
        sheet.show(childFragmentManager, AddCategoryBottomSheet::class.java.simpleName)
    }

    private fun loadCategoriesFromFirestore() {
        val uid = sharedViewModel.currentUid()
        if (uid.isBlank()) return
        lifecycleScope.launch {
            val categories = sharedViewModel.getCategories(type = "expense")
            categoryAdapter.submitCategories(categories, selectFirst = true)
            categoryAdapter.selectCategoryById(pendingCategoryId)
        }
    }

    private fun showSuccessPopup() {
        val dialog = AddSuccessDialogFragment()
        dialog.onContinue = { findNavController().popBackStack() }
        dialog.show(parentFragmentManager)
    }

    private fun saveBudget() {
        val uid = sharedViewModel.currentUid()
        if (uid.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            return
        }
        val budgetName = binding?.etBudgetName?.text?.toString()?.trim().orEmpty()
        if (budgetName.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        val categoryId = categoryAdapter.selectedCategoryId.orEmpty()
        if (categoryId.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        if (fromDate.after(toDate)) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        val amount = binding?.etAmount?.text?.toString()?.trim()?.replace(",", "")?.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
            return
        }
        val now = Timestamp.now()
        val targetId = editingBudgetId.orEmpty().ifBlank { firestore.collection(COLLECTION_BUDGETS).document().id }
        val docRef = firestore.collection(COLLECTION_BUDGETS).document(targetId)
        val payload = hashMapOf(
            "id" to targetId,
            "user_id" to uid,
            "category_id" to categoryId,
            "budget_name" to budgetName,
            "amount" to amount,
            "used_amount" to (editingUsedAmount ?: 0.0),
            "from_date" to toIsoDate(fromDate),
            "to_date" to toIsoDate(toDate),
            "created_at" to (editingCreatedAt ?: now),
            "updated_at" to now,
        )
        showHideLoading(true)
        lifecycleScope.launch {
            runCatching { docRef.set(payload).await() }
                .onSuccess {
                    if (editingBudgetId == null) {
                        showSuccessPopup()
                    } else {
                        Toast.makeText(requireContext(), R.string.add_budget_updated_success, Toast.LENGTH_SHORT).show()
                        findNavController().popBackStack()
                    }
                }
                .onFailure {
                    Toast.makeText(requireContext(), it.message ?: getString(R.string.change_pwd_error_generic), Toast.LENGTH_SHORT).show()
                }
            showHideLoading(false)
        }
    }

    private fun formatDate(calendar: Calendar): String {
        return String.format(
            Locale.getDefault(),
            "%02d/%02d/%04d",
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.YEAR),
        )
    }

    private fun toIsoDate(calendar: Calendar): String {
        return "%04d-%02d-%02d".format(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun loadBudgetForEdit() {
        val budgetId = editingBudgetId ?: return
        showHideLoading(true)
        lifecycleScope.launch {
            runCatching {
                firestore.collection(COLLECTION_BUDGETS)
                    .document(budgetId)
                    .get()
                    .await()
            }.onSuccess { doc ->
                if (!doc.exists()) return@onSuccess
                val amount = doc.getDouble("amount") ?: 0.0
                val categoryId = doc.getString("category_id").orEmpty()
                val budgetName = doc.getString("budget_name").orEmpty()
                val fromIso = doc.getString("from_date").orEmpty()
                val toIso = doc.getString("to_date").orEmpty()
                editingCreatedAt = doc.getTimestamp("created_at")
                editingUsedAmount = doc.getDouble("used_amount") ?: 0.0
                binding?.etAmount?.setText(amount.toLong().toString())
                binding?.etBudgetName?.setText(budgetName)
                setCalendarFromIso(fromDate, fromIso)
                setCalendarFromIso(toDate, toIso)
                bindDateLabels()
                pendingCategoryId = categoryId
                categoryAdapter.selectCategoryById(categoryId)
            }.onFailure {
                Toast.makeText(requireContext(), it.message ?: getString(R.string.change_pwd_error_generic), Toast.LENGTH_SHORT).show()
            }
            showHideLoading(false)
        }
    }

    private fun setCalendarFromIso(calendar: Calendar, isoDate: String) {
        val parts = isoDate.split("-")
        if (parts.size != 3) return
        val year = parts[0].toIntOrNull() ?: return
        val month = parts[1].toIntOrNull() ?: return
        val day = parts[2].toIntOrNull() ?: return
        calendar.set(year, month - 1, day)
    }

    companion object {
        const val COLLECTION_BUDGETS = "budgets"
        const val ARG_BUDGET_ID = "budget_id"
    }
}
