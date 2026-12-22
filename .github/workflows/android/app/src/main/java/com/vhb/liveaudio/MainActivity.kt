package com.vhb.liveaudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val VhbNavy = Color(0xFF1F327A)
val VhbGold = Color(0xFFD9A326)
val VhbBg = Color(0xFFF7F8FC)
val VhbGreen = Color(0xFF2E9E5B)

data class RoomItem(
    val id: String,
    val name: String,
    val topic: String,
    val currentUsers: Int,
    val maxUsers: Int = 50,
    val isPrivate: Boolean = false,
    val color: Color
)

data class ChatMsg(val sender: String, val text: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                VhbLiveAudioApp()
            }
        }
    }
}

@Composable
fun VhbLiveAudioApp() {
    var currentScreen by remember { mutableStateOf("M01") }
    var selectedRoom by remember { mutableStateOf<RoomItem?>(null) }

    when (currentScreen) {
        "M01" -> LoginScreen(
            onLoginSuccess = { currentScreen = "M06" }
        )
        "M06" -> HomeScreen(
            onJoinRoom = { room ->
                selectedRoom = room
                currentScreen = "M09"
            }
        )
        "M09" -> selectedRoom?.let { room ->
            RoomScreen(
                room = room,
                onLeave = { currentScreen = "M06" }
            )
        }
    }
}

@Composable
fun LoginScreen(onLoginSuccess: () -> Unit) {
    var email by remember { mutableStateOf("linh@vhb.edu.vn") }
    var password by remember { mutableStateOf("123456") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VhbBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = VhbGold,
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                )
                .padding(bottom = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = VhbNavy,
                        shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)
                    )
                    .padding(horizontal = 24.dp, vertical = 48.dp)
            ) {
                Text(
                    text = "VHB Live Audio",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Phòng trò chuyện audio dành cho sinh viên Trường Đại học Victoria Hòa Bình",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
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
                Text(errorMessage!!, color = Color(0xFFD32F2F), fontSize = 13.sp)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    if (email.isBlank() || password.isBlank()) {
                        errorMessage = "Vui lòng nhập đầy đủ email và mật khẩu"
                    } else {
                        onLoginSuccess()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Đăng nhập", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun HomeScreen(onJoinRoom: (RoomItem) -> Unit) {
    val topics = listOf("Tất cả", "Học tập", "Âm nhạc", "Tâm sự", "Game")
    var selectedTopic by remember { mutableStateOf("Tất cả") }
    var searchQuery by remember { mutableStateOf("") }

    val sampleRooms = remember {
        listOf(
            RoomItem("1", "Ôn thi Kinh tế vi mô", "Học tập", 12, 50, false, VhbNavy),
            RoomItem("2", "Chill cuối tuần", "Âm nhạc", 38, 50, false, Color(0xFF0E7A6D)),
            RoomItem("3", "Phòng kín K18", "Tâm sự", 7, 50, true, Color(0xFFB55D12)),
            RoomItem("4", "Săn rank đêm", "Game", 50, 50, false, Color(0xFFC2185B))
        )
    }

    val filteredRooms = sampleRooms.filter {
        (selectedTopic == "Tất cả" || it.topic == selectedTopic) &&
                (searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true))
    }

    Column(modifier = Modifier.fillMaxSize().background(VhbBg)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(VhbGold, RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                .padding(bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VhbNavy, RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Xin chào, Linh · Khoa Kinh tế", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Phòng đang mở", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFC2185B)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("L", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(modifier = Modifier.padding(16.dp).weight(1f)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm theo tên hoặc chủ đề") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(topics) { topic ->
                    val isSelected = topic == selectedTopic
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) VhbNavy else Color(0xFFE6EAF5))
                            .clickable { selectedTopic = topic }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = topic,
                            color = if (isSelected) Color.White else VhbNavy,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(filteredRooms) { room ->
                    val isFull = room.currentUsers >= room.maxUsers
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isFull) { onJoinRoom(room) }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(CircleShape).background(room.color),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(room.name.first().toString(), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                val sub = buildString {
                                    append(room.topic)
                                    if (room.isPrivate) append(" · Riêng tư")
                                    if (isFull) append(" · Đầy")
                                }
                                Text(sub, color = Color.Gray, fontSize = 13.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFE6EAF5))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("${room.currentUsers}/${room.maxUsers}", color = VhbNavy, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomScreen(room: RoomItem, onLeave: () -> Unit) {
    var chatInput by remember { mutableStateOf("") }
    var isRequestingSpeak by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(
            ChatMsg("An", "Chào mọi người"),
            ChatMsg("Bình", "Nghe rõ không?")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VhbBg)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(room.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("${room.topic} · ${room.currentUsers}/${room.maxUsers} · Vai trò: Listener", color = Color.Gray, fontSize = 13.sp)
            }
            OutlinedButton(onClick = onLeave, shape = RoundedCornerShape(12.dp)) {
                Text("Rời", color = VhbNavy, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text("Người nói (3/8)", color = Color.Gray, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            SpeakerAvatar("H", "Host", VhbNavy, true)
            SpeakerAvatar("L", "Lan", Color(0xFF0E7A6D), false)
            SpeakerAvatar("M", "Minh", Color(0xFFB55D12), true)
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text("Chat · tối đa 300 ký tự/tin", color = Color.Gray, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { msg ->
                Surface(color = Color.White, shape = RoundedCornerShape(14.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("${msg.sender} ", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(msg.text, fontSize = 14.sp)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = chatInput,
                onValueChange = { if (it.length <= 300) chatInput = it },
                placeholder = { Text("Nhập tin nhắn...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (chatInput.isNotBlank()) {
                        messages.add(ChatMsg("Linh", chatInput.trim()))
                        chatInput = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Gửi")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { isRequestingSpeak = !isRequestingSpeak },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRequestingSpeak) Color(0xFFB55D12) else VhbNavy
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text(if (isRequestingSpeak) "Hủy yêu cầu" else "Xin quyền nói")
            }
            OutlinedButton(
                onClick = { messages.add(ChatMsg("Linh", "👍")) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("Cảm xúc", color = VhbNavy)
            }
        }
    }
}

@Composable
fun SpeakerAvatar(initial: String, name: String, bgColor: Color, isSpeaking: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .border(
                    width = if (isSpeaking) 3.dp else 0.dp,
                    color = if (isSpeaking) VhbGreen else Color.Transparent,
                    shape = CircleShape
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Text(initial, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text(
            text = if (isSpeaking) "Đang nói" else "Tắt mic",
            fontSize = 11.sp,
            color = if (isSpeaking) VhbGreen else Color.Gray
        )
    }
}
