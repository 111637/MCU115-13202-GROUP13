package com.example.app.data

import android.content.Context
import android.content.SharedPreferences
import com.example.app.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local session persistence backed by SharedPreferences.
 * Exposes a reactive [currentUserFlow] so UI and telemetry stay in sync across login/logout.
 */
class SessionManager(context: Context) {

    companion object {
        private const val PREFS_NAME = "campus_session_prefs"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_EMAIL = "email"
        private const val KEY_ROLE_DEPT = "role_dept"
        private const val KEY_MONTHLY_BUDGET = "monthly_budget"
        private const val KEY_LOGIN_AT_MS = "login_at_ms"
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _currentUserFlow = MutableStateFlow<User?>(readStoredUser())
    val currentUserFlow: StateFlow<User?> = _currentUserFlow.asStateFlow()

    val currentUser: User?
        get() = _currentUserFlow.value

    val loginAtWallTimeMs: Long
        get() = prefs.getLong(KEY_LOGIN_AT_MS, 0L)

    fun saveSession(user: User) {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putLong(KEY_USER_ID, user.id)
            .putString(KEY_USERNAME, user.username)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_ROLE_DEPT, user.roleDept)
            .putFloat(KEY_MONTHLY_BUDGET, user.monthlyBudget.toFloat())
            .putLong(KEY_LOGIN_AT_MS, System.currentTimeMillis())
            .apply()
        _currentUserFlow.value = user
    }

    fun clearSession() {
        prefs.edit().clear().apply()
        _currentUserFlow.value = null
    }

    private fun readStoredUser(): User? {
        if (!prefs.getBoolean(KEY_IS_LOGGED_IN, false)) return null
        val id = prefs.getLong(KEY_USER_ID, -1L)
        val username = prefs.getString(KEY_USERNAME, null)
        if (id <= 0L || username.isNullOrBlank()) return null
        return User(
            id = id,
            username = username,
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            roleDept = prefs.getString(KEY_ROLE_DEPT, "大學部") ?: "大學部",
            monthlyBudget = prefs.getFloat(KEY_MONTHLY_BUDGET, 0f).toDouble()
        )
    }
}
