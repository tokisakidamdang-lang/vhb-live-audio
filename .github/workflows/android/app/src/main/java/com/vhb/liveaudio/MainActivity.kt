package com.vhb.liveaudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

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
    var pendingEmail by remember { mutableStateOf("") }
    var selectedRoom by remember { mutableStateOf<RoomItem?>(null) }
    var currentRole by remember { mutableStateOf(RoomRole.LISTENER) }

    val rooms = remember {
        mutableStateListOf(
            RoomItem("1", "Ôn thi Kinh tế vi mô", "Học tập", "", 12, 50, false, "", VhbNavy),
            RoomItem("2", "Chill cuối tuần", "Âm nhạc", "", 38, 50, false, "", Color(0xFF0E7A6D)),
            RoomItem("3", "Phòng kín K18", "Tâm sự", "", 7, 50, true, "VHB123", Color(0xFFB55D12)),
            RoomItem("4", "Săn rank đêm", "Game", "", 50, 50, false, "", Color(0xFFC2185B))
        )
    }

    when (currentScreen) {
        "M01" -> LoginScreen(
            onLoginSuccess = { currentScreen = "M06" },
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
            onJoinRoom = { room, role ->
                selectedRoom = room
                currentRole = role
                currentScreen = "M09"
            },
            onCreateRoomClick = { currentScreen = "M07" },
            onLogout = { currentScreen = "M01" }
        )
        "M07" -> CreateRoomScreen(
            onBack = { currentScreen = "M06" },
            onRoomCreated = { newRoom ->
                rooms.add(0, newRoom)
                selectedRoom = newRoom
                currentRole = RoomRole.HOST
                currentScreen = "M09"
            }
        )
        "M09" -> selectedRoom?.let { room ->
            RoomScreen(
                room = room,
                initialRole = currentRole,
                onLeave = { currentScreen = "M06" }
            )
        }
    }
}
