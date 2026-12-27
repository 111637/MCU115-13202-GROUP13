package com.example.app.data

import android.content.ContentValues
import com.example.app.database.DatabaseHelper
import com.example.app.model.PageDwellLog
import com.example.app.model.UsageSession

class TelemetryRepository(
    private val dbHelper: DatabaseHelper
) {
    fun insertSession(
        userId: Long?,
        startWallTimeMs: Long,
        startElapsedMs: Long,
        appVersion: String = "1.0"
    ): Long {
        return dbHelper.writableDatabase.insert(
            DatabaseHelper.TABLE_USAGE_SESSIONS,
            null,
            ContentValues().apply {
                if (userId != null && userId > 0L) put("user_id", userId) else putNull("user_id")
                put("start_wall_time_ms", startWallTimeMs)
                put("start_elapsed_ms", startElapsedMs)
                putNull("end_wall_time_ms")
                putNull("end_elapsed_ms")
                put("total_duration_sec", 0L)
                put("app_version", appVersion)
                put("is_closed", 0)
            }
        )
    }

    fun attachUserToSession(sessionId: Long, userId: Long?) {
        val values = ContentValues().apply {
            if (userId != null && userId > 0L) put("user_id", userId) else putNull("user_id")
        }
        dbHelper.writableDatabase.update(
            DatabaseHelper.TABLE_USAGE_SESSIONS,
            values,
            "session_id = ?",
            arrayOf(sessionId.toString())
        )
    }

    fun updateSessionDuration(
        sessionId: Long,
        endWallTimeMs: Long?,
        endElapsedMs: Long?,
        totalDurationSec: Long,
        isClosed: Boolean
    ) {
        val values = ContentValues().apply {
            if (endWallTimeMs != null) put("end_wall_time_ms", endWallTimeMs) else putNull("end_wall_time_ms")
            if (endElapsedMs != null) put("end_elapsed_ms", endElapsedMs) else putNull("end_elapsed_ms")
            put("total_duration_sec", totalDurationSec.coerceAtLeast(0L))
            put("is_closed", if (isClosed) 1 else 0)
        }
        dbHelper.writableDatabase.update(
            DatabaseHelper.TABLE_USAGE_SESSIONS,
            values,
            "session_id = ?",
            arrayOf(sessionId.toString())
        )
    }

    fun insertPageDwell(
        sessionId: Long,
        pageName: String,
        enterWallTimeMs: Long,
        enterElapsedMs: Long
    ): Long {
        return dbHelper.writableDatabase.insert(
            DatabaseHelper.TABLE_PAGE_DWELL_LOGS,
            null,
            ContentValues().apply {
                put("session_id", sessionId)
                put("page_name", pageName)
                put("enter_wall_time_ms", enterWallTimeMs)
                put("enter_elapsed_ms", enterElapsedMs)
                putNull("exit_wall_time_ms")
                putNull("exit_elapsed_ms")
                put("duration_sec", 0L)
            }
        )
    }

    fun updatePageDwell(
        dwellId: Long,
        exitWallTimeMs: Long?,
        exitElapsedMs: Long?,
        durationSec: Long
    ) {
        val values = ContentValues().apply {
            if (exitWallTimeMs != null) put("exit_wall_time_ms", exitWallTimeMs) else putNull("exit_wall_time_ms")
            if (exitElapsedMs != null) put("exit_elapsed_ms", exitElapsedMs) else putNull("exit_elapsed_ms")
            put("duration_sec", durationSec.coerceAtLeast(0L))
        }
        dbHelper.writableDatabase.update(
            DatabaseHelper.TABLE_PAGE_DWELL_LOGS,
            values,
            "dwell_id = ?",
            arrayOf(dwellId.toString())
        )
    }

    fun getPageUsageTotals(): Map<String, Long> {
        val map = mutableMapOf<String, Long>()
        val cursor = dbHelper.readableDatabase.rawQuery(
            """
            SELECT page_name, SUM(duration_sec)
            FROM ${DatabaseHelper.TABLE_PAGE_DWELL_LOGS}
            GROUP BY page_name
            """.trimIndent(),
            null
        )
        cursor.use {
            while (it.moveToNext()) {
                map[it.getString(0)] = it.getLong(1)
            }
        }
        return map
    }

    fun getRecentSessions(limit: Int = 10): List<UsageSession> {
        val list = mutableListOf<UsageSession>()
        val cursor = dbHelper.readableDatabase.rawQuery(
            """
            SELECT session_id, user_id, start_wall_time_ms, start_elapsed_ms,
                   end_wall_time_ms, end_elapsed_ms, total_duration_sec, app_version, is_closed
            FROM ${DatabaseHelper.TABLE_USAGE_SESSIONS}
            ORDER BY session_id DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(limit.toString())
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    UsageSession(
                        sessionId = it.getLong(0),
                        userId = if (it.isNull(1)) null else it.getLong(1),
                        startWallTimeMs = it.getLong(2),
                        startElapsedMs = it.getLong(3),
                        endWallTimeMs = if (it.isNull(4)) null else it.getLong(4),
                        endElapsedMs = if (it.isNull(5)) null else it.getLong(5),
                        totalDurationSec = it.getLong(6),
                        appVersion = it.getString(7) ?: "1.0",
                        isClosed = it.getInt(8) == 1
                    )
                )
            }
        }
        return list
    }

    fun getRecentDwellLogs(limit: Int = 20): List<PageDwellLog> {
        val list = mutableListOf<PageDwellLog>()
        val cursor = dbHelper.readableDatabase.rawQuery(
            """
            SELECT dwell_id, session_id, page_name, enter_wall_time_ms, enter_elapsed_ms,
                   exit_wall_time_ms, exit_elapsed_ms, duration_sec
            FROM ${DatabaseHelper.TABLE_PAGE_DWELL_LOGS}
            ORDER BY dwell_id DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(limit.toString())
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    PageDwellLog(
                        dwellId = it.getLong(0),
                        sessionId = it.getLong(1),
                        pageName = it.getString(2),
                        enterWallTimeMs = it.getLong(3),
                        enterElapsedMs = it.getLong(4),
                        exitWallTimeMs = if (it.isNull(5)) null else it.getLong(5),
                        exitElapsedMs = if (it.isNull(6)) null else it.getLong(6),
                        durationSec = it.getLong(7)
                    )
                )
            }
        }
        return list
    }
}
