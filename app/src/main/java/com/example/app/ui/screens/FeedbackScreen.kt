package com.example.app.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.data.FeedbackRepository
import com.example.app.database.DatabaseHelper
import com.example.app.model.FeedbackItem
import com.example.app.model.User
import com.example.app.tracking.ReminderScheduler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedbackScreen(
    currentUser: User?,
    feedbackRepository: FeedbackRepository
) {
    val context = LocalContext.current

    var feedbackText by remember { mutableStateOf("") }
    var rating by remember { mutableIntStateOf(5) }

    val categories = listOf("功能建言", "問題回報", "優惠比價", "介面體驗", "其他")
    var selectedCategory by remember { mutableStateOf(categories[0]) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    var isSubmitted by remember { mutableStateOf(false) }
    var feedbackList by remember { mutableStateOf(feedbackRepository.getAllFeedback()) }

    // Collapsible Settings / Reminder Section
    var showSettings by remember { mutableStateOf(false) }
    val reminderDelayOptions = listOf("10 秒後（Demo 測試）" to 10L, "1 分鐘後" to 60L, "每日提醒（8 小時後）" to 28800L)
    var selectedReminder by remember { mutableStateOf(reminderDelayOptions[0]) }
    var reminderExpanded by remember { mutableStateOf(false) }

    // Linked Filter Dropdowns for Feedback History: Category -> Min Rating
    val filterCategoryOptions = remember(feedbackList) {
        listOf("全部分類") + feedbackList.map { it.category }.distinct()
    }
    var filterCategory by remember { mutableStateOf("全部分類") }
    var filterCatExpanded by remember { mutableStateOf(false) }

    val minRatingOptions = remember(feedbackList, filterCategory) {
        val scoped = if (filterCategory == "全部分類") feedbackList else feedbackList.filter { it.category == filterCategory }
        val maxStar = scoped.maxOfOrNull { it.rating } ?: 5
        buildList {
            add("全部星等" to 1)
            if (maxStar >= 3) add("3 星以上" to 3)
            if (maxStar >= 4) add("4 星以上" to 4)
            if (maxStar >= 5) add("僅 5 星" to 5)
        }
    }
    var selectedMinRating by remember { mutableStateOf("全部星等" to 1) }
    var minRatingExpanded by remember { mutableStateOf(false) }

    val filteredFeedback = remember(feedbackList, filterCategory, selectedMinRating) {
        feedbackList.filter { item ->
            (filterCategory == "全部分類" || item.category == filterCategory) &&
                item.rating >= selectedMinRating.second
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Feedback,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("使用者回饋與提醒設定", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "寫入 Feedbacks 資料表，並支援定時提醒排程",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
                IconButton(onClick = { showSettings = !showSettings }) {
                    Icon(Icons.Default.Settings, contentDescription = "Toggle reminder settings")
                }
            }
        }

        // Collapsible Reminder Settings Panel
        AnimatedVisibility(
            visible = showSettings,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("⏰ 定時記帳提醒設定 (AlarmManager → Receiver)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    ExposedDropdownMenuBox(
                        expanded = reminderExpanded,
                        onExpandedChange = { reminderExpanded = !reminderExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedReminder.first,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("提醒時間") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = reminderExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = reminderExpanded,
                            onDismissRequest = { reminderExpanded = false }
                        ) {
                            reminderDelayOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.first) },
                                    onClick = {
                                        selectedReminder = option
                                        reminderExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                ReminderScheduler.scheduleReminder(
                                    context = context,
                                    delaySeconds = selectedReminder.second
                                )
                                Toast.makeText(context, "已排程：${selectedReminder.first}", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Alarm, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("設定提醒")
                        }
                        OutlinedButton(
                            onClick = {
                                ReminderScheduler.cancelReminder(context)
                                Toast.makeText(context, "已取消定時提醒", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(0.8f)
                        ) {
                            Text("取消提醒")
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = isSubmitted,
            transitionSpec = {
                fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(300))
            },
            label = "FeedbackTransition"
        ) { submitted ->
            if (submitted) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "回饋已成功送出！",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            "感謝您的寶貴建議，系統將持續優化校園服務。",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                isSubmitted = false
                                feedbackText = ""
                                rating = 5
                            }
                        ) {
                            Text("繼續填寫回饋")
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        ExposedDropdownMenuBox(
                            expanded = dropdownExpanded,
                            onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedCategory,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("回饋分類") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false }
                            ) {
                                categories.forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat) },
                                        onClick = {
                                            selectedCategory = cat
                                            dropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Text("評分：", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            (1..5).forEach { starIndex ->
                                val isSelected = starIndex <= rating
                                val animatedScale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.2f else 1.0f,
                                    animationSpec = tween(durationMillis = 200),
                                    label = "StarScale"
                                )
                                Icon(
                                    imageVector = if (isSelected) Icons.Default.Star else Icons.Default.StarOutline,
                                    contentDescription = "Star $starIndex",
                                    tint = if (isSelected) Color(0xFFFFB300) else Color.Gray,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .scale(animatedScale)
                                        .clickable { rating = starIndex }
                                )
                            }
                            Text(" ($rating 星)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedTextField(
                            value = feedbackText,
                            onValueChange = { feedbackText = it },
                            label = { Text("請輸入您的建議或遭遇的問題...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                if (feedbackText.isBlank()) {
                                    Toast.makeText(context, "請填寫意見回饋內容", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val newItem = FeedbackItem(
                                    userId = currentUser?.id,
                                    username = currentUser?.username ?: "匿名學生",
                                    category = selectedCategory,
                                    rating = rating,
                                    message = feedbackText.trim(),
                                    timestamp = DatabaseHelper.nowIso()
                                )
                                feedbackRepository.addFeedback(newItem)
                                feedbackList = feedbackRepository.getAllFeedback()
                                isSubmitted = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("提交回饋 (Submit)")
                        }
                    }
                }
            }
        }

        // Linked Filter Dropdowns for History
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExposedDropdownMenuBox(
                expanded = filterCatExpanded,
                onExpandedChange = { filterCatExpanded = !filterCatExpanded },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = filterCategory,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("篩選分類") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = filterCatExpanded)
                    },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = filterCatExpanded,
                    onDismissRequest = { filterCatExpanded = false }
                ) {
                    filterCategoryOptions.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                filterCategory = cat
                                selectedMinRating = "全部星等" to 1
                                filterCatExpanded = false
                            }
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = minRatingExpanded,
                onExpandedChange = { minRatingExpanded = !minRatingExpanded },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = selectedMinRating.first,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("聯動星等") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = minRatingExpanded)
                    },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = minRatingExpanded,
                    onDismissRequest = { minRatingExpanded = false }
                ) {
                    minRatingOptions.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt.first) },
                            onClick = {
                                selectedMinRating = opt
                                minRatingExpanded = false
                            }
                        )
                    }
                }
            }
        }

        Text(
            "歷史回饋紀錄 (${filteredFeedback.size} / ${feedbackList.size} 筆)",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(filteredFeedback, key = { it.id }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${item.username} • [${item.category}]",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Row {
                                repeat(item.rating) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFFB300),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(item.message, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "時間：${item.timestamp}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}
