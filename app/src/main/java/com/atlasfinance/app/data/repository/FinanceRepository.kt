package com.atlasfinance.app.data.repository

import com.atlasfinance.app.data.local.dao.*
import com.atlasfinance.app.data.local.entity.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FinanceRepository(
    private val transactionDao: TransactionDao,
    private val debtDao: DebtDao,
    private val creditCardDao: CreditCardDao,
    private val goalDao: GoalDao,
    private val categoryDao: CategoryDao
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
}
