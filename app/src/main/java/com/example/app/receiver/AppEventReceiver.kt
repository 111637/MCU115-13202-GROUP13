package com.example.app.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ReceiverEventState(
    val isNetworkConnected: Boolean = true,
    val lastNetworkLabel: String = "網路連線正常",
    val lastEventMessage: String = "尚未收到廣播事件",
    val lastSyncSummary: String = "尚未執行背景同步",
    val lastUpdatedWallMs: Long = 0L
)

/**
 * Handles custom campus events, scheduled reminders, background sync completion,
 * periodic usage updates, and dynamically registered network connectivity changes.
 */
class AppEventReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CAMPUS_EVENT = "com.example.app.ACTION_CAMPUS_EVENT"
        const val ACTION_DAILY_REMINDER = "com.example.app.ACTION_DAILY_REMINDER"
        const val ACTION_USAGE_UPDATE = "com.example.app.ACTION_USAGE_UPDATE"
        const val ACTION_SYNC_COMPLETED = "com.example.app.ACTION_SYNC_COMPLETED"

        private const val CHANNEL_ID = "campus_reminders"
        private const val NOTIFICATION_ID_REMINDER = 2001
        private const val TAG = "AppEventReceiver"

        private val _eventStateFlow = MutableStateFlow(ReceiverEventState())
        val eventStateFlow: StateFlow<ReceiverEventState> = _eventStateFlow.asStateFlow()

        fun updateNetworkStatus(isConnected: Boolean, label: String) {
            _eventStateFlow.value = _eventStateFlow.value.copy(
                isNetworkConnected = isConnected,
                lastNetworkLabel = label,
                lastUpdatedWallMs = System.currentTimeMillis()
            )
        }

        fun checkCurrentNetwork(context: Context): Pair<Boolean, String> {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false to "無法取得網路狀態"
            val network = cm.activeNetwork ?: return false to "目前離線（自動切換快取）"
            val caps = cm.getNetworkCapabilities(network) ?: return false to "目前離線（自動切換快取）"
            return when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true to "Wi-Fi 已連線"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true to "行動網路已連線"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true to "乙太網路已連線"
                else -> caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) to "網路已連線"
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val now = System.currentTimeMillis()
        when (intent.action) {
            ACTION_CAMPUS_EVENT -> {
                val message = intent.getStringExtra("event_message") ?: "校園訊息通告"
                _eventStateFlow.value = _eventStateFlow.value.copy(
                    lastEventMessage = "校園廣播：$message",
                    lastUpdatedWallMs = now
                )
                Toast.makeText(context, "【校園廣播】: $message", Toast.LENGTH_SHORT).show()
                showNotificationIfPermitted(context, "校園優惠／活動通知", message)
            }

            ACTION_DAILY_REMINDER -> {
                val message = intent.getStringExtra("event_message") ?: "提醒您記錄今日校園消費並查看優惠！"
                _eventStateFlow.value = _eventStateFlow.value.copy(
                    lastEventMessage = "定時提醒：$message",
                    lastUpdatedWallMs = now
                )
                Toast.makeText(context, "【記帳提醒】: $message", Toast.LENGTH_LONG).show()
                showNotificationIfPermitted(context, "校園記帳定時提醒", message)
            }

            ACTION_SYNC_COMPLETED -> {
                val dealsCount = intent.getIntExtra("deals_count", 0)
                val sessionsCount = intent.getIntExtra("sessions_count", 0)
                val dwellsCount = intent.getIntExtra("dwells_count", 0)
                val sourceLabel = intent.getStringExtra("source_label") ?: "本機快取"
                val summary = "同步完成（$sourceLabel）｜優惠 $dealsCount 筆｜批次埋點 $sessionsCount Sessions / $dwellsCount 頁次"
                _eventStateFlow.value = _eventStateFlow.value.copy(
                    lastSyncSummary = summary,
                    lastUpdatedWallMs = now
                )
                Toast.makeText(context, summary, Toast.LENGTH_SHORT).show()
            }

            ACTION_USAGE_UPDATE -> {
                val sessionId = intent.getLongExtra("session_id", -1L)
                val totalSeconds = intent.getLongExtra("total_seconds", 0L)
                val currentPage = intent.getStringExtra("current_page") ?: "Unknown"
                Log.d(TAG, "Usage update: session=$sessionId page=$currentPage total=${totalSeconds}s")
            }

            @Suppress("DEPRECATION")
            ConnectivityManager.CONNECTIVITY_ACTION -> {
                val (connected, label) = checkCurrentNetwork(context)
                updateNetworkStatus(connected, label)
                Log.d(TAG, "Network changed: $label")
            }
        }
    }

    private fun showNotificationIfPermitted(context: Context, title: String, content: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "校園記帳提醒與廣播通知",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIFICATION_ID_REMINDER, notification)
    }
}
