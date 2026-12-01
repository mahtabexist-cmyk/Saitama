package com.example.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferences
import com.example.domain.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RevisionReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val isTest = intent.getBooleanExtra(RevisionReminderScheduler.EXTRA_IS_TEST, false)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!RevisionReminderScheduler.hasNotificationPermission(context)) {
                    return@launch
                }
                val prefs = UserPreferences(context)
                val enabled = prefs.revisionReminderEnabled.first()
                if (!enabled && !isTest) {
                    return@launch
                }

                val today = DateUtils.todayEpochDay()
                val dueTasks = AppDatabase.getInstance(context)
                    .revisionTaskDao()
                    .getAllRevisionTasks()
                    .filter { !it.isDone && it.dueEpochDay <= today }

                if (dueTasks.isEmpty() && !isTest) {
                    return@launch
                }

                RevisionReminderScheduler.ensureNotificationChannel(context)
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val contentIntent = PendingIntent.getActivity(
                    context,
                    0,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val title = if (dueTasks.isEmpty()) {
                    "HSC Mission · Revision Reminder Active"
                } else {
                    "আজকে ${DateUtils.toBnNum(dueTasks.size)}টি অধ্যায়ের ৭-দিন Revision বাকি!"
                }
                val body = if (dueTasks.isEmpty()) {
                    "আজকে কোনো বকেয়া রিভিশন নেই — দারুণ! নতুন অধ্যায় শেষ করলে অটো ৭-দিন পর রিমাইন্ডার আসবে।"
                } else {
                    dueTasks.take(3).joinToString(", ") { "${it.chapterTitle} (Cycle #${it.cycleNumber})" }
                }

                val notification = NotificationCompat.Builder(context, RevisionReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent)
                    .build()

                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                manager?.notify(7702, notification)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferences(context)
                if (prefs.revisionReminderEnabled.first()) {
                    val (hour, minute) = prefs.revisionReminderTime.first()
                    RevisionReminderScheduler.scheduleDailyReminder(context, hour, minute)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
