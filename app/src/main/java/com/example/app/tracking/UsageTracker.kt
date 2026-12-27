package com.example.app.tracking

import android.os.SystemClock
import com.example.app.data.TelemetryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveTrackingSnapshot(
    val sessionId: Long? = null,
    val currentPageName: String = "LoginScreen",
    val sessionStartWallMs: Long = 0L,
    val sessionStartElapsedMs: Long = 0L,
    val pageEnterElapsedMs: Long = 0L,
    val isTrackingActive: Boolean = false,
    val lastFlushReason: String = "尚未寫入",
    val lastFlushWallMs: Long = 0L
) {
    fun currentSessionSeconds(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (!isTrackingActive || sessionStartElapsedMs <= 0L) return 0L
        return ((nowElapsedMs - sessionStartElapsedMs).coerceAtLeast(0L)) / 1000L
    }

    fun currentPageSeconds(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (!isTrackingActive || pageEnterElapsedMs <= 0L) return 0L
        return ((nowElapsedMs - pageEnterElapsedMs).coerceAtLeast(0L)) / 1000L
    }
}

/**
 * Single source of truth for app session & page dwell telemetry.
 * Uses [SystemClock.elapsedRealtime] for monotonic duration calculations so wall-clock
 * changes never skew dwell time, while storing wall timestamps for display.
 */
class UsageTracker(
    private val telemetryRepository: TelemetryRepository
) {
    private val lock = Any()

    private var activeSessionId: Long? = null
    private var sessionStartWallMs: Long = 0L
    private var sessionStartElapsedMs: Long = 0L
    private var activeUserId: Long? = null

    private var activeDwellId: Long? = null
    private var currentPageName: String = "LoginScreen"
    private var pageEnterWallMs: Long = 0L
    private var pageEnterElapsedMs: Long = 0L

    private val _snapshotFlow = MutableStateFlow(ActiveTrackingSnapshot())
    val snapshotFlow: StateFlow<ActiveTrackingSnapshot> = _snapshotFlow.asStateFlow()

    /**
     * Starts a new UsageSession when app launches or returns from background.
     */
    fun onAppForeground(userId: Long?, initialPage: String = currentPageName) {
        synchronized(lock) {
            activeUserId = userId
            currentPageName = initialPage
            if (activeSessionId != null) {
                telemetryRepository.attachUserToSession(activeSessionId!!, userId)
                return
            }

            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            sessionStartWallMs = nowWall
            sessionStartElapsedMs = nowElapsed
            activeSessionId = telemetryRepository.insertSession(
                userId = userId,
                startWallTimeMs = nowWall,
                startElapsedMs = nowElapsed
            )

            openPageLogLocked(currentPageName, nowWall, nowElapsed)
            publishSnapshotLocked(isActive = true, flushReason = "App 啟動 / 回到前景")
        }
    }

    /**
     * Updates userId attached to current active session when user logs in or logs out.
     */
    fun onUserChanged(userId: Long?) {
        synchronized(lock) {
            activeUserId = userId
            activeSessionId?.let { sessionId ->
                telemetryRepository.attachUserToSession(sessionId, userId)
            }
        }
    }

    /**
     * Closes the previous page dwell log and starts a new one for [pageName].
     */
    fun onPageEnter(pageName: String) {
        synchronized(lock) {
            if (activeSessionId == null) {
                currentPageName = pageName
                onAppForeground(activeUserId, pageName)
                return
            }
            if (activeDwellId != null && currentPageName == pageName) {
                return
            }

            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            closeCurrentPageLogLocked(nowWall, nowElapsed)
            currentPageName = pageName
            openPageLogLocked(pageName, nowWall, nowElapsed)
            flushSessionProgressLocked(nowWall, nowElapsed, isClosed = false)
            publishSnapshotLocked(isActive = true, flushReason = "切換頁面：$pageName")
        }
    }

    /**
     * Persists latest monotonic elapsed duration without closing the active session or page log.
     * Safe to invoke periodically from background service or before manual refresh.
     */
    fun flushSnapshot(reason: String = "定期 Flush") {
        synchronized(lock) {
            if (activeSessionId == null) return
            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()

            activeDwellId?.let { dwellId ->
                val durationSec = elapsedSeconds(pageEnterElapsedMs, nowElapsed)
                telemetryRepository.updatePageDwell(
                    dwellId = dwellId,
                    exitWallTimeMs = null,
                    exitElapsedMs = null,
                    durationSec = durationSec
                )
            }
            flushSessionProgressLocked(nowWall, nowElapsed, isClosed = false)
            publishSnapshotLocked(isActive = true, flushReason = reason)
        }
    }

    /**
     * Flushes and closes both current page dwell log and active session.
     * Called on background switch (onStop), back exit, or process destroy/task removal.
     */
    fun closeSessionAndFlush(reason: String = "進入背景 / 關閉前 Flush") {
        synchronized(lock) {
            val sessionId = activeSessionId ?: return
            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()

            closeCurrentPageLogLocked(nowWall, nowElapsed)

            val totalDurationSec = elapsedSeconds(sessionStartElapsedMs, nowElapsed)
            telemetryRepository.updateSessionDuration(
                sessionId = sessionId,
                endWallTimeMs = nowWall,
                endElapsedMs = nowElapsed,
                totalDurationSec = totalDurationSec,
                isClosed = true
            )

            activeSessionId = null
            activeDwellId = null
            publishSnapshotLocked(isActive = false, flushReason = reason)
        }
    }

    private fun openPageLogLocked(pageName: String, nowWall: Long, nowElapsed: Long) {
        val sessionId = activeSessionId ?: return
        pageEnterWallMs = nowWall
        pageEnterElapsedMs = nowElapsed
        activeDwellId = telemetryRepository.insertPageDwell(
            sessionId = sessionId,
            pageName = pageName,
            enterWallTimeMs = nowWall,
            enterElapsedMs = nowElapsed
        )
    }

    private fun closeCurrentPageLogLocked(nowWall: Long, nowElapsed: Long) {
        val dwellId = activeDwellId ?: return
        val durationSec = elapsedSeconds(pageEnterElapsedMs, nowElapsed)
        telemetryRepository.updatePageDwell(
            dwellId = dwellId,
            exitWallTimeMs = nowWall,
            exitElapsedMs = nowElapsed,
            durationSec = durationSec
        )
        activeDwellId = null
    }

    private fun flushSessionProgressLocked(nowWall: Long, nowElapsed: Long, isClosed: Boolean) {
        val sessionId = activeSessionId ?: return
        val totalDurationSec = elapsedSeconds(sessionStartElapsedMs, nowElapsed)
        telemetryRepository.updateSessionDuration(
            sessionId = sessionId,
            endWallTimeMs = if (isClosed) nowWall else null,
            endElapsedMs = if (isClosed) nowElapsed else null,
            totalDurationSec = totalDurationSec,
            isClosed = isClosed
        )
    }

    private fun publishSnapshotLocked(isActive: Boolean, flushReason: String) {
        _snapshotFlow.value = ActiveTrackingSnapshot(
            sessionId = activeSessionId,
            currentPageName = currentPageName,
            sessionStartWallMs = sessionStartWallMs,
            sessionStartElapsedMs = sessionStartElapsedMs,
            pageEnterElapsedMs = pageEnterElapsedMs,
            isTrackingActive = isActive,
            lastFlushReason = flushReason,
            lastFlushWallMs = System.currentTimeMillis()
        )
    }

    private fun elapsedSeconds(startElapsedMs: Long, endElapsedMs: Long): Long {
        if (startElapsedMs <= 0L) return 0L
        return ((endElapsedMs - startElapsedMs).coerceAtLeast(0L)) / 1000L
    }
}
