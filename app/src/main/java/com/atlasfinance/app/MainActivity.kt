package com.atlasfinance.app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.atlasfinance.app.ui.navigation.AtlasNavGraph
import com.atlasfinance.app.ui.theme.AtlasBlack
import com.atlasfinance.app.ui.theme.AtlasFinanceTheme
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.widget.AtlasWidgetProvider
import kotlinx.coroutines.flow.combine

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as AtlasApplication
        updateWidget()
        setContent {
            // Tema reativo: acentos mudam conforme a saúde do mês.
            val healthFlow = remember {
                combine(
                    app.financeRepository.getAllTransactions(),
                    app.financeRepository.getBalance(),
                    app.settingsRepository.initialBalance
                ) { transactions, movement, initial ->
                    val balance = movement + initial
                    FinanceInsights.monthHealth(transactions, balance)
                }
            }
            val health by healthFlow.collectAsState(initial = 0.8)
            AtlasFinanceTheme(health = health) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = AtlasBlack
                ) {
                    AtlasNavGraph()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateWidget()
    }

    private fun updateWidget() {
        runCatching {
            val manager = AppWidgetManager.getInstance(this)
            val ids = manager.getAppWidgetIds(
                ComponentName(this, AtlasWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                val intent = Intent(this, AtlasWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                sendBroadcast(intent)
            }
        }
    }
}
