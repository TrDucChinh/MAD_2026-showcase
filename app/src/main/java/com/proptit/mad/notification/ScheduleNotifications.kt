package com.proptit.mad.notification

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
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (!alarmManager.canScheduleExactAlarms()) {
                    // We shouldn't automatically jump to settings from a BroadcastReceiver 
                    // without user interaction, but if we must, we need FLAG_ACTIVITY_NEW_TASK.
                    // Better to just log or notify the user.
                    // requestExactAlarmPermission(context)
                    return
                }
            } catch (e: Exception) {
                // handle case where canScheduleExactAlarms might fail
            }
        }
        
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
            
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } catch (e: Exception) {
                // Fallback for exact alarm permission issues
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
        }
    }

    private fun requestExactAlarmPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

}