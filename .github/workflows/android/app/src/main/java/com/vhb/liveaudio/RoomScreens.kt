package com.vhb.liveaudio

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.livekit.android.LiveKit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun RoomScreen(
    room: RoomItem,
    initialRole: RoomRole,
    currentUserEmail: String,
    currentUserName: String,
    livekitUrl: String,
    livekitToken: String,
    onLeave: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var myRole by remember { mutableStateOf(initialRole) }
    var isMicOn by remember { mutableStateOf(false) }
    var audioStatus by remember { mutableStateOf("Đang kết nối âm thanh...") }
    var chatInput by remember { mutableStateOf("") }
    var hasLeft by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<ChatMsg>() }
    val participants = remember { mutableStateListOf<RoomParticipant>() }

    val lkRoom = remember { LiveKit.create(appContext = context.applicationContext) }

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

    fun leaveCleanly() {
        if (hasLeft) return
        hasLeft = true
        scope.launch {
            NetworkClient.leaveRoom(room.id)
            NetworkClient.disconnectChat()
            lkRoom.disconnect()
            onLeave()
        }
    }

    LaunchedEffect(room.id, livekitToken) {
        NetworkClient.connectChat(
            roomId = room.id,
            userEmail = currentUserEmail,
            onMessage = { msg -> scope.launch { messages.add(msg) } },
            onParticipants = { list ->
                scope.launch {
                    participants.clear()
                    participants.addAll(list)
                }
            },
            onRoleUpdated = { email, roleStr, newToken ->
                if (email == currentUserEmail) {
                    scope.launch {
                        val isSpeaker = roleStr == "SPEAKER"
                        myRole = if (isSpeaker) RoomRole.SPEAKER else RoomRole.LISTENER
                        try {
                            lkRoom.disconnect()
                            lkRoom.connect(url = livekitUrl, token = newToken)
                            if (isSpeaker) {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    lkRoom.localParticipant.setMicrophoneEnabled(true)
                                    isMicOn = true
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                Toast.makeText(context, "Host đã cấp quyền nói cho bạn!", Toast.LENGTH_SHORT).show()
                            } else {
                                lkRoom.localParticipant.setMicrophoneEnabled(false)
                                isMicOn = false
                                Toast.makeText(context, "Host đã thu hồi quyền nói", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            audioStatus = "Lỗi đổi quyền: ${e.message}"
                        }
                    }
                }
            },
            onRoomClosed = {
                scope.launch {
                    hasLeft = true
                    Toast.makeText(context, "Host đã đóng phòng", Toast.LENGTH_SHORT).show()
                    NetworkClient.disconnectChat()
                    lkRoom.disconnect()
                    onLeave()
                }
            }
        )

        try {
            if (livekitUrl.isNotBlank() && livekitToken.isNotBlank()) {
                lkRoom.connect(url = livekitUrl, token = livekitToken)
                audioStatus = "Đã kết nối âm thanh"
                if (myRole != RoomRole.LISTENER) {
                    val hasMic = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) {
                        lkRoom.localParticipant.setMicrophoneEnabled(true)
                        isMicOn = true
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            } else {
                audioStatus = "Chế độ offline"
            }
        } catch (e: Exception) {
            audioStatus = "Lỗi âm thanh: ${e.message}"
        }
    }

    // Tự động gửi yêu cầu rời phòng khi thoát màn hình / tắt app (lỗi 4)
    DisposableEffect(Unit) {
        onDispose {
            if (!hasLeft) {
                hasLeft = true
                CoroutineScope(Dispatchers.IO).launch {
                    NetworkClient.leaveRoom(room.id)
                }
            }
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
                    "${room.topic} · ${myRole.label} · $audioStatus",
                    color = if (audioStatus.contains("Đã kết nối")) VhbGreen else Color.Gray,
                    fontSize = 12.sp
                )
            }
            OutlinedButton(onClick = { leaveCleanly() }, shape = RoundedCornerShape(12.dp)) {
                Text("Rời", color = VhbNavy, fontWeight = FontWeight.Bold)
            }
        }

        // Hiển thị mã mời cho phòng riêng tư (lỗi 2b)
        if (room.isPrivate && room.inviteCode.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = Color(0xFFE6EAF5),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Mã mời phòng riêng tư: ${room.inviteCode}",
                        color = VhbNavy,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    TextButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(room.inviteCode))
                            Toast.makeText(context, "Đã sao chép mã: ${room.inviteCode}", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text("Sao chép", color = VhbNavy, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("Thành viên trong phòng (${participants.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = VhbNavy)
        Spacer(modifier = Modifier.height(8.dp))

        // Danh sách thành viên + nút duyệt mic cho Host
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(participants) { p ->
                val isMe = p.email == currentUserEmail
                val canSpeak = p.role != "LISTENER"
                Surface(color = Color.White, shape = RoundedCornerShape(14.dp)) {
                    Column(
                        modifier = Modifier.padding(10.dp).widthIn(min = 90.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .border(if (canSpeak) 2.dp else 0.dp, if (canSpeak) VhbGreen else Color.Transparent, CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(if (p.role == "HOST") VhbNavy else Color.DarkGray),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(p.name.firstOrNull()?.uppercase() ?: "U", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(if (isMe) "${p.name} (Bạn)" else p.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(p.role, fontSize = 10.sp, color = if (canSpeak) VhbGreen else Color.Gray)

                        if (myRole == RoomRole.HOST && !isMe) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val nextRole = if (p.role == "SPEAKER") "LISTENER" else "SPEAKER"
                            Button(
                                onClick = {
                                    scope.launch {
                                        NetworkClient.setParticipantRole(room.id, p.email, nextRole)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (p.role == "SPEAKER") Color.Red else VhbGreen
                                ),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(if (p.role == "SPEAKER") "Thu mic" else "Cấp mic", fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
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

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (myRole != RoomRole.LISTENER) {
                Button(
                    onClick = {
                        val targetState = !isMicOn
                        if (targetState) {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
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
