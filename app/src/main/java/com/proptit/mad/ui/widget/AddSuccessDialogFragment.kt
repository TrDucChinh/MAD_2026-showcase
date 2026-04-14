package com.proptit.mad.ui.widget

import com.proptit.mad.R
import com.proptit.mad.common.dialog.BaseDialogFragment
import com.proptit.mad.databinding.DialogAddSuccessBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class AddSuccessDialogFragment : BaseDialogFragment<DialogAddSuccessBinding>() {

    override val layoutId: Int
        get() = R.layout.dialog_add_success

    var onContinue: (() -> Unit)? = null

    override fun setupUI() {
        super.setupUI()
        isCancelable = true
    }

    override fun setupListener() {
        super.setupListener()
        binding.btnContinue.setOnSingleClickListener {
            dismiss()
            onContinue?.invoke()
        }
    }
}
