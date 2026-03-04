package com.proptit.baseapp.core.battery

import kotlinx.coroutines.flow.MutableStateFlow

object BatteryInfo {
    val batteryPercent = MutableStateFlow(0)
    val batteryTemperature = MutableStateFlow(0f)
    val batteryVoltage = MutableStateFlow(0f)
    val batteryTechnology = MutableStateFlow("")
    val batteryHealth = MutableStateFlow("")
    val batteryCapacity = MutableStateFlow("")
    val isPhoneCharging = MutableStateFlow("")
}