package com.proptit.mad.ui.main.notification

import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.data.repository.BudgetInsightGenerator
import com.proptit.mad.databinding.FragmentBudgetAlertDetailBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@AndroidEntryPoint
class BudgetAlertDetailFragment : BaseFragmentNotRequireVM<FragmentBudgetAlertDetailBinding>() {

    @Inject
    lateinit var firestore: FirebaseFirestore

    @Inject
    lateinit var budgetInsightGenerator: BudgetInsightGenerator

    override val layoutId: Int = R.layout.fragment_budget_alert_detail

    override fun setupUI() {
        super.setupUI()
        loadDetail()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.btnBack?.setOnSingleClickListener { findNavController().popBackStack() }
    }

    private fun loadDetail() {
        val alertId = arguments?.getString(ARG_ALERT_ID).orEmpty()
        if (alertId.isBlank()) return
        showHideLoading(true)
        lifecycleScope.launch {
            runCatching { markAlertAsRead(alertId) }
            runCatching {
                firestore.collection(COLLECTION_BUDGET_ALERTS).document(alertId).get().await()
            }.onSuccess { doc ->
                if (!doc.exists()) return@onSuccess
                val title = doc.getString("title").orEmpty()
                val percent = doc.getLong("percent")?.toInt() ?: 0
                val usedAmount = doc.getDouble("used_amount") ?: 0.0
                val budgetAmount = doc.getDouble("budget_amount") ?: 0.0
                val budgetName = doc.getString("budget_name").orEmpty()
                val categoryId = doc.getString("category_id").orEmpty()
                binding?.tvTitle?.text = title
                binding?.tvPercent?.text = "$percent%"
                binding?.pbLoading?.visibility = android.view.View.VISIBLE
                val insight = budgetInsightGenerator.generateInsight(
                    budgetName = budgetName,
                    categoryName = categoryId,
                    usedAmount = usedAmount,
                    limitAmount = budgetAmount,
                    percent = percent,
                )
                binding?.pbLoading?.visibility = android.view.View.GONE
                binding?.tvInsight?.text = insight
            }.onFailure {
                binding?.tvInsight?.text = it.message ?: getString(R.string.change_pwd_error_generic)
            }
            showHideLoading(false)
        }
    }

    companion object {
        const val ARG_ALERT_ID = "alert_id"
        private const val COLLECTION_BUDGET_ALERTS = "budget_alerts"
    }

    private suspend fun markAlertAsRead(alertId: String) {
        firestore.collection(COLLECTION_BUDGET_ALERTS)
            .document(alertId)
            .set(mapOf("is_read" to true), SetOptions.merge())
            .await()
    }
}
