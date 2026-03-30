package com.proptit.mad.ui.main.test


import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentBlankBinding
import com.proptit.mad.ultis.setOnSingleClickListener

class TestFragment : BaseFragmentNotRequireVM<FragmentBlankBinding>() {
    override val layoutId: Int
        get() = R.layout.fragment_blank

    override fun setupUI() {
        super.setupUI()
        binding?.apply {

        }

    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            bt1.setOnSingleClickListener {

            }
        }
    }

    override fun setupData() {
        super.setupData()

    }
}