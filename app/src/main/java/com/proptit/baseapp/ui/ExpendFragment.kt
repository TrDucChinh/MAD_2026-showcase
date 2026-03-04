package com.proptit.baseapp.ui

import android.util.Log
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.proptit.baseapp.domain.usecase.ExpendUseCases
import com.proptit.baseapp.R
import com.proptit.baseapp.common.fragment.BaseFragmentNotRequireVM
import com.proptit.baseapp.data.local.entity.ExpendEntity
import com.proptit.baseapp.databinding.FragmentExpendBinding

import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ExpendFragment : BaseFragmentNotRequireVM<FragmentExpendBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_expend

    @Inject
    lateinit var expendUseCases: ExpendUseCases

    override fun setupUI() {
        super.setupUI()
        setupRecyclerView()
        setupListeners()
        observeExpends()
    }

    private fun setupRecyclerView() {
        binding?.rvExpends?.layoutManager = LinearLayoutManager(requireContext())
        // TODO: Set adapter for RecyclerView
    }

    private fun setupListeners() {
        binding?.apply {
            btnAdd.setOnClickListener {
                val amount = etAmount.text.toString().toDoubleOrNull() ?: 0.0
                val category = etCategory.text.toString()
                val note = etNote.text.toString()

                val expend = ExpendEntity(
                    amount = amount,
                    category = category,
                    note = note,
                    date = System.currentTimeMillis(),
                    time = null
                )
                lifecycleScope.launch {
                    expendUseCases.add(expend)
                }
            }
        }
    }

    private fun observeExpends() {
        lifecycleScope.launch {
            expendUseCases.getAll().collect { expends ->
                Log.d("ExpendFragment", "Expends: $expends")
            }
        }
    }
} 