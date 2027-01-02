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
import com.atlasfinance.app.util.Automation
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.Money
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Motor de automação diária do Atlas (WorkManager, 1x por dia):
 * - lança sozinho as contas recorrentes marcadas como automáticas;
 * - lembra fatura/contas 2 dias antes e no dia do vencimento;
 * - alertas proativos: orçamento perto de estourar/estourado,
 *   fechamento do cartão amanhã e gasto incomum (1x por mês/categoria);
 * - gera o relatório semanal sozinho a cada 7 dias e avisa;
 * - no dia 1º, fecha o mês anterior com resumo comparativo.
 * Cada bloco roda isolado: falha em um não bloqueia os outros.
 */
class BillReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AtlasApplication ?: return Result.success()
        val now = System.currentTimeMillis()
        val prefs = applicationContext.getSharedPreferences("atlas_alerts", Context.MODE_PRIVATE)
        val monthKey = Automation.monthKey(now)

        val canNotify = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        fun oncePerMonth(key: String): Boolean {
            if (!canNotify) return false
            val fullKey = "${key}_$monthKey"
            if (prefs.getBoolean(fullKey, false)) return false
            prefs.edit().putBoolean(fullKey, true).apply()
            return true
        }

        val remindersEnabled = runCatching {
            app.settingsRepository.billRemindersEnabled.first()
        }.getOrDefault(true)
        val proactiveEnabled = runCatching {
            app.settingsRepository.proactiveAlertsEnabled.first()
        }.getOrDefault(true)

        // 1) Contas recorrentes automáticas: lança no dia, sem digitar.
        runCatching {
            val bills = app.financeRepository.getAllBills().first()
            Automation.billsDueForAutoLaunch(bills, now).forEach { bill ->
                val launched = app.financeRepository.launchBillForMonth(bill, monthKey)
                if (!launched) return@forEach
                notify(
                    id = 6000 + bill.id.toInt(),
                    title = if (bill.kind == "INCOME") {
                        "Receita lançada automaticamente"
                    } else {
                        "Conta lançada automaticamente"
                    },
                    text = "${bill.name}: ${Money.formatBrl(bill.amount)} " +
                        "lançado em ${bill.category}. Confirme na tela inicial."
                )
            }
        }

        // 2) Lembretes de fatura e contas (2 dias antes e no dia).
        if (remindersEnabled) runCatching {
            val inTwoDays = now + 2 * FinanceInsights.DAY_MS
            val cards = app.financeRepository.getAllCards().first()
            cards.filter { it.currentInvoice > 0 }.forEach { card ->
                when {
                    matchesDay(card.dueDay, inTwoDays) -> notify(
                        id = 1000 + card.id.toInt(),
                        title = "Fatura vence em 2 dias",
                        text = "Cartão ${card.name}: fatura de " +
                            "${Money.formatBrl(card.currentInvoice)} vence dia ${card.dueDay}."
                    )
                    matchesDay(card.dueDay, now) -> notify(
                        id = 2000 + card.id.toInt(),
                        title = "Fatura vence hoje",
                        text = "Cartão ${card.name}: fatura de " +
                            "${Money.formatBrl(card.currentInvoice)} vence hoje."
                    )
                }
                // Fechamento amanhã: última chance de segurar o cartão.
                if (proactiveEnabled &&
                    matchesDay(card.closingDay, now + FinanceInsights.DAY_MS) &&
                    oncePerMonth("closing_${card.id}")
                ) {
                    notify(
                        id = 7000 + card.id.toInt(),
                        title = "Cartão ${card.name} fecha amanhã",
                        text = "Fatura atual: ${Money.formatBrl(card.currentInvoice)}. " +
                            "Compras de hoje ainda entram nesta fatura."
                    )
                }
            }

            val bills = app.financeRepository.getAllBills().first()
            bills.filter { it.kind != "INCOME" && matchesDay(it.dueDay, inTwoDays) }
                .forEach { bill ->
                    notify(
                        id = 3000 + bill.id.toInt(),
                        title = "Conta vence em 2 dias",
                        text = "${bill.name}: ${Money.formatBrl(bill.amount)} vence dia ${bill.dueDay}." +
                            if (bill.autoLaunch) " Será lançada automaticamente." else ""
                    )
                }
        }

        // 3) Alertas proativos: orçamento e gasto incomum.
        if (proactiveEnabled) runCatching {
            val transactions = app.financeRepository.getAllTransactions().first()
            val monthExpenses = FinanceInsights.monthTransactions(transactions, now)
                .filter { it.type == "EXPENSE" }
                .groupBy { it.category }
                .mapValues { (_, txs) -> txs.sumOf { it.amount } }
            app.financeRepository.getAllBudgets().first()
                .filter { it.monthlyLimit > 0 }
                .forEach { budget ->
                    val spent = monthExpenses[budget.category] ?: 0.0
                    val ratio = spent / budget.monthlyLimit
                    when {
                        ratio >= 1.0 && oncePerMonth("budget_over_${budget.category}") ->
                            notify(
                                id = 8000 + budget.category.hashCode().mod(400),
                                title = "Orçamento de ${budget.category} estourado",
                                text = "Você gastou ${Money.formatBrl(spent)} de " +
                                    "${Money.formatBrl(budget.monthlyLimit)} este mês."
                            )
                        ratio >= 0.8 && oncePerMonth("budget_near_${budget.category}") ->
                            notify(
                                id = 8400 + budget.category.hashCode().mod(400),
                                title = "Orçamento de ${budget.category} quase no limite",
                                text = "Já foram ${Money.formatBrl(spent)} de " +
                                    "${Money.formatBrl(budget.monthlyLimit)} " +
                                    "(${"%.0f".format(ratio * 100)}%)."
                            )
                    }
                }

            FinanceInsights.unusualSpending(transactions, now).forEach { item ->
                if (oncePerMonth("unusual_${item.category}")) {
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

        // 4) Relatório semanal automático (a cada 7 dias).
        runCatching {
            val enabled = app.settingsRepository.autoWeeklyReportEnabled.first()
            val lastAt = app.settingsRepository.weeklyReportAt.first()
            if (enabled && now - lastAt >= 7 * FinanceInsights.DAY_MS) {
                val transactions = app.financeRepository.getAllTransactions().first()
                if (transactions.isNotEmpty()) {
                    val balance = app.financeRepository.getBalance().first() +
                        app.settingsRepository.initialBalance.first()
                    app.settingsRepository.setWeeklyReport(
                        Automation.weeklySummary(transactions, balance, now)
                    )
                    notify(
                        id = 9000,
                        title = "Seu relatório da semana está pronto",
                        text = "O Atlas resumiu seus últimos 7 dias. " +
                            "Abra a aba Ferramentas para ver."
                    )
                }
            }
        }

        // 5) Fechamento automático do mês anterior (dia 1º em diante,
        //    uma vez por mês, mesmo se o aparelho estava desligado).
        runCatching {
            val enabled = app.settingsRepository.monthCloseEnabled.first()
            val lastClosed = app.settingsRepository.monthCloseMonth.first()
            val prevMonthKey = Automation.monthKey(
                FinanceInsights.addMonths(FinanceInsights.startOfMonth(now), -1)
            )
            if (enabled && lastClosed != prevMonthKey) {
                val transactions = app.financeRepository.getAllTransactions().first()
                val prevStart = FinanceInsights.addMonths(
                    FinanceInsights.startOfMonth(now), -1
                )
                val hasPrevMonthData = transactions.any {
                    it.date in prevStart until FinanceInsights.startOfMonth(now)
                }
                if (hasPrevMonthData) {
                    app.settingsRepository.setMonthCloseSummary(
                        prevMonthKey,
                        Automation.previousMonthSummary(transactions, now)
                    )
                    notify(
                        id = 9100,
                        title = "Fechamento do mês pronto",
                        text = "O Atlas fechou o mês passado com comparativo. " +
                            "Veja na tela inicial."
                    )
                } else {
                    // Sem dados do mês anterior: marca como fechado para
                    // não tentar de novo todo dia.
                    app.settingsRepository.setMonthCloseSummary(prevMonthKey, "")
                }
            }
        }

        return Result.success()
    }

    /**
     * O dia [dueDay] cai na data de [millis]? Meses curtos: vencimento
     * dia 31 em fevereiro conta como último dia do mês.
     */
    private fun matchesDay(dueDay: Int, millis: Long): Boolean {
        val effective = minOf(
            dueDay.coerceIn(1, 31),
            FinanceInsights.daysInMonth(millis)
        )
        return FinanceInsights.dayOfMonth(millis) == effective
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
        // Ancora na manhã seguinte (~8h): "vence hoje" às 23h não ajuda.
        val now = Calendar.getInstance()
        val nextMorning = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val initialDelay = nextMorning.timeInMillis - now.timeInMillis
        val request = PeriodicWorkRequestBuilder<BillReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "atlas_bill_reminders",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
