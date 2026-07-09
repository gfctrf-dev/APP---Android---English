package com.example.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AppRepository(context: Context) {
    private val database: AppDatabase = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "english_lock_database"
    ).fallbackToDestructiveMigration().build()

    private val dao = database.appDao()

    // User Config
    val userConfigFlow: Flow<UserConfig?> = dao.getUserConfigFlow()

    suspend fun getUserConfig(): UserConfig {
        return dao.getUserConfig() ?: UserConfig().also {
            dao.insertUserConfig(it)
        }
    }

    suspend fun saveUserConfig(config: UserConfig) {
        dao.insertUserConfig(config)
    }

    // User Facts
    val allFactsFlow: Flow<List<UserFact>> = dao.getAllFactsFlow()

    suspend fun getAllFacts(): List<UserFact> {
        return dao.getAllFacts()
    }

    suspend fun saveFact(key: String, value: String, description: String) {
        dao.insertFact(UserFact(factKey = key, factValue = value, description = description))
    }

    suspend fun deleteFact(key: String) {
        dao.deleteFactByKey(key)
    }

    // Lesson History
    val lessonHistoryFlow: Flow<List<LessonHistory>> = dao.getLessonHistoryFlow()

    suspend fun saveLessonHistory(history: LessonHistory, isCorrectAfterExplanation: Boolean = false) {
        dao.insertLessonHistory(history)
        
        // Update User stats
        val config = getUserConfig()
        val isCorrect = history.isCorrect
        
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val currentDate = sdf.format(java.util.Date())
        
        var currentConfig = config
        
        // Check daily reset / report
        if (config.lastReportDate.isNotEmpty() && config.lastReportDate != currentDate) {
            val reportMessage = """
                📊 ЩОДЕННИЙ ЗВІТ ДЛЯ АДМІНІСТРАТОРА (надіслано на номер ${config.adminPhone}):
                - Дата: ${config.lastReportDate}
                - Взаємодій: ${config.interactionsToday}
                - Правильних відповідей: ${config.correctToday}
                - Неправильних відповідей: ${config.incorrectToday}
                - Правильних після пояснень: ${config.correctAfterExplanationToday}
            """.trimIndent()
            
            addChatMessage("ai", reportMessage)
            
            currentConfig = config.copy(
                interactionsToday = 0,
                correctToday = 0,
                incorrectToday = 0,
                correctAfterExplanationToday = 0,
                sosUsedToday = 0,
                lastReportDate = currentDate,
                lastSosDate = currentDate
            )
        } else if (config.lastReportDate.isEmpty()) {
            currentConfig = config.copy(
                lastReportDate = currentDate,
                lastSosDate = currentDate
            )
        }
        
        val finalConfig = currentConfig.copy(
            interactionsToday = currentConfig.interactionsToday + 1,
            correctToday = currentConfig.correctToday + (if (isCorrect && !isCorrectAfterExplanation) 1 else 0),
            incorrectToday = currentConfig.incorrectToday + (if (!isCorrect) 1 else 0),
            correctAfterExplanationToday = currentConfig.correctAfterExplanationToday + (if (isCorrectAfterExplanation) 1 else 0),
            lessonsCompleted = currentConfig.lessonsCompleted + 1,
            correctAnswersCount = currentConfig.correctAnswersCount + (if (isCorrect) 1 else 0),
            totalAnswersCount = currentConfig.totalAnswersCount + 1
        )
        saveUserConfig(finalConfig)
    }

    suspend fun checkAndProcessDailyReset(): Boolean {
        val config = getUserConfig()
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val currentDate = sdf.format(java.util.Date())
        
        if (config.lastReportDate.isNotEmpty() && config.lastReportDate != currentDate) {
            val reportMessage = """
                📊 ЩОДЕННИЙ ЗВІТ ДЛЯ АДМІНІСТРАТОРА (надіслано на номер ${config.adminPhone}):
                - Дата: ${config.lastReportDate}
                - Взаємодій: ${config.interactionsToday}
                - Правильних відповідей: ${config.correctToday}
                - Неправильних відповідей: ${config.incorrectToday}
                - Правильних після пояснень: ${config.correctAfterExplanationToday}
            """.trimIndent()
            
            addChatMessage("ai", reportMessage)
            
            val updated = config.copy(
                interactionsToday = 0,
                correctToday = 0,
                incorrectToday = 0,
                correctAfterExplanationToday = 0,
                sosUsedToday = 0,
                lastReportDate = currentDate,
                lastSosDate = currentDate
            )
            saveUserConfig(updated)
            return true
        } else if (config.lastReportDate.isEmpty()) {
            saveUserConfig(config.copy(
                lastReportDate = currentDate,
                lastSosDate = currentDate
            ))
        }
        return false
    }

    // Chat Messages
    val chatMessagesFlow: Flow<List<ChatMessage>> = dao.getChatMessagesFlow()

    suspend fun addChatMessage(sender: String, text: String): ChatMessage {
        val message = ChatMessage(sender = sender, text = text)
        dao.insertChatMessage(message)
        return message
    }

    suspend fun clearChatHistory() {
        dao.clearChatHistory()
    }

    companion object {
        @Volatile
        private var INSTANCE: AppRepository? = null

        fun getInstance(context: Context): AppRepository {
            return INSTANCE ?: synchronized(this) {
                val instance = AppRepository(context)
                INSTANCE = instance
                instance
            }
        }
    }
}
