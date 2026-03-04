package com.proptit.baseapp.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.proptit.baseapp.R
import kotlin.random.Random

class ScheduleNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        println("---onReceive: ${intent?.action}")
        context?.let { ctx ->
            if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
                ScheduleNotifications(ctx).scheduleNotifications()
            } else {
                val title = "Reminder"
                val message = "Time Notify"
                showNotification(ctx, title, message)
            }
        }

    }

    private fun showNotification(context: Context, title: String, message: String) {
        val channelId = "daily_notifications"
        val notificationId = Random.nextInt()

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Daily Notifications",
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        notificationManager.notify(notificationId, notification)
    }
}
