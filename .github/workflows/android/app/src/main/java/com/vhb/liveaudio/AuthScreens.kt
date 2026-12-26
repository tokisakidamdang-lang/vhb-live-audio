package com.vhb.liveaudio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

internal val EMAIL_REGEX = Regex("""^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

internal fun isValidEmail(email: String): Boolean {
    val trimmed = email.trim()
    if (trimmed.contains("..") || trimmed.contains(" ")) return false
    return EMAIL_REGEX.matches(trimmed)
}

@Composable
fun LoginScreen(
    onLoginSuccess: (AuthUser) -> Unit,
    onGoToRegister: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(VhbBg).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("VHB Live Audio", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = VhbNavy)
        Text("Đăng nhập bằng Email / Gmail", color = Color.Gray, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; errorMessage = "" },
            label = { Text("Email / Gmail") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMessage = "" },
            label = { Text("Mật khẩu") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorMessage, color = Color.Red, fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                when {
                    email.isBlank() || password.isBlank() -> {
                        errorMessage = "Vui lòng nhập đủ email và mật khẩu"
                        return@Button
                    }
                    !isValidEmail(email) -> {
                        errorMessage = "Email không hợp lệ"
                        return@Button
                    }
                }
                isLoading = true
                scope.launch {
                    val res = NetworkClient.login(email.trim(), password)
                    isLoading = false
                    res.onSuccess { onLoginSuccess(it) }
                        .onFailure { errorMessage = it.message ?: "Đăng nhập thất bại" }
                }
            },
            enabled = !isLoading,
            colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text(if (isLoading) "Đang đăng nhập..." else "Đăng nhập", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onGoToRegister) {
            Text("Chưa có tài khoản? Đăng ký ngay", color = VhbNavy)
        }
    }
}

@Composable
fun RegisterScreen(
    onRegisterSuccess: (AuthUser) -> Unit,
    onBackToLogin: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var faculty by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(VhbBg).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Tạo tài khoản mới", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = VhbNavy)
        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 50) { name = it; errorMessage = "" } },
            label = { Text("Tên hiển thị (tối đa 50 ký tự)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = faculty,
            onValueChange = { if (it.length <= 80) { faculty = it; errorMessage = "" } },
            label = { Text("Khoa (VD: Công nghệ thông tin, Kinh tế...)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; errorMessage = "" },
            label = { Text("Email / Gmail") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMessage = "" },
            label = { Text("Mật khẩu (tối thiểu 6 ký tự)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMessage.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorMessage, color = Color.Red, fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                when {
                    name.isBlank() -> errorMessage = "Vui lòng nhập tên hiển thị"
                    name.trim().length > 50 -> errorMessage = "Tên hiển thị tối đa 50 ký tự"
                    faculty.isBlank() -> errorMessage = "Vui lòng nhập tên Khoa"
                    !isValidEmail(email) -> errorMessage = "Email không hợp lệ"
                    password.isBlank() || password.trim().length < 6 ->
                        errorMessage = "Mật khẩu phải từ 6 ký tự trở lên và không chỉ gồm khoảng trắng"
                    else -> {
                        isLoading = true
                        scope.launch {
                            val res = NetworkClient.register(email.trim(), password, name.trim(), faculty.trim())
                            isLoading = false
                            res.onSuccess { onRegisterSuccess(it) }
                                .onFailure { errorMessage = it.message ?: "Đăng ký thất bại" }
                        }
                    }
                }
            },
            enabled = !isLoading,
            colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text(if (isLoading) "Đang tạo..." else "Đăng ký", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onBackToLogin) {
            Text("Quay lại Đăng nhập", color = VhbNavy)
        }
    }
}
