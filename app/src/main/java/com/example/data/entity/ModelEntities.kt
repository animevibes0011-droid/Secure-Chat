package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Stores profile details for both the primary user ("user_me") and matched chat partners.
 */
@Entity(tableName = "user_profiles")
data class UserProfile(
    @PrimaryKey val id: String,
    val name: String,
    val gender: String, // "Male", "Female", "Non-binary", "Prefer not to say"
    val age: Int,
    val interests: String, // Comma-separated like "Chess, Gaming, Travel"
    val avatarUrl: String, // Custom color identifier or resource name
    val publicKey: String, // RSA Public key for E2EE
    val isBanned: Boolean = false,
    val warningCount: Int = 0,
    val bio: String = ""
)

/**
 * Represents a chat stream which can be Private (E2EE) or a Group Chat (Standard TLS).
 */
@Entity(tableName = "chat_rooms")
data class ChatRoom(
    @PrimaryKey val id: String, // For private chat: "private_${user1}_${user2}". For group: "group_${uuid}"
    val name: String,
    val isGroup: Boolean,
    val lastMessage: String,
    val lastMsgTimestamp: Long,
    val groupAvatarUrl: String = "",
    val sharedE2EEPublicKey: String = "", // Partner public key for quick E2EE initiation
    val privateKeyLocal: String = "" // Locally held RSA Private Key. Under E2EE, this NEVER leaves the client.
)

/**
 * Chat messages. For secure private messaging, messageText contains Base64 encoded RSA ciphertext.
 */
@Entity(tableName = "messages")
data class Message(
    @PrimaryKey val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarUrl: String,
    val messageText: String, // Stores ciphertext Base64 if isEncrypted, otherwise normal text
    val isEncrypted: Boolean,
    val mediaUrl: String = "", // Empty unless image/voice
    val mediaType: String = "", // "IMAGE", "VOICE" or ""
    val voiceDurationS: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Direct reporting system models for robust community safety and moderation.
 */
@Entity(tableName = "safety_reports")
data class SafetyReport(
    @PrimaryKey val id: String,
    val reportedUserId: String,
    val reportedUserName: String,
    val reporterUserId: String = "user_me",
    val reason: String, // "Harassment", "Spam", "Toxic Comments", "Explicit Media"
    val details: String,
    val messageExcerpt: String,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "PENDING" // "PENDING", "RESOLVED_WARNED", "RESOLVED_BANNED", "DISMISSED"
)
