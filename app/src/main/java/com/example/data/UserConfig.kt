package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_config")
data class UserConfig(
    @PrimaryKey val id: Int = 0,
    val userName: String = "",
    val passwordHash: String = "", // This is the Master Password (Admin)
    val sosPassword: String = "", // This is the SOS Password (User)
    val sosLimit: Int = 3, // Daily SOS bypass limit (configured by Admin)
    val sosUsedToday: Int = 0, // Number of SOS bypasses used today
    val lastSosDate: String = "", // Date string (yyyy-MM-dd) to reset SOS daily count
    val isRegistered: Boolean = false,
    val lockMode: Int = 1, // 1 = Soft, 2 = Hard (3 min timeout), 3 = Absolute
    val isCurrentlyLocked: Boolean = false,
    val lastLockTime: Long = 0,
    val learningLevel: String = "Beginner", // Beginner, Intermediate, Advanced
    val ageGroup: String = "Adults", // Kids (6-10), Teens (11-16), Adults (17+)
    val adminPhone: String = "", // Admin phone number for daily reports
    val lessonsCompleted: Int = 0,
    val correctAnswersCount: Int = 0,
    val totalAnswersCount: Int = 0,
    
    // Daily report metrics
    val interactionsToday: Int = 0,
    val correctToday: Int = 0,
    val incorrectToday: Int = 0,
    val correctAfterExplanationToday: Int = 0,
    val lastReportDate: String = "" // Date string (yyyy-MM-dd) of the last processed day
)
