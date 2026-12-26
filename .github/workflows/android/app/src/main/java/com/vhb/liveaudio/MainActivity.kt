package com.vhb.liveaudio

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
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

    var currentUser by remember { mutableStateOf<AuthUser?>(null) }
    var currentScreen by remember { mutableStateOf("M01") }
    var selectedRoom by remember { mutableStateOf<RoomItem?>(null) }
    var currentRole by remember { mutableStateOf(RoomRole.LISTENER) }
    var currentLkUrl by remember { mutableStateOf("") }
    var currentLkToken by remember { mutableStateOf("") }
    var roomsError by remember { mutableStateOf<String?>(null) }

    val rooms = remember { mutableStateListOf<RoomItem>() }

    suspend fun loadRooms() {
        NetworkClient.fetchRooms()
            .onSuccess { serverRooms ->
                roomsError = null
                rooms.clear()
                rooms.addAll(serverRooms)
            }
            .onFailure { err ->
                roomsError = err.message ?: "Không tải được danh sách phòng"
            }
    }

    LaunchedEffect(currentScreen) {
        if (currentScreen == "M06") {
            while (currentScreen == "M06") {
                loadRooms()
                delay(5000)
            }
        }
    }

    when (currentScreen) {
        "M01" -> LoginScreen(
            onLoginSuccess = { user ->
                currentUser = user
                currentScreen = "M06"
            },
            onGoToRegister = { currentScreen = "M02" }
        )
        "M02" -> RegisterScreen(
            onRegisterSuccess = { user ->
                currentUser = user
                Toast.makeText(context, "Đăng ký thành công!", Toast.LENGTH_SHORT).show()
                currentScreen = "M06"
            },
            onBackToLogin = { currentScreen = "M01" }
        )
        "M06" -> {
            val user = currentUser
            Column(modifier = Modifier.fillMaxSize()) {
                if (user?.role == "ADMIN") {
                    Surface(color = VhbNavy, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Chế độ Quản trị viên", color = Color.White, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { currentScreen = "ADMIN" },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White)
                            ) {
                                Text("Quản lý User", color = VhbNavy, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    MainHomeScreen(
                        userName = user?.name ?: "Người dùng",
                        userEmail = user?.email ?: "",
                        userFaculty = user?.faculty ?: "Sinh viên VHB",
                        rooms = rooms,
                        roomsError = roomsError,
                        onRefreshRooms = { scope.launch { loadRooms() } },
                        onJoinRoom = { room, _ ->
                            if (user == null) return@MainHomeScreen
                            scope.launch {
                                val res = NetworkClient.joinRoom(room.id)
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
                        onJoinByCode = { code, onError, onSuccess ->
                            scope.launch {
                                NetworkClient.joinRoomByCode(code)
                                    .onSuccess { joined ->
                                        onSuccess()
                                        selectedRoom = joined.room
                                        currentRole = RoomRole.LISTENER
                                        currentLkUrl = joined.livekitUrl
                                        currentLkToken = joined.token
                                        currentScreen = "M09"
                                    }
                                    .onFailure { err ->
                                        onError(err.message ?: "Mã mời không đúng")
                                    }
                            }
                        },
                        onProfileUpdated = { updated ->
                            currentUser = updated
                        },
                        onCreateRoomClick = { currentScreen = "M07" },
                        onLogout = {
                            NetworkClient.clearSession()
                            currentUser = null
                            currentScreen = "M01"
                        }
                    )
                }
            }
        }
        "ADMIN" -> {
            AdminPanelScreen(onBack = { currentScreen = "M06" })
        }
        "M07" -> CreateRoomScreen(
            onBack = { currentScreen = "M06" },
            onRoomCreated = { newRoom ->
                scope.launch {
                    val res = NetworkClient.createRoom(
                        name = newRoom.name,
                        topic = newRoom.topic,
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
                currentUserEmail = currentUser?.email ?: "",
                currentUserName = currentUser?.name ?: "User",
                livekitUrl = currentLkUrl,
                livekitToken = currentLkToken,
                onLeave = { currentScreen = "M06" }
            )
        }
    }
}

@Composable
fun AdminPanelScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val users = remember { mutableStateListOf<AuthUser>() }

    fun reload() {
        scope.launch {
            NetworkClient.fetchAllUsers()
                .onSuccess {
                    users.clear()
                    users.addAll(it)
                }
                .onFailure {
                    Toast.makeText(context, it.message ?: "Không tải được danh sách", Toast.LENGTH_SHORT).show()
                }
        }
    }

    LaunchedEffect(Unit) { reload() }

    Column(modifier = Modifier.fillMaxSize().background(VhbBg).padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Quản trị tài khoản", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = VhbNavy)
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp)) {
                Text("Quay lại", color = VhbNavy)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(users) { u ->
                Surface(color = Color.White, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${u.name} (${u.role})", fontWeight = FontWeight.Bold)
                            Text(u.email, fontSize = 13.sp, color = Color.Gray)
                            if (u.isLocked) Text("Đang bị khóa", fontSize = 12.sp, color = Color.Red)
                        }
                        if (u.role != "ADMIN") {
                            Button(
                                onClick = {
                                    scope.launch {
                                        NetworkClient.toggleLockUser(u.email, !u.isLocked)
                                            .onSuccess {
                                                Toast.makeText(context, if (!u.isLocked) "Đã khóa" else "Đã mở khóa", Toast.LENGTH_SHORT).show()
                                                reload()
                                            }
                                            .onFailure {
                                                Toast.makeText(context, it.message ?: "Thao tác thất bại", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (u.isLocked) VhbGreen else Color.Red
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(if (u.isLocked) "Mở khóa" else "Khóa", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
