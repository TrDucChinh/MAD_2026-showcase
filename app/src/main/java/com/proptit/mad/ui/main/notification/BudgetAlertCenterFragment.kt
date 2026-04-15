package com.proptit.mad.ui.main.notification

import android.view.View
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.Timestamp
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragmentNotRequireVM
import com.proptit.mad.databinding.FragmentBudgetAlertCenterBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BudgetAlertCenterFragment : BaseFragmentNotRequireVM<FragmentBudgetAlertCenterBinding>() {

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var firestore: FirebaseFirestore

    override val layoutId: Int = R.layout.fragment_budget_alert_center

    private val adapter = BudgetAlertAdapter { item ->
        findNavController().navigate(
            R.id.budgetAlertDetailFragment,
            bundleOf(BudgetAlertDetailFragment.ARG_ALERT_ID to item.id),
        )
    }
    private var registration: ListenerRegistration? = null

    override fun setupUI() {
        super.setupUI()
        binding?.rvAlerts?.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@BudgetAlertCenterFragment.adapter
        }
        observeAlerts()
    }

    private fun observeAlerts() {
        val uid = firebaseAuth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) return
        registration?.remove()
        registration = firestore.collection(COLLECTION_BUDGET_ALERTS)
            .whereEqualTo("user_id", uid)
            .addSnapshotListener { snapshot, _ ->
                val items = snapshot?.documents
                    ?.mapNotNull { doc ->
                        val id = doc.getString("id").orEmpty().ifBlank { doc.id }
                        val title = doc.getString("title").orEmpty()
                        val message = doc.getString("message").orEmpty()
                        val percent = doc.getLong("percent")?.toInt() ?: 0
                        val isRead = doc.getBoolean("is_read") ?: false
                        val createdAt = doc.getTimestamp("created_at") ?: Timestamp.now()
                        if (id.isBlank()) return@mapNotNull null
                        BudgetAlertUi(id, title, message, percent, createdAt.seconds, isRead)
                    }
                    .orEmpty()
                    .sortedByDescending { it.createdAt }
                binding?.tvEmpty?.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                adapter.submitList(items)
            }
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        super.onDestroyView()
    }

    private companion object {
        const val COLLECTION_BUDGET_ALERTS = "budget_alerts"
    }
}
