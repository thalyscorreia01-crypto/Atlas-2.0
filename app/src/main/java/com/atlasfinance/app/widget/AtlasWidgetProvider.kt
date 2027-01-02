package com.atlasfinance.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.MainActivity
import com.atlasfinance.app.R
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.Money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Widget da tela inicial: saldo do mês e teto diário de gasto
 * ("quanto posso gastar hoje"). Atualiza a cada 30 min pelo sistema
 * e ao abrir o app.
 */
class AtlasWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? AtlasApplication
                var balanceText = "R$ 0,00"
                var dailyText = "Abra o Atlas"
                if (app != null) {
                    val transactions = app.financeRepository.getAllTransactions().first()
                    val balance = app.financeRepository.getBalance().first() +
                        app.settingsRepository.initialBalance.first()
                    val income = FinanceInsights.monthIncome(transactions)
                    val expense = FinanceInsights.monthExpense(transactions)
                    val monthBalance = if (income > 0) income - expense else balance
                    val daily = FinanceInsights.dailyAllowance(transactions, balance)
                    balanceText = Money.formatBrl(monthBalance)
                    dailyText = if (daily >= 0) {
                        "Hoje: até ${Money.formatBrl(daily)}"
                    } else {
                        "Hoje: segure os gastos"
                    }
                }
                appWidgetIds.forEach { id ->
                    val views = RemoteViews(context.packageName, R.layout.widget_atlas)
                    views.setTextViewText(R.id.widget_balance, balanceText)
                    views.setTextViewText(R.id.widget_daily, dailyText)
                    val intent = Intent(context, MainActivity::class.java)
                    val pending = PendingIntent.getActivity(
                        context, id, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_root, pending)
                    appWidgetManager.updateAppWidget(id, views)
                }
            } catch (e: Exception) {
                // Widget nunca deve derrubar o app.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
