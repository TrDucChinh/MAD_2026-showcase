package com.proptit.baseapp.core.battery

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.util.Log
import com.proptit.baseapp.R


class ChargeStateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {

        when (intent.action) {
            Intent.ACTION_BATTERY_CHANGED -> {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 50)
                val extraTemperature =
                    intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                val temperature =
                    if (extraTemperature > 50f || extraTemperature < 0f) 45f else extraTemperature
                val extraVoltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0).toFloat()
                val voltage = if (extraVoltage < 5f) extraVoltage else extraVoltage / 1000.0f
                val extraTechnology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
                val technology = if (extraTechnology.isNullOrEmpty()) "Li-ion" else extraTechnology
                val health = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> context.getString(R.string.good)
                    BatteryManager.BATTERY_HEALTH_OVERHEAT,
                    BatteryManager.BATTERY_HEALTH_DEAD,
                    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> context.getString(R.string.danger)

                    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> context.getString(R.string.unspecified_failure)
                    BatteryManager.BATTERY_HEALTH_COLD -> context.getString(R.string.good)
                    else -> context.getString(R.string.normal)
                }
                val capacity = getBatteryCapacity(context).toInt().toString() + "mAh"
                val status: Int = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
                val isCharging: Boolean = status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL
                val isPlugged = if (isCharging)
                    context.getString(R.string.is_plugged)
                else context.getString(R.string.unplugged)

                Log.d("ChargeStateReceiver:level", level.toString())
                Log.d("ChargeStateReceiver:temperature", temperature.toString())
                Log.d("ChargeStateReceiver:voltage", voltage.toString())
                Log.d("ChargeStateReceiver:technology", technology)
                Log.d("ChargeStateReceiver:health", health)
                Log.d("ChargeStateReceiver:batteryCapacity", capacity)
                BatteryInfo.apply {
                    batteryPercent.value = level
                    batteryTemperature.value = temperature
                    batteryVoltage.value = voltage
                    batteryTechnology.value = technology
                    batteryHealth.value = health
                    batteryCapacity.value = capacity
                    isPhoneCharging.value = isPlugged
                }
            }

            Intent.ACTION_POWER_CONNECTED -> {

            }

            Intent.ACTION_POWER_DISCONNECTED -> {

            }
        }
    }

    @SuppressLint("PrivateApi")
    fun getBatteryCapacity(context: Context?): Double {
        val mPowerProfile: Any
        var batteryCapacity = 0.0
        val powerProfileClass = "com.android.internal.os.PowerProfile"
        val powerProfileMethod = "getBatteryCapacity"
        try {
            mPowerProfile = Class
                .forName(powerProfileClass)
                .getConstructor(Context::class.java)
                .newInstance(context)
            batteryCapacity = Class
                .forName(powerProfileClass)
                .getMethod(powerProfileMethod)
                .invoke(mPowerProfile) as Double
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return batteryCapacity
    }
}

