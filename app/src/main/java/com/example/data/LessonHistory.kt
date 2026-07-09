package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lesson_history")
data class LessonHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val question: String,
    val optionsJson: String, // Comma-separated or JSON list of options
    val correctAnswer: String,
    val userAnswer: String,
    val isCorrect: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
