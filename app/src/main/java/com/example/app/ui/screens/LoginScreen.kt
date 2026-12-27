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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.app.data.AuthRepository
import com.example.app.model.AuthResult
import com.example.app.model.User
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    currentUser: User?,
    authRepository: AuthRepository,
    loginAtWallTimeMs: Long,
    onAuthChanged: (User?) -> Unit
) {
    val context = LocalContext.current

    var isRegisterMode by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Linked Dropdowns: College -> Department / Role
    val collegeDeptMap = remember {
        linkedMapOf(
            "電資學院" to listOf("資工系", "電機系", "通訊系"),
            "管理學院" to listOf("資管系", "企管系", "財金系"),
            "理學院" to listOf("應用數學系", "物理系", "化學系"),
            "其他／教職員" to listOf("大學部", "碩士班", "博士班", "教職員")
        )
    }
    val collegeOptions = collegeDeptMap.keys.toList()
    var selectedCollege by remember { mutableStateOf(collegeOptions[0]) }
    var collegeExpanded by remember { mutableStateOf(false) }

    val availableDepts = collegeDeptMap[selectedCollege] ?: listOf("大學部")
    var selectedDept by remember { mutableStateOf(availableDepts[0]) }
    var deptExpanded by remember { mutableStateOf(false) }

    val submitInteraction = remember { MutableInteractionSource() }
    val isSubmitPressed by submitInteraction.collectIsPressedAsState()
    val submitScale by animateFloatAsState(
        targetValue = if (isSubmitPressed) 0.96f else 1f,
        animationSpec = tween(120),
        label = "SubmitButtonScale"
    )

    val formattedLoginTime = remember(loginAtWallTimeMs) {
        if (loginAtWallTimeMs > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(loginAtWallTimeMs))
        } else {
            "尚未記錄"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "User Avatar",
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "校園記帳與優惠比價助手",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = if (currentUser != null) "已登入：${currentUser.username} (${currentUser.roleDept})" else "帳號登入與本機 Session 管理",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }

        AnimatedContent(
            targetState = currentUser != null,
            transitionSpec = {
                fadeIn(tween(260)) togetherWith fadeOut(tween(200))
            },
            label = "AuthStateTransition"
        ) { isLoggedIn ->
            if (isLoggedIn && currentUser != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("當前本機 Session 資訊", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("使用者 ID：${currentUser.id}")
                        Text("帳號名稱：${currentUser.username}")
                        Text("電子郵件：${currentUser.email}")
                        Text("學院／系所身分：${currentUser.roleDept}")
                        Text("Session 建立時間：$formattedLoginTime", color = MaterialTheme.colorScheme.outline, fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                authRepository.logout()
                                onAuthChanged(null)
                                usernameInput = ""
                                passwordInput = ""
                                emailInput = ""
                                errorMessage = null
                                Toast.makeText(context, "已登出並清除本機 Session", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("登出並清除 Session (Logout)")
                        }
                    }
                }
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        AnimatedContent(
                            targetState = isRegisterMode,
                            label = "FormModeTransition"
                        ) { registering ->
                            Text(
                                text = if (registering) "註冊新學生帳號" else "學生會員登入",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = {
                                usernameInput = it
                                errorMessage = null
                            },
                            label = { Text("使用者帳號 (Username)") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = {
                                passwordInput = it
                                errorMessage = null
                            },
                            label = { Text("密碼 (Password)") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        AnimatedVisibility(
                            visible = isRegisterMode,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = emailInput,
                                    onValueChange = {
                                        emailInput = it
                                        errorMessage = null
                                    },
                                    label = { Text("電子郵件 (Email)") },
                                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Parent Dropdown: College
                                ExposedDropdownMenuBox(
                                    expanded = collegeExpanded,
                                    onExpandedChange = { collegeExpanded = !collegeExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = selectedCollege,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("學院（聯動系所選單）") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = collegeExpanded)
                                        },
                                        modifier = Modifier
                                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = collegeExpanded,
                                        onDismissRequest = { collegeExpanded = false }
                                    ) {
                                        collegeOptions.forEach { college ->
                                            DropdownMenuItem(
                                                text = { Text(college) },
                                                onClick = {
                                                    selectedCollege = college
                                                    selectedDept = collegeDeptMap[college]?.firstOrNull() ?: "大學部"
                                                    collegeExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Child Dropdown: Department / Role filtered by selected College
                                ExposedDropdownMenuBox(
                                    expanded = deptExpanded,
                                    onExpandedChange = { deptExpanded = !deptExpanded }
                                ) {
                                    OutlinedTextField(
                                        value = selectedDept,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("系所／身分") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptExpanded)
                                        },
                                        modifier = Modifier
                                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = deptExpanded,
                                        onDismissRequest = { deptExpanded = false }
                                    ) {
                                        availableDepts.forEach { dept ->
                                            DropdownMenuItem(
                                                text = { Text(dept) },
                                                onClick = {
                                                    selectedDept = dept
                                                    deptExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                            Text(
                                text = errorMessage ?: "",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                val result = if (isRegisterMode) {
                                    authRepository.register(
                                        username = usernameInput,
                                        password = passwordInput,
                                        email = emailInput,
                                        roleDept = "$selectedCollege / $selectedDept"
                                    )
                                } else {
                                    authRepository.login(
                                        username = usernameInput,
                                        password = passwordInput
                                    )
                                }

                                when (result) {
                                    is AuthResult.Success -> {
                                        errorMessage = null
                                        passwordInput = ""
                                        onAuthChanged(result.user)
                                        val msg = if (isRegisterMode) {
                                            "註冊成功並已自動登入：${result.user.username}"
                                        } else {
                                            "登入成功！歡迎 ${result.user.username}"
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        isRegisterMode = false
                                    }

                                    is AuthResult.Error -> {
                                        errorMessage = result.message
                                    }
                                }
                            },
                            interactionSource = submitInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .scale(submitScale)
                        ) {
                            Text(if (isRegisterMode) "完成註冊並登入" else "登入系統 (Login)")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = {
                                isRegisterMode = !isRegisterMode
                                errorMessage = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isRegisterMode) "切換至 登入模式" else "沒有帳號？按此註冊新帳號")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "💡 預設測試帳號 [ student ] ／ 密碼 [ 1234 ]（加鹽 SHA-256 雜湊）",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }
    }
}
