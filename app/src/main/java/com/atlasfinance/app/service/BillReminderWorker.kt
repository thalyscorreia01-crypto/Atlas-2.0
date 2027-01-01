package com.atlasfinance.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.MainActivity
import com.atlasfinance.app.R
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.Money
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Lembrete local de fatura e contas: roda 1x por dia (WorkManager) e
 * avisa 2 dias antes do vencimento do cartão (com o valor da fatura)
 * e das contas recorrentes cadastradas. Também avisa gasto incomum
 * por categoria, no máximo uma vez por categoria por mês.
 */
class BillReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AtlasApplication ?: return Result.success()
        val remindersEnabled = runCatching {
            app.settingsRepository.billRemindersEnabled.first()
        }.getOrDefault(true)
        if (!remindersEnabled) return Result.success()

        val now = System.currentTimeMillis()
        val targetDay = dayOfMonthPlusDays(now, 2)
        val todayDay = FinanceInsights.dayOfMonth(now)

        runCatching {
            val cards = app.financeRepository.getAllCards().first()
            cards.filter { it.dueDay == targetDay && it.currentInvoice > 0 }
                .forEach { card ->
                    notify(
                        id = 1000 + card.id.toInt(),
                        title = "Fatura vence em 2 dias",
                        text = "Cartão ${card.name}: fatura de " +
                            "${Money.formatBrl(card.currentInvoice)} vence dia ${card.dueDay}."
                    )
                }
            cards.filter { it.dueDay == todayDay && it.currentInvoice > 0 }
                .forEach { card ->
                    notify(
                        id = 2000 + card.id.toInt(),
                        title = "Fatura vence hoje",
                        text = "Cartão ${card.name}: fatura de " +
                            "${Money.formatBrl(card.currentInvoice)} vence hoje."
                    )
                }

            val bills = app.financeRepository.getAllBills().first()
            bills.filter { it.dueDay == targetDay }.forEach { bill ->
                notify(
                    id = 3000 + bill.id.toInt(),
                    title = "Conta vence em 2 dias",
                    text = "${bill.name}: ${Money.formatBrl(bill.amount)} vence dia ${bill.dueDay}."
                )
            }

            // Gasto incomum: avisa uma vez por categoria/mês.
            val transactions = app.financeRepository.getAllTransactions().first()
            val unusual = FinanceInsights.unusualSpending(transactions, now)
            val prefs = applicationContext.getSharedPreferences("atlas_alerts", Context.MODE_PRIVATE)
            val monthKey = FinanceInsights.startOfMonth(now).toString()
            unusual.forEach { item ->
                val key = "unusual_${item.category}_$monthKey"
                if (!prefs.getBoolean(key, false)) {
                    prefs.edit().putBoolean(key, true).apply()
                    notify(
                        id = 4000 + item.category.hashCode().mod(500),
                        title = "Gasto incomum em ${item.category}",
                        text = "Você já gastou ${Money.formatBrl(item.currentMonth)} em " +
                            "${item.category} este mês — " +
                            "${"%.1f".format(item.ratio)}x sua média de " +
                            "${Money.formatBrl(item.monthlyAverage)}."
                    )
                }
            }
        }
        return Result.success()
    }

    private fun dayOfMonthPlusDays(now: Long, days: Int): Int {
        val c = Calendar.getInstance()
        c.timeInMillis = now
        c.add(Calendar.DAY_OF_MONTH, days)
        return c.get(Calendar.DAY_OF_MONTH)
    }

    private fun notify(id: Int, title: String, text: String) {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Lembretes do Atlas",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Faturas, contas e alertas de gasto do Atlas Finance"
        }
        manager.createNotificationChannel(channel)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pending = PendingIntent.getActivity(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_atlas)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    companion object {
        const val CHANNEL_ID = "atlas_reminders"
    }
}

object ReminderScheduler {
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<BillReminderWorker>(1, TimeUnit.DAYS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "atlas_bill_reminders",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
