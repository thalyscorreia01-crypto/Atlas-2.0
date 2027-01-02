package com.atlasfinance.app.data.repository

import com.atlasfinance.app.data.local.dao.*
import com.atlasfinance.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.InterviewAnswers
import com.atlasfinance.app.util.InterviewLogic
import com.atlasfinance.app.util.Ledger
import com.atlasfinance.app.util.SpreadsheetData
import com.atlasfinance.app.util.StatementImport

class FinanceRepository(
    private val database: com.atlasfinance.app.data.local.AtlasDatabase,
    private val transactionDao: TransactionDao,
    private val debtDao: DebtDao,
    private val creditCardDao: CreditCardDao,
    private val goalDao: GoalDao,
    private val categoryDao: CategoryDao,
    private val categoryBudgetDao: CategoryBudgetDao,
    private val challengeDao: ChallengeDao,
    private val billDao: BillDao
) {
    // Transactions
    fun getAllTransactions(): Flow<List<TransactionEntity>> = transactionDao.getAll()
    fun getTransactionsByType(type: String) = transactionDao.getByType(type)
    /**
     * Insere e mantém a fatura do cartão atualizada sozinha: despesa no
     * crédito (categoria do listener ou conta/cartão com o nome do
     * cartão) soma na fatura atual e reduz o limite disponível.
     * Tudo numa transação; editar/excluir reverte o efeito na fatura.
     */
    suspend fun insertTransaction(tx: TransactionEntity): Long {
        requireValidTransaction(tx)
        return database.withTransaction {
            // Re-inserir com id existente não soma na fatura de novo.
            val existing = if (tx.id != 0L) transactionDao.getById(tx.id) else null
            if (existing != null) applyCardEffect(existing, -1)
            val id = transactionDao.insert(tx)
            applyCardEffect(tx, +1)
            id
        }
    }

    suspend fun updateTransaction(tx: TransactionEntity) {
        requireValidTransaction(tx)
        database.withTransaction {
            val old = transactionDao.getById(tx.id)
            if (old != null) applyCardEffect(old, -1)
            transactionDao.update(tx)
            applyCardEffect(tx, +1)
        }
    }

    suspend fun deleteTransaction(tx: TransactionEntity) {
        database.withTransaction {
            val old = transactionDao.getById(tx.id) ?: tx
            applyCardEffect(old, -1)
            transactionDao.delete(old)
        }
    }

    /**
     * Efeito no cartão: compra no crédito (+1) soma na fatura;
     * pagamento de fatura (TRANSFER) baixa a fatura e libera limite.
     * Reverter (-1) desfaz exatamente o mesmo efeito. Pagar fatura
     * nunca vira despesa (ver Ledger).
     */
    private suspend fun applyCardEffect(tx: TransactionEntity, sign: Int) {
        if (tx.amount <= 0) return
        val isPurchase = tx.type == "EXPENSE"
        val isPayment = Ledger.isInvoicePayment(tx)
        if (!isPurchase && !isPayment) return
        val cards = creditCardDao.getAll().first()
        val card = cards.firstOrNull { c ->
            tx.accountOrCard?.equals(c.name, ignoreCase = true) == true
        } ?: if ((tx.category == "Cartão de crédito" || isPayment) &&
            cards.size == 1
        ) {
            cards.first()
        } else {
            null
        } ?: return
        val delta = if (isPurchase) sign * tx.amount else -sign * tx.amount
        val newInvoice = (card.currentInvoice + delta).coerceAtLeast(0.0)
        // Parcela futura baixada ao quitar a fatura: registrada nas
        // notas do pagamento para reverter ao editar/excluir.
        val futureInstallment = tx.notes
            ?.substringAfter("futureInstallment=", "")
            ?.substringBefore(";")
            ?.toDoubleOrNull() ?: 0.0
        val newFutureTotal = if (isPayment && futureInstallment > 0) {
            (card.futureInstallmentsTotal - sign * futureInstallment)
                .coerceAtLeast(0.0)
        } else {
            card.futureInstallmentsTotal
        }
        val newFutureCount = if (isPayment && futureInstallment > 0) {
            (card.futureInstallmentsCount - sign).coerceAtLeast(0)
        } else {
            card.futureInstallmentsCount
        }
        creditCardDao.update(
            card.copy(
                currentInvoice = newInvoice,
                futureInstallmentsTotal = newFutureTotal,
                futureInstallmentsCount = newFutureCount,
                availableLimit = if (card.limitAmount > 0) {
                    card.limitAmount - newInvoice - newFutureTotal
                } else {
                    card.availableLimit - delta
                }
            )
        )
    }

    private fun requireValidTransaction(tx: TransactionEntity) {
        require(
            tx.type == "INCOME" || tx.type == "EXPENSE" ||
                tx.type == Ledger.TYPE_TRANSFER
        ) { "Tipo inválido" }
        require(tx.amount.isFinite() && tx.amount >= 0) { "Valor inválido" }
        require(tx.date > 0) { "Data inválida" }
    }

    /** Confirma um lançamento automático da fila de revisão. */
    suspend fun confirmTransaction(tx: TransactionEntity) {
        transactionDao.update(tx.copy(reviewed = true))
    }

    fun getPendingReview(): Flow<List<TransactionEntity>> =
        transactionDao.getAll().map { txs -> txs.filter { !it.reviewed } }

    suspend fun hasRecentNotificationDuplicate(
        type: String,
        amount: Double,
        description: String,
        sinceMillis: Long
    ): Boolean {
        // Compara em centavos e descrição normalizada (caixa/acento),
        // numa janela fechada — igualdade exata de Double falhava.
        val cents = kotlin.math.round(amount * 100).toLong()
        val normalized = FinanceInsights.normalizeText(description)
        return transactionDao.recentNotificationTransactions(type, sinceMillis)
            .any { tx ->
                kotlin.math.round(tx.amount * 100).toLong() == cents &&
                    FinanceInsights.normalizeText(tx.description) == normalized
            }
    }

    fun getTotalIncome(): Flow<Double> = transactionDao.getTotalIncome().map { it ?: 0.0 }
    fun getTotalExpense(): Flow<Double> = transactionDao.getTotalExpense().map { it ?: 0.0 }

    /**
     * Saldo em dinheiro das movimentações (sem o saldo inicial):
     * receita entra, despesa fora do cartão sai, compra no cartão
     * não sai da conta agora e pagamento de fatura sai. Ver Ledger.
     */
    fun getBalance(): Flow<Double> = combine(
        transactionDao.getAll(),
        creditCardDao.getAll()
    ) { transactions, cards ->
        transactions.sumOf {
            Ledger.cashEffect(it, cards.map { card -> card.name })
        }
    }

    // Debts
    fun getAllDebts(): Flow<List<DebtEntity>> = debtDao.getAll()
    suspend fun insertDebt(debt: DebtEntity): Long {
        require(debt.totalAmount.isFinite() && debt.remainingAmount.isFinite()) {
            "Valor de dívida inválido"
        }
        require(debt.dueDay == null || debt.dueDay in 1..31) { "Dia inválido" }
        return debtDao.insert(debt)
    }
    suspend fun updateDebt(debt: DebtEntity) = debtDao.update(debt)
    suspend fun deleteDebt(debt: DebtEntity) = debtDao.delete(debt)

    // Cards
    fun getAllCards(): Flow<List<CreditCardEntity>> = creditCardDao.getAll()
    suspend fun insertCard(card: CreditCardEntity): Long {
        require(card.limitAmount.isFinite() && card.currentInvoice.isFinite()) {
            "Valor de cartão inválido"
        }
        require(card.closingDay in 1..31 && card.dueDay in 1..31) { "Dia inválido" }
        return creditCardDao.insert(
            card.copy(
                availableLimit = if (card.limitAmount > 0) {
                    card.limitAmount - card.currentInvoice -
                        card.futureInstallmentsTotal
                } else {
                    card.availableLimit
                }
            )
        )
    }
    suspend fun updateCard(card: CreditCardEntity) {
        // Mantém o limite livre coerente com a situação informada.
        creditCardDao.update(
            card.copy(
                availableLimit = if (card.limitAmount > 0) {
                    card.limitAmount - card.currentInvoice -
                        card.futureInstallmentsTotal
                } else {
                    card.availableLimit
                }
            )
        )
    }
    suspend fun deleteCard(card: CreditCardEntity) = creditCardDao.delete(card)

    /**
     * Registra pagamento da fatura como TRANSFERÊNCIA: baixa a
     * fatura, libera limite e sai do dinheiro em conta — mas NÃO é
     * gasto novo (as compras já contaram quando aconteceram).
     * Parcelas futuras viram fatura dos próximos meses: ao quitar,
     * uma parcela média sai do comprometido futuro.
     */
    suspend fun payCardInvoice(card: CreditCardEntity, amount: Double) {
        require(amount.isFinite() && amount > 0) { "Valor inválido" }
        database.withTransaction {
            val current = creditCardDao.getAll().first()
                .firstOrNull { it.id == card.id } ?: return@withTransaction
            val paidFull = amount >= current.currentInvoice &&
                current.currentInvoice > 0
            val installment = if (paidFull &&
                current.futureInstallmentsCount > 0
            ) {
                current.futureInstallmentsTotal /
                    current.futureInstallmentsCount
            } else {
                0.0
            }
            insertTransaction(
                TransactionEntity(
                    type = Ledger.TYPE_TRANSFER,
                    amount = amount,
                    description = "Pagamento da fatura ${current.name}",
                    category = Ledger.INVOICE_PAYMENT_CATEGORY,
                    date = System.currentTimeMillis(),
                    accountOrCard = current.name,
                    reviewed = true,
                    notes = "Pagamento de fatura (não é gasto novo)" +
                        if (installment > 0) {
                            ";futureInstallment=$installment"
                        } else {
                            ""
                        }
                )
            )
        }
    }

    /**
     * Importa as movimentações novas da prévia do extrato, numa
     * transação só. Duplicados já foram marcados na prévia e não
     * entram. Pagamento de fatura importado vira transferência e
     * baixa a fatura do cartão (único, ou pelo nome na descrição).
     * Retorna quantas entraram.
     */
    suspend fun importStatement(
        preview: StatementImport.Preview,
        includeDuplicates: Boolean = false
    ): Int {
        val fresh = if (includeDuplicates) {
            preview.items
        } else {
            preview.items.filter { !it.duplicate }
        }
        if (fresh.isEmpty()) return 0
        return database.withTransaction {
            // Revalida na confirmação: notificação que chegou com a
            // prévia aberta não entra duplicada.
            val existingNow = transactionDao.getAll().first().toMutableList()
            val cards = creditCardDao.getAll().first()
            var inserted = 0
            for (previewItem in fresh) {
                val item = previewItem.item
                if (!includeDuplicates &&
                    existingNow.any {
                        StatementImport.isDuplicate(item, it)
                    }
                ) {
                    continue
                }
                val cardName = if (item.type == Ledger.TYPE_TRANSFER) {
                    cards.firstOrNull { card ->
                        FinanceInsights.normalizeText(item.description)
                            .contains(
                                FinanceInsights.normalizeText(card.name)
                            )
                    }?.name ?: cards.singleOrNull()?.name
                } else {
                    null
                }
                val tx = item.toTransaction(cardName)
                insertTransaction(tx)
                existingNow += tx
                inserted++
            }
            inserted
        }
    }

    // Goals
    fun getAllGoals(): Flow<List<GoalEntity>> = goalDao.getAll()
    suspend fun insertGoal(goal: GoalEntity): Long {
        require(goal.targetAmount.isFinite() && goal.targetAmount > 0) {
            "Valor de meta inválido"
        }
        return goalDao.insert(goal)
    }
    suspend fun updateGoal(goal: GoalEntity) = goalDao.update(goal)
    suspend fun deleteGoal(goal: GoalEntity) = goalDao.delete(goal)

    // Categories
    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAll()
    fun getCategoriesByType(type: String) = categoryDao.getByType(type)
    suspend fun insertCategory(cat: CategoryEntity) = categoryDao.insert(cat)

    // Orçamentos por categoria
    fun getAllBudgets(): Flow<List<CategoryBudgetEntity>> = categoryBudgetDao.getAll()
    suspend fun upsertBudget(budget: CategoryBudgetEntity) {
        require(budget.monthlyLimit.isFinite() && budget.monthlyLimit >= 0) {
            "Orçamento inválido"
        }
        categoryBudgetDao.insert(budget)
    }
    suspend fun deleteBudget(budget: CategoryBudgetEntity) = categoryBudgetDao.delete(budget)

    // Desafios de economia
    fun getAllChallenges(): Flow<List<ChallengeEntity>> = challengeDao.getAll()
    suspend fun insertChallenge(challenge: ChallengeEntity): Long {
        require(challenge.days >= 1) { "Desafio precisa de pelo menos 1 dia" }
        return challengeDao.insert(challenge)
    }
    suspend fun deleteChallenge(challenge: ChallengeEntity) = challengeDao.delete(challenge)

    // Contas recorrentes (calendário de vencimentos)
    fun getAllBills(): Flow<List<BillEntity>> = billDao.getAll()
    suspend fun insertBill(bill: BillEntity): Long {
        require(bill.amount.isFinite() && bill.amount >= 0) { "Valor inválido" }
        require(bill.dueDay in 1..31) { "Dia de vencimento inválido" }
        return billDao.insert(bill)
    }
    suspend fun updateBill(bill: BillEntity) = billDao.update(bill)

    /**
     * Lança a conta recorrente do mês e marca como lançada, numa
     * transação só (crash entre insert e marcação relançaria a conta).
     * A data do lançamento é o dia de vencimento deste mês.
     */
    suspend fun launchBillForMonth(bill: BillEntity, monthKey: String): Boolean {
        return database.withTransaction {
            val current = billDao.getAll().first().firstOrNull { it.id == bill.id }
                ?: return@withTransaction false
            if (current.lastLaunchedMonth == monthKey) return@withTransaction false
            val now = System.currentTimeMillis()
            val dueCal = java.util.Calendar.getInstance().apply {
                timeInMillis = FinanceInsights.startOfDay(now)
                set(
                    java.util.Calendar.DAY_OF_MONTH,
                    minOf(
                        current.dueDay.coerceIn(1, 31),
                        FinanceInsights.daysInMonth(now)
                    )
                )
            }
            insertTransaction(
                TransactionEntity(
                    type = if (current.kind == "INCOME") "INCOME" else "EXPENSE",
                    amount = current.amount,
                    description = current.name,
                    category = current.category,
                    date = dueCal.timeInMillis,
                    reviewed = false,
                    notes = "Lançamento automático de conta recorrente"
                )
            )
            billDao.update(current.copy(lastLaunchedMonth = monthKey))
            true
        }
    }
    suspend fun deleteBill(bill: BillEntity) = billDao.delete(bill)

    /**
     * Marca uma renda esperada como recebida neste mês, com um toque:
     * lança a receita (confirmada) e marca a recorrente, sem duplicar
     * se já estava marcada. No mês seguinte ela volta a "a receber".
     */
    suspend fun markIncomeReceived(bill: BillEntity, monthKey: String): Boolean {
        return database.withTransaction {
            val current = billDao.getAll().first().firstOrNull { it.id == bill.id }
                ?: return@withTransaction false
            if (current.kind != "INCOME" ||
                current.lastLaunchedMonth == monthKey
            ) {
                return@withTransaction false
            }
            insertTransaction(
                TransactionEntity(
                    type = "INCOME",
                    amount = current.amount,
                    description = current.name,
                    category = current.category,
                    date = System.currentTimeMillis(),
                    reviewed = true,
                    notes = "Renda recebida (marcada com um toque)"
                )
            )
            billDao.update(current.copy(lastLaunchedMonth = monthKey))
            true
        }
    }

    /**
     * Salva a planilha inicial alimentando o resto do app, sem duplicar
     * em edições repetidas:
     * - receitas/despesas viram contas recorrentes automáticas
     *   (fromSpreadsheet), atualizadas por nome; linhas removidas
     *   apagam só a recorrente que veio da planilha;
     * - despesas também viram orçamento mensal por categoria (soma);
     * - cartões e dívidas são criados/atualizados por nome.
     * Nada do que o usuário já tinha fora da planilha é apagado.
     */
    suspend fun syncSpreadsheet(data: SpreadsheetData) {
        database.withTransaction {
            val existingBills = billDao.getAll().first()
            val sheetBills = existingBills.filter { it.fromSpreadsheet }
            val rows = data.validIncomes().map { it to "INCOME" } +
                data.validExpenses().map { it to "EXPENSE" }
            val keptIds = mutableSetOf<Long>()
            for ((row, kind) in rows) {
                val match = sheetBills.firstOrNull {
                    it.kind == kind &&
                        FinanceInsights.normalizeText(it.name) ==
                        FinanceInsights.normalizeText(row.name)
                } ?: existingBills.firstOrNull {
                    !it.fromSpreadsheet && it.kind == kind &&
                        FinanceInsights.normalizeText(it.name) ==
                        FinanceInsights.normalizeText(row.name)
                }
                val bill = (match ?: BillEntity(
                    name = row.name.trim(),
                    amount = row.amount,
                    dueDay = row.day.coerceIn(1, 31)
                )).copy(
                    name = row.name.trim(),
                    amount = row.amount,
                    dueDay = row.day.coerceIn(1, 31),
                    category = row.category,
                    autoLaunch = true,
                    kind = kind,
                    fromSpreadsheet = true
                )
                if (match == null) {
                    keptIds.add(billDao.insert(bill))
                } else {
                    billDao.update(bill)
                    keptIds.add(match.id)
                }
            }
            sheetBills.filter { it.id !in keptIds }
                .forEach { billDao.delete(it) }

            // Orçamentos por categoria a partir das despesas da planilha.
            data.validExpenses()
                .groupBy { it.category }
                .forEach { (category, categoryRows) ->
                    categoryBudgetDao.insert(
                        CategoryBudgetEntity(
                            category = category,
                            monthlyLimit = categoryRows.sumOf { it.amount }
                        )
                    )
                }

            // Cartões: valor da linha = fatura atual conhecida.
            val existingCards = creditCardDao.getAll().first()
            for (row in data.validCards()) {
                val match = existingCards.firstOrNull {
                    FinanceInsights.normalizeText(it.name) ==
                        FinanceInsights.normalizeText(row.name)
                }
                if (match == null) {
                    creditCardDao.insert(
                        CreditCardEntity(
                            name = row.name.trim(),
                            lastFourDigits = "",
                            limitAmount = 0.0,
                            currentInvoice = row.amount,
                            availableLimit = 0.0,
                            closingDay = (row.day - 7).let {
                                if (it < 1) it + 28 else it
                            }.coerceIn(1, 31),
                            dueDay = row.day.coerceIn(1, 31)
                        )
                    )
                } else {
                    creditCardDao.update(
                        match.copy(
                            currentInvoice = row.amount,
                            dueDay = row.day.coerceIn(1, 31),
                            availableLimit = if (match.limitAmount > 0) {
                                match.limitAmount - row.amount -
                                    match.futureInstallmentsTotal
                            } else {
                                match.availableLimit
                            }
                        )
                    )
                }
            }

            // Dívidas: valor da linha = saldo devedor atual.
            val existingDebts = debtDao.getAll().first()
            for (row in data.validDebts()) {
                val match = existingDebts.firstOrNull {
                    FinanceInsights.normalizeText(it.name) ==
                        FinanceInsights.normalizeText(row.name)
                }
                if (match == null) {
                    debtDao.insert(
                        DebtEntity(
                            name = row.name.trim(),
                            totalAmount = row.amount,
                            remainingAmount = row.amount,
                            dueDay = row.day.coerceIn(1, 31)
                        )
                    )
                } else {
                    debtDao.update(
                        match.copy(
                            remainingAmount = row.amount,
                            dueDay = row.day.coerceIn(1, 31)
                        )
                    )
                }
            }
        }
    }

    /**
     * Aplica o resultado da entrevista inicial no app inteiro, sem
     * duplicar em repetições:
     * - respostas viram planilha (recorrentes automáticos, orçamentos,
     *   cartão e dívida) pelo mesmo sync da planilha;
     * - orçamentos sugeridos (com teto de delivery/hábitos quando a
     *   pessoa aceitou reduzir) substituem os da planilha nas mesmas
     *   categorias;
     * - meta é criada/atualizada pelo nome, com o valor já guardado
     *   e o prazo escolhido; reserva vira meta própria se houver
     *   valor guardado e ainda faltar para 3 meses do essencial.
     * Nada fora da entrevista é apagado.
     */
    suspend fun syncInterview(
        answers: InterviewAnswers,
        applyBudgets: Boolean,
        applyGoal: Boolean
    ) {
        syncSpreadsheet(InterviewLogic.toSpreadsheet(answers))
        // Fontes que já caíram neste mês: só marca como recebidas,
        // sem lançar (o dinheiro já está no saldo inicial informado,
        // lançar de novo contaria duas vezes).
        if (answers.receivedThisMonth.isNotEmpty()) {
            val monthKey = com.atlasfinance.app.util.Automation
                .monthKey(System.currentTimeMillis())
            database.withTransaction {
                val received = answers.receivedThisMonth.map {
                    FinanceInsights.normalizeText(it)
                }.toSet()
                billDao.getAll().first()
                    .filter {
                        it.kind == "INCOME" &&
                            FinanceInsights.normalizeText(it.name) in received
                    }
                    .forEach {
                        billDao.update(it.copy(lastLaunchedMonth = monthKey))
                    }
            }
        }
        // Situação real do cartão informada na entrevista (limite,
        // já gasto, parcelas futuras, fechamento) por cima do sync
        // genérico da planilha.
        if (answers.hasCard) {
            database.withTransaction {
                val existing = creditCardDao.getAll().first().firstOrNull {
                    FinanceInsights.normalizeText(it.name) ==
                        FinanceInsights.normalizeText("Cartão de crédito")
                } ?: creditCardDao.getAll().first().singleOrNull()
                val card = (existing ?: CreditCardEntity(
                    name = "Cartão de crédito",
                    lastFourDigits = "",
                    limitAmount = answers.cardLimit,
                    availableLimit = 0.0,
                    closingDay = answers.cardClosingDay.coerceIn(1, 31),
                    dueDay = answers.cardDueDay.coerceIn(1, 31)
                )).copy(
                    limitAmount = if (answers.cardLimit > 0) {
                        answers.cardLimit
                    } else {
                        existing?.limitAmount ?: 0.0
                    },
                    currentInvoice = answers.cardInvoice.coerceAtLeast(0.0),
                    futureInstallmentsTotal =
                        answers.cardFutureInstallmentsTotal.coerceAtLeast(0.0),
                    futureInstallmentsCount =
                        answers.cardFutureInstallmentsCount.coerceAtLeast(0),
                    closingDay = answers.cardClosingDay.coerceIn(1, 31),
                    dueDay = answers.cardDueDay.coerceIn(1, 31)
                )
                val withAvailable = card.copy(
                    availableLimit = if (card.limitAmount > 0) {
                        card.limitAmount - card.currentInvoice -
                            card.futureInstallmentsTotal
                    } else {
                        card.availableLimit
                    }
                )
                if (existing == null) {
                    creditCardDao.insert(withAvailable)
                } else {
                    creditCardDao.update(withAvailable)
                }
            }
        }
        database.withTransaction {
            if (applyBudgets) {
                InterviewLogic.suggestedBudgets(answers).forEach { (category, limit) ->
                    categoryBudgetDao.insert(
                        CategoryBudgetEntity(category = category, monthlyLimit = limit)
                    )
                }
            }
            if (applyGoal && answers.hasGoal && answers.goalTarget > 0) {
                val title = answers.goalName.ifBlank { "Minha meta" }
                val existing = goalDao.getAll().first().firstOrNull {
                    FinanceInsights.normalizeText(it.title) ==
                        FinanceInsights.normalizeText(title)
                }
                val goal = (existing ?: GoalEntity(
                    title = title, targetAmount = answers.goalTarget
                )).copy(
                    title = title,
                    targetAmount = answers.goalTarget,
                    currentAmount = answers.goalSaved.coerceIn(0.0, answers.goalTarget),
                    deadline = InterviewLogic.goalDeadlineMillis(
                        answers, System.currentTimeMillis()
                    ),
                    isCompleted = answers.goalSaved >= answers.goalTarget,
                    notes = "Criada na entrevista inicial"
                )
                if (existing == null) goalDao.insert(goal) else goalDao.update(goal)
            }
            val emergencyTarget = InterviewLogic.emergencyTarget(answers)
            if (applyGoal && emergencyTarget > 0 &&
                answers.emergencySaved < emergencyTarget
            ) {
                val title = "Reserva de emergência"
                val existing = goalDao.getAll().first().firstOrNull {
                    FinanceInsights.normalizeText(it.title) ==
                        FinanceInsights.normalizeText(title)
                }
                val goal = (existing ?: GoalEntity(
                    title = title, targetAmount = emergencyTarget
                )).copy(
                    targetAmount = emergencyTarget,
                    currentAmount = answers.emergencySaved
                        .coerceIn(0.0, emergencyTarget),
                    isCompleted = false,
                    notes = "3 meses do essencial (entrevista inicial)"
                )
                if (existing == null) goalDao.insert(goal) else goalDao.update(goal)
            }
        }
    }

    // Backup: fotografia completa dos dados financeiros (sem chave de IA).
    suspend fun exportSnapshot(): BackupSnapshot =
        database.withTransaction { exportSnapshotInternal() }

    private suspend fun exportSnapshotInternal(): BackupSnapshot = BackupSnapshot(
        version = 3,
        exportedAt = System.currentTimeMillis(),
        transactions = transactionDao.getAll().first(),
        debts = debtDao.getAll().first(),
        cards = creditCardDao.getAll().first(),
        goals = goalDao.getAll().first(),
        categories = categoryDao.getAll().first(),
        budgets = categoryBudgetDao.getAll().first(),
        challenges = challengeDao.getAll().first(),
        bills = billDao.getAll().first()
    )

    /**
     * Importa substituindo os dados atuais (o usuário confirma antes).
     * Valida o essencial ANTES de apagar qualquer coisa e faz tudo
     * numa transação: backup inválido não destrói os dados atuais.
     */
    suspend fun importSnapshot(rawSnapshot: BackupSnapshot) {
        require(rawSnapshot.version in 1..3) { "Versão de backup não suportada" }
        // Backup vazio não pode apagar tudo.
        val totalItems = rawSnapshot.transactions.size + rawSnapshot.debts.size +
            rawSnapshot.cards.size + rawSnapshot.goals.size +
            rawSnapshot.categories.size + rawSnapshot.budgets.size +
            rawSnapshot.challenges.size + rawSnapshot.bills.size
        require(totalItems > 0) { "Backup vazio: nada para importar" }

        // Gson ignora defaults do Kotlin: backup antigo vem com campos
        // novos zerados/nulos. Normaliza antes de validar/gravar.
        val snapshot = rawSnapshot.copy(
            transactions = rawSnapshot.transactions.map { tx ->
                tx.copy(
                    description = (tx.description as String?) ?: "",
                    category = (tx.category as String?) ?: "Outros",
                    reviewed = if (rawSnapshot.version < 3) true else tx.reviewed
                )
            },
            bills = rawSnapshot.bills.map { bill ->
                bill.copy(
                    name = (bill.name as String?) ?: "Conta",
                    category = (bill.category as String?) ?: "Outros",
                    kind = (bill.kind as String?)?.takeIf {
                        it == "INCOME" || it == "EXPENSE"
                    } ?: "EXPENSE",
                    dueDay = bill.dueDay.coerceIn(1, 31)
                )
            },
            categories = rawSnapshot.categories.map { cat ->
                cat.copy(
                    name = (cat.name as String?) ?: "Outros",
                    type = (cat.type as String?)?.takeIf {
                        it == "INCOME" || it == "EXPENSE"
                    } ?: "EXPENSE",
                    icon = (cat.icon as String?) ?: "category",
                    colorHex = (cat.colorHex as String?) ?: "#00E676"
                )
            }
        )

        fun requireUniqueIds(ids: List<Long>, label: String) {
            val nonZero = ids.filter { it != 0L }
            require(nonZero.size == nonZero.toSet().size) {
                "Backup com $label duplicados"
            }
        }
        requireUniqueIds(snapshot.transactions.map { it.id }, "movimentações")
        requireUniqueIds(snapshot.debts.map { it.id }, "dívidas")
        requireUniqueIds(snapshot.cards.map { it.id }, "cartões")
        requireUniqueIds(snapshot.goals.map { it.id }, "metas")
        requireUniqueIds(snapshot.challenges.map { it.id }, "desafios")
        requireUniqueIds(snapshot.bills.map { it.id }, "contas")

        snapshot.transactions.forEach { requireValidTransaction(it) }
        snapshot.debts.forEach { debt ->
            require(debt.totalAmount.isFinite() && debt.remainingAmount.isFinite()) {
                "Dívida inválida no backup"
            }
            require(debt.dueDay == null || debt.dueDay in 1..31) {
                "Dia de dívida inválido no backup"
            }
        }
        snapshot.cards.forEach { card ->
            require(
                card.limitAmount.isFinite() && card.currentInvoice.isFinite() &&
                    card.availableLimit.isFinite()
            ) { "Cartão inválido no backup" }
            require(card.closingDay in 1..31 && card.dueDay in 1..31) {
                "Dia de cartão inválido no backup"
            }
        }
        snapshot.goals.forEach { goal ->
            require(goal.targetAmount.isFinite() && goal.currentAmount.isFinite()) {
                "Meta inválida no backup"
            }
        }
        snapshot.bills.forEach { bill ->
            require(bill.amount.isFinite() && bill.amount >= 0) {
                "Conta inválida no backup"
            }
        }
        snapshot.budgets.forEach { budget ->
            require(budget.monthlyLimit.isFinite() && budget.monthlyLimit >= 0) {
                "Orçamento inválido no backup"
            }
        }
        snapshot.challenges.forEach { challenge ->
            require(challenge.days >= 1) { "Desafio inválido no backup" }
        }
        database.withTransaction { importSnapshotInternal(snapshot) }
    }

    private suspend fun importSnapshotInternal(snapshot: BackupSnapshot) {
        transactionDao.deleteAll()
        debtDao.deleteAll()
        creditCardDao.deleteAll()
        goalDao.deleteAll()
        categoryDao.deleteAll()
        categoryBudgetDao.deleteAll()
        challengeDao.deleteAll()
        billDao.deleteAll()
        categoryDao.insertAll(snapshot.categories)
        transactionDao.insertAll(snapshot.transactions)
        debtDao.insertAll(snapshot.debts)
        creditCardDao.insertAll(snapshot.cards)
        goalDao.insertAll(snapshot.goals)
        snapshot.budgets.forEach { categoryBudgetDao.insert(it) }
        snapshot.challenges.forEach { challengeDao.insert(it) }
        snapshot.bills.forEach { billDao.insert(it) }
    }
}

/** Formato do arquivo de backup JSON do Atlas. */
data class BackupSnapshot(
    val version: Int = 3,
    val exportedAt: Long = 0,
    val transactions: List<TransactionEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val cards: List<CreditCardEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val budgets: List<CategoryBudgetEntity> = emptyList(),
    val challenges: List<ChallengeEntity> = emptyList(),
    val bills: List<BillEntity> = emptyList()
)
