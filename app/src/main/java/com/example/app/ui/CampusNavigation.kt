package com.example.app.ui

import android.app.Activity
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.example.app.AppContainer
import com.example.app.ui.screens.DiscountScreen
import com.example.app.ui.screens.ExpenseScreen
import com.example.app.ui.screens.FeedbackScreen
import com.example.app.ui.screens.LoginScreen
import com.example.app.ui.screens.UsageAnalyticsScreen
import kotlinx.coroutines.delay

enum class CampusTab(val title: String, val icon: ImageVector, val screenKey: String) {
    LOGIN("帳號登入", Icons.Default.Person, "LoginScreen"),
    EXPENSE("校園記帳", Icons.Default.AccountBalanceWallet, "ExpenseScreen"),
    DISCOUNT("優惠比價", Icons.Default.LocalOffer, "DiscountScreen"),
    USAGE("使用分析", Icons.Default.Analytics, "UsageAnalyticsScreen"),
    FEEDBACK("意見回饋", Icons.Default.Feedback, "FeedbackScreen")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusAppMainShell(container: AppContainer) {
    val context = LocalContext.current
    val activity = context as? Activity

    val currentUser by container.sessionManager.currentUserFlow.collectAsState()
    val trackingSnapshot by container.usageTracker.snapshotFlow.collectAsState()

    var selectedTab by remember {
        mutableStateOf(if (currentUser != null) CampusTab.EXPENSE else CampusTab.LOGIN)
    }

    // UI-only monotonic tick for displaying live elapsed seconds (NO DB write here!)
    var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowElapsedMs = SystemClock.elapsedRealtime()
            delay(1000L)
        }
    }

    // Single source of truth: notify UsageTracker when page changes
    LaunchedEffect(selectedTab) {
        container.usageTracker.onPageEnter(selectedTab.screenKey)
    }

    // Handle back button: flush page/session cleanly before navigating back or exiting
    BackHandler(enabled = true) {
        if (selectedTab != CampusTab.LOGIN && selectedTab != CampusTab.EXPENSE) {
            selectedTab = CampusTab.EXPENSE
        } else {
            container.usageTracker.closeSessionAndFlush("返回鍵離開 App 前 Flush")
            activity?.finish()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("🎓 校園記帳與優惠比價助手") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        bottomBar = {
            NavigationBar {
                CampusTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier.padding(innerPadding)
        ) {
            Crossfade(targetState = selectedTab, label = "TabCrossfade") { tab ->
                when (tab) {
                    CampusTab.LOGIN -> LoginScreen(
                        currentUser = currentUser,
                        authRepository = container.authRepository,
                        loginAtWallTimeMs = container.sessionManager.loginAtWallTimeMs,
                        onAuthChanged = { user ->
                            container.usageTracker.onUserChanged(user?.id)
                        }
                    )

                    CampusTab.EXPENSE -> ExpenseScreen(
                        currentUser = currentUser,
                        expenseRepository = container.expenseRepository
                    )

                    CampusTab.DISCOUNT -> DiscountScreen(
                        currentUser = currentUser,
                        dealRepository = container.dealRepository,
                        expenseRepository = container.expenseRepository
                    )

                    CampusTab.USAGE -> UsageAnalyticsScreen(
                        currentUser = currentUser,
                        trackingSnapshot = trackingSnapshot,
                        nowElapsedMs = nowElapsedMs,
                        usageTracker = container.usageTracker,
                        telemetryRepository = container.telemetryRepository,
                        expenseRepository = container.expenseRepository
                    )

                    CampusTab.FEEDBACK -> FeedbackScreen(
                        currentUser = currentUser,
                        feedbackRepository = container.feedbackRepository
                    )
                }
            }
        }
    }
}
