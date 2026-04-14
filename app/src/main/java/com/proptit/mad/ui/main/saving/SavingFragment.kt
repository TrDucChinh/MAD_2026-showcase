package com.proptit.mad.ui.main.saving

import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentSavingBinding
import com.proptit.mad.domain.model.RecentTransaction
import com.proptit.mad.domain.repository.WalletRepository
import com.proptit.mad.ui.main.home.LatestEntryAdapter
import com.proptit.mad.ui.main.home.LatestEntryUi
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class SavingFragment : BaseFragmentNotRequireVM<FragmentSavingBinding>() {
    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var walletRepository: WalletRepository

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
        observeIncomeTransactions()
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

    private fun observeIncomeTransactions() {
        val uid = firebaseAuth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return
        lifecycleScope.launch {
            walletRepository.observeHomeWalletSnapshot(uid, limit = 30).collect { snapshot ->
                latestAdapter.submitList(snapshot.recentTransactions.map { it.toUi() })
            }
        }
    }

    private fun RecentTransaction.toUi(): LatestEntryUi {
        val dateLabel = runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val out = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            out.format(sdf.parse(date) ?: Date())
        }.getOrElse { date }
        val sign = if (type.equals("income", ignoreCase = true)) "+" else "-"
        val amountText = "$sign${NumberFormat.getNumberInstance(Locale("vi", "VN")).format(amount)}đ"
        return LatestEntryUi(
            id = id,
            categoryName = note.ifBlank { merchant.ifBlank { categoryId } },
            dateLabel = dateLabel,
            amountSigned = amountText,
            paymentMethod = paymentMethod.ifBlank { source },
            categoryIcon = R.drawable.ic_entry_shopping,
        )
    }
}
