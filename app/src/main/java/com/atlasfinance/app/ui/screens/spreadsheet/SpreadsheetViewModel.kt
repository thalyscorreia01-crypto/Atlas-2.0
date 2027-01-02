package com.atlasfinance.app.ui.screens.spreadsheet

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.util.SpreadsheetData
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SpreadsheetViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AtlasApplication
    private val repo = app.financeRepository
    private val settings = app.settingsRepository
    private val gson = Gson()

    private val _data = MutableStateFlow(SpreadsheetData.template())
    val data: StateFlow<SpreadsheetData> = _data.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    val categories = repo.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val json = settings.spreadsheetJson.first()
            if (json.isNotBlank()) {
                runCatching {
                    gson.fromJson(json, SpreadsheetData::class.java)
                }.getOrNull()?.let { saved ->
                    // Gson pode deixar listas nulas em JSON antigo/incompleto.
                    _data.value = SpreadsheetData(
                        incomes = saved.incomes ?: emptyList(),
                        expenses = saved.expenses ?: emptyList(),
                        cards = saved.cards ?: emptyList(),
                        debts = saved.debts ?: emptyList()
                    )
                }
            }
            _loaded.value = true
        }
    }

    fun update(data: SpreadsheetData) {
        _data.value = data
    }

    /** Salva a planilha e alimenta recorrentes/orçamentos/cartões/dívidas. */
    fun save(onDone: () -> Unit) {
        viewModelScope.launch {
            _saving.value = true
            try {
                val current = _data.value
                settings.setSpreadsheetJson(gson.toJson(current))
                repo.syncSpreadsheet(current)
                settings.setSpreadsheetDone(true)
                onDone()
            } finally {
                _saving.value = false
            }
        }
    }

    /** "Fazer depois": entra no app sem montar a planilha agora. */
    fun skip(onDone: () -> Unit) {
        viewModelScope.launch {
            settings.setSpreadsheetDone(true)
            onDone()
        }
    }
}
