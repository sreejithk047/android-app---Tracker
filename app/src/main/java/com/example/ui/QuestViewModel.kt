package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class CategoryProgress(
    val completed: Int,
    val total: Int,
    val percent: Float
)

class QuestViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: QuestRepository
    
    // UI Screen Navigation State (null = Categories Home, Long = Detail Category Quest List)
    private val _activeCategoryId = MutableStateFlow<Long?>(null)
    val activeCategoryId: StateFlow<Long?> = _activeCategoryId.asStateFlow()

    val categories: StateFlow<List<CategoryEntity>>
    val allTasks: StateFlow<List<TaskEntity>>
    val userStats: StateFlow<UserStatsEntity?>

    // Combined live progress ratios per category
    val categoryProgress: StateFlow<Map<Long, CategoryProgress>>

    // Event flow for showing a glamorous Level Up dialog
    private val _levelUpEvent = MutableStateFlow<Int?>(null)
    val levelUpEvent: StateFlow<Int?> = _levelUpEvent.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = QuestRepository(database)

        categories = repository.allCategories.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allTasks = repository.allTasks.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        userStats = repository.userStats.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

        categoryProgress = combine(categories, allTasks) { catList, taskList ->
            catList.associate { category ->
                val catTasks = taskList.filter { it.categoryId == category.id }
                val total = catTasks.size
                val completed = catTasks.count { it.isCompleted }
                val percent = if (total > 0) completed.toFloat() / total else 0f
                category.id to CategoryProgress(
                    completed = completed,
                    total = total,
                    percent = percent
                )
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

        // Run seeding in background immediately
        viewModelScope.launch {
            repository.seedIfNeeded()
        }
    }

    fun getTasksForCategory(categoryId: Long): Flow<List<TaskEntity>> {
        return repository.getTasksForCategory(categoryId)
    }

    // Navigation Controls
    fun openCategory(categoryId: Long) {
        _activeCategoryId.value = categoryId
    }

    fun closeCategory() {
        _activeCategoryId.value = null
    }

    // Category CRUD operations
    fun createCategory(name: String, iconName: String) {
        viewModelScope.launch {
            repository.insertCategory(name, iconName)
        }
    }

    fun editCategory(category: CategoryEntity, newName: String, newIcon: String) {
        viewModelScope.launch {
            repository.updateCategory(category.copy(name = newName, iconName = newIcon))
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            // If deleting the active category, go back home
            if (_activeCategoryId.value == category.id) {
                _activeCategoryId.value = null
            }
            repository.deleteCategory(category)
        }
    }

    // Task CRUD operations
    fun createTask(categoryId: Long, title: String, rank: String) {
        viewModelScope.launch {
            // Rank stats corresponding to Solo Leveling Ranks
            val (xp, gold) = getRewardsForRank(rank)
            repository.insertTask(
                categoryId = categoryId,
                title = title,
                rank = rank,
                xpReward = xp,
                goldReward = gold
            )
        }
    }

    fun editTask(task: TaskEntity, title: String, rank: String) {
        viewModelScope.launch {
            val (xp, gold) = getRewardsForRank(rank)
            repository.updateTask(task.copy(title = title, rank = rank, xpReward = xp, goldReward = gold))
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            repository.deleteTask(task)
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch {
            val leveledUp = repository.toggleTaskCompletion(task)
            if (leveledUp) {
                // Fetch latest level to alert
                val stats = repository.userStats.firstOrNull() ?: databaseStats()
                _levelUpEvent.value = stats?.level ?: 2
            }
        }
    }

    fun clearLevelUpEvent() {
        _levelUpEvent.value = null
    }

    // Helper secondary lookup for stats inside ViewModel initialization if needed
    private suspend fun databaseStats(): UserStatsEntity? {
        val database = AppDatabase.getDatabase(getApplication())
        return database.userStatsDao().getUserStats()
    }

    // Reward balancing matching hunter rank expectations
    private fun getRewardsForRank(rank: String): Pair<Int, Int> {
        return when (rank) {
            "S-Rank" -> Pair(150, 75)
            "A-Rank" -> Pair(80, 40)
            "B-Rank" -> Pair(50, 25)
            "C-Rank" -> Pair(30, 15)
            "D-Rank" -> Pair(20, 10)
            else -> Pair(10, 5) // E-Rank
        }
    }
}
