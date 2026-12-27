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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ShoppingCart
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.data.ExpenseRepository
import com.example.app.database.DatabaseHelper
import com.example.app.model.Expense
import com.example.app.model.User
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseScreen(
    currentUser: User?,
    expenseRepository: ExpenseRepository
) {
    val context = LocalContext.current

    var expensesList by remember { mutableStateOf(expenseRepository.getExpenses(currentUser?.id)) }
    LaunchedEffect(currentUser?.id) {
        expensesList = expenseRepository.getExpenses(currentUser?.id)
    }

    var formExpanded by remember { mutableStateOf(true) }
    var titleInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    val categories = listOf("餐飲", "教科書", "校園交通", "生活雜費", "娛樂影音", "其他")
    var selectedCategory by remember { mutableStateOf(categories[0]) }
    var categoryExpanded by remember { mutableStateOf(false) }

    val paymentMethods = listOf("現金", "悠遊卡", "行動支付", "信用卡")
    var selectedPayment by remember { mutableStateOf(paymentMethods[0]) }
    var paymentExpanded by remember { mutableStateOf(false) }

    // Linked filter Dropdowns: Category -> available Payment Methods in that category
    val filterCategoryOptions = remember(expensesList) {
        listOf("全部分類") + expensesList.map { it.category }.distinct()
    }
    var filterCategory by remember { mutableStateOf("全部分類") }
    var filterCatExpanded by remember { mutableStateOf(false) }

    val filterPaymentOptions = remember(expensesList, filterCategory) {
        val scoped = if (filterCategory == "全部分類") expensesList else expensesList.filter { it.category == filterCategory }
        listOf("全部付款") + scoped.map { it.paymentMethod }.distinct()
    }
    var filterPayment by remember { mutableStateOf("全部付款") }
    var filterPayExpanded by remember { mutableStateOf(false) }

    val filteredExpenses = remember(expensesList, filterCategory, filterPayment) {
        expensesList.filter { item ->
            (filterCategory == "全部分類" || item.category == filterCategory) &&
                (filterPayment == "全部付款" || item.paymentMethod == filterPayment)
        }
    }

    val addInteraction = remember { MutableInteractionSource() }
    val isAddPressed by addInteraction.collectIsPressedAsState()
    val addScale by animateFloatAsState(
        targetValue = if (isAddPressed) 0.96f else 1f,
        animationSpec = tween(120),
        label = "AddExpenseScale"
    )

    fun refreshExpenses() {
        expensesList = expenseRepository.getExpenses(currentUser?.id)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        val totalSpent = filteredExpenses.sumOf { it.amount }
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.ShoppingCart,
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("校園記帳本與關聯資料庫", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    AnimatedContent(
                        targetState = String.format(Locale.getDefault(), "%.1f", totalSpent),
                        label = "TotalSpentAnim"
                    ) { formatted ->
                        Text(
                            text = "篩選支出合計：$ $formatted 元（${currentUser?.username ?: "全部帳號"}）",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Collapsible Add Form Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("新增消費紀錄", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = { formExpanded = !formExpanded }) {
                        Icon(
                            imageVector = if (formExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle form"
                        )
                    }
                }

                AnimatedVisibility(
                    visible = formExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text("消費項目 (例如: 校園便當)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = { amountInput = it },
                                label = { Text("金額 ($)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            ExposedDropdownMenuBox(
                                expanded = categoryExpanded,
                                onExpandedChange = { categoryExpanded = !categoryExpanded },
                                modifier = Modifier.weight(1.2f)
                            ) {
                                OutlinedTextField(
                                    value = selectedCategory,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("分類") },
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
                                    categories.forEach { category ->
                                        DropdownMenuItem(
                                            text = { Text(category) },
                                            onClick = {
                                                selectedCategory = category
                                                categoryExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = paymentExpanded,
                                onExpandedChange = { paymentExpanded = !paymentExpanded },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = selectedPayment,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("付款方式") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = paymentExpanded)
                                    },
                                    modifier = Modifier
                                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = paymentExpanded,
                                    onDismissRequest = { paymentExpanded = false }
                                ) {
                                    paymentMethods.forEach { method ->
                                        DropdownMenuItem(
                                            text = { Text(method) },
                                            onClick = {
                                                selectedPayment = method
                                                paymentExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it },
                                label = { Text("備註 / 店家") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val amount = amountInput.toDoubleOrNull()
                                    if (titleInput.isBlank() || amount == null || amount <= 0) {
                                        Toast.makeText(context, "請輸入有效的消費名稱與正確金額", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    val newExpense = Expense(
                                        userId = currentUser?.id ?: 0L,
                                        title = titleInput.trim(),
                                        amount = amount,
                                        category = selectedCategory,
                                        paymentMethod = selectedPayment,
                                        date = DatabaseHelper.todayDate(),
                                        note = noteInput.trim()
                                    )
                                    expenseRepository.addExpense(newExpense)
                                    refreshExpenses()
                                    titleInput = ""
                                    amountInput = ""
                                    noteInput = ""
                                    Toast.makeText(context, "已寫入 SQLite Expenses 資料表", Toast.LENGTH_SHORT).show()
                                },
                                interactionSource = addInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .scale(addScale)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("新增紀錄")
                            }
                            OutlinedButton(
                                onClick = {
                                    titleInput = ""
                                    amountInput = ""
                                    noteInput = ""
                                },
                                modifier = Modifier.weight(0.8f)
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("清空")
                            }
                        }
                    }
                }
            }
        }

        // Linked Filter Dropdowns for History List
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
                                filterPayment = "全部付款"
                                filterCatExpanded = false
                            }
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = filterPayExpanded,
                onExpandedChange = { filterPayExpanded = !filterPayExpanded },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = filterPayment,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("聯動付款方式") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = filterPayExpanded)
                    },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = filterPayExpanded,
                    onDismissRequest = { filterPayExpanded = false }
                ) {
                    filterPaymentOptions.forEach { pay ->
                        DropdownMenuItem(
                            text = { Text(pay) },
                            onClick = {
                                filterPayment = pay
                                filterPayExpanded = false
                            }
                        )
                    }
                }
            }
        }

        Text(
            text = "歷史消費紀錄 (${filteredExpenses.size} / ${expensesList.size} 筆)",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(filteredExpenses, key = { it.id }) { expense ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(expense.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                if (expense.dealId != null) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Text(
                                            text = "優惠 #${expense.dealId}",
                                            fontSize = 10.sp,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "分類：${expense.category} | ${expense.paymentMethod} | ${expense.date}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.outline
                            )
                            if (expense.note.isNotBlank()) {
                                Text("備註：${expense.note}", fontSize = 12.sp)
                            }
                        }
                        Text(
                            text = "$ ${expense.amount}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = {
                                expenseRepository.deleteExpense(expense.id)
                                refreshExpenses()
                                Toast.makeText(context, "已從資料庫刪除紀錄", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
