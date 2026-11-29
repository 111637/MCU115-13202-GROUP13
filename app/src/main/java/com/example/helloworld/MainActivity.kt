package com.example.helloworld

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.helloworld.data.Car
import com.example.helloworld.data.CarDatabaseHelper
import com.example.helloworld.ui.theme.HelloWorldTheme

class MainActivity : ComponentActivity() {
    private lateinit var dbHelper: CarDatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dbHelper = CarDatabaseHelper(this)

        // 如果資料庫是空的，自動加入幾筆範例車輛資料
        if (dbHelper.getAllCars().isEmpty()) {
            dbHelper.insertCar(Car("Toyota", "RAV4", 2022, 780000))
            dbHelper.insertCar(Car("Honda", "CR-V", 2021, 720000))
            dbHelper.insertCar(Car("BMW", "X3", 2020, 1250000))
            dbHelper.insertCar(Car("Porsche", "Macan", 2023, 2480000))
        }

        enableEdgeToEdge()
        setContent {
            HelloWorldTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    CarAppScreen(
                        dbHelper = dbHelper,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarAppScreen(dbHelper: CarDatabaseHelper, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var carList by remember { mutableStateOf(dbHelper.getAllCars()) }

    // 重新整理資料列表
    fun refreshData() {
        carList = if (searchQuery.isBlank()) {
            dbHelper.getAllCars()
        } else {
            dbHelper.searchCars(searchQuery)
        }
    }

    // 對話框狀態
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCar by remember { mutableStateOf<Car?>(null) } // 非空代表正在修改

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("二手車商車輛資料庫", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { 
                editingCar = null
                showAddDialog = true 
            }) {
                Icon(Icons.Default.Add, contentDescription = "新增車輛")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // 查詢 (Search / Query Bar)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { 
                    searchQuery = it
                    refreshData()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("查詢廠牌或車型") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "查詢") },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 車輛列表
            if (carList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("查無車輛資料，請點擊右下角新增", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(carList, key = { it.brand }) { car ->
                        CarItemCard(
                            car = car,
                            onEdit = {
                                editingCar = car
                                showAddDialog = true
                            },
                            onDelete = {
                                val deletedCount = dbHelper.deleteCar(car.brand)
                                if (deletedCount > 0) {
                                    Toast.makeText(context, "已刪除: ${car.brand}", Toast.LENGTH_SHORT).show()
                                    refreshData()
                                } else {
                                    Toast.makeText(context, "刪除失敗", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // 新增 / 修改對話框 (Add / Update Dialog)
    if (showAddDialog) {
        CarDialog(
            carToEdit = editingCar,
            onDismiss = { showAddDialog = false },
            onSave = { brand, model, year, price ->
                if (brand.isBlank() || model.isBlank()) {
                    Toast.makeText(context, "廠牌與車型不能為空", Toast.LENGTH_SHORT).show()
                    return@CarDialog
                }
                if (editingCar == null) {
                    // 新增 (Add)
                    val newCar = Car(brand, model, year, price)
                    val success = dbHelper.insertCar(newCar)
                    if (success) {
                        Toast.makeText(context, "新增成功！", Toast.LENGTH_SHORT).show()
                        refreshData()
                        showAddDialog = false
                    } else {
                        Toast.makeText(context, "新增失敗，該廠牌 (Primary Key) 可能已存在", Toast.LENGTH_LONG).show()
                    }
                } else {
                    // 修改 (Update)
                    val updatedCar = Car(brand, model, year, price)
                    val rows = dbHelper.updateCar(updatedCar)
                    if (rows > 0) {
                        Toast.makeText(context, "修改成功！", Toast.LENGTH_SHORT).show()
                        refreshData()
                        showAddDialog = false
                    } else {
                        Toast.makeText(context, "修改失敗", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

@Composable
fun CarItemCard(car: Car, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${car.brand} - ${car.model}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "年份: ${car.year} 年  |  價格: $ ${car.price} 元",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "修改", tint = MaterialTheme.colorScheme.secondary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "刪除", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun CarDialog(
    carToEdit: Car?,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Long) -> Unit
) {
    var brand by remember { mutableStateOf(carToEdit?.brand ?: "") }
    var model by remember { mutableStateOf(carToEdit?.model ?: "") }
    var yearStr by remember { mutableStateOf(carToEdit?.year?.toString() ?: "") }
    var priceStr by remember { mutableStateOf(carToEdit?.price?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (carToEdit == null) "新增車輛資料" else "修改車輛資料") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("車子廠牌 (Primary Key)") },
                    enabled = carToEdit == null, // 廠牌為主鍵，修改時不可更改廠牌
                    singleLine = true
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("車型") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = yearStr,
                    onValueChange = { yearStr = it },
                    label = { Text("年份 (例如: 2022)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it },
                    label = { Text("價格 (例如: 800000)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val year = yearStr.toIntOrNull() ?: 2023
                val price = priceStr.toLongOrNull() ?: 0L
                onSave(brand.trim(), model.trim(), year, price)
            }) {
                Text("儲存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
