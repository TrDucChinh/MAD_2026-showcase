package com.proptit.mad.ui.main.saving

import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentAddBudgetBinding
import com.proptit.mad.domain.repository.CategoryRepository
import com.proptit.mad.ui.main.inputmethod.AddCategoryBottomSheet
import com.proptit.mad.ui.widget.AddSuccessDialogFragment
import com.proptit.mad.ui.widget.CustomCalendarDialogFragment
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

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var categoryRepository: CategoryRepository

    @Inject
    lateinit var firestore: FirebaseFirestore

    override val layoutId: Int
        get() = R.layout.fragment_add_budget

    private val fromDate = Calendar.getInstance()
    private val toDate = Calendar.getInstance()
    private val categoryAdapter = CategoryChipAdapter { }

    override fun setupUI() {
        super.setupUI()
        bindDateLabels()
        binding?.rvCategory?.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = categoryAdapter
            setHasFixedSize(false)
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
            val uid = firebaseAuth.currentUser?.uid.orEmpty()
            if (uid.isBlank()) {
                Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
            } else {
                lifecycleScope.launch {
                    val created = categoryRepository.createCategory(uid, name, type)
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
        val uid = firebaseAuth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return
        lifecycleScope.launch {
            val categories = categoryRepository.getCategoriesForUser(uid, type = "expense")
            categoryAdapter.submitCategories(categories, selectFirst = true)
        }
    }

    private fun showSuccessPopup() {
        val dialog = AddSuccessDialogFragment()
        dialog.onContinue = { findNavController().popBackStack() }
        dialog.show(parentFragmentManager)
    }

    private fun saveBudget() {
        val uid = firebaseAuth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            Toast.makeText(requireContext(), R.string.auth_error_generic, Toast.LENGTH_SHORT).show()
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
        val docRef = firestore.collection(COLLECTION_BUDGETS).document()
        val now = Timestamp.now()
        val payload = hashMapOf(
            "id" to docRef.id,
            "user_id" to uid,
            "category_id" to categoryId,
            "amount" to amount,
            "from_date" to toIsoDate(fromDate),
            "to_date" to toIsoDate(toDate),
            "created_at" to now,
            "updated_at" to now,
        )
        showHideLoading(true)
        lifecycleScope.launch {
            runCatching { docRef.set(payload).await() }
                .onSuccess { showSuccessPopup() }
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

    private companion object {
        const val COLLECTION_BUDGETS = "budgets"
    }
}
