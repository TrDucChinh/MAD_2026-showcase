package com.proptit.mad.ui.widget


import com.proptit.mad.R

import com.proptit.mad.common.dialog.BaseDialogFragment
import com.proptit.mad.databinding.LayoutDialogExitBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class PopupExitDialogFragment : BaseDialogFragment<LayoutDialogExitBinding>() {

    override val layoutId: Int
        get() = R.layout.layout_dialog_exit

    var actionYes = {}
    override fun setupUI() {
        super.setupUI()
        isCancelable = false
    }

    override fun onStart() {
        super.onStart()
    }

    override fun setupListener() {
        super.setupListener()
        binding.apply {
            btnExitYes.setOnSingleClickListener {
                dismiss()
                actionYes.invoke()
            }

            btnExitNo.setOnSingleClickListener {
                dismiss()
            }
        }
    }

}