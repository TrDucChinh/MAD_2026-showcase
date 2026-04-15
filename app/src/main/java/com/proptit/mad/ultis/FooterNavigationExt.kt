package com.proptit.mad.ultis

import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.proptit.mad.R
import com.proptit.mad.databinding.IncludeBottomFooterBinding

fun IncludeBottomFooterBinding.bindFooterClicks(
    onHome: () -> Unit = {},
    onReport: () -> Unit = {},
    onAdd: () -> Unit = {},
    onNotification: () -> Unit = {},
    onSettings: () -> Unit = {},
) {
    navHome.setOnSingleClickListener { onHome() }
    navReport.setOnSingleClickListener { onReport() }
    fabAdd.setOnSingleClickListener { onAdd() }
    navNotification.setOnSingleClickListener { onNotification() }
    navSettings.setOnSingleClickListener { onSettings() }
}

fun IncludeBottomFooterBinding.bindFooterNavigation(navController: NavController) {
    navHome.setOnSingleClickListener {
        if (!navController.popBackStack(R.id.homeFragment, false)) {
            navController.navigate(R.id.homeFragment)
        }
    }

    navReport.setOnSingleClickListener {
        when (navController.currentDestination?.id) {
            R.id.budgetOverviewFragment -> Unit
            R.id.addBudgetFragment -> navController.popBackStack(R.id.budgetOverviewFragment, false)
            else -> navController.navigate(R.id.budgetOverviewFragment)
        }
    }

    fabAdd.setOnSingleClickListener {
        if (navController.currentDestination?.id != R.id.inputMethodFragment) {
            navController.navigate(R.id.inputMethodFragment)
        }
    }

    navSettings.setOnSingleClickListener {
        when (navController.currentDestination?.id) {
            R.id.settingFragment -> Unit
            R.id.accountInfoFragment,
            R.id.settingsChangePasswordFragment,
            -> navController.popBackStack(R.id.settingFragment, false)
            else -> navController.navigate(R.id.settingFragment)
        }
    }

    navNotification.setOnSingleClickListener {
        when (navController.currentDestination?.id) {
            R.id.budgetAlertCenterFragment -> Unit
            R.id.budgetAlertDetailFragment -> navController.popBackStack(R.id.budgetAlertCenterFragment, false)
            else -> navController.navigate(R.id.budgetAlertCenterFragment)
        }
    }

    syncFooterTabHighlight(navController.currentDestination?.id)
}

/**
 * Đồng bộ icon Home / Settings (active = [home_nav_active]) theo destination hiện tại.
 * Gọi sau [bindFooterNavigation] hoặc khi cần (ví dụ `onResume`).
 */
fun IncludeBottomFooterBinding.syncFooterTabHighlight(destinationId: Int?) {
    when (destinationId) {
        R.id.homeFragment -> {
            navHome.setImageResource(R.drawable.ic_home_home_active)
            navHome.imageTintList = null
            navReport.setImageResource(R.drawable.ic_home_report)
            navReport.setColorFilter(null)
            navSettings.setImageResource(R.drawable.ic_home_settings)
            navSettings.imageTintList = null
        }
        R.id.budgetOverviewFragment,
        R.id.addBudgetFragment,
        -> {
            navHome.setImageResource(R.drawable.ic_home_home_inactive)
            navHome.imageTintList = null
            navReport.setImageResource(R.drawable.ic_home_report)
            navReport.setColorFilter(
                ContextCompat.getColor(
                    navReport.context,
                    R.color.home_nav_active,
                ),
            )
            navSettings.setImageResource(R.drawable.ic_home_settings)
            navSettings.imageTintList = null
            navNotification.setColorFilter(null)
        }
        R.id.budgetAlertCenterFragment,
        R.id.budgetAlertDetailFragment,
        -> {
            navHome.setImageResource(R.drawable.ic_home_home_inactive)
            navHome.imageTintList = null
            navReport.setImageResource(R.drawable.ic_home_report)
            navReport.setColorFilter(null)
            navSettings.setImageResource(R.drawable.ic_home_settings)
            navSettings.imageTintList = null
            navNotification.setColorFilter(
                ContextCompat.getColor(
                    navNotification.context,
                    R.color.home_nav_active,
                ),
            )
        }
        R.id.settingFragment,
        R.id.accountInfoFragment,
        R.id.settingsChangePasswordFragment,
        -> {
            navHome.setImageResource(R.drawable.ic_home_home_inactive)
            navHome.imageTintList = null
            navReport.setImageResource(R.drawable.ic_home_report)
            navReport.setColorFilter(null)
            navSettings.setImageResource(R.drawable.ic_home_settings_active)
            navSettings.imageTintList = null
            navNotification.setColorFilter(null)
        }
        R.id.inputMethodFragment,
        R.id.manualInputFragment,
        -> {
            navHome.setImageResource(R.drawable.ic_home_home_inactive)
            navHome.imageTintList = null
            navReport.setImageResource(R.drawable.ic_home_report)
            navReport.setColorFilter(null)
            navSettings.setImageResource(R.drawable.ic_home_settings)
            navSettings.imageTintList = null
            navNotification.setColorFilter(null)
        }
        else -> {
            navHome.setImageResource(R.drawable.ic_home_home_inactive)
            navHome.imageTintList = null
            navReport.setImageResource(R.drawable.ic_home_report)
            navReport.setColorFilter(null)
            navSettings.setImageResource(R.drawable.ic_home_settings)
            navSettings.imageTintList = null
            navNotification.setColorFilter(null)
        }
    }
}


