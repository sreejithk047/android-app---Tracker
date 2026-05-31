package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val iconName: String = "Quest", // e.g., "Work", "Fitness", "Study", "Chores", "Combat"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["categoryId"])]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val categoryId: Long,
    val title: String,
    val isCompleted: Boolean = false,
    val rank: String = "E-Rank", // E-Rank, D-Rank, C-Rank, B-Rank, A-Rank, S-Rank
    val xpReward: Int = 10,
    val goldReward: Int = 5,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_stats")
data class UserStatsEntity(
    @PrimaryKey val id: Int = 1, // Static ID for single-row
    val level: Int = 1,
    val currentXp: Int = 0,
    val requiredXp: Int = 100,
    val dailyStreak: Int = 0,
    val totalGold: Int = 0,
    val lastCompletionTime: Long = 0L,
    val totalTasksCompleted: Int = 0
)
