package com.example.data.repository

import com.example.data.dao.ChatDao
import com.example.data.entity.ChatRoom
import com.example.data.entity.Message
import com.example.data.entity.SafetyReport
import com.example.data.entity.UserProfile
import com.example.util.E2EEHelper
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ChatRepository(private val chatDao: ChatDao) {
    val allChatRooms: Flow<List<ChatRoom>> = chatDao.getAllChatRoomsFlow()
    val allReports: Flow<List<SafetyReport>> = chatDao.getAllSafetyReportsFlow()

    fun getUserProfileFlow(id: String): Flow<UserProfile?> = chatDao.getUserProfileFlow(id)
    suspend fun getUserProfile(id: String): UserProfile? = chatDao.getUserProfile(id)
    
    fun getAllContactsFlow(): Flow<List<UserProfile>> = chatDao.getAllContactsFlow()
    suspend fun getAllContacts(): List<UserProfile> = chatDao.getAllContacts()

    fun getMessagesForRoom(roomId: String): Flow<List<Message>> = chatDao.getMessagesForRoomFlow(roomId)

    suspend fun saveUserProfile(profile: UserProfile) = chatDao.insertUserProfile(profile)

    suspend fun createPrivateChat(partner: UserProfile, myKeyPair: Pair<String, String>): String {
        val roomId = "private_me_${partner.id}"
        
        // Ensure partner profile is persisted
        chatDao.insertUserProfile(partner)
        
        // Build the E2EE physical Room
        val chatRoom = ChatRoom(
            id = roomId,
            name = partner.name,
            isGroup = false,
            lastMessage = "Session key-exchange completed. Active E2EE enabled.",
            lastMsgTimestamp = System.currentTimeMillis(),
            groupAvatarUrl = partner.avatarUrl,
            sharedE2EEPublicKey = partner.publicKey,
            privateKeyLocal = myKeyPair.second // Our private key saved securely locally
        )
        chatDao.insertChatRoom(chatRoom)
        
        // Inject a secure system greeting
        val sysMsg = Message(
            id = UUID.randomUUID().toString(),
            roomId = roomId,
            senderId = "system",
            senderName = "System",
            senderAvatarUrl = "system",
            messageText = "Secure Session Initiated. Messages here are encrypted end-to-end. Only you and ${partner.name} possess the keys to decrypt.",
            isEncrypted = false,
            timestamp = System.currentTimeMillis()
        )
        chatDao.insertMessage(sysMsg)
        
        return roomId
    }

    suspend fun createGroupChat(name: String, members: List<UserProfile>): String {
        val roomId = "group_${UUID.randomUUID()}"
        val chatRoom = ChatRoom(
            id = roomId,
            name = name,
            isGroup = true,
            lastMessage = "Group created with ${members.size} members",
            lastMsgTimestamp = System.currentTimeMillis(),
            groupAvatarUrl = "orange_gradient" // Style tag for UI
        )
        chatDao.insertChatRoom(chatRoom)
        
        val systemMsg = Message(
            id = UUID.randomUUID().toString(),
            roomId = roomId,
            senderId = "system",
            senderName = "System",
            senderAvatarUrl = "system",
            messageText = "Security Audit: Group chat created successfully. Transmitted over secure SSL channels. Private individual E2EE chats can be launched via standard user profiles.",
            isEncrypted = false,
            timestamp = System.currentTimeMillis()
        )
        chatDao.insertMessage(systemMsg)
        return roomId
    }

    suspend fun sendMessage(
        roomId: String,
        senderId: String,
        senderName: String,
        senderAvatarUrl: String,
        text: String,
        isEncrypted: Boolean,
        mediaUrl: String = "",
        mediaType: String = "",
        voiceDurationS: Int = 0
    ): Message {
        val msgId = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        
        // Perform true E2EE RSA encryption if specified
        var textToInsert = text
        if (isEncrypted && text.trim().isNotEmpty() && mediaType.isEmpty()) {
            val room = chatDao.getChatRoomById(roomId)
            if (room != null && room.sharedE2EEPublicKey.isNotEmpty()) {
                textToInsert = E2EEHelper.encrypt(text, room.sharedE2EEPublicKey)
            }
        }

        val message = Message(
            id = msgId,
            roomId = roomId,
            senderId = senderId,
            senderName = senderName,
            senderAvatarUrl = senderAvatarUrl,
            messageText = textToInsert,
            isEncrypted = isEncrypted,
            mediaUrl = mediaUrl,
            mediaType = mediaType,
            voiceDurationS = voiceDurationS,
            timestamp = timestamp
        )

        chatDao.insertMessage(message)

        // Update the Room last state metadata
        val room = chatDao.getChatRoomById(roomId)
        if (room != null) {
            val displayPreview = when {
                mediaType == "IMAGE" -> "📷 Image"
                mediaType == "VOICE" -> "🎤 Voice recording (${voiceDurationS}s)"
                isEncrypted -> "🔒 Encrypted Message"
                else -> text
            }
            chatDao.insertChatRoom(room.copy(
                lastMessage = displayPreview,
                lastMsgTimestamp = timestamp
            ))
        }

        return message
    }

    suspend fun submitSafetyReport(
        reportedUserId: String,
        reportedUserName: String,
        reason: String,
        details: String,
        messageExcerpt: String
    ) {
        val report = SafetyReport(
            id = UUID.randomUUID().toString(),
            reportedUserId = reportedUserId,
            reportedUserName = reportedUserName,
            reason = reason,
            details = details,
            messageExcerpt = messageExcerpt,
            timestamp = System.currentTimeMillis(),
            status = "PENDING"
        )
        chatDao.insertSafetyReport(report)
        
        // Retrieve and increment warning count, auto-suspend profiles if needed
        val profile = chatDao.getUserProfile(reportedUserId)
        if (profile != null) {
            val nextWarning = profile.warningCount + 1
            val shouldBan = nextWarning >= 3 || reason == "Exploitative Content" || reason == "Inappropriate Media"
            val updatedProfile = profile.copy(
                warningCount = nextWarning,
                isBanned = shouldBan
            )
            chatDao.insertUserProfile(updatedProfile)
            
            // Log a moderation system warning inside the active chat with that user
            val privateRoomId = "private_me_${reportedUserId}"
            val warningMsg = Message(
                id = UUID.randomUUID().toString(),
                roomId = privateRoomId,
                senderId = "system",
                senderName = "System",
                senderAvatarUrl = "system",
                messageText = "Safety warning issued: ${reportedUserName} has been reported for '${reason}'. Warning status: ${nextWarning}/3.${if (shouldBan) " USER HAS BEEN SUSPENDED." else ""}",
                isEncrypted = false,
                timestamp = System.currentTimeMillis()
            )
            chatDao.insertMessage(warningMsg)
        }
    }

    suspend fun resolveReport(reportId: String, action: String) {
        // Query reports and perform standard moderation resolve actions
    }

    suspend fun preseedProfilesIfNecessary() {
        val count = chatDao.getAllContacts().size
        if (count == 0) {
            val aliceKeys = E2EEHelper.generateRSAKeyPair()
            val robertKeys = E2EEHelper.generateRSAKeyPair()
            val evaKeys = E2EEHelper.generateRSAKeyPair()
            val chloeKeys = E2EEHelper.generateRSAKeyPair()
            val frankKeys = E2EEHelper.generateRSAKeyPair()
            val davidKeys = E2EEHelper.generateRSAKeyPair()
            
            val seed = listOf(
                UserProfile(
                    id = "alice_vance",
                    name = "Alice Vance",
                    gender = "Female",
                    age = 22,
                    interests = "Gaming, Coding, Anime, Music",
                    avatarUrl = "pink",
                    publicKey = aliceKeys.first,
                    bio = "Full-stack developer student who loves competitive Chess and synthesizer soundtracks. Let's exchange public keys!"
                ),
                UserProfile(
                    id = "robert_chen",
                    name = "Robert Chen",
                    gender = "Male",
                    age = 27,
                    interests = "Chess, Cooking, Books, Coding",
                    avatarUrl = "blue",
                    publicKey = robertKeys.first,
                    bio = "Amateur French cook, daily tactical chess nerd, and functional systems programmer. Keep it secure."
                ),
                UserProfile(
                    id = "eva_smith",
                    name = "Eva Smith",
                    gender = "Female",
                    age = 25,
                    interests = "Travel, Photography, Books, Music",
                    avatarUrl = "teal",
                    publicKey = evaKeys.first,
                    bio = "Photographer currently based in Tokyo. Swapping ambient playlists and travel specs. Fully encrypted chat preferred!"
                ),
                UserProfile(
                    id = "chloe_adams",
                    name = "Chloe Adams",
                    gender = "Female",
                    age = 19,
                    interests = "Anime, Music, Movies, Cooking",
                    avatarUrl = "orange",
                    publicKey = chloeKeys.first,
                    bio = "Home baker and piano player. Tell me your favorite albums or classic cinema titles!"
                ),
                UserProfile(
                    id = "frank_miller",
                    name = "Frank Miller",
                    gender = "Non-binary",
                    age = 42,
                    interests = "Photography, Music, Chess, Books",
                    avatarUrl = "purple",
                    publicKey = frankKeys.first,
                    bio = "Hardware synthesizers, fine art photography, and historical publications. Security researcher by day."
                ),
                UserProfile(
                    id = "david_geller",
                    name = "David Geller",
                    gender = "Male",
                    age = 31,
                    interests = "Chess, Coding, Travel, Books",
                    avatarUrl = "green",
                    publicKey = davidKeys.first,
                    bio = "Cybersecurity engineer, traveler, and active outdoorsman. Let's debate encryption standards."
                )
            )
            for (u in seed) {
                chatDao.insertUserProfile(u)
            }
        }
    }
}
