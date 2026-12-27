package com.example.app.service

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.util.Log
import com.example.app.AppContainer
import com.example.app.receiver.AppEventReceiver
import kotlinx.coroutines.runBlocking
import java.util.Timer
import java.util.TimerTask
import java.util.concurrent.Executors

/**
 * Background Service responsible for:
 * 1. Periodically flushing the single-source-of-truth [AppContainer.usageTracker] snapshot to SQLite.
 * 2. On-demand background sync ([ACTION_SYNC_NOW]): syncs deals (network-first with cache fallback)
 *    and runs a simulated batched upload summary of UsageSessions / PageDwellLogs.
 */
class UsageTrackingService : Service() {

    private val binder = LocalBinder()
    private val workerExecutor = Executors.newSingleThreadExecutor()
    private var timer: Timer? = null
    private lateinit var container: AppContainer

    companion object {
        const val ACTION_SYNC_NOW = "com.example.app.ACTION_SYNC_NOW"
        private const val FLUSH_INTERVAL_MS = 5000L
        private const val TAG = "UsageTrackingService"
    }

    inner class LocalBinder : Binder() {
        fun getService(): UsageTrackingService = this@UsageTrackingService
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer.getInstance(applicationContext)
        startPeriodicFlush()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (timer == null) {
            startPeriodicFlush()
        }
        if (intent?.action == ACTION_SYNC_NOW) {
            runBackgroundSyncAndBatchUpload()
        }
        return START_NOT_STICKY
    }

    private fun startPeriodicFlush() {
        timer?.cancel()
        timer = Timer("UsageFlushTimer", true).apply {
            scheduleAtFixedRate(
                object : TimerTask() {
                    override fun run() {
                        val tracker = container.usageTracker
                        tracker.flushSnapshot("Service 定期 Flush")
                        val snapshot = tracker.snapshotFlow.value
                        val broadcast = Intent(AppEventReceiver.ACTION_USAGE_UPDATE).apply {
                            setPackage(packageName)
                            putExtra("session_id", snapshot.sessionId ?: -1L)
                            putExtra("total_seconds", snapshot.currentSessionSeconds())
                            putExtra("current_page", snapshot.currentPageName)
                        }
                        sendBroadcast(broadcast)
                    }
                },
                FLUSH_INTERVAL_MS,
                FLUSH_INTERVAL_MS
            )
        }
    }

    private fun runBackgroundSyncAndBatchUpload() {
        workerExecutor.execute {
            try {
                // 1. Flush latest dwell telemetry before preparing batch upload payload
                container.usageTracker.flushSnapshot("批次同步前 Flush")

                // 2. Sync deals (network-first with SQLite cache/seed fallback)
                val dealResult = runBlocking {
                    container.dealRepository.searchDeals(
                        query = "",
                        location = "全部區域",
                        preferCacheOnly = false
                    )
                }

                // 3. Collect telemetry batch summary (ready to POST to a real backend endpoint)
                val sessions = container.telemetryRepository.getRecentSessions(limit = 50)
                val dwells = container.telemetryRepository.getRecentDwellLogs(limit = 100)
                Log.i(
                    TAG,
                    "Batch sync complete: source=${dealResult.dataSource.name}, deals=${dealResult.items.size}, sessions=${sessions.size}, dwells=${dwells.size}"
                )

                // 4. Broadcast completion back to UI / Receiver
                val doneIntent = Intent(AppEventReceiver.ACTION_SYNC_COMPLETED).apply {
                    setPackage(packageName)
                    putExtra("deals_count", dealResult.items.size)
                    putExtra("sessions_count", sessions.size)
                    putExtra("dwells_count", dwells.size)
                    putExtra("source_label", dealResult.dataSource.label)
                }
                sendBroadcast(doneIntent)
            } catch (e: Exception) {
                Log.e(TAG, "Background sync failed", e)
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        container.usageTracker.closeSessionAndFlush("App Task 移除前 Flush")
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        timer?.cancel()
        timer = null
        workerExecutor.shutdownNow()
        container.usageTracker.flushSnapshot("Service 停止前 Flush")
        super.onDestroy()
    }
}
