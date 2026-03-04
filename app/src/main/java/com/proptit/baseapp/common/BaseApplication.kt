package com.proptit.baseapp.common

import android.app.Application
import android.content.Intent
import android.os.Process
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.proptit.baseapp.BuildConfig
import com.proptit.baseapp.MainActivity
import com.proptit.baseapp.ultis.timber.MyDebugTree

import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import javax.inject.Inject
import kotlin.system.exitProcess

@HiltAndroidApp
class BaseApplication : Application() {

    @Inject
    lateinit var firebaseRemoteConfig: FirebaseRemoteConfig

    override fun onCreate() {
        super.onCreate()
//        Fresco.initialize(this)
        BasePrefers.initPrefs(applicationContext)
        firebaseRemoteConfig.initRemoteConfig()
        setupTimber()
        if (BuildConfig.DEBUG.not()) handleException()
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
            FirebaseCrashlytics.getInstance().log("handleException : ${throwable.message}")
            FirebaseCrashlytics.getInstance().recordException(throwable)
            Timber.tag("MyApp").e(throwable, "Uncaught exception: %s", throwable.message)
            val intent = Intent(this, MainActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(intent)
            Process.killProcess(Process.myPid())
            exitProcess(0)
        }
    }
}
