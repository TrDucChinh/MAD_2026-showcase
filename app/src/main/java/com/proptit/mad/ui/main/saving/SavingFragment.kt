package com.proptit.mad.ui.main.saving

import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentSavingBinding
import com.proptit.mad.ui.main.home.LatestEntryAdapter
import com.proptit.mad.ui.main.home.LatestEntryUi
import com.proptit.mad.ultis.setOnSingleClickListener

class SavingFragment : BaseFragmentNotRequireVM<FragmentSavingBinding>() {

    override val layoutId: Int
        get() = R.layout.fragment_saving
    private val latestAdapter = LatestEntryAdapter()

    override fun setupUI() {
        super.setupUI()
        binding?.rvLatestEntries?.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = latestAdapter
            isNestedScrollingEnabled = false
        }
        latestAdapter.submitList(
            listOf(
                LatestEntryUi(
                    categoryName = getString(R.string.saving_salary),
                    dateLabel = "20 Feb 2024",
                    amountSigned = "+ 5,000,000đ",
                    paymentMethod = getString(R.string.home_payment_google_pay),
                    categoryIcon = R.drawable.ic_result_money,
                ),
                LatestEntryUi(
                    categoryName = getString(R.string.saving_cashback),
                    dateLabel = "13 Mar 2024",
                    amountSigned = "+ 500,000đ",
                    paymentMethod = getString(R.string.home_payment_cash),
                    categoryIcon = R.drawable.ic_reward,
                ),
                LatestEntryUi(
                    categoryName = getString(R.string.saving_prize_money),
                    dateLabel = "03 Jun 2024",
                    amountSigned = "+ 1,000,000đ",
                    paymentMethod = getString(R.string.home_payment_paytm),
                    categoryIcon = R.drawable.ic_result_tag,
                ),
            ),
        )
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            btnBack.setOnSingleClickListener {
                findNavController().popBackStack()
            }
            cardAddIncome.setOnSingleClickListener {
                findNavController().navigate(R.id.action_savingFragment_to_addIncomeFragment)
            }
            cardAddExpense.setOnSingleClickListener {
                findNavController().navigate(R.id.action_savingFragment_to_addExpenseFragment)
            }
        }
    }
}
