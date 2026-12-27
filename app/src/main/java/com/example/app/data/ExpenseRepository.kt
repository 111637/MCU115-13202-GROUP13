package com.example.app.data

import android.content.ContentValues
import android.content.Context
import com.example.app.database.DatabaseHelper
import com.example.app.model.DiscountItem
import com.example.app.model.Expense
import com.example.app.provider.CampusDataContentProvider

class ExpenseRepository(
    context: Context,
    private val dbHelper: DatabaseHelper
) {
    private val appContext = context.applicationContext

    fun getExpenses(userId: Long?): List<Expense> {
        val db = dbHelper.readableDatabase
        val cursor = if (userId != null) {
            db.rawQuery(
                """
                SELECT expense_id, user_id, deal_id, title, amount, category,
                       payment_method, expense_date, note, created_at
                FROM ${DatabaseHelper.TABLE_EXPENSES}
                WHERE user_id = ?
                ORDER BY expense_id DESC
                """.trimIndent(),
                arrayOf(userId.toString())
            )
        } else {
            db.rawQuery(
                """
                SELECT expense_id, user_id, deal_id, title, amount, category,
                       payment_method, expense_date, note, created_at
                FROM ${DatabaseHelper.TABLE_EXPENSES}
                ORDER BY expense_id DESC
                """.trimIndent(),
                null
            )
        }

        val list = mutableListOf<Expense>()
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    Expense(
                        id = it.getLong(0),
                        userId = it.getLong(1),
                        dealId = if (it.isNull(2)) null else it.getLong(2),
                        title = it.getString(3),
                        amount = it.getDouble(4),
                        category = it.getString(5),
                        paymentMethod = it.getString(6) ?: "現金",
                        date = it.getString(7),
                        note = it.getString(8) ?: "",
                        createdAt = it.getString(9) ?: ""
                    )
                )
            }
        }
        return list
    }

    fun addExpense(expense: Expense): Long {
        val resolvedUserId = expense.userId.takeIf { it > 0L }
            ?: dbHelper.getDefaultSeedUserId()
            ?: return -1L

        val db = dbHelper.writableDatabase
        val id = db.insert(
            DatabaseHelper.TABLE_EXPENSES,
            null,
            ContentValues().apply {
                put("user_id", resolvedUserId)
                if (expense.dealId != null) put("deal_id", expense.dealId) else putNull("deal_id")
                put("title", expense.title)
                put("amount", expense.amount)
                put("category", expense.category)
                put("payment_method", expense.paymentMethod)
                put("expense_date", expense.date.ifBlank { DatabaseHelper.todayDate() })
                put("note", expense.note)
                put("created_at", expense.createdAt.ifBlank { DatabaseHelper.nowIso() })
            }
        )
        if (id != -1L) {
            appContext.contentResolver.notifyChange(CampusDataContentProvider.EXPENSES_URI, null)
        }
        return id
    }

    fun addExpenseFromDeal(userId: Long?, deal: DiscountItem): Long {
        val resolvedUserId = userId ?: dbHelper.getDefaultSeedUserId() ?: return -1L
        return addExpense(
            Expense(
                userId = resolvedUserId,
                dealId = deal.id.takeIf { it > 0L },
                title = deal.title,
                amount = deal.discountPrice,
                category = deal.category,
                paymentMethod = "現金",
                date = DatabaseHelper.todayDate(),
                note = "套用優惠：${deal.location}（省 $${deal.savedAmount.toInt()}）"
            )
        )
    }

    fun deleteExpense(expenseId: Long): Boolean {
        val rows = dbHelper.writableDatabase.delete(
            DatabaseHelper.TABLE_EXPENSES,
            "expense_id = ?",
            arrayOf(expenseId.toString())
        )
        if (rows > 0) {
            appContext.contentResolver.notifyChange(CampusDataContentProvider.EXPENSES_URI, null)
        }
        return rows > 0
    }

    fun getCategoryTotals(userId: Long?): Map<String, Double> {
        val db = dbHelper.readableDatabase
        val cursor = if (userId != null) {
            db.rawQuery(
                "SELECT category, SUM(amount) FROM ${DatabaseHelper.TABLE_EXPENSES} WHERE user_id = ? GROUP BY category ORDER BY SUM(amount) DESC",
                arrayOf(userId.toString())
            )
        } else {
            db.rawQuery(
                "SELECT category, SUM(amount) FROM ${DatabaseHelper.TABLE_EXPENSES} GROUP BY category ORDER BY SUM(amount) DESC",
                null
            )
        }
        val map = linkedMapOf<String, Double>()
        cursor.use {
            while (it.moveToNext()) {
                map[it.getString(0)] = it.getDouble(1)
            }
        }
        return map
    }
}
