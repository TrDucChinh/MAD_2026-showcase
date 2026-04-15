package com.proptit.mad.ultis

import android.view.View
import androidx.navigation.NavController
import com.proptit.mad.R
import com.proptit.mad.databinding.IncludeBottomFooterBinding

/** Các destination thuộc shell chính (đã vào app): hiển thị thanh điều hướng dưới. */
private val destinationsWithBottomFooter = setOf(
    R.id.homeFragment,
    R.id.settingFragment,
    R.id.accountInfoFragment,
    R.id.settingsChangePasswordFragment,
    R.id.inputMethodFragment,
    R.id.manualInputFragment,
    R.id.voiceInputFragment,
    R.id.aiProcessingFragment,
    R.id.recognitionResultFragment,
    R.id.changePasswordStartFragment,
    R.id.changePasswordOtpFragment,
    R.id.changePasswordNewFragment,
    R.id.languageFragment,
    R.id.expendFragment,
    R.id.savingFragment,
    R.id.addIncomeFragment,
    R.id.addExpenseFragment,
    R.id.addBudgetFragment,
    R.id.receiptScanFragment,
    R.id.cameraPermissionFragment,
    R.id.ocrLoadingFragment,
    R.id.ocrResultFragment,
    R.id.ocrSupermarketResultFragment,
    R.id.ocrErrorFragment,
    R.id.ocrSaveSuccessFragment,
    R.id.receiptDetailFragment,
)

fun shouldShowBottomFooter(destinationId: Int?): Boolean =
    destinationId != null && destinationId in destinationsWithBottomFooter

fun IncludeBottomFooterBinding.setFooterVisible(visible: Boolean) {
    root.visibility = if (visible) View.VISIBLE else View.GONE
}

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

    // Destinations not added to nav graph yet.
    navReport.setOnSingleClickListener { }
    navNotification.setOnSingleClickListener { }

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
            navSettings.setImageResource(R.drawable.ic_home_settings)
            navSettings.imageTintList = null
        }
        R.id.settingFragment,
        R.id.accountInfoFragment,
        R.id.settingsChangePasswordFragment,
        -> {
            navHome.setImageResource(R.drawable.ic_home_home_inactive)
            navHome.imageTintList = null
            navSettings.setImageResource(R.drawable.ic_home_settings_active)
            navSettings.imageTintList = null
        }
        R.id.inputMethodFragment,
        R.id.manualInputFragment,
        -> {
            navHome.setImageResource(R.drawable.ic_home_home_inactive)
            navHome.imageTintList = null
            navSettings.setImageResource(R.drawable.ic_home_settings)
            navSettings.imageTintList = null
        }
        else -> {
            navHome.setImageResource(R.drawable.ic_home_home_inactive)
            navHome.imageTintList = null
            navSettings.setImageResource(R.drawable.ic_home_settings)
            navSettings.imageTintList = null
        }
    }
}


