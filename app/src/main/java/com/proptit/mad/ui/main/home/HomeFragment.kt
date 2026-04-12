package com.proptit.mad.ui.main.home

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.proptit.mad.R
import com.proptit.mad.common.fragment.BaseFragment
import com.proptit.mad.core.mediaplayer.MediaPlayerHelper
import com.proptit.mad.databinding.FragmentHomeBinding
import com.proptit.mad.ultis.setOnSingleClickListener
import com.proptit.mad.ultis.signOutAndNavigateToLogin
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding, HomeViewModel>() {

    @Inject
    lateinit var mediaPlayerHelper: MediaPlayerHelper

    override val layoutId: Int
        get() = R.layout.fragment_home
    override val viewModel: HomeViewModel by viewModels()

    private val overviewAdapter = OverviewCardAdapter()
    private val latestAdapter = LatestEntryAdapter()

    companion object {
        fun newInstance(): HomeFragment {
            val args = Bundle()
            val fragment = HomeFragment()
            fragment.arguments = args
            return fragment
        }

        var isShowDialogForceUpdate: Boolean? = true
    }

    override fun setupUI() {
        super.setupUI()
        binding?.apply {
            rvOverviewCards.layoutManager = LinearLayoutManager(
                requireContext(),
                RecyclerView.HORIZONTAL,
                false,
            )
            rvOverviewCards.adapter = overviewAdapter
            rvOverviewCards.setHasFixedSize(false)

            rvLatestEntries.layoutManager = LinearLayoutManager(requireContext())
            rvLatestEntries.adapter = latestAdapter
            rvLatestEntries.isNestedScrollingEnabled = false

            overviewAdapter.submitList(sampleOverviewCards())
            latestAdapter.submitList(sampleLatestEntries())
        }
    }

    override fun setupData() {
        super.setupData()
    }

    override fun setupListener() {
        super.setupListener()
        binding?.apply {
            fabAdd.setOnSingleClickListener {
                findNavController().navigate(R.id.expendFragment)
            }
            navSettings.setOnSingleClickListener {
                findNavController().navigate(R.id.settingFragment)
            }
            // Placeholder: report / notification — có thể nối màn sau
            navReport.setOnSingleClickListener { }
            navNotification.setOnSingleClickListener { }
            navHome.setOnSingleClickListener { /* đang ở Home */ }
            ivProfile.setOnSingleClickListener { showLogoutConfirmDialog() }
            btnSavings.setOnSingleClickListener { }
            btnAlert.setOnSingleClickListener { }
            btnBudget.setOnSingleClickListener { }
            btnLatestMenu.setOnSingleClickListener { }
        }
    }

    private fun sampleOverviewCards(): List<OverviewCardUi> = listOf(
        OverviewCardUi(
            title = getString(R.string.home_total_salary),
            amount = "10,000,000đ",
            isGradient = false,
        ),
        OverviewCardUi(
            title = getString(R.string.home_total_expense),
            amount = "5,050,000đ",
            isGradient = true,
        ),
        OverviewCardUi(
            title = getString(R.string.home_monthly_budget),
            amount = "2,500,000đ",
            isGradient = false,
        ),
    )

    private fun sampleLatestEntries(): List<LatestEntryUi> = listOf(
        LatestEntryUi(
            categoryName = getString(R.string.home_category_food),
            dateLabel = "Today, 10:30 AM",
            amountSigned = "+50,000đ",
            paymentMethod = getString(R.string.home_payment_google_pay),
            categoryIcon = R.drawable.ic_entry_food,
        ),
        LatestEntryUi(
            categoryName = getString(R.string.home_category_transport),
            dateLabel = "Yesterday, 6:20 PM",
            amountSigned = "-120,000đ",
            paymentMethod = getString(R.string.home_payment_cash),
            categoryIcon = R.drawable.ic_entry_transport,
        ),
        LatestEntryUi(
            categoryName = getString(R.string.home_category_shopping),
            dateLabel = "Mon, 3 Mar 2025",
            amountSigned = "-350,000đ",
            paymentMethod = getString(R.string.home_payment_paytm),
            categoryIcon = R.drawable.ic_entry_shopping,
        ),
    )

    private fun showLogoutConfirmDialog() {
        AlertDialog.Builder(requireContext())
            .setMessage(R.string.auth_logout_confirm_message)
            .setPositiveButton(R.string.auth_logout) { _, _ -> signOutAndNavigateToLogin() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
