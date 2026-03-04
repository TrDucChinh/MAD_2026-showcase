package com.proptit.baseapp.ultis

import android.content.Context
import android.content.pm.PackageManager
import com.proptit.baseapp.BuildConfig
import com.proptit.baseapp.common.BasePrefers

import kotlin.math.max

private fun compareVersions(versionA: String): Int {
    val versionTokensA = versionA.split("\\.".toRegex()).dropLastWhile { it.isEmpty() }
        .toTypedArray()
    val versionTokensB =
        BuildConfig.VERSION_NAME.split("\\.".toRegex()).dropLastWhile { it.isEmpty() }
            .toTypedArray()
    val versionNumbersA: MutableList<Int> = ArrayList()
    val versionNumbersB: MutableList<Int> = ArrayList()
    for (versionToken in versionTokensA) {
        versionNumbersA.add(versionToken.toInt())
    }
    for (versionToken in versionTokensB) {
        versionNumbersB.add(versionToken.toInt())
    }
    val versionASize = versionNumbersA.size
    val versionBSize = versionNumbersB.size
    val maxSize = max(versionASize, versionBSize)
    for (i in 0 until maxSize) {
        if ((if (i < versionASize) versionNumbersA[i] else 0) > (if (i < versionBSize) versionNumbersB[i] else 0)) {
            return 1
        } else if ((if (i < versionASize) versionNumbersA[i] else 0) < (if (i < versionBSize) versionNumbersB[i] else 0)) {
            return -1
        }
    }
    return 0
}

fun setupShowForceUpdate(
    onShowForceUpdate: () -> Unit,
    onShowOptionUpdate: () -> Unit
) {
    when (compareVersions(BasePrefers.getPrefsInstance().app_version_latest.toString())) {
        0, -1 -> return
    }
    when (compareVersions(BasePrefers.getPrefsInstance().app_version_force_update.toString())) {
        1 -> {
            onShowForceUpdate.invoke()
        }

        0, -1 -> {
            onShowOptionUpdate.invoke()
        }
    }
}

fun getAppVerInfo(context: Context?): String {
    if (context == null) return ""
    val applicationInfo = context.packageManager.getApplicationInfo(
        context.packageName,
        PackageManager.GET_META_DATA
    )
    val admobAppId =
        applicationInfo.metaData.getString("com.google.android.gms.ads.APPLICATION_ID") ?: ""
    return BuildConfig.VERSION_NAME + "(${BuildConfig.VERSION_CODE})" + "-" + admobAppId.takeLast(5)
}