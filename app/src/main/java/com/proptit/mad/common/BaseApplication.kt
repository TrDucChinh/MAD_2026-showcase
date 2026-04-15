package com.proptit.mad.common

import android.app.Application
import android.content.Intent
import android.os.Process
import androidx.appcompat.app.AppCompatDelegate
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.proptit.mad.BuildConfig
import com.proptit.mad.MainActivity
import com.proptit.mad.ultis.timber.MyDebugTree

import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import javax.inject.Inject
import kotlin.system.exitProcess

@HiltAndroidApp
class BaseApplication : Application() {

    @Inject
    lateinit var firebaseRemoteConfig: FirebaseRemoteConfig

    @Inject
    lateinit var firebaseCrashlytics: FirebaseCrashlytics

    override fun onCreate() {
        super.onCreate()
//        Fresco.initialize(this)
        BasePrefers.initPrefs(applicationContext)
        applyStoredNightMode()
        firebaseRemoteConfig.initRemoteConfig()
        setupTimber()
        if (BuildConfig.DEBUG.not()) handleException()
    }

    /** App luôn dùng giao diện sáng. */
    private fun applyStoredNightMode() {
        BasePrefers.getPrefsInstance().settingsDarkMode = false
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    }

    /** Setup Timber Log*/
    private fun setupTimber() {
        if (BuildConfig.DEBUG) {
            val logDebugTree = MyDebugTree(this, false)
            logDebugTree.deleteFileLogFolder(this)
            Timber.plant(logDebugTree)
        }
    }

    private fun handleException() {
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            firebaseCrashlytics.log("handleException : ${throwable.message}")
            firebaseCrashlytics.recordException(throwable)
            Timber.tag("MyApp").e(throwable, "Uncaught exception: %s", throwable.message)
            val intent = Intent(this, MainActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(intent)
            Process.killProcess(Process.myPid())
            exitProcess(0)
        }
    }
}
