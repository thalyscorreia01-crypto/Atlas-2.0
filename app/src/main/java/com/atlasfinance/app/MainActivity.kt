package com.atlasfinance.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.atlasfinance.app.ui.navigation.AtlasNavGraph
import com.atlasfinance.app.ui.theme.AtlasBlack
import com.atlasfinance.app.ui.theme.AtlasFinanceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AtlasFinanceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = AtlasBlack
                ) {
                    AtlasNavGraph()
                }
            }
        }
    }
}
