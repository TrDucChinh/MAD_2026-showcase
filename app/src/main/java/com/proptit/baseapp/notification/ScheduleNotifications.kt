package com.proptit.baseapp.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import java.util.Calendar

class ScheduleNotifications(private val context: Context) {
    fun scheduleNotifications() {
        println("---scheduleNotifications")
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        //Doc tu prefer ra de set lai times
        //Pair: first = hour, second = minute
        val times = listOf(
            Pair(13, 59),
            Pair(5, 0),
            Pair(6, 0),
            Pair(12, 0),
            Pair(15, 0),
            Pair(18, 0),
            Pair(19, 0)
        )

        for (time in times) {
            val intent = Intent(context, ScheduleNotificationReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                time.first * 100 + time.second,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, time.first)
                set(Calendar.MINUTE, time.second)
                set(Calendar.SECOND, 0)
                if (before(Calendar.getInstance())) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (!alarmManager.canScheduleExactAlarms()) {
                    requestExactAlarmPermission(context)
                }
            }
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
        }
    }

    private fun requestExactAlarmPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        ) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            context.startActivity(intent)
        }
    }

}