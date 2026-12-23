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
import org.json.JSONObject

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

object NetworkClient {
    const val BASE_URL = "https://vhb-live-audio-production.up.railway.app"

    private val client = OkHttpClient()
    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
    private var socket: Socket? = null

    data class JoinResult(
        val room: RoomItem,
        val livekitUrl: String,
        val token: String
    )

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
                    val json = JSONObject(res.body?.string() ?: "{}")
                    if (!res.isSuccessful) Result.failure(Exception(json.optString("error", "Lỗi đăng ký")))
                    else Result.success(
                        AuthUser(
                            email = json.getString("email"),
                            name = json.getString("name"),
                            faculty = json.optString("faculty", "Sinh viên VHB"),
                            role = json.optString("role", "USER")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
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
                    val json = JSONObject(res.body?.string() ?: "{}")
                    if (!res.isSuccessful) Result.failure(Exception(json.optString("error", "Lỗi đăng nhập")))
                    else Result.success(
                        AuthUser(
                            email = json.getString("email"),
                            name = json.getString("name"),
                            faculty = json.optString("faculty", "Sinh viên VHB"),
                            role = json.optString("role", "USER")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchAllUsers(adminEmail: String): Result<List<AuthUser>> =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("$BASE_URL/api/admin/users")
                    .addHeader("x-admin-email", adminEmail)
                    .get().build()
                client.newCall(req).execute().use { res ->
                    val text = res.body?.string() ?: "[]"
                    if (!res.isSuccessful) return@withContext Result.failure(Exception("Không có quyền Admin"))
                    val arr = JSONArray(text)
                    val list = List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        AuthUser(
                            email = o.getString("email"),
                            name = o.optString("name", ""),
                            faculty = o.optString("faculty", "Sinh viên VHB"),
                            role = o.optString("role", "USER"),
                            isLocked = o.optBoolean("is_locked", false)
                        )
                    }
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun toggleLockUser(adminEmail: String, targetEmail: String, lock: Boolean): Result<Boolean> =
        withContext(Dispatchers.IO) {
            try {
                val body = JSONObject()
                    .put("adminEmail", adminEmail)
                    .put("targetEmail", targetEmail)
                    .put("lock", lock)
                    .toString().toRequestBody(JSON_TYPE)
                val req = Request.Builder().url("$BASE_URL/api/admin/lock").post(body).build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) Result.failure(Exception("Thao tác thất bại"))
                    else Result.success(true)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchRooms(): List<RoomItem> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/api/rooms").get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext emptyList()
                val arr = JSONArray(res.body?.string() ?: "[]")
                List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    RoomItem(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        topic = o.optString("topic", "Học tập"),
                        currentUsers = o.optJSONArray("participants")?.length() ?: 1,
                        isPrivate = o.optBoolean("isPrivate", false),
                        inviteCode = o.optString("inviteCode", "")
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun createRoom(name: String, topic: String, hostEmail: String, hostName: String, isPrivate: Boolean): Result<JoinResult> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("name", name)
                    .put("topic", topic)
                    .put("hostEmail", hostEmail)
                    .put("hostName", hostName)
                    .put("isPrivate", isPrivate)
                val req = Request.Builder().url("$BASE_URL/api/rooms").post(payload.toString().toRequestBody(JSON_TYPE)).build()
                client.newCall(req).execute().use { res ->
                    val json = JSONObject(res.body?.string() ?: "{}")
                    if (!res.isSuccessful) return@withContext Result.failure(Exception(json.optString("error", "Không tạo được phòng")))
                    val r = json.getJSONObject("room")
                    Result.success(
                        JoinResult(
                            room = RoomItem(r.getString("id"), r.getString("name"), r.optString("topic"), currentUsers = 1, isPrivate = r.optBoolean("isPrivate")),
                            livekitUrl = json.getString("livekitUrl"),
                            token = json.getString("token")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun joinRoom(roomId: String, email: String, name: String): Result<JoinResult> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().put("email", email).put("name", name)
                val req = Request.Builder().url("$BASE_URL/api/rooms/$roomId/join").post(payload.toString().toRequestBody(JSON_TYPE)).build()
                client.newCall(req).execute().use { res ->
                    val json = JSONObject(res.body?.string() ?: "{}")
                    if (!res.isSuccessful) return@withContext Result.failure(Exception(json.optString("error", "Không vào được phòng")))
                    val r = json.getJSONObject("room")
                    Result.success(
                        JoinResult(
                            room = RoomItem(r.getString("id"), r.getString("name"), r.optString("topic"), currentUsers = r.optJSONArray("participants")?.length() ?: 1),
                            livekitUrl = json.getString("livekitUrl"),
                            token = json.getString("token")
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun leaveRoom(roomId: String, email: String) = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().put("email", email)
            val req = Request.Builder()
                .url("$BASE_URL/api/rooms/$roomId/leave")
                .post(payload.toString().toRequestBody(JSON_TYPE))
                .build()
            client.newCall(req).execute().close()
        } catch (_: Exception) {}
    }

    suspend fun setParticipantRole(roomId: String, hostEmail: String, targetEmail: String, role: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("hostEmail", hostEmail)
                    .put("targetEmail", targetEmail)
                    .put("role", role)
                val req = Request.Builder()
                    .url("$BASE_URL/api/rooms/$roomId/role")
                    .post(payload.toString().toRequestBody(JSON_TYPE))
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) Result.failure(Exception("Không đổi được quyền"))
                    else Result.success(true)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun connectChat(
        roomId: String,
        onMessage: (ChatMsg) -> Unit,
        onParticipants: (List<RoomParticipant>) -> Unit = {},
        onRoleUpdated: (email: String, role: String, token: String) -> Unit = { _, _, _ -> },
        onRoomClosed: () -> Unit = {}
    ) {
        disconnectChat()
        socket = IO.socket(BASE_URL).apply {
            on(Socket.EVENT_CONNECT) { emit("room:join_ws", roomId) }
            on("chat:new_message") { args ->
                val data = args.firstOrNull() as? JSONObject ?: return@on
                onMessage(ChatMsg(data.optString("sender"), data.optString("text")))
            }
            on("room:participants") { args ->
                val arr = args.firstOrNull() as? JSONArray ?: return@on
                val list = List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    RoomParticipant(o.getString("email"), o.optString("name", ""), o.optString("role", "LISTENER"))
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
