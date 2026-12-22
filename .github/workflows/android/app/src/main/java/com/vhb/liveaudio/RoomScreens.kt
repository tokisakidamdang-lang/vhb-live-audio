package com.vhb.liveaudio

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun RoomScreen(
    room: RoomItem,
    initialRole: RoomRole,
    onLeave: () -> Unit
) {
    var myRole by remember { mutableStateOf(initialRole) }
    var isMicOn by remember { mutableStateOf(initialRole != RoomRole.LISTENER) }
    var isRequestingSpeak by remember { mutableStateOf(false) }
    var rejectCooldown by remember { mutableIntStateOf(0) }
    var chatInput by remember { mutableStateOf("") }

    var showSpeakQueueDialog by remember { mutableStateOf(false) } // M10
    var showMembersDialog by remember { mutableStateOf(false) }    // M11
    var reportTarget by remember { mutableStateOf<String?>(null) } // M13

    val participants = remember {
        mutableStateListOf(
            Participant("1", "Host", RoomRole.HOST, isSpeaking = true, color = VhbNavy),
            Participant("2", "Lan", RoomRole.SPEAKER, isMuted = true, color = Color(0xFF0E7A6D)),
            Participant("3", "Minh", RoomRole.SPEAKER, isSpeaking = true, color = Color(0xFFB55D12)),
            Participant("4", "Hà", RoomRole.LISTENER, color = Color(0xFFC2185B)),
            Participant("5", "Nam", RoomRole.LISTENER, color = Color(0xFF455A64)),
            Participant("6", "Vy", RoomRole.LISTENER, color = Color(0xFF0E7A6D))
        )
    }
    val speakRequests = remember {
        mutableStateListOf(
            SpeakRequest("r1", "4", "Hà", "1 phút trước", Color(0xFFC2185B)),
            SpeakRequest("r2", "5", "Nam", "3 phút trước", Color(0xFF455A64))
        )
    }
    val messages = remember {
        mutableStateListOf(
            ChatMsg("An", "Chào mọi người"),
            ChatMsg("Bình", "Nghe rõ không?")
        )
    }

    LaunchedEffect(rejectCooldown) {
        if (rejectCooldown > 0) {
            delay(1000)
            rejectCooldown -= 1
        }
    }

    val speakers = participants.filter { it.role != RoomRole.LISTENER }
    val listeners = participants.filter { it.role == RoomRole.LISTENER }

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
                    "${room.topic} · ${participants.size}/${room.maxUsers} · Vai trò: ${myRole.label}",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            }
            OutlinedButton(onClick = onLeave, shape = RoundedCornerShape(12.dp)) {
                Text("Rời", color = VhbNavy, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Người nói (${speakers.size}/8)", color = Color.Gray, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(speakers) { p ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        if (myRole == RoomRole.HOST) showMembersDialog = true else reportTarget = p.name
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .border(
                                width = if (p.isSpeaking) 3.dp else 0.dp,
                                color = if (p.isSpeaking) VhbGreen else Color.Transparent,
                                shape = CircleShape
                            )
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(p.color),
                        contentAlignment = Alignment.Center
                    ) { Text(p.name.first().toString(), color = Color.White, fontWeight = FontWeight.Bold) }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(p.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (p.isSpeaking) "Đang nói" else "Tắt mic",
                        fontSize = 11.sp,
                        color = if (p.isSpeaking) VhbGreen else Color.Gray
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Người nghe (${listeners.size})", color = Color.Gray, fontSize = 13.sp)
            TextButton(onClick = { showMembersDialog = true }) {
                Text("Xem tất cả", color = VhbNavy, fontSize = 12.sp)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(listeners) { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(42.dp).clip(CircleShape).background(p.color),
                        contentAlignment = Alignment.Center
                    ) { Text(p.name.first().toString(), color = Color.White, fontWeight = FontWeight.Bold) }
                    Text(p.name, fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("Chat · tối đa 300 ký tự/tin", color = Color.Gray, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            ) { Text("Gửi") }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Thanh công cụ động theo vai trò (M09)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (myRole) {
                RoomRole.HOST -> {
                    Button(
                        onClick = { isMicOn = !isMicOn },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isMicOn) VhbNavy else Color.Gray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(if (isMicOn) "Mic Bật" else "Mic Tắt", fontSize = 12.sp) }

                    OutlinedButton(
                        onClick = { showSpeakQueueDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Chờ (${speakRequests.size})", fontSize = 12.sp, color = VhbNavy) }

                    OutlinedButton(
                        onClick = onLeave,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Đóng", fontSize = 12.sp, color = VhbRed) }
                }
                RoomRole.SPEAKER -> {
                    Button(
                        onClick = { isMicOn = !isMicOn },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isMicOn) VhbNavy else Color.Gray),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(if (isMicOn) "Mic Bật" else "Mic Tắt") }

                    OutlinedButton(
                        onClick = { messages.add(ChatMsg("Linh", "👏")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Cảm xúc", color = VhbNavy) }
                }
                RoomRole.LISTENER -> {
                    Button(
                        onClick = { if (rejectCooldown == 0) isRequestingSpeak = !isRequestingSpeak },
                        enabled = rejectCooldown == 0,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRequestingSpeak) Color(0xFFB55D12) else VhbNavy
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            when {
                                rejectCooldown > 0 -> "Chờ ${rejectCooldown}s"
                                isRequestingSpeak -> "Hủy yêu cầu"
                                else -> "Xin quyền nói"
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = { messages.add(ChatMsg("Linh", "👍")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("Cảm xúc", color = VhbNavy) }
                }
            }
        }
    }

    // M10: Danh sách chờ nói (Host)
    if (showSpeakQueueDialog) {
        AlertDialog(
            onDismissRequest = { showSpeakQueueDialog = false },
            title = { Text("Chờ nói (${speakRequests.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (speakers.size >= 8) {
                        Text("Đã đủ 8 Speaker: cần hạ 1 Speaker trước.", color = Color(0xFFB55D12), fontSize = 12.sp)
                    }
                    if (speakRequests.isEmpty()) Text("Không có yêu cầu nào.", color = Color.Gray)
                    speakRequests.toList().forEach { req ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(req.userName, fontWeight = FontWeight.Bold)
                                Text(req.timeAgo, fontSize = 12.sp, color = Color.Gray)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    enabled = speakers.size < 8,
                                    onClick = {
                                        val idx = participants.indexOfFirst { it.id == req.userId }
                                        if (idx != -1) participants[idx] = participants[idx].copy(role = RoomRole.SPEAKER)
                                        speakRequests.remove(req)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VhbNavy)
                                ) { Text("Duyệt", fontSize = 12.sp) }
                                TextButton(onClick = { speakRequests.remove(req) }) {
                                    Text("Từ chối", fontSize = 12.sp, color = VhbRed)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeakQueueDialog = false }) { Text("Đóng") } }
        )
    }

    // M11: Quản lý thành viên
    if (showMembersDialog) {
        AlertDialog(
            onDismissRequest = { showMembersDialog = false },
            title = { Text("Thành viên (${participants.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    participants.toList().forEach { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${p.name} (${p.role.label})", fontSize = 14.sp)
                            Row {
                                if (myRole == RoomRole.HOST && p.role == RoomRole.SPEAKER) {
                                    TextButton(onClick = {
                                        val idx = participants.indexOfFirst { it.id == p.id }
                                        if (idx != -1) participants[idx] = p.copy(role = RoomRole.LISTENER, isSpeaking = false)
                                    }) { Text("Hạ", fontSize = 12.sp) }
                                }
                                TextButton(onClick = { showMembersDialog = false; reportTarget = p.name }) {
                                    Text("Báo cáo", fontSize = 12.sp, color = VhbRed)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMembersDialog = false }) { Text("Đóng") } }
        )
    }

    // M13: Báo cáo vi phạm
    if (reportTarget != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text("Báo cáo ${reportTarget}") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    placeholder = { Text("Nhập lý do vi phạm...") }
                )
            },
            confirmButton = {
                Button(
                    onClick = { reportTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = VhbRed)
                ) { Text("Gửi báo cáo") }
            },
            dismissButton = { TextButton(onClick = { reportTarget = null }) { Text("Hủy") } }
        )
    }
}
