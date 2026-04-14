package com.proptit.mad.ui.main.inputmethod

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.proptit.mad.R
import com.proptit.mad.databinding.BottomSheetAddCategoryBinding
import com.proptit.mad.ultis.setOnSingleClickListener

/**
 * Bottom sheet thêm category (Tên + loại Chi tiêu/Thu nhập).
 */
class AddCategoryBottomSheet : BottomSheetDialogFragment() {

    var onAdd: ((name: String, type: String) -> Unit)? = null
    var defaultTypeLabel: String? = null

    private var _binding: BottomSheetAddCategoryBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = BottomSheetAddCategoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val expense = getString(R.string.add_category_type_expense)
        val income = getString(R.string.add_category_type_income)
        var selectedType = defaultTypeLabel ?: expense
        binding.actCategoryType.text = selectedType

        binding.layoutCategoryType.setOnSingleClickListener {
            val dialog = CategoryTypeDialogFragment()
            dialog.selectedType = selectedType
            dialog.onTypeSelected = { type ->
                selectedType = type
                binding.actCategoryType.text = type
            }
            dialog.show(parentFragmentManager)
        }

        binding.btnAdd.setOnSingleClickListener {
            val name = binding.etCategoryName.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                Toast.makeText(requireContext(), R.string.auth_error_fill_all, Toast.LENGTH_SHORT).show()
                return@setOnSingleClickListener
            }
            val typeKey = if (selectedType == income) "income" else "expense"
            onAdd?.invoke(name, typeKey)
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
