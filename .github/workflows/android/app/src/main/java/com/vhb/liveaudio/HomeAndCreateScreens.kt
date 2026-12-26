package com.vhb.liveaudio

import android.widget.Toast
import androidx.compose.foundation.background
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
import kotlinx.coroutines.launch

@Composable
fun MainHomeScreen(
    userName: String,
    userEmail: String,
    userFaculty: String,
    rooms: List<RoomItem>,
    roomsError: String? = null,
    onRefreshRooms: () -> Unit = {},
    onJoinRoom: (RoomItem, RoomRole) -> Unit,
    onJoinByCode: (String, onError: (String) -> Unit, onSuccess: () -> Unit) -> Unit,
    onProfileUpdated: (AuthUser) -> Unit,
    onCreateRoomClick: () -> Unit,
    onLogout: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCodeDialog by remember { mutableStateOf(false) }
    var inputCode by remember { mutableStateOf("") }
    var codeError by remember { mutableStateOf("") }
    var isJoiningCode by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = VhbBg,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Text("🏠") },
                    label = { Text("Trang chủ") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Text("👥") },
                    label = { Text("Bạn bè") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Text("👤") },
                    label = { Text("Hồ sơ") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> HomeTabContent(
                    userName = userName,
                    userFaculty = userFaculty,
                    rooms = rooms,
                    roomsError = roomsError,
                    onRefreshRooms = onRefreshRooms,
                    onJoinRoom = { onJoinRoom(it, RoomRole.LISTENER) },
                    onCreateRoomClick = onCreateRoomClick,
                    onOpenCodeDialog = {
                        inputCode = ""
                        codeError = ""
                        showCodeDialog = true
                    }
                )
                1 -> FriendsTabContent()
                2 -> ProfileScreen(
                    userName = userName,
                    userEmail = userEmail,
                    userFaculty = userFaculty,
                    onProfileUpdated = onProfileUpdated,
                    onLogout = onLogout
                )
            }
        }
    }

    if (showCodeDialog) {
        AlertDialog(
            onDismissRequest = { if (!isJoiningCode) showCodeDialog = false },
            title = { Text("Nhập mã phòng riêng tư") },
            text = {
                Column {
                    OutlinedTextField(
                        value = inputCode,
                        onValueChange = {
                            if (it.length <= 6) {
                                inputCode = it.uppercase()
                                codeError = ""
                            }
                        },
                        placeholder = { Text("Mã 6 ký tự") },
                        singleLine = true
                    )
                    if (codeError.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(codeError, color = VhbRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isJoiningCode,
                    onClick = {
                        val cleaned = inputCode.trim().uppercase()
                        if (cleaned.length != 6 || !cleaned.all { it.isLetterOrDigit() }) {
                            codeError = "Mã mời phải gồm đúng 6 ký tự chữ hoặc số"
                            return@Button
                        }
                        isJoiningCode = true
                        onJoinByCode(
                            cleaned,
                            { err ->
                                isJoiningCode = false
                                codeError = err
                            },
                            {
                                isJoiningCode = false
                                showCodeDialog = false
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VhbNavy)
                ) { Text(if (isJoiningCode) "Đang kiểm tra..." else "Vào phòng") }
            },
            dismissButton = {
                TextButton(enabled = !isJoiningCode, onClick = { showCodeDialog = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun HomeTabContent(
    userName: String,
    userFaculty: String,
    rooms: List<RoomItem>,
    roomsError: String?,
    onRefreshRooms: () -> Unit,
    onJoinRoom: (RoomItem) -> Unit,
    onCreateRoomClick: () -> Unit,
    onOpenCodeDialog: () -> Unit
) {
    val topics = listOf("Tất cả", "Học tập", "Âm nhạc", "Tâm sự", "Game")
    var selectedTopic by remember { mutableStateOf("Tất cả") }
    var searchQuery by remember { mutableStateOf("") }
    val avatarInitial = userName.trim().firstOrNull()?.uppercase() ?: "U"

    val filteredRooms = rooms.filter {
        !it.isPrivate &&
            (selectedTopic == "Tất cả" || it.topic == selectedTopic) &&
            (searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true))
    }

    Column(modifier = Modifier.fillMaxSize()) {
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
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Xin chào, $userName · $userFaculty", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Phòng đang mở", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onRefreshRooms) {
                        Text("Làm mới", color = Color.White, fontSize = 12.sp)
                    }
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFC2185B)),
                        contentAlignment = Alignment.Center
                    ) { Text(avatarInitial, color = Color.White, fontWeight = FontWeight.Bold) }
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
                        Text(topic, color = if (isSelected) Color.White else VhbNavy, fontSize = 13.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            if (roomsError != null) {
                Surface(
                    color = Color(0xFFFFEBEE),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(roomsError, color = VhbRed, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onRefreshRooms) { Text("Thử lại", color = VhbNavy) }
                    }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(filteredRooms) { room ->
                    val isFull = room.currentUsers >= room.maxUsers
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !isFull) { onJoinRoom(room) }
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(CircleShape).background(room.color),
                                contentAlignment = Alignment.Center
                            ) { Text(room.name.firstOrNull()?.toString() ?: "R", color = Color.White, fontWeight = FontWeight.Bold) }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                val sub = buildString {
                                    append(room.topic)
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

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onCreateRoomClick,
                    colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("+ Tạo phòng", fontWeight = FontWeight.Bold) }

                OutlinedButton(
                    onClick = onOpenCodeDialog,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) { Text("Nhập mã", color = VhbNavy, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun FriendsTabContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<FriendsData?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            NetworkClient.fetchFriends()
                .onSuccess { data = it; errorMsg = null }
                .onFailure { errorMsg = it.message }
        }
    }

    LaunchedEffect(Unit) { reload() }

    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bạn bè cùng trường", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = VhbNavy)
            TextButton(onClick = { reload() }) { Text("Làm mới", color = VhbNavy) }
        }
        if (errorMsg != null) {
            Text(errorMsg!!, color = VhbRed, fontSize = 13.sp)
        }
        Spacer(modifier = Modifier.height(10.dp))

        val friendsData = data
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (friendsData != null && friendsData.incoming.isNotEmpty()) {
                item { Text("Lời mời kết bạn (${friendsData.incoming.size})", fontWeight = FontWeight.Bold, color = VhbNavy) }
                items(friendsData.incoming) { u ->
                    Surface(color = Color.White, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.name, fontWeight = FontWeight.Bold)
                                Text(u.faculty, fontSize = 12.sp, color = Color.Gray)
                            }
                            Button(
                                onClick = {
                                    scope.launch {
                                        NetworkClient.respondFriendRequest(u.email, true).onSuccess {
                                            Toast.makeText(context, "Đã kết bạn với ${u.name}", Toast.LENGTH_SHORT).show()
                                            reload()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VhbGreen),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("Chấp nhận", fontSize = 12.sp) }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        NetworkClient.respondFriendRequest(u.email, false).onSuccess { reload() }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("Từ chối", fontSize = 12.sp, color = VhbRed) }
                        }
                    }
                }
            }

            item { Text("Danh sách bạn bè (${friendsData?.friends?.size ?: 0})", fontWeight = FontWeight.Bold, color = VhbNavy) }
            if (friendsData == null || friendsData.friends.isEmpty()) {
                item { Text("Chưa có bạn bè nào.", color = Color.Gray, fontSize = 13.sp) }
            } else {
                items(friendsData.friends) { u ->
                    Surface(color = Color.White, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(u.name, fontWeight = FontWeight.Bold)
                            Text("${u.faculty} · ${u.email}", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }

            if (friendsData != null && friendsData.suggestions.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Gợi ý bạn cùng trường", fontWeight = FontWeight.Bold, color = VhbNavy)
                }
                items(friendsData.suggestions) { u ->
                    Surface(color = Color.White, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.name, fontWeight = FontWeight.Bold)
                                Text(u.faculty, fontSize = 12.sp, color = Color.Gray)
                            }
                            Button(
                                enabled = !u.sent,
                                onClick = {
                                    scope.launch {
                                        NetworkClient.sendFriendRequest(u.email).onSuccess {
                                            Toast.makeText(context, "Đã gửi lời mời tới ${u.name}", Toast.LENGTH_SHORT).show()
                                            reload()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = VhbNavy)
                            ) { Text(if (u.sent) "Đã gửi" else "Kết bạn", fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    userName: String,
    userEmail: String,
    userFaculty: String,
    onProfileUpdated: (AuthUser) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEditDialog by remember { mutableStateOf(false) }
    var editName by remember(userName) { mutableStateOf(userName) }
    var editFaculty by remember(userFaculty) { mutableStateOf(userFaculty) }
    var editError by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    val avatarInitial = userName.trim().firstOrNull()?.uppercase() ?: "U"
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(modifier = Modifier.height(24.dp))
        Box(
            modifier = Modifier.size(80.dp).clip(CircleShape).background(Color(0xFFC2185B)),
            contentAlignment = Alignment.Center
        ) { Text(avatarInitial, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold) }
        Spacer(modifier = Modifier.height(12.dp))
        Text(userName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("$userFaculty · $userEmail", color = Color.Gray, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = {
                editName = userName
                editFaculty = userFaculty
                editError = ""
                showEditDialog = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("Chỉnh sửa hồ sơ", fontWeight = FontWeight.Bold) }
        Spacer(modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = onLogout,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Đăng xuất", color = VhbRed, fontWeight = FontWeight.Bold) }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showEditDialog = false },
            title = { Text("Chỉnh sửa hồ sơ") },
            text = {
                Column {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { if (it.length <= 50) { editName = it; editError = "" } },
                        label = { Text("Tên hiển thị") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = editFaculty,
                        onValueChange = { if (it.length <= 80) { editFaculty = it; editError = "" } },
                        label = { Text("Khoa") },
                        singleLine = true
                    )
                    if (editError.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(editError, color = VhbRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        when {
                            editName.isBlank() -> editError = "Vui lòng nhập tên hiển thị"
                            editFaculty.isBlank() -> editError = "Vui lòng nhập tên Khoa"
                            else -> {
                                isSaving = true
                                scope.launch {
                                    NetworkClient.updateProfile(editName.trim(), editFaculty.trim())
                                        .onSuccess { updated ->
                                            isSaving = false
                                            showEditDialog = false
                                            onProfileUpdated(updated)
                                            Toast.makeText(context, "Đã lưu hồ sơ!", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            isSaving = false
                                            editError = it.message ?: "Không lưu được hồ sơ"
                                        }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VhbNavy)
                ) { Text(if (isSaving) "Đang lưu..." else "Lưu") }
            },
            dismissButton = {
                TextButton(enabled = !isSaving, onClick = { showEditDialog = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
fun CreateRoomScreen(
    onBack: () -> Unit,
    onRoomCreated: (RoomItem) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("Học tập") }
    var description by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val topics = listOf("Học tập", "Âm nhạc", "Tâm sự", "Game")

    Column(modifier = Modifier.fillMaxSize().background(VhbBg).padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("< Quay lại", color = VhbNavy) }
            Spacer(modifier = Modifier.width(8.dp))
            Text("Tạo phòng", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = VhbNavy)
        }
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 50) { name = it; errorMessage = null } },
            label = { Text("Tên phòng (3–50 ký tự)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(14.dp))

        Text("Chủ đề", fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(topics) { item ->
                val selected = item == topic
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) VhbNavy else Color(0xFFE6EAF5))
                        .clickable { topic = item }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text(item, color = if (selected) Color.White else VhbNavy, fontSize = 13.sp) }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 150) description = it },
            label = { Text("Mô tả (tối đa 150 ký tự)") },
            minLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { isPrivate = false },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!isPrivate) VhbNavy else Color.White,
                    contentColor = if (!isPrivate) Color.White else VhbNavy
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Công khai") }

            Button(
                onClick = { isPrivate = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPrivate) VhbNavy else Color.White,
                    contentColor = if (isPrivate) Color.White else VhbNavy
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("Riêng tư") }
        }

        if (isPrivate) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("Hệ thống sẽ tự sinh mã 6 ký tự sau khi tạo.", color = Color.Gray, fontSize = 12.sp)
        }
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(errorMessage!!, color = VhbRed, fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.weight(1f))
        Button(
            onClick = {
                if (name.trim().length < 3) {
                    errorMessage = "Tên phòng phải từ 3 đến 50 ký tự"
                } else {
                    onRoomCreated(
                        RoomItem(
                            id = System.currentTimeMillis().toString(),
                            name = name.trim(),
                            topic = topic,
                            description = description.trim(),
                            currentUsers = 1,
                            isPrivate = isPrivate,
                            inviteCode = "",
                            color = VhbNavy
                        )
                    )
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = VhbNavy),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Tạo phòng", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}
