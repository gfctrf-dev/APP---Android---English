package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // User Config
    @Query("SELECT * FROM user_config WHERE id = 0")
    fun getUserConfigFlow(): Flow<UserConfig?>

    @Query("SELECT * FROM user_config WHERE id = 0")
    suspend fun getUserConfig(): UserConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserConfig(config: UserConfig)

    // User Facts
    @Query("SELECT * FROM user_facts ORDER BY timestamp DESC")
    fun getAllFactsFlow(): Flow<List<UserFact>>

    @Query("SELECT * FROM user_facts ORDER BY timestamp DESC")
    suspend fun getAllFacts(): List<UserFact>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFact(fact: UserFact)

    @Query("DELETE FROM user_facts WHERE factKey = :key")
    suspend fun deleteFactByKey(key: String)

    // Lesson History
    @Query("SELECT * FROM lesson_history ORDER BY timestamp DESC")
    fun getLessonHistoryFlow(): Flow<List<LessonHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessonHistory(history: LessonHistory)

    // Chat Messages
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getChatMessagesFlow(): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatHistory()
}
