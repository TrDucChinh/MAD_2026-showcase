package com.proptit.baseapp.core.network

import android.content.Context
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.widget.Toast
import androidx.lifecycle.MutableLiveData
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Singleton
class WifiAccessManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var wifiInfo: WifiInfo? = null
    private var wifiManager: WifiManager? = null
    private var job: Job? = null
    private var isRunning = false
    val liveData = MutableLiveData<WifiInfo>()

    fun dBmToPercent(dBm: Int): Int {
        return if (dBm <= -100)
            0;
        else if (dBm >= -50)
            100;
        else
            2 * (dBm + 100)
    }

    fun registerNetworkCallback() {
        if (isRunning) {
            Toast.makeText(context, "registerNetworkCallback is Running", Toast.LENGTH_SHORT).show()
            return
        }
        job = CoroutineScope(Dispatchers.Main).launch {
            repeat(Int.MAX_VALUE) {
                delay(5000L)
                wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
                wifiInfo = wifiManager?.connectionInfo
                if (wifiInfo != null) {
                    liveData.postValue(wifiInfo!!)
                }
            }
        }
        isRunning = true
    }

}