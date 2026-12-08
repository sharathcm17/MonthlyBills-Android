package com.example.monthlybills

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.monthlybills.data.AppDatabase
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class BillReminderWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val dao = AppDatabase.get(applicationContext).billDao()
            val bills = dao.observeBills().first()
            val today = LocalDate.now()
            val channelId = "bill_due_reminders"
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                manager.createNotificationChannel(
                    NotificationChannel(channelId, "Bill reminders", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }

            bills.forEach { bill ->
                var due = today.withDayOfMonth(minOf(bill.dueDay, today.lengthOfMonth()))
                if (due.isBefore(today)) {
                    val nextMonth = today.plusMonths(1)
                    due = nextMonth.withDayOfMonth(minOf(bill.dueDay, nextMonth.lengthOfMonth()))
                }
                if (ChronoUnit.DAYS.between(today, due) == 5L) {
                    val notification = NotificationCompat.Builder(applicationContext, channelId)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle("${bill.name} is due in 5 days")
                        .setContentText("Upcoming payment: ₹${"%.2f".format(bill.amount)}")
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setAutoCancel(true)
                        .build()
                    try {
                        NotificationManagerCompat.from(applicationContext).notify(bill.id.toInt(), notification)
                    } catch (_: SecurityException) {
                        // Notification permission has not been granted.
                    }
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<BillReminderWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "monthly_bill_reminders",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
