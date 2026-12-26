package com.vhb.liveaudio

import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class AuthUser(
    val email: String,
    val name: String,
    val faculty: String = "Sinh viên VHB",
    val role: String = "USER",
    val isLocked: Boolean = false
)

data class RoomParticipant(
    val email: String,
    val name: String,
    val role: String
)

data class FriendUser(
    val email: String,
    val name: String,
    val faculty: String,
    val sent: Boolean = false
)

data class FriendsData(
    val friends: List<FriendUser>,
    val incoming: List<FriendUser>,
    val suggestions: List<FriendUser>
)

object NetworkClient {
    const val BASE_URL = "https://vhb-live-audio-production.up.railway.app"

    private val client = OkHttpClient()
    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
    private var socket: Socket? = null
    @Volatile
    private var authToken: String = ""

    data class JoinResult(
        val room: RoomItem,
        val livekitUrl: String,
        val token: String
    )

    fun clearSession() {
        authToken = ""
        disconnectChat()
    }

    private fun Request.Builder.withAuth(): Request.Builder {
        if (authToken.isNotBlank()) {
            addHeader("Authorization", "Bearer $authToken")
        }
        return this
    }

    private fun parseJsonObjectSafe(raw: String?): JSONObject? {
        if (raw.isNullOrBlank()) return null
        return try {
            JSONObject(raw)
        } catch (_: JSONException) {
            null
        }
    }

    private fun friendlyException(e: Exception, fallback: String = "Đã xảy ra lỗi, vui lòng thử lại"): Exception {
        val msg = when (e) {
            is UnknownHostException, is ConnectException -> "Không có kết nối mạng, vui lòng kiểm tra lại"
            is SocketTimeoutException -> "Kết nối tới máy chủ quá thời gian chờ"
            is JSONException -> "Máy chủ phản hồi không hợp lệ, vui lòng thử lại sau"
            is IOException -> "Lỗi kết nối mạng, vui lòng thử lại"
            else -> e.message?.takeIf { it.isNotBlank() } ?: fallback
        }
        return Exception(msg)
    }

    suspend fun register(email: String, password: String, name: String, faculty: String): Result<AuthUser> =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("email", email)
                    .put("password", password)
                    .put("name", name)
                    .put("faculty", faculty)
                    .toString().toRequestBody(JSON_TYPE)
                val req = Request.Builder().url("$BASE_URL/api/auth/register").post(body).build()
                client.newCall(req).execute().use { res ->
                    val json = parseJsonObjectSafe(res.body?.string())
                    if (!res.isSuccessful) {
                        val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() }
                            ?: "Máy chủ đang gặp sự cố (${res.code})"
                        return@withContext Result.failure(Exception(errMsg))
                    }
                    val resEmail = json?.optString("email", "") ?: ""
                    val resName = json?.optString("name", "") ?: ""
                    if (resEmail.isBlank() || resName.isBlank()) {
                        return@withContext Result.failure(Exception("Dữ liệu đăng ký trả về không hợp lệ"))
                    }
                    authToken = json?.optString("token", "") ?: ""
                    Result.success(
                        AuthUser(
                            email = resEmail,
                            name = resName,
                            faculty = json?.optString("faculty", "Sinh viên VHB") ?: "Sinh viên VHB",
                            role = json?.optString("role", "USER") ?: "USER"
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Lỗi đăng ký"))
            }
        }

    suspend fun login(email: String, password: String): Result<AuthUser> =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("email", email)
                    .put("password", password)
                    .toString().toRequestBody(JSON_TYPE)
                val req = Request.Builder().url("$BASE_URL/api/auth/login").post(body).build()
                client.newCall(req).execute().use { res ->
                    val json = parseJsonObjectSafe(res.body?.string())
                    if (!res.isSuccessful) {
                        val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() }
                            ?: "Máy chủ đang gặp sự cố (${res.code})"
                        return@withContext Result.failure(Exception(errMsg))
                    }
                    val resEmail = json?.optString("email", "") ?: ""
                    val resName = json?.optString("name", "") ?: ""
                    if (resEmail.isBlank() || resName.isBlank()) {
                        return@withContext Result.failure(Exception("Dữ liệu đăng nhập trả về không hợp lệ"))
                    }
                    authToken = json?.optString("token", "") ?: ""
                    Result.success(
                        AuthUser(
                            email = resEmail,
                            name = resName,
                            faculty = json?.optString("faculty", "Sinh viên VHB") ?: "Sinh viên VHB",
                            role = json?.optString("role", "USER") ?: "USER"
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Lỗi đăng nhập"))
            }
        }

    suspend fun updateProfile(name: String, faculty: String): Result<AuthUser> =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("name", name)
                    .put("faculty", faculty)
                    .toString().toRequestBody(JSON_TYPE)
                val req = Request.Builder().url("$BASE_URL/api/profile").withAuth().put(body).build()
                client.newCall(req).execute().use { res ->
                    val json = parseJsonObjectSafe(res.body?.string())
                    if (!res.isSuccessful) {
                        val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() } ?: "Không cập nhật được hồ sơ"
                        return@withContext Result.failure(Exception(errMsg))
                    }
                    Result.success(
                        AuthUser(
                            email = json?.optString("email", "") ?: "",
                            name = json?.optString("name", name) ?: name,
                            faculty = json?.optString("faculty", faculty) ?: faculty,
                            role = json?.optString("role", "USER") ?: "USER"
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Không cập nhật được hồ sơ"))
            }
        }

    suspend fun fetchFriends(): Result<FriendsData> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/api/friends").withAuth().get().build()
            client.newCall(req).execute().use { res ->
                val json = parseJsonObjectSafe(res.body?.string())
                if (!res.isSuccessful || json == null) {
                    return@withContext Result.failure(Exception("Không tải được danh sách bạn bè"))
                }
                fun parseList(key: String): List<FriendUser> {
                    val arr = json.optJSONArray(key) ?: return emptyList()
                    return List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        FriendUser(
                            email = o.optString("email", ""),
                            name = o.optString("name", ""),
                            faculty = o.optString("faculty", "Sinh viên VHB"),
                            sent = o.optBoolean("sent", false)
                        )
                    }
                }
                Result.success(
                    FriendsData(
                        friends = parseList("friends"),
                        incoming = parseList("incoming"),
                        suggestions = parseList("suggestions")
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(friendlyException(e, "Không tải được danh sách bạn bè"))
        }
    }

    suspend fun sendFriendRequest(targetEmail: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("targetEmail", targetEmail).toString().toRequestBody(JSON_TYPE)
            val req = Request.Builder().url("$BASE_URL/api/friends/request").withAuth().post(body).build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) Result.success(true)
                else Result.failure(Exception("Không gửi được lời mời kết bạn"))
            }
        } catch (e: Exception) {
            Result.failure(friendlyException(e, "Không gửi được lời mời kết bạn"))
        }
    }

    suspend fun respondFriendRequest(fromEmail: String, accept: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val path = if (accept) "accept" else "reject"
            val body = JSONObject().put("fromEmail", fromEmail).toString().toRequestBody(JSON_TYPE)
            val req = Request.Builder().url("$BASE_URL/api/friends/$path").withAuth().post(body).build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) Result.success(true)
                else Result.failure(Exception("Thao tác thất bại"))
            }
        } catch (e: Exception) {
            Result.failure(friendlyException(e, "Thao tác thất bại"))
        }
    }

    suspend fun fetchAllUsers(): Result<List<AuthUser>> =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("$BASE_URL/api/admin/users")
                    .withAuth()
                    .get().build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string() ?: "[]"
                    if (!res.isSuccessful) return@withContext Result.failure(Exception("Không có quyền Admin"))
                    val arr = JSONArray(text)
                    val list = List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        AuthUser(
                            email = o.optString("email", ""),
                            name = o.optString("name", ""),
                            faculty = o.optString("faculty", "Sinh viên VHB"),
                            role = o.optString("role", "USER"),
                            isLocked = o.optBoolean("is_locked", false)
                        )
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Không tải được danh sách người dùng"))
            }
        }

    suspend fun toggleLockUser(targetEmail: String, lock: Boolean): Result<Boolean> =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("targetEmail", targetEmail)
                    .put("lock", lock)
                    .toString().toRequestBody(JSON_TYPE)
                val req = Request.Builder().url("$BASE_URL/api/admin/lock").withAuth().post(body).build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) Result.failure(Exception("Thao tác thất bại"))
                    else Result.success(true)
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Thao tác thất bại"))
            }
        }

    suspend fun fetchRooms(): Result<List<RoomItem>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/api/rooms").get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(Exception("Không tải được danh sách phòng (lỗi ${res.code})"))
                }
                val arr = JSONArray(res.body?.string() ?: "[]")
                val list = List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    RoomItem(
                        id = o.optString("id", ""),
                        name = o.optString("name", "Phòng không tên"),
                        topic = o.optString("topic", "Học tập"),
                        currentUsers = o.optJSONArray("participants")?.length() ?: 1,
                        isPrivate = o.optBoolean("isPrivate", false),
                        inviteCode = o.optString("inviteCode", "")
                    )
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(friendlyException(e, "Không tải được danh sách phòng"))
        }
    }

    suspend fun createRoom(name: String, topic: String, isPrivate: Boolean): Result<JoinResult> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("name", name)
                    .put("topic", topic)
                    .put("isPrivate", isPrivate)
                val req = Request.Builder().url("$BASE_URL/api/rooms").withAuth().post(payload.toString().toRequestBody(JSON_TYPE)).build()
                client.newCall(req).execute().use { res ->
                    val json = parseJsonObjectSafe(res.body?.string())
                    if (!res.isSuccessful) {
                        val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() } ?: "Không tạo được phòng"
                        return@withContext Result.failure(Exception(errMsg))
                    }
                    val r = json?.optJSONObject("room")
                        ?: return@withContext Result.failure(Exception("Dữ liệu phòng trả về không hợp lệ"))
                    Result.success(
                        JoinResult(
                            room = RoomItem(
                                id = r.optString("id", ""),
                                name = r.optString("name", name),
                                topic = r.optString("topic", topic),
                                currentUsers = 1,
                                isPrivate = r.optBoolean("isPrivate", isPrivate),
                                inviteCode = r.optString("inviteCode", "")
                            ),
                            livekitUrl = json.optString("livekitUrl", ""),
                            token = json.optString("token", "")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Không tạo được phòng"))
            }
        }

    suspend fun joinRoom(roomId: String): Result<JoinResult> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                val req = Request.Builder().url("$BASE_URL/api/rooms/$roomId/join").withAuth().post(payload.toString().toRequestBody(JSON_TYPE)).build()
                client.newCall(req).execute().use { res ->
                    val json = parseJsonObjectSafe(res.body?.string())
                    if (!res.isSuccessful) {
                        val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() } ?: "Không vào được phòng"
                        return@withContext Result.failure(Exception(errMsg))
                    }
                    val r = json?.optJSONObject("room")
                        ?: return@withContext Result.failure(Exception("Dữ liệu phòng trả về không hợp lệ"))
                    Result.success(
                        JoinResult(
                            room = RoomItem(
                                id = r.optString("id", roomId),
                                name = r.optString("name", "Phòng"),
                                topic = r.optString("topic", "Học tập"),
                                currentUsers = r.optJSONArray("participants")?.length() ?: 1,
                                isPrivate = r.optBoolean("isPrivate", false),
                                inviteCode = r.optString("inviteCode", "")
                            ),
                            livekitUrl = json.optString("livekitUrl", ""),
                            token = json.optString("token", "")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Không vào được phòng"))
            }
        }

    suspend fun joinRoomByCode(code: String): Result<JoinResult> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().put("code", code.trim().uppercase())
                val req = Request.Builder().url("$BASE_URL/api/rooms/join-by-code").withAuth().post(payload.toString().toRequestBody(JSON_TYPE)).build()
                client.newCall(req).execute().use { res ->
                    val json = parseJsonObjectSafe(res.body?.string())
                    if (!res.isSuccessful) {
                        val errMsg = json?.optString("error")?.takeIf { it.isNotBlank() } ?: "Mã mời không đúng"
                        return@withContext Result.failure(Exception(errMsg))
                    }
                    val r = json?.optJSONObject("room")
                        ?: return@withContext Result.failure(Exception("Dữ liệu phòng trả về không hợp lệ"))
                    Result.success(
                        JoinResult(
                            room = RoomItem(
                                id = r.optString("id", ""),
                                name = r.optString("name", "Phòng riêng tư"),
                                topic = r.optString("topic", "Học tập"),
                                currentUsers = r.optJSONArray("participants")?.length() ?: 1,
                                isPrivate = r.optBoolean("isPrivate", true),
                                inviteCode = r.optString("inviteCode", code.trim().uppercase())
                            ),
                            livekitUrl = json.optString("livekitUrl", ""),
                            token = json.optString("token", "")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Không vào được phòng bằng mã mời"))
            }
        }

    suspend fun leaveRoom(roomId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("$BASE_URL/api/rooms/$roomId/leave")
                .withAuth()
                .post("{}".toRequestBody(JSON_TYPE))
                .build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) Result.success(true)
                else Result.failure(Exception("Không gửi được yêu cầu rời phòng (${res.code})"))
            }
        } catch (e: Exception) {
            Result.failure(friendlyException(e, "Lỗi khi rời phòng"))
        }
    }

    suspend fun setParticipantRole(roomId: String, targetEmail: String, role: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("targetEmail", targetEmail)
                    .put("role", role)
                val req = Request.Builder()
                    .url("$BASE_URL/api/rooms/$roomId/role")
                    .withAuth()
                    .post(payload.toString().toRequestBody(JSON_TYPE))
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) Result.failure(Exception("Không đổi được quyền"))
                    else Result.success(true)
                }
            } catch (e: Exception) {
                Result.failure(friendlyException(e, "Không đổi được quyền"))
            }
        }

    fun connectChat(
        roomId: String,
        userEmail: String,
        onMessage: (ChatMsg) -> Unit,
        onParticipants: (List<RoomParticipant>) -> Unit = {},
        onRoleUpdated: (email: String, role: String, token: String) -> Unit = { _, _, _ -> },
        onRoomClosed: () -> Unit = {}
    ) {
        disconnectChat()
        socket = IO.socket(BASE_URL).apply {
            on(Socket.EVENT_CONNECT) {
                val joinPayload = JSONObject().put("roomId", roomId).put("email", userEmail)
                emit("room:join_ws", joinPayload)
            }
            on("chat:new_message") { args ->
                val data = args.firstOrNull() as? JSONObject ?: return@on
                onMessage(ChatMsg(data.optString("sender"), data.optString("text")))
            }
            on("room:participants") { args ->
                val arr = args.firstOrNull() as? JSONArray ?: return@on
                val list = List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    RoomParticipant(o.optString("email", ""), o.optString("name", ""), o.optString("role", "LISTENER"))
                }
                onParticipants(list)
            }
            on("room:role_updated") { args ->
                val data = args.firstOrNull() as? JSONObject ?: return@on
                onRoleUpdated(data.optString("email"), data.optString("role"), data.optString("token"))
            }
            on("room:closed") { onRoomClosed() }
            connect()
        }
    }

    fun sendChat(roomId: String, sender: String, text: String) {
        val payload = JSONObject().put("roomId", roomId).put("sender", sender).put("text", text)
        socket?.emit("chat:send", payload)
    }

    fun disconnectChat() {
        socket?.disconnect()
        socket?.off()
        socket = null
    }
}
