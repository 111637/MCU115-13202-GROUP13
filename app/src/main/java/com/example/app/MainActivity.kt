package com.example.app

import android.Manifest
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.app.receiver.AppEventReceiver
import com.example.app.service.UsageTrackingService
import com.example.app.ui.CampusAppMainShell
import com.example.app.ui.theme.App程設期末專題Theme

class MainActivity : ComponentActivity() {

    private val eventReceiver = AppEventReceiver()
    private lateinit var container: AppContainer
    private var receiverRegistered = false
    private var connectivityManager: ConnectivityManager? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val (connected, label) = AppEventReceiver.checkCurrentNetwork(applicationContext)
            AppEventReceiver.updateNetworkStatus(connected, label)
        }

        override fun onLost(network: Network) {
            val (connected, label) = AppEventReceiver.checkCurrentNetwork(applicationContext)
            AppEventReceiver.updateNetworkStatus(connected, label)
        }
    }

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* Optional for broadcast notifications */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        container = AppContainer.getInstance(applicationContext)
        container.authRepository.restoreSession()

        // Request notification permission on Android 13+ so reminder broadcasts can show notifications
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Initial network state & modern NetworkCallback
        val (connected, label) = AppEventReceiver.checkCurrentNetwork(applicationContext)
        AppEventReceiver.updateNetworkStatus(connected, label)
        connectivityManager = getSystemService(ConnectivityManager::class.java)
        connectivityManager?.registerDefaultNetworkCallback(networkCallback)

        // Register dynamic BroadcastReceiver for campus events, reminders, sync completion, usage updates & network changes
        val filter = IntentFilter().apply {
            addAction(AppEventReceiver.ACTION_CAMPUS_EVENT)
            addAction(AppEventReceiver.ACTION_DAILY_REMINDER)
            addAction(AppEventReceiver.ACTION_USAGE_UPDATE)
            addAction(AppEventReceiver.ACTION_SYNC_COMPLETED)
            @Suppress("DEPRECATION")
            addAction(ConnectivityManager.CONNECTIVITY_ACTION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(eventReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(eventReceiver, filter)
        }
        receiverRegistered = true

        setContent {
            App程設期末專題Theme {
                CampusAppMainShell(container = container)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val currentUserId = container.sessionManager.currentUser?.id
        container.usageTracker.onAppForeground(userId = currentUserId)
        startService(Intent(this, UsageTrackingService::class.java))
    }

    override fun onStop() {
        val reason = if (isFinishing) "Activity 關閉前 Flush" else "App 切換至背景"
        container.usageTracker.closeSessionAndFlush(reason)
        super.onStop()
    }

    override fun onDestroy() {
        container.usageTracker.closeSessionAndFlush("Activity Destroy 前 Flush")
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
            // Already unregistered
        }
        if (receiverRegistered) {
            try {
                unregisterReceiver(eventReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            receiverRegistered = false
        }
        super.onDestroy()
    }
}
