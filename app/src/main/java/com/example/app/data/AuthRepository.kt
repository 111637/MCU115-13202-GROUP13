package com.example.app.data

import android.content.ContentValues
import android.database.sqlite.SQLiteConstraintException
import com.example.app.database.DatabaseHelper
import com.example.app.model.AuthResult
import com.example.app.model.User

class AuthRepository(
    private val dbHelper: DatabaseHelper,
    private val sessionManager: SessionManager
) {
    /**
     * Validates persisted local session against SQLite Users table on startup.
     * Clears stale session if the user record no longer exists.
     */
    fun restoreSession(): User? {
        val stored = sessionManager.currentUser ?: return null
        val dbUser = getUserById(stored.id)
        return if (dbUser != null) {
            sessionManager.saveSession(dbUser)
            dbUser
        } else {
            sessionManager.clearSession()
            null
        }
    }

    fun register(
        username: String,
        password: String,
        email: String,
        roleDept: String = "大學部"
    ): AuthResult {
        val trimmedUser = username.trim()
        val trimmedEmail = email.trim().ifBlank { "$trimmedUser@campus.edu.tw" }

        if (trimmedUser.length < 3) {
            return AuthResult.Error("帳號長度至少需 3 個字元")
        }
        if (password.length < 4) {
            return AuthResult.Error("密碼長度至少需 4 個字元")
        }
        if (!trimmedEmail.contains("@")) {
            return AuthResult.Error("請輸入有效的電子郵件格式")
        }

        val now = DatabaseHelper.nowIso()
        val db = dbHelper.writableDatabase
        return try {
            val id = db.insertOrThrow(
                DatabaseHelper.TABLE_USERS,
                null,
                ContentValues().apply {
                    put("username", trimmedUser)
                    put("password_hash", PasswordHasher.hash(password))
                    put("email", trimmedEmail)
                    put("role_dept", roleDept)
                    put("monthly_budget", 0.0)
                    put("created_at", now)
                }
            )
            val user = User(
                id = id,
                username = trimmedUser,
                email = trimmedEmail,
                roleDept = roleDept,
                monthlyBudget = 0.0,
                createdAt = now
            )
            sessionManager.saveSession(user)
            AuthResult.Success(user)
        } catch (_: SQLiteConstraintException) {
            AuthResult.Error("此帳號或電子郵件已被註冊")
        } catch (e: Exception) {
            AuthResult.Error("註冊失敗：${e.localizedMessage ?: "資料庫錯誤"}")
        }
    }

    fun login(username: String, password: String): AuthResult {
        val trimmedUser = username.trim()
        if (trimmedUser.isBlank() || password.isBlank()) {
            return AuthResult.Error("請輸入帳號與密碼")
        }

        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery(
            """
            SELECT user_id, username, password_hash, email, role_dept, monthly_budget, created_at
            FROM ${DatabaseHelper.TABLE_USERS}
            WHERE username = ?
            """.trimIndent(),
            arrayOf(trimmedUser)
        )

        cursor.use {
            if (!it.moveToFirst()) {
                return AuthResult.Error("查無此帳號（預設測試帳號：student / 密碼：1234）")
            }
            val storedHash = it.getString(2)
            if (!PasswordHasher.verify(password, storedHash)) {
                return AuthResult.Error("密碼錯誤（預設測試帳號：student / 密碼：1234）")
            }
            val user = User(
                id = it.getLong(0),
                username = it.getString(1),
                email = it.getString(3) ?: "",
                roleDept = it.getString(4) ?: "大學部",
                monthlyBudget = it.getDouble(5),
                createdAt = it.getString(6) ?: ""
            )
            sessionManager.saveSession(user)
            return AuthResult.Success(user)
        }
    }

    fun logout() {
        sessionManager.clearSession()
    }

    fun getUserById(userId: Long): User? {
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery(
            """
            SELECT user_id, username, email, role_dept, monthly_budget, created_at
            FROM ${DatabaseHelper.TABLE_USERS}
            WHERE user_id = ?
            """.trimIndent(),
            arrayOf(userId.toString())
        )
        return cursor.use {
            if (!it.moveToFirst()) null
            else User(
                id = it.getLong(0),
                username = it.getString(1),
                email = it.getString(2) ?: "",
                roleDept = it.getString(3) ?: "大學部",
                monthlyBudget = it.getDouble(4),
                createdAt = it.getString(5) ?: ""
            )
        }
    }
}
