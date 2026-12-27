package com.example.app.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.app.data.PasswordHasher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DatabaseHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "campus_assistant.db"
        const val DATABASE_VERSION = 2

        // Round 1 target schema table names (6 tables)
        const val TABLE_USERS = "Users"
        const val TABLE_EXPENSES = "Expenses"
        const val TABLE_DEALS = "Deals"
        const val TABLE_USAGE_SESSIONS = "UsageSessions"
        const val TABLE_PAGE_DWELL_LOGS = "PageDwellLogs"
        const val TABLE_FEEDBACKS = "Feedbacks"

        @Volatile
        private var instance: DatabaseHelper? = null

        fun getInstance(context: Context): DatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: DatabaseHelper(context.applicationContext).also { instance = it }
            }
        }

        fun nowIso(): String =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).format(Date())

        fun todayDate(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_USERS (
                user_id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT UNIQUE NOT NULL,
                password_hash TEXT NOT NULL,
                email TEXT UNIQUE,
                role_dept TEXT NOT NULL DEFAULT '大學部',
                monthly_budget REAL NOT NULL DEFAULT 0,
                created_at TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_DEALS (
                deal_id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                merchant_name TEXT NOT NULL DEFAULT '',
                original_price REAL NOT NULL,
                discount_price REAL NOT NULL,
                category TEXT NOT NULL,
                location TEXT NOT NULL,
                source TEXT NOT NULL,
                valid_until TEXT,
                is_saved INTEGER NOT NULL DEFAULT 0,
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_EXPENSES (
                expense_id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER NOT NULL,
                deal_id INTEGER,
                title TEXT NOT NULL,
                amount REAL NOT NULL CHECK(amount > 0),
                category TEXT NOT NULL,
                payment_method TEXT NOT NULL DEFAULT '現金',
                expense_date TEXT NOT NULL,
                note TEXT DEFAULT '',
                created_at TEXT NOT NULL,
                FOREIGN KEY(user_id) REFERENCES $TABLE_USERS(user_id) ON DELETE CASCADE,
                FOREIGN KEY(deal_id) REFERENCES $TABLE_DEALS(deal_id) ON DELETE SET NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_USAGE_SESSIONS (
                session_id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER,
                start_wall_time_ms INTEGER NOT NULL,
                start_elapsed_ms INTEGER NOT NULL,
                end_wall_time_ms INTEGER,
                end_elapsed_ms INTEGER,
                total_duration_sec INTEGER NOT NULL DEFAULT 0,
                app_version TEXT NOT NULL DEFAULT '1.0',
                is_closed INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(user_id) REFERENCES $TABLE_USERS(user_id) ON DELETE SET NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_PAGE_DWELL_LOGS (
                dwell_id INTEGER PRIMARY KEY AUTOINCREMENT,
                session_id INTEGER NOT NULL,
                page_name TEXT NOT NULL,
                enter_wall_time_ms INTEGER NOT NULL,
                enter_elapsed_ms INTEGER NOT NULL,
                exit_wall_time_ms INTEGER,
                exit_elapsed_ms INTEGER,
                duration_sec INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(session_id) REFERENCES $TABLE_USAGE_SESSIONS(session_id) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_FEEDBACKS (
                feedback_id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER,
                username_snapshot TEXT NOT NULL,
                category TEXT NOT NULL,
                rating INTEGER NOT NULL CHECK(rating BETWEEN 1 AND 5),
                message TEXT NOT NULL,
                created_at TEXT NOT NULL,
                FOREIGN KEY(user_id) REFERENCES $TABLE_USERS(user_id) ON DELETE SET NULL
            )
            """.trimIndent()
        )

        // Indexes for frequent queries
        db.execSQL("CREATE INDEX idx_expenses_user_date ON $TABLE_EXPENSES(user_id, expense_date)")
        db.execSQL("CREATE INDEX idx_expenses_category ON $TABLE_EXPENSES(category)")
        db.execSQL("CREATE INDEX idx_deals_location_category ON $TABLE_DEALS(location, category)")
        db.execSQL("CREATE INDEX idx_dwell_session_page ON $TABLE_PAGE_DWELL_LOGS(session_id, page_name)")

        seedInitialData(db)
    }

    private fun seedInitialData(db: SQLiteDatabase) {
        val now = nowIso()
        val today = todayDate()

        val defaultUserId = db.insert(
            TABLE_USERS,
            null,
            ContentValues().apply {
                put("username", "student")
                put("password_hash", PasswordHasher.hash("1234"))
                put("email", "student@campus.edu.tw")
                put("role_dept", "大學部")
                put("monthly_budget", 8000.0)
                put("created_at", now)
            }
        )

        val deal1Id = db.insert(
            TABLE_DEALS,
            null,
            ContentValues().apply {
                put("title", "學餐巨無霸雞排飯")
                put("merchant_name", "第一餐廳 佳味便當")
                put("original_price", 120.0)
                put("discount_price", 90.0)
                put("category", "餐飲")
                put("location", "第一餐廳")
                put("source", "校園特約快取")
                put("is_saved", 1)
                put("updated_at", now)
            }
        )

        if (defaultUserId != -1L) {
            db.insert(
                TABLE_EXPENSES,
                null,
                ContentValues().apply {
                    put("user_id", defaultUserId)
                    put("deal_id", if (deal1Id != -1L) deal1Id else null)
                    put("title", "學生活動中心午餐")
                    put("amount", 90.0)
                    put("category", "餐飲")
                    put("payment_method", "悠遊卡")
                    put("expense_date", today)
                    put("note", "套用學生優惠雞排飯")
                    put("created_at", now)
                }
            )
            db.insert(
                TABLE_EXPENSES,
                null,
                ContentValues().apply {
                    put("user_id", defaultUserId)
                    putNull("deal_id")
                    put("title", "計算機概論課本影印")
                    put("amount", 220.0)
                    put("category", "教科書")
                    put("payment_method", "現金")
                    put("expense_date", today)
                    put("note", "校門口影印店")
                    put("created_at", now)
                }
            )
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Drop legacy v1 tables and v2 tables before rebuilding schema cleanly
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PAGE_DWELL_LOGS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USAGE_SESSIONS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_FEEDBACKS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_EXPENSES")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_DEALS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USERS")
        // Legacy v1 names
        db.execSQL("DROP TABLE IF EXISTS page_usage")
        db.execSQL("DROP TABLE IF EXISTS discounts")
        db.execSQL("DROP TABLE IF EXISTS feedback")
        db.execSQL("DROP TABLE IF EXISTS expenses")
        db.execSQL("DROP TABLE IF EXISTS users")
        onCreate(db)
    }

    fun getDefaultSeedUserId(): Long? {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT user_id FROM $TABLE_USERS ORDER BY user_id ASC LIMIT 1",
            null
        )
        return cursor.use {
            if (it.moveToFirst()) it.getLong(0) else null
        }
    }
}
