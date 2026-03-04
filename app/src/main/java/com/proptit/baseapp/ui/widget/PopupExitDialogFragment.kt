package com.proptit.baseapp.ui.widget


import com.proptit.baseapp.R
import com.proptit.baseapp.common.BasePrefers
import com.proptit.baseapp.ultis.gone

import com.proptit.baseapp.ultis.visible

import com.proptit.baseapp.common.dialog.BaseDialogFragment
import com.proptit.baseapp.databinding.LayoutDialogExitBinding
import com.proptit.baseapp.ultis.setOnSingleClickListener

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