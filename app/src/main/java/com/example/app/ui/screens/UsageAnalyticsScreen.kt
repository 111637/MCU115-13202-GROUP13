package com.example.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.data.ExpenseRepository
import com.example.app.data.TelemetryRepository
import com.example.app.model.User
import com.example.app.provider.CampusDataContentProvider
import com.example.app.receiver.AppEventReceiver
import com.example.app.service.UsageTrackingService
import com.example.app.tracking.ActiveTrackingSnapshot
import com.example.app.tracking.ReminderScheduler
import com.example.app.tracking.UsageTracker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageAnalyticsScreen(
    currentUser: User?,
    trackingSnapshot: ActiveTrackingSnapshot,
    nowElapsedMs: Long,
    usageTracker: UsageTracker,
    telemetryRepository: TelemetryRepository,
    expenseRepository: ExpenseRepository
) {
    val context = LocalContext.current
    val receiverState by AppEventReceiver.eventStateFlow.collectAsState()

    var isServiceRunning by remember { mutableStateOf(true) }
    var isSyncing by remember { mutableStateOf(false) }
    var pageTotals by remember { mutableStateOf(telemetryRepository.getPageUsageTotals()) }
    var recentSessions by remember { mutableStateOf(telemetryRepository.getRecentSessions(15)) }
    var recentDwells by remember { mutableStateOf(telemetryRepository.getRecentDwellLogs(30)) }
    var categoryTotals by remember { mutableStateOf(expenseRepository.getCategoryTotals(currentUser?.id)) }
    var providerSummary by remember { mutableStateOf<String?>(null) }

    // Linked Filter Dropdowns: Time Period -> Page Name Filter
    val periodOptions = listOf("全部紀錄", "今日", "近 1 小時")
    var selectedPeriod by remember { mutableStateOf(periodOptions[0]) }
    var periodExpanded by remember { mutableStateOf(false) }

    val periodCutoffMs = remember(selectedPeriod) {
        val now = System.currentTimeMillis()
        when (selectedPeriod) {
            "今日" -> now - 24 * 60 * 60 * 1000L
            "近 1 小時" -> now - 60 * 60 * 1000L
            else -> 0L
        }
    }

    val periodFilteredDwells = remember(recentDwells, periodCutoffMs) {
        recentDwells.filter { it.enterWallTimeMs >= periodCutoffMs }
    }

    val pageFilterOptions = remember(periodFilteredDwells) {
        listOf("全部頁面") + periodFilteredDwells.map { it.pageName }.distinct()
    }
    var selectedPageFilter by remember { mutableStateOf("全部頁面") }
    var pageFilterExpanded by remember { mutableStateOf(false) }

    val filteredDwells = remember(periodFilteredDwells, selectedPageFilter) {
        if (selectedPageFilter == "全部頁面") periodFilteredDwells
        else periodFilteredDwells.filter { it.pageName == selectedPageFilter }
    }

    val filteredSessions = remember(recentSessions, periodCutoffMs) {
        recentSessions.filter { it.startWallTimeMs >= periodCutoffMs }
    }

    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }

    fun formatTime(ms: Long?): String {
        if (ms == null || ms <= 0L) return "進行中"
        return timeFmt.format(Date(ms))
    }

    fun refreshAll() {
        pageTotals = telemetryRepository.getPageUsageTotals()
        recentSessions = telemetryRepository.getRecentSessions(15)
        recentDwells = telemetryRepository.getRecentDwellLogs(30)
        categoryTotals = expenseRepository.getCategoryTotals(currentUser?.id)
        isSyncing = false
    }

    androidx.compose.runtime.LaunchedEffect(receiverState.lastUpdatedWallMs, receiverState.lastSyncSummary) {
        if (isSyncing && receiverState.lastSyncSummary != "尚未執行背景同步") {
            refreshAll()
        }
    }

    fun queryContentProvider() {
        try {
            val expCursor = context.contentResolver.query(CampusDataContentProvider.EXPENSES_URI, null, null, null, null)
            val dealCursor = context.contentResolver.query(CampusDataContentProvider.DEALS_URI, null, null, null, null)
            val dwellCursor = context.contentResolver.query(CampusDataContentProvider.PAGE_DWELLS_URI, null, null, null, null)
            val expCount = expCursor?.count ?: 0
            val dealCount = dealCursor?.count ?: 0
            val dwellCount = dwellCursor?.count ?: 0
            expCursor?.close()
            dealCursor?.close()
            dwellCursor?.close()
            providerSummary = "Expenses: $expCount ｜ Deals: $dealCount ｜ PageDwellLogs: $dwellCount"
            Toast.makeText(context, "ContentProvider 查詢成功", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "ContentProvider 查詢失敗：${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    val liveSessionSec = trackingSnapshot.currentSessionSeconds(nowElapsedMs)
    val livePageSec = trackingSnapshot.currentPageSeconds(nowElapsedMs)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("行為埋點檢視器 & 系統元件展示", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    "網路：${receiverState.lastNetworkLabel} ｜ ${receiverState.lastEventMessage}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }

        // Active Session Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⏱️ 當前活躍 Session", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row {
                        IconButton(
                            onClick = {
                                usageTracker.flushSnapshot("手動 Flush")
                                refreshAll()
                                Toast.makeText(context, "已立即 Flush 當前埋點至 SQLite", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Default.Save, contentDescription = "Flush now")
                        }
                        IconButton(onClick = { refreshAll() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    }
                }
                Text("• Session ID：#${trackingSnapshot.sessionId ?: "-"}")
                Text("• 啟動時間：${formatTime(trackingSnapshot.sessionStartWallMs)}")
                Text("• 單調計時 (elapsedRealtime)：$liveSessionSec 秒")
                Text("• 當前頁面：${trackingSnapshot.currentPageName}（停留 $livePageSec 秒）")
                Text(
                    "• 最近 Flush：${trackingSnapshot.lastFlushReason}（${formatTime(trackingSnapshot.lastFlushWallMs)}）",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }

        // Aggregated Page Dwell Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("📊 各頁面累計停留時間 (PageDwellLogs)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))

                val pages = listOf(
                    "帳號登入" to "LoginScreen",
                    "校園記帳" to "ExpenseScreen",
                    "優惠比價" to "DiscountScreen",
                    "使用分析" to "UsageAnalyticsScreen",
                    "意見回饋" to "FeedbackScreen"
                )
                val maxSeconds = (pages.maxOfOrNull { pageTotals[it.second] ?: 0L } ?: 1L).coerceAtLeast(10L)

                pages.forEach { (label, key) ->
                    val seconds = pageTotals[key] ?: 0L
                    val progress by animateFloatAsState(
                        targetValue = (seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f),
                        animationSpec = tween(300),
                        label = "DwellProgress"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("$label ($key)", fontSize = 13.sp)
                        Text("$seconds 秒", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        // Expense Category Summary Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("💰 消費分類統計 (Expenses)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(6.dp))
                val maxSpend = (categoryTotals.values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
                if (categoryTotals.isEmpty()) {
                    Text("尚無記帳資料", fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
                } else {
                    categoryTotals.forEach { (cat, total) ->
                        val ratio by animateFloatAsState(
                            targetValue = (total / maxSpend).toFloat().coerceIn(0f, 1f),
                            animationSpec = tween(300),
                            label = "CategoryBar"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat, fontSize = 13.sp)
                            Text(
                                String.format(Locale.getDefault(), "$ %.1f", total),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // Linked Dropdown Filter for Telemetry Logs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExposedDropdownMenuBox(
                expanded = periodExpanded,
                onExpandedChange = { periodExpanded = !periodExpanded },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = selectedPeriod,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("統計期間") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = periodExpanded)
                    },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = periodExpanded,
                    onDismissRequest = { periodExpanded = false }
                ) {
                    periodOptions.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt) },
                            onClick = {
                                selectedPeriod = opt
                                selectedPageFilter = "全部頁面"
                                periodExpanded = false
                            }
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = pageFilterExpanded,
                onExpandedChange = { pageFilterExpanded = !pageFilterExpanded },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = selectedPageFilter,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("聯動頁面") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = pageFilterExpanded)
                    },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = pageFilterExpanded,
                    onDismissRequest = { pageFilterExpanded = false }
                ) {
                    pageFilterOptions.forEach { page ->
                        DropdownMenuItem(
                            text = { Text(page) },
                            onClick = {
                                selectedPageFilter = page
                                pageFilterExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Filtered Sessions
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("🗂️ UsageSessions (${filteredSessions.size} 筆)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(6.dp))
                filteredSessions.take(8).forEach { s ->
                    Text(
                        text = "Session #${s.sessionId} ｜ User=${s.userId ?: "訪客"} ｜ ${if (s.isClosed) "已關閉" else "進行中"} ｜ ${s.totalDurationSec}s",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "起 ${formatTime(s.startWallTimeMs)} → 迄 ${formatTime(s.endWallTimeMs)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.outline
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }

        // Filtered Dwell Logs
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("🧾 PageDwellLogs 明細 (${filteredDwells.size} 筆)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(6.dp))
                filteredDwells.take(10).forEach { d ->
                    Text(
                        text = "#${d.dwellId} (S${d.sessionId}) ${d.pageName} — ${d.durationSec}s",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "進 ${formatTime(d.enterWallTimeMs)} → 離 ${formatTime(d.exitWallTimeMs)} ｜ elapsed=${d.enterElapsedMs}→${d.exitElapsedMs ?: "open"}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.outline
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }

        // System Components Controls
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("⚙️ Android 系統元件展示區", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            context.startService(Intent(context, UsageTrackingService::class.java))
                            isServiceRunning = true
                            Toast.makeText(context, "Service 已啟動（每 5 秒定期 Flush）", Toast.LENGTH_SHORT).show()
                        },
                        enabled = !isServiceRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("啟動")
                    }
                    OutlinedButton(
                        onClick = {
                            context.stopService(Intent(context, UsageTrackingService::class.java))
                            isServiceRunning = false
                            Toast.makeText(context, "Service 已停止", Toast.LENGTH_SHORT).show()
                        },
                        enabled = isServiceRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("停止")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        isSyncing = true
                        val syncIntent = Intent(context, UsageTrackingService::class.java).apply {
                            action = UsageTrackingService.ACTION_SYNC_NOW
                        }
                        context.startService(syncIntent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("背景同步中...")
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("觸發背景同步優惠 & 批次埋點上傳")
                    }
                }

                AnimatedVisibility(visible = receiverState.lastSyncSummary != "尚未執行背景同步") {
                    Text(
                        text = receiverState.lastSyncSummary,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val broadcastIntent = Intent(AppEventReceiver.ACTION_CAMPUS_EVENT).apply {
                                setPackage(context.packageName)
                                putExtra("event_message", "校園活動公告：今日學餐憑學生證 8 折！")
                            }
                            context.sendBroadcast(broadcastIntent)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("校園廣播")
                    }
                    OutlinedButton(
                        onClick = {
                            ReminderScheduler.scheduleReminder(
                                context = context,
                                delaySeconds = 10L,
                                label = "定時提醒：別忘了記下今天的午餐花費！"
                            )
                            Toast.makeText(context, "已排程 10 秒後發送定時提醒廣播", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Alarm, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("10秒提醒")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { queryContentProvider() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Info, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("查詢 ContentProvider (對外資料表)")
                }

                AnimatedVisibility(visible = providerSummary != null) {
                    Text(
                        text = "📍 ${providerSummary ?: ""}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}
