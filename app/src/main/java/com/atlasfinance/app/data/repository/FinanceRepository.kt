package com.atlasfinance.app.data.repository

import com.atlasfinance.app.data.local.dao.*
import com.atlasfinance.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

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
    suspend fun insertTransaction(tx: TransactionEntity) = transactionDao.insert(tx)
    suspend fun updateTransaction(tx: TransactionEntity) = transactionDao.update(tx)
    suspend fun deleteTransaction(tx: TransactionEntity) = transactionDao.delete(tx)

    suspend fun hasRecentNotificationDuplicate(
        type: String,
        amount: Double,
        description: String,
        sinceMillis: Long
    ): Boolean = transactionDao.countRecentNotificationDuplicate(
        type, amount, description, sinceMillis
    ) > 0

    fun getTotalIncome(): Flow<Double> = transactionDao.getTotalIncome().map { it ?: 0.0 }
    fun getTotalExpense(): Flow<Double> = transactionDao.getTotalExpense().map { it ?: 0.0 }

    fun getBalance(): Flow<Double> = combine(
        getTotalIncome(),
        getTotalExpense()
    ) { income, expense -> income - expense }

    // Debts
    fun getAllDebts(): Flow<List<DebtEntity>> = debtDao.getAll()
    suspend fun insertDebt(debt: DebtEntity) = debtDao.insert(debt)
    suspend fun updateDebt(debt: DebtEntity) = debtDao.update(debt)
    suspend fun deleteDebt(debt: DebtEntity) = debtDao.delete(debt)

    // Cards
    fun getAllCards(): Flow<List<CreditCardEntity>> = creditCardDao.getAll()
    suspend fun insertCard(card: CreditCardEntity) = creditCardDao.insert(card)
    suspend fun updateCard(card: CreditCardEntity) = creditCardDao.update(card)
    suspend fun deleteCard(card: CreditCardEntity) = creditCardDao.delete(card)

    // Goals
    fun getAllGoals(): Flow<List<GoalEntity>> = goalDao.getAll()
    suspend fun insertGoal(goal: GoalEntity) = goalDao.insert(goal)
    suspend fun updateGoal(goal: GoalEntity) = goalDao.update(goal)
    suspend fun deleteGoal(goal: GoalEntity) = goalDao.delete(goal)

    // Categories
    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAll()
    fun getCategoriesByType(type: String) = categoryDao.getByType(type)
    suspend fun insertCategory(cat: CategoryEntity) = categoryDao.insert(cat)

    // Orçamentos por categoria
    fun getAllBudgets(): Flow<List<CategoryBudgetEntity>> = categoryBudgetDao.getAll()
    suspend fun upsertBudget(budget: CategoryBudgetEntity) = categoryBudgetDao.insert(budget)
    suspend fun deleteBudget(budget: CategoryBudgetEntity) = categoryBudgetDao.delete(budget)

    // Desafios de economia
    fun getAllChallenges(): Flow<List<ChallengeEntity>> = challengeDao.getAll()
    suspend fun insertChallenge(challenge: ChallengeEntity) = challengeDao.insert(challenge)
    suspend fun deleteChallenge(challenge: ChallengeEntity) = challengeDao.delete(challenge)

    // Contas recorrentes (calendário de vencimentos)
    fun getAllBills(): Flow<List<BillEntity>> = billDao.getAll()
    suspend fun insertBill(bill: BillEntity) = billDao.insert(bill)
    suspend fun deleteBill(bill: BillEntity) = billDao.delete(bill)

    // Backup: fotografia completa dos dados financeiros (sem chave de IA).
    suspend fun exportSnapshot(): BackupSnapshot = BackupSnapshot(
        version = 2,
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
    suspend fun importSnapshot(snapshot: BackupSnapshot) {
        require(snapshot.version in 1..2) { "Versão de backup não suportada" }
        snapshot.transactions.forEach { tx ->
            require(tx.type == "INCOME" || tx.type == "EXPENSE") { "Movimentação inválida" }
            require(tx.amount.isFinite()) { "Valor inválido no backup" }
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
    val version: Int = 2,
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
