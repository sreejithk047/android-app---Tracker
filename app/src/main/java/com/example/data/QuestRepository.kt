package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import java.util.Calendar

class QuestRepository(private val database: AppDatabase) {

    val allCategories: Flow<List<CategoryEntity>> = database.categoryDao().getAllCategories()
    val allTasks: Flow<List<TaskEntity>> = database.taskDao().getAllTasks()
    val userStats: Flow<UserStatsEntity?> = database.userStatsDao().getUserStatsFlow()

    fun getTasksForCategory(categoryId: Long): Flow<List<TaskEntity>> {
        return database.taskDao().getTasksForCategory(categoryId)
    }

    // Initialize Default Seed Data
    suspend fun seedIfNeeded() {
        // 1. Seed categories if empty
        val currentCategories = database.categoryDao().getAllCategories().firstOrNull()
        if (currentCategories.isNullOrEmpty()) {
            val defaults = listOf(
                CategoryEntity(name = "Fitness", iconName = "Fitness"),
                CategoryEntity(name = "Study", iconName = "Study"),
                CategoryEntity(name = "Work", iconName = "Work"),
                CategoryEntity(name = "Chores", iconName = "Chores"),
                CategoryEntity(name = "JavaScript", iconName = "Combat")
            )
            for (cat in defaults) {
                val catId = database.categoryDao().insertCategory(cat)
                
                // Add an initial demo quest to each seeded category
                val initialQuest = when (cat.name) {
                    "Fitness" -> TaskEntity(
                        categoryId = catId,
                        title = "Daily Warmup: 50 Pushups & 50 Squats",
                        rank = "D-Rank",
                        xpReward = 20,
                        goldReward = 10
                    )
                    "Study" -> TaskEntity(
                        categoryId = catId,
                        title = "Hunter's Creed: Read 10 pages of training guide",
                        rank = "E-Rank",
                        xpReward = 10,
                        goldReward = 5
                    )
                    "Work" -> TaskEntity(
                        categoryId = catId,
                        title = "Instance Dungeon: Complete main ticket sprint",
                        rank = "B-Rank",
                        xpReward = 50,
                        goldReward = 25
                    )
                    "Chores" -> TaskEntity(
                        categoryId = catId,
                        title = "Camp Cleaning: Wash dishes & take out trash",
                        rank = "E-Rank",
                        xpReward = 10,
                        goldReward = 5
                    )
                    else -> TaskEntity(
                        categoryId = catId,
                        title = "Shadow Monarch: Study Modern JavaScript closures",
                        rank = "C-Rank",
                        xpReward = 30,
                        goldReward = 15
                    )
                }
                database.taskDao().insertTask(initialQuest)
            }
        }

        // 2. Seed User Stats if empty
        val currentStats = database.userStatsDao().getUserStats()
        if (currentStats == null) {
            val initialStats = UserStatsEntity(
                id = 1,
                level = 1,
                currentXp = 0,
                requiredXp = 100,
                dailyStreak = 0,
                totalGold = 0,
                lastCompletionTime = 0L,
                totalTasksCompleted = 0
            )
            database.userStatsDao().insertOrUpdateUserStats(initialStats)
        }
    }

    // Category CRUD
    suspend fun insertCategory(name: String, iconName: String): Long {
        return database.categoryDao().insertCategory(
            CategoryEntity(name = name, iconName = iconName)
        )
    }

    suspend fun updateCategory(category: CategoryEntity) {
        database.categoryDao().updateCategory(category)
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        database.categoryDao().deleteCategory(category)
    }

    suspend fun deleteCategoryById(id: Long) {
        database.categoryDao().deleteCategoryById(id)
    }

    // Task CRUD
    suspend fun insertTask(
        categoryId: Long,
        title: String,
        rank: String,
        xpReward: Int,
        goldReward: Int
    ): Long {
        return database.taskDao().insertTask(
            TaskEntity(
                categoryId = categoryId,
                title = title,
                rank = rank,
                xpReward = xpReward,
                goldReward = goldReward,
                isCompleted = false
            )
        )
    }

    suspend fun updateTask(task: TaskEntity) {
        database.taskDao().updateTask(task)
    }

    suspend fun deleteTask(task: TaskEntity) {
        database.taskDao().deleteTask(task)
    }

    suspend fun deleteTaskById(id: Long) {
        database.taskDao().deleteTaskById(id)
    }

    // Task check toggle containing leveling/XP physics
    // Returns boolean indicating if a Level Up occurred!
    suspend fun toggleTaskCompletion(task: TaskEntity): Boolean {
        val newStatus = !task.isCompleted
        val updatedTask = task.copy(
            isCompleted = newStatus,
            completedAt = if (newStatus) System.currentTimeMillis() else null
        )
        database.taskDao().updateTask(updatedTask)

        // Get and update stats
        val stats = database.userStatsDao().getUserStats() ?: UserStatsEntity(id = 1)
        var didLevelUp = false

        val updatedStats = if (newStatus) {
            // Task Completed: Add XP and Gold
            var tempXp = stats.currentXp + task.xpReward
            var tempLevel = stats.level
            var tempRequiredXp = stats.requiredXp
            
            // Loop in case user earns enough XP to level up multiple times in one go
            while (tempXp >= tempRequiredXp) {
                tempXp -= tempRequiredXp
                tempLevel += 1
                tempRequiredXp = 100 + (tempLevel - 1) * 50
                didLevelUp = true
            }

            // Streak system computation
            val now = System.currentTimeMillis()
            val newStreak = calculateNewStreak(stats.lastCompletionTime, now, stats.dailyStreak)

            stats.copy(
                level = tempLevel,
                currentXp = tempXp,
                requiredXp = tempRequiredXp,
                dailyStreak = newStreak,
                totalGold = stats.totalGold + task.goldReward,
                lastCompletionTime = now,
                totalTasksCompleted = stats.totalTasksCompleted + 1
            )
        } else {
            // Task Uncompleted: Subtract XP and Gold (cap progress values at 0)
            var tempXp = stats.currentXp - task.xpReward
            if (tempXp < 0) {
                tempXp = 0
            }
            val newGold = (stats.totalGold - task.goldReward).coerceAtLeast(0)
            val completedCount = (stats.totalTasksCompleted - 1).coerceAtLeast(0)

            stats.copy(
                currentXp = tempXp,
                totalGold = newGold,
                totalTasksCompleted = completedCount
            )
        }

        database.userStatsDao().insertOrUpdateUserStats(updatedStats)
        return didLevelUp
    }

    // Helper to compute consecutive daily streaks
    private fun calculateNewStreak(lastTime: Long, now: Long, currentStreak: Int): Int {
        if (lastTime == 0L) return 1

        val lastCal = Calendar.getInstance().apply { timeInMillis = lastTime }
        val nowCal = Calendar.getInstance().apply { timeInMillis = now }

        // Standard days since epoch difference
        val lastDayEpoch = lastTime / (1000 * 60 * 60 * 24)
        val nowDayEpoch = now / (1000 * 60 * 60 * 24)

        return when {
            nowDayEpoch == lastDayEpoch -> {
                // Same day, streak does not change
                currentStreak.coerceAtLeast(1)
            }
            nowDayEpoch == lastDayEpoch + 1 -> {
                // Next day, increment streak!
                currentStreak + 1
            }
            else -> {
                // Missed a day or more: streak resets to 1
                1
            }
        }
    }
}
