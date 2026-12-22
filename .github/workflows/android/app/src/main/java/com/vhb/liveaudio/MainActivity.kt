package com.vhb.liveaudio

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Tạo tên/email riêng cho từng máy để test nhiều điện thoại cùng lúc
    val deviceUserId = remember { (100..999).random() }
    val currentEmail = remember { "sv$deviceUserId@vhb.edu.vn" }
    val currentName = remember { "SV $deviceUserId" }

    var currentScreen by remember { mutableStateOf("M01") }
    var pendingEmail by remember { mutableStateOf("") }
    var selectedRoom by remember { mutableStateOf<RoomItem?>(null) }
    var currentRole by remember { mutableStateOf(RoomRole.LISTENER) }
    var currentLkUrl by remember { mutableStateOf("") }
    var currentLkToken by remember { mutableStateOf("") }

    val rooms = remember { mutableStateListOf<RoomItem>() }

    // Tự tải danh sách phòng thật từ Render mỗi khi mở Trang chủ (M06)
    LaunchedEffect(currentScreen) {
        if (currentScreen == "M06") {
            val serverRooms = NetworkClient.fetchRooms()
            rooms.clear()
            rooms.addAll(serverRooms)
        }
    }

    when (currentScreen) {
        "M01" -> LoginScreen(
            onLoginSuccess = {
                scope.launch {
                    NetworkClient.login(currentEmail, currentName)
                    currentScreen = "M06"
                }
            },
            onGoToRegister = { currentScreen = "M02" }
        )
        "M02" -> RegisterScreen(
            onRegisterSuccess = { email ->
                pendingEmail = email
                currentScreen = "M03"
            },
            onBackToLogin = { currentScreen = "M01" }
        )
        "M03" -> VerifyEmailScreen(
            email = pendingEmail,
            onVerified = { currentScreen = "M06" }
        )
        "M06" -> MainHomeScreen(
            rooms = rooms,
            onJoinRoom = { room, _ ->
                scope.launch {
                    val res = NetworkClient.joinRoom(room.id, currentEmail, currentName)
                    res.onSuccess { joined ->
                        selectedRoom = joined.room
                        currentRole = RoomRole.LISTENER
                        currentLkUrl = joined.livekitUrl
                        currentLkToken = joined.token
                        currentScreen = "M09"
                    }.onFailure {
                        Toast.makeText(context, it.message ?: "Lỗi vào phòng", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onCreateRoomClick = { currentScreen = "M07" },
            onLogout = { currentScreen = "M01" }
        )
        "M07" -> CreateRoomScreen(
            onBack = { currentScreen = "M06" },
            onRoomCreated = { newRoom ->
                scope.launch {
                    val res = NetworkClient.createRoom(
                        name = newRoom.name,
                        topic = newRoom.topic,
                        hostEmail = currentEmail,
                        hostName = currentName,
                        isPrivate = newRoom.isPrivate
                    )
                    res.onSuccess { created ->
                        selectedRoom = created.room
                        currentRole = RoomRole.HOST
                        currentLkUrl = created.livekitUrl
                        currentLkToken = created.token
                        currentScreen = "M09"
                    }.onFailure {
                        Toast.makeText(context, it.message ?: "Lỗi tạo phòng", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
        "M09" -> selectedRoom?.let { room ->
            RoomScreen(
                room = room,
                initialRole = currentRole,
                currentUserName = currentName,
                livekitUrl = currentLkUrl,
                livekitToken = currentLkToken,
                onLeave = { currentScreen = "M06" }
            )
        }
    }
}
