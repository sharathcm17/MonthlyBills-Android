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

class BillReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val prefs = applicationContext.getSharedPreferences("monthly_bills_settings", Context.MODE_PRIVATE)
        val dao = AppDatabase.get(applicationContext).billDao()
        val bills = dao.observeBills().first()
        val today = LocalDate.now()
        val allPayments = dao.observePayments().first()
        val channelId = "bill_due_reminders"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) manager.createNotificationChannel(
            NotificationChannel(channelId, "Bill reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val offsets = listOf(5, 1, 0).filter { prefs.getBoolean("reminder_$it", true) }
        bills.forEach { bill ->
            val due = today.withDayOfMonth(minOf(bill.dueDay, today.lengthOfMonth()))
            val nextDue = if (due.isBefore(today)) {
                val next = today.plusMonths(1); next.withDayOfMonth(minOf(bill.dueDay, next.lengthOfMonth()))
            } else due
            val dueMonthKey = nextDue.toString().substring(0, 7)
            val alreadyPaid = allPayments.any { it.billId == bill.id && it.monthKey == dueMonthKey }
            val amount = dao.observeMonthlyAmounts(dueMonthKey).first().firstOrNull { it.billId == bill.id }?.amount ?: bill.amount
            val days = ChronoUnit.DAYS.between(today, nextDue).toInt()
            if (!alreadyPaid && days in offsets) {
                val title = when (days) { 0 -> "${bill.name} is due today"; 1 -> "${bill.name} is due tomorrow"; else -> "${bill.name} is due in $days days" }
                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title)
                    .setContentText("Expected amount: ₹${"%.2f".format(amount)}")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT).setAutoCancel(true).build()
                try { NotificationManagerCompat.from(applicationContext).notify((bill.id * 10 + days).toInt(), notification) }
                catch (_: SecurityException) { }
            }
        }
        Result.success()
    } catch (_: Exception) { Result.retry() }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<BillReminderWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("monthly_bill_reminders", ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
