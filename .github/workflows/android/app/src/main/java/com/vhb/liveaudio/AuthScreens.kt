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
import kotlinx.coroutines.delay

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onGoToRegister: () -> Unit
) {
    var email by remember { mutableStateOf("linh@vhb.edu.vn") }
    var password by remember { mutableStateOf("123456") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(VhbBg)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(VhbGold, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .padding(bottom = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VhbNavy, RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                    .padding(horizontal = 24.dp, vertical = 48.dp)
            ) {
                Text("VHB Live Audio", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Phòng trò chuyện audio dành cho sinh viên Trường Đại học Victoria Hòa Bình",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; errorMessage = null },
                placeholder = { Text("Email trường") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorMessage = null },
                placeholder = { Text("Mật khẩu") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(errorMessage!!, color = VhbRed, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
            }
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    when {
                        email.isBlank() || password.isBlank() -> errorMessage = "Vui lòng nhập đầy đủ email và mật khẩu"
                        !email.contains("@") -> errorMessage = "Email không hợp lệ"
                        else -> onLoginSuccess()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Đăng nhập", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { errorMessage = "Liên hệ quản trị viên để cấp lại mật khẩu" }) {
                    Text("Quên mật khẩu?", color = VhbNavy, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onGoToRegister) {
                    Text("Đăng ký", color = VhbNavy, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun RegisterScreen(
    onRegisterSuccess: (String) -> Unit,
    onBackToLogin: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(VhbBg).padding(24.dp)) {
        Spacer(modifier = Modifier.height(24.dp))
        Text("Tạo tài khoản", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = VhbNavy)
        Spacer(modifier = Modifier.height(6.dp))
        Text("Dùng email trường để đăng ký", color = Color.Gray, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it; errorMessage = null },
            label = { Text("Email trường") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMessage = null },
            label = { Text("Mật khẩu") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; errorMessage = null },
            label = { Text("Nhập lại mật khẩu") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(errorMessage!!, color = VhbRed, fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                when {
                    !email.endsWith(".edu.vn") -> errorMessage = "Email phải thuộc tên miền trường (.edu.vn)"
                    password.length < 6 -> errorMessage = "Mật khẩu tối thiểu 6 ký tự"
                    password != confirmPassword -> errorMessage = "Hai mật khẩu không khớp"
                    else -> onRegisterSuccess(email)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Đăng ký", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Đã có tài khoản?", color = Color.Gray)
            TextButton(onClick = onBackToLogin) {
                Text("Đăng nhập", color = VhbNavy, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun VerifyEmailScreen(
    email: String,
    onVerified: () -> Unit
) {
    var otp by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(600) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(secondsLeft) {
        if (secondsLeft > 0) {
            delay(1000)
            secondsLeft -= 1
        }
    }

    val mm = secondsLeft / 60
    val ss = secondsLeft % 60

    Column(modifier = Modifier.fillMaxSize().background(VhbBg).padding(24.dp)) {
        Spacer(modifier = Modifier.height(24.dp))
        Text("Xác thực email", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = VhbNavy)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Mã 6 chữ số đã gửi tới $email", color = Color.Gray, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = otp,
            onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) { otp = it; errorMessage = null } },
            placeholder = { Text("Nhập 6 chữ số (VD: 123456)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (secondsLeft > 0) "Mã hết hạn sau %02d:%02d".format(mm, ss) else "Mã đã hết hạn",
            color = if (secondsLeft > 0) Color.Gray else VhbRed,
            fontSize = 13.sp
        )
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorMessage!!, color = VhbRed, fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                when {
                    secondsLeft == 0 -> errorMessage = "Mã đã hết hạn, vui lòng gửi lại mã"
                    otp.length != 6 -> errorMessage = "Vui lòng nhập đủ 6 chữ số"
                    else -> onVerified()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Xác nhận", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = { secondsLeft = 600; errorMessage = null },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Gửi lại mã", color = VhbNavy, fontWeight = FontWeight.SemiBold)
        }
    }
}
