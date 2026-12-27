package com.example.app

import android.content.Context
import com.example.app.data.AuthRepository
import com.example.app.data.DealRepository
import com.example.app.data.ExpenseRepository
import com.example.app.data.FeedbackRepository
import com.example.app.data.SessionManager
import com.example.app.data.TelemetryRepository
import com.example.app.database.DatabaseHelper
import com.example.app.tracking.UsageTracker

/**
 * Lightweight dependency container shared across Activity, Service, and Compose UI.
 */
class AppContainer private constructor(context: Context) {

    private val appContext = context.applicationContext

    val dbHelper: DatabaseHelper = DatabaseHelper.getInstance(appContext)
    val sessionManager: SessionManager = SessionManager(appContext)
    val authRepository: AuthRepository = AuthRepository(dbHelper, sessionManager)
    val dealRepository: DealRepository = DealRepository(appContext, dbHelper)
    val expenseRepository: ExpenseRepository = ExpenseRepository(appContext, dbHelper)
    val feedbackRepository: FeedbackRepository = FeedbackRepository(dbHelper)
    val telemetryRepository: TelemetryRepository = TelemetryRepository(dbHelper)
    val usageTracker: UsageTracker = UsageTracker(telemetryRepository)

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun getInstance(context: Context): AppContainer {
            return instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
        }
    }
}
