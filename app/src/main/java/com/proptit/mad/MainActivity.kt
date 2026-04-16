package com.proptit.mad

import android.Manifest
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.NavHostFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.proptit.mad.common.UserAppSettingsThemeApplier
import com.proptit.mad.domain.usecase.settings.GetOrCreateUserSettingsUseCase
import com.proptit.mad.ultis.AppManager
import kotlinx.coroutines.launch
import com.proptit.mad.ultis.bindFooterNavigation
import com.proptit.mad.ultis.NetworkState
import com.proptit.mad.common.BasePrefers
import com.proptit.mad.common.FirebaseRemoteConfig
import com.proptit.mad.common.activity.BaseActivityNotRequireVM
import com.proptit.mad.databinding.ActivityMainBinding
import com.proptit.mad.ultis.setFooterVisible
import com.proptit.mad.ultis.shouldShowBottomFooter
import com.proptit.mad.notification.BudgetAlertNotifier
import com.proptit.mad.ui.main.notification.BudgetAlertDetailFragment
import com.proptit.mad.ultis.bindUnreadAlertBadge
import com.proptit.mad.ultis.syncFooterTabHighlight
import com.proptit.mad.ui.widget.NoInternetDialogFragment
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject
import kotlin.system.exitProcess

@AndroidEntryPoint
class MainActivity : BaseActivityNotRequireVM<ActivityMainBinding>() {

    @Inject
    lateinit var appManager: AppManager

    @Inject
    lateinit var remoteConfig: FirebaseRemoteConfig

    @Inject
    lateinit var networkState: NetworkState

    @Inject
    lateinit var basePrefers: BasePrefers

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var getOrCreateUserSettings: GetOrCreateUserSettingsUseCase

    @Inject
    lateinit var userAppSettingsThemeApplier: UserAppSettingsThemeApplier

    private var navController: NavController? = null
    private var unreadAlertRegistration: ListenerRegistration? = null
    override val layoutId: Int
        get() = R.layout.activity_main

    @Inject
    lateinit var firestore: FirebaseFirestore

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        when (it) {
            true -> {
                Timber.tag("----").d("Permission has been granted by user")
            }

            false -> {
                Timber.tag("----").e("Permission notification has been denied")
            }
        }
    }

    override fun setupUI() {
        super.setupUI()
        if (intent.data.toString() == "open_from_uninstall") {

        }
        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
        navController = navHostFragment?.navController
        navController?.let { controller ->
            binding?.includeBottomFooter?.bindFooterNavigation(controller)
            controller.addOnDestinationChangedListener { _, destination, _ ->
                applyBottomFooterForDestination(destination.id)
                binding?.includeBottomFooter?.syncFooterTabHighlight(destination.id)
                binding?.includeBottomFooter?.root?.visibility =
                    if (shouldShowBottomNav(destination.id)) View.VISIBLE else View.GONE
            }
            applyBottomFooterForDestination(controller.currentDestination?.id)
            handleNotificationNavigation(controller, intent)
        }
        checkNetworkState()
        requestPermissionAndroid13()
        syncRemoteSettingsForLoggedInUser()
        unreadAlertRegistration = binding?.includeBottomFooter?.bindUnreadAlertBadge(
            firestore = firestore,
            uid = firebaseAuth.currentUser?.uid.orEmpty(),
            previousRegistration = unreadAlertRegistration,
        )
        //fixme: Ver1 No Ads
//        remoteConfig.initAdsComplete.observeTrue(this) {
//            loadAndShowCMP {
//                loadNativeSplash()
//                loadInterSplash()
//                preloadNativeAds()
//            }
//        }
        //fixme: Ver2 Ads
        registerBackPress()
    }

    private fun applyBottomFooterForDestination(destinationId: Int?) {
        val footer = binding?.includeBottomFooter ?: return
        val show = shouldShowBottomFooter(destinationId)
        footer.setFooterVisible(show)
        if (show) {
            footer.syncFooterTabHighlight(destinationId)
        }
    }

    /** Đồng bộ theme (và cache prefs) từ Firestore khi đã đăng nhập — đa thiết bị nhất quán. */
    private fun syncRemoteSettingsForLoggedInUser() {
        val uid = firebaseAuth.currentUser?.uid ?: return
        lifecycleScope.launch {
            getOrCreateUserSettings(uid).onSuccess { settings ->
                userAppSettingsThemeApplier.apply(settings)
            }
        }
    }

    private fun registerBackPress() {
        onBackPressedDispatcher.addCallback(this) {
            when (navController?.currentDestination?.id) {
                R.id.splashFragment,
                R.id.homeFragment,
                R.id.firstLanguageFragment,
                R.id.onboardFragment,
                R.id.welcomeFragment
                    -> {
                    if (appManager.isBackPressFinish) {
                        finishAffinity()
                        exitProcess(0)
                    } else {
                        Toast.makeText(
                            this@MainActivity,
                            R.string.back_pressed_finish,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                else -> navController?.popBackStack()
            }
        }
    }

    private fun requestPermissionAndroid13() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PermissionChecker.PERMISSION_DENIED &&
                !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    private fun checkNetworkState() {
        val dialog = NoInternetDialogFragment.newInstance()
        dialog.isCancelable = false
        networkState.observe(this) {
            if (it.not()) {
                dialog.show(supportFragmentManager)
            } else {
                if (dialog.isAdded) {
                    val intent = Intent(this, MainActivity::class.java)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    finish()
                    startActivity(intent)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        networkState.postNetworkCallback()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        navController?.let { controller ->
            handleNotificationNavigation(controller, intent)
        }
    }

    private fun handleNotificationNavigation(controller: NavController, incomingIntent: Intent?) {
        val openDetail = incomingIntent?.getBooleanExtra(BudgetAlertNotifier.EXTRA_OPEN_BUDGET_ALERT_DETAIL, false) == true
        if (!openDetail) return
        val alertId = incomingIntent.getStringExtra(BudgetAlertNotifier.EXTRA_BUDGET_ALERT_ID).orEmpty()
        if (alertId.isBlank()) return
        controller.navigate(
            R.id.budgetAlertDetailFragment,
            bundleOf(BudgetAlertDetailFragment.ARG_ALERT_ID to alertId),
        )
        incomingIntent.removeExtra(BudgetAlertNotifier.EXTRA_OPEN_BUDGET_ALERT_DETAIL)
        incomingIntent.removeExtra(BudgetAlertNotifier.EXTRA_BUDGET_ALERT_ID)
    }

    private fun navigateNextScreen() {
        val navOption = NavOptions.Builder().setPopUpTo(
            destinationId = R.id.splashFragment,
            inclusive = true,
            saveState = false
        ).build()
        val newUser = basePrefers.newUser
        if (newUser) {
            navController?.navigate(R.id.firstLanguageFragment, null, navOption)
        } else {
            if (!basePrefers.doneOnboard) {
                navController?.navigate(R.id.onboardFragment, null, navOption)
            } else {
                if (!basePrefers.doneWelcome) {
                    navController?.navigate(R.id.welcomeFragment, null, navOption)
                } else {
                    navController?.navigate(R.id.homeFragment, null, navOption)
                }
            }
        }
    }

    private fun shouldShowBottomNav(destinationId: Int): Boolean {
        return destinationId == R.id.homeFragment ||
            destinationId == R.id.budgetOverviewFragment ||
            destinationId == R.id.budgetAlertCenterFragment ||
            destinationId == R.id.settingFragment
    }

    override fun onDestroy() {
        unreadAlertRegistration?.remove()
        unreadAlertRegistration = null
        super.onDestroy()
    }

}
