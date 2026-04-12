package com.proptit.mad.ultis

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

    fabAdd.setOnSingleClickListener {
        if (navController.currentDestination?.id != R.id.inputMethodFragment) {
            navController.navigate(R.id.inputMethodFragment)
        }
    }

    navSettings.setOnSingleClickListener {
        if (navController.currentDestination?.id != R.id.settingFragment) {
            navController.navigate(R.id.settingFragment)
        }
    }

    // Destinations not added to nav graph yet.
    navReport.setOnSingleClickListener { }
    navNotification.setOnSingleClickListener { }
}


