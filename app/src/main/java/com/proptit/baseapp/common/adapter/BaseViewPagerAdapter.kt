package com.proptit.baseapp.common.adapter

import androidx.databinding.ViewDataBinding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.proptit.baseapp.common.fragment.BaseFragmentNotRequireVM


open class BaseViewPagerAdapter(
    fragmentManager: FragmentManager,
    lifecycle: Lifecycle,
) : FragmentStateAdapter(fragmentManager, lifecycle) {
    private lateinit var listFragment: ArrayList<BaseFragmentNotRequireVM<out ViewDataBinding>>
    fun init(listFragment: ArrayList<BaseFragmentNotRequireVM<out ViewDataBinding>>) {
        this.listFragment = listFragment
    }

    override fun getItemCount(): Int {
        return listFragment.size
    }

    override fun createFragment(position: Int): Fragment {
        return listFragment[position]
    }
}