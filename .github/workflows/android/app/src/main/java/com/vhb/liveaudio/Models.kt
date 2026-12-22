package com.vhb.liveaudio

import androidx.compose.ui.graphics.Color

val VhbNavy = Color(0xFF1F327A)
val VhbGold = Color(0xFFD9A326)
val VhbBg = Color(0xFFF7F8FC)
val VhbGreen = Color(0xFF2E9E5B)
val VhbRed = Color(0xFFD32F2F)

enum class RoomRole(val label: String) {
    HOST("Host"),
    SPEAKER("Speaker"),
    LISTENER("Listener")
}

data class RoomItem(
    val id: String,
    val name: String,
    val topic: String,
    val description: String = "",
    val currentUsers: Int,
    val maxUsers: Int = 50,
    val isPrivate: Boolean = false,
    val inviteCode: String = "",
    val color: Color = VhbNavy
)

data class Participant(
    val id: String,
    val name: String,
    val role: RoomRole,
    val isSpeaking: Boolean = false,
    val isMuted: Boolean = false,
    val color: Color = VhbNavy
)

data class ChatMsg(
    val sender: String,
    val text: String
)

data class SpeakRequest(
    val id: String,
    val userId: String,
    val userName: String,
    val timeAgo: String,
    val color: Color
)
