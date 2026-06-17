package com.example.data.dao

import androidx.room.*
import com.example.data.entity.ChatRoom
import com.example.data.entity.Message
import com.example.data.entity.SafetyReport
import com.example.data.entity.UserProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    // --- User Profile Queries ---
    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    fun getUserProfileFlow(id: String): Flow<UserProfile?>

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getUserProfile(id: String): UserProfile?

    @Query("SELECT * FROM user_profiles WHERE id != 'user_me'")
    fun getAllContactsFlow(): Flow<List<UserProfile>>

    @Query("SELECT * FROM user_profiles WHERE id != 'user_me'")
    suspend fun getAllContacts(): List<UserProfile>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserProfile(userProfile: UserProfile)

    @Query("DELETE FROM user_profiles WHERE id = :id")
    suspend fun deleteUserProfile(id: String)

    // --- Chat Room Queries ---
    @Query("SELECT * FROM chat_rooms ORDER BY lastMsgTimestamp DESC")
    fun getAllChatRoomsFlow(): Flow<List<ChatRoom>>

    @Query("SELECT * FROM chat_rooms WHERE id = :roomId LIMIT 1")
    suspend fun getChatRoomById(roomId: String): ChatRoom?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatRoom(chatRoom: ChatRoom)

    @Query("DELETE FROM chat_rooms WHERE id = :roomId")
    suspend fun deleteChatRoom(roomId: String)

    // --- Message Queries ---
    @Query("SELECT * FROM messages WHERE roomId = :roomId ORDER BY timestamp ASC")
    fun getMessagesForRoomFlow(roomId: String): Flow<List<Message>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message)

    @Query("DELETE FROM messages WHERE roomId = :roomId")
    suspend fun deleteMessagesForRoom(roomId: String)

    // --- Safety Reports Queries ---
    @Query("SELECT * FROM safety_reports ORDER BY timestamp DESC")
    fun getAllSafetyReportsFlow(): Flow<List<SafetyReport>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSafetyReport(report: SafetyReport)
}
