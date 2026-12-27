package com.example.app.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.data.DealRepository
import com.example.app.data.ExpenseRepository
import com.example.app.model.DealDataSource
import com.example.app.model.DealSortOrder
import com.example.app.model.DiscountItem
import com.example.app.model.User
import com.example.app.receiver.AppEventReceiver
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscountScreen(
    currentUser: User?,
    dealRepository: DealRepository,
    expenseRepository: ExpenseRepository
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val receiverState by AppEventReceiver.eventStateFlow.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }

    // Linked Dropdowns: Location -> available Categories in that Location -> Sort
    val locations = listOf("全部區域", "第一餐廳", "第二餐廳", "校門口商圈", "學生會特約店家")
    var selectedLocation by remember { mutableStateOf(locations[0]) }
    var locationExpanded by remember { mutableStateOf(false) }

    var allLoadedDeals by remember { mutableStateOf<List<DiscountItem>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf("全部分類") }
    var categoryExpanded by remember { mutableStateOf(false) }

    val availableCategories = remember(allLoadedDeals, selectedLocation) {
        val scoped = if (selectedLocation == "全部區域") allLoadedDeals else allLoadedDeals.filter { it.location == selectedLocation }
        listOf("全部分類") + scoped.map { it.category }.distinct()
    }

    var selectedSort by remember { mutableStateOf(DealSortOrder.DEFAULT) }
    var sortExpanded by remember { mutableStateOf(false) }

    var expandedDealId by remember { mutableStateOf<Long?>(null) }
    var currentSource by remember { mutableStateOf(DealDataSource.LOCAL_CACHE) }
    var statusMessage by remember { mutableStateOf("正在載入優惠資料...") }

    val filteredResults = remember(allLoadedDeals, selectedCategory, selectedSort) {
        val catFiltered = if (selectedCategory == "全部分類") allLoadedDeals else allLoadedDeals.filter { it.category == selectedCategory }
        when (selectedSort) {
            DealSortOrder.DEFAULT -> catFiltered
            DealSortOrder.PRICE_LOW_TO_HIGH -> catFiltered.sortedBy { it.discountPrice }
            DealSortOrder.BIGGEST_SAVINGS -> catFiltered.sortedByDescending { it.savedAmount }
        }
    }

    fun performSearch(preferCacheOnly: Boolean = false) {
        coroutineScope.launch {
            isSearching = true
            val result = dealRepository.searchDeals(
                query = searchQuery,
                location = selectedLocation,
                sortOrder = selectedSort,
                preferCacheOnly = preferCacheOnly
            )
            allLoadedDeals = result.items
            currentSource = result.dataSource
            statusMessage = result.message
            isSearching = false
        }
    }

    LaunchedEffect(Unit) {
        performSearch(preferCacheOnly = false)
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
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "校園優惠比價（網路 + 快取）",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Icon(
                        imageVector = if (receiverState.isNetworkConnected) Icons.Default.Wifi else Icons.Default.WifiOff,
                        contentDescription = receiverState.lastNetworkLabel,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "連線：${receiverState.lastNetworkLabel} ｜ 來源：${currentSource.label}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = statusMessage,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("關鍵字搜尋 (例如: 雞排、咖啡、影印)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Parent Dropdown: Location
                    ExposedDropdownMenuBox(
                        expanded = locationExpanded,
                        onExpandedChange = { locationExpanded = !locationExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = selectedLocation,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("區域") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = locationExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = locationExpanded,
                            onDismissRequest = { locationExpanded = false }
                        ) {
                            locations.forEach { loc ->
                                DropdownMenuItem(
                                    text = { Text(loc) },
                                    onClick = {
                                        selectedLocation = loc
                                        selectedCategory = "全部分類"
                                        locationExpanded = false
                                        performSearch(preferCacheOnly = true)
                                    }
                                )
                            }
                        }
                    }

                    // Child Dropdown: Category linked to selected Location
                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = !categoryExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = selectedCategory,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("聯動分類") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            availableCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        selectedCategory = cat
                                        categoryExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                ExposedDropdownMenuBox(
                    expanded = sortExpanded,
                    onExpandedChange = { sortExpanded = !sortExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedSort.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("排序方式") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = sortExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = sortExpanded,
                        onDismissRequest = { sortExpanded = false }
                    ) {
                        DealSortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.label) },
                                onClick = {
                                    selectedSort = order
                                    sortExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { performSearch(preferCacheOnly = false) },
                        enabled = !isSearching,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("同步中...")
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("搜尋 / 同步")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            searchQuery = ""
                            selectedLocation = locations[0]
                            selectedCategory = "全部分類"
                            selectedSort = DealSortOrder.DEFAULT
                            performSearch(preferCacheOnly = true)
                        },
                        modifier = Modifier.weight(0.8f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("重置/離線")
                    }
                }
            }
        }

        Text(
            text = "優惠比價結果 (${filteredResults.size} 筆，點擊卡片展開詳情)",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(filteredResults, key = { it.id }) { discount ->
                val isExpanded = expandedDealId == discount.id
                val bookmarkScale by animateFloatAsState(
                    targetValue = if (discount.isSaved) 1.2f else 1.0f,
                    animationSpec = tween(180),
                    label = "BookmarkScale"
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .animateContentSize(animationSpec = tween(220))
                        .clickable {
                            expandedDealId = if (isExpanded) null else discount.id
                        }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(discount.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = discount.discountRateLabel,
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "$${discount.originalPrice}",
                                        fontSize = 12.sp,
                                        textDecoration = TextDecoration.LineThrough,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "優惠價 $${discount.discountPrice}（省 $${discount.savedAmount.toInt()}）",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "${discount.location} • ${discount.category} • ${discount.source}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val rowId = expenseRepository.addExpenseFromDeal(currentUser?.id, discount)
                                        if (rowId != -1L) {
                                            Toast.makeText(
                                                context,
                                                "已將「${discount.title}」加入記帳本",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddShoppingCart,
                                        contentDescription = "Add deal to expense",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val nextSaved = !discount.isSaved
                                        if (dealRepository.toggleSaved(discount.id, nextSaved)) {
                                            allLoadedDeals = allLoadedDeals.map {
                                                if (it.id == discount.id) it.copy(isSaved = nextSaved) else it
                                            }
                                            Toast.makeText(
                                                context,
                                                if (nextSaved) "已收藏優惠" else "已取消收藏",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (discount.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = "Bookmark",
                                        tint = if (discount.isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.scale(bookmarkScale)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                Text(
                                    text = "特約店家：${discount.merchantName.ifBlank { "校園合作商家" }}",
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "優惠期限：${discount.validUntil ?: "依現場公告"} ｜ 本機更新：${discount.updatedAt}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
