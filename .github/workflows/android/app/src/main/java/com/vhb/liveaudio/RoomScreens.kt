package com.vhb.liveaudio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.livekit.android.LiveKit
import kotlinx.coroutines.launch

@Composable
fun RoomScreen(
    room: RoomItem,
    initialRole: RoomRole,
    currentUserName: String,
    livekitUrl: String,
    livekitToken: String,
    onLeave: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var myRole by remember { mutableStateOf(initialRole) }
    var isMicOn by remember { mutableStateOf(false) }
    var audioStatus by remember { mutableStateOf("Đang kết nối âm thanh...") }
    var chatInput by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf<ChatMsg>() }

    // Khởi tạo đối tượng phòng LiveKit
    val lkRoom = remember { LiveKit.create(appContext = context.applicationContext) }

    // Xin quyền Micro khi cần bật mic
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scope.launch {
                try {
                    lkRoom.localParticipant.setMicrophoneEnabled(true)
                    isMicOn = true
                } catch (e: Exception) {
                    audioStatus = "Lỗi bật mic: ${e.message}"
                }
            }
        } else {
            audioStatus = "Chưa cấp quyền Micro"
        }
    }

    // Kết nối LiveKit Audio + Socket.IO Chat khi vào phòng, tự ngắt khi rời phòng
    LaunchedEffect(room.id, livekitToken) {
        NetworkClient.connectChat(room.id) { msg ->
            messages.add(msg)
        }
        try {
            if (livekitUrl.isNotBlank() && livekitToken.isNotBlank()) {
                lkRoom.connect(url = livekitUrl, token = livekitToken)
                audioStatus = "Đã kết nối âm thanh"
                if (myRole != RoomRole.LISTENER) {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        lkRoom.localParticipant.setMicrophoneEnabled(true)
                        isMicOn = true
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            } else {
                audioStatus = "Chế độ offline (chưa có token)"
            }
        } catch (e: Exception) {
            audioStatus = "Lỗi âm thanh: ${e.message}"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            NetworkClient.disconnectChat()
            lkRoom.disconnect()
            lkRoom.release()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(VhbBg).padding(20.dp)) {
        // Header phòng
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(room.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${room.topic} · Vai trò: ${myRole.label} · $audioStatus",
                    color = if (audioStatus.contains("Đã kết nối")) VhbGreen else Color.Gray,
                    fontSize = 12.sp
                )
            }
            OutlinedButton(
                onClick = {
                    NetworkClient.disconnectChat()
                    lkRoom.disconnect()
                    onLeave()
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Rời", color = VhbNavy, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Hiển thị trạng thái bản thân
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .border(
                        width = if (isMicOn) 3.dp else 0.dp,
                        color = if (isMicOn) VhbGreen else Color.Transparent,
                        shape = CircleShape
                    )
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(VhbNavy),
                contentAlignment = Alignment.Center
            ) {
                Text(currentUserName.first().uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text("$currentUserName (Bạn)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    if (isMicOn) "Mic đang bật (đang phát tiếng)" else "Mic đang tắt",
                    fontSize = 13.sp,
                    color = if (isMicOn) VhbGreen else Color.Gray
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text("Chat thời gian thực · tối đa 300 ký tự", color = Color.Gray, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { msg ->
                Surface(color = Color.White, shape = RoundedCornerShape(14.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text("${msg.sender}: ", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = VhbNavy)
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
                    val text = chatInput.trim()
                    if (text.isNotEmpty()) {
                        NetworkClient.sendChat(room.id, currentUserName, text)
                        chatInput = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Gửi") }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Thanh điều khiển Mic thật
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (myRole != RoomRole.LISTENER) {
                Button(
                    onClick = {
                        val targetState = !isMicOn
                        if (targetState) {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasMic) {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                return@Button
                            }
                        }
                        scope.launch {
                            try {
                                lkRoom.localParticipant.setMicrophoneEnabled(targetState)
                                isMicOn = targetState
                            } catch (e: Exception) {
                                audioStatus = "Lỗi mic: ${e.message}"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (isMicOn) VhbGreen else Color.Gray),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(if (isMicOn) "Đang bật Mic" else "Đang tắt Mic", fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = { NetworkClient.sendChat(room.id, currentUserName, "✋ Xin quyền nói") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Xin quyền nói", color = VhbNavy) }
            }

            OutlinedButton(
                onClick = { NetworkClient.sendChat(room.id, currentUserName, "👍") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp)
            ) { Text("👍", fontSize = 18.sp) }
        }
    }
}
