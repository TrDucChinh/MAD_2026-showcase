package com.proptit.mad.ui.main.inputmethod

import androidx.navigation.fragment.findNavController
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentRecognitionSaveSuccessBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class RecognitionSaveSuccessFragment : BaseFragmentNotRequireVM<FragmentRecognitionSaveSuccessBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_recognition_save_success

    override fun setupData() {
        super.setupData()
        binding?.apply {
            tvAmountValue.text = arguments?.getString(ARG_AMOUNT).orEmpty().ifBlank { "-" }
            tvTransactionTypeValue.text = arguments?.getString(ARG_TRANSACTION_TYPE).orEmpty().ifBlank { "-" }
            tvCategoryValue.text = arguments?.getString(ARG_CATEGORY).orEmpty().ifBlank { "-" }
            tvBudgetValue.text = arguments?.getString(ARG_BUDGET).orEmpty().ifBlank { "-" }
            tvDateValue.text = arguments?.getString(ARG_DATE).orEmpty().ifBlank { "-" }
            tvNoteValue.text = arguments?.getString(ARG_NOTE).orEmpty().ifBlank { "-" }
        }
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnCreateNew.setOnSingleClickListener {
                findNavController().navigate(R.id.action_recognitionSaveSuccess_to_inputMethod)
            }
            btnViewTransactions.setOnSingleClickListener {
                findNavController().navigate(R.id.action_recognitionSaveSuccess_to_transactionList)
            }
        }
    }

    companion object {
        const val ARG_AMOUNT = "amount"
        const val ARG_TRANSACTION_TYPE = "transactionType"
        const val ARG_CATEGORY = "category"
        const val ARG_BUDGET = "budget"
        const val ARG_DATE = "date"
        const val ARG_NOTE = "note"
    }
}



