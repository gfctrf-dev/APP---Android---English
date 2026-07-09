package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_facts")
data class UserFact(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val factKey: String, // e.g., "girlfriend", "music_genre", "hobby"
    val factValue: String, // e.g., "Inna", "rock", "guitar"
    val description: String, // e.g., "Дівчину звуть Інна"
    val timestamp: Long = System.currentTimeMillis()
)
