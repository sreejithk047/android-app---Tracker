package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.CategoryEntity
import com.example.data.TaskEntity
import com.example.data.UserStatsEntity
import com.example.ui.QuestViewModel
import com.example.ui.theme.*

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(SoloBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
          QuestTrackerApp()
        }
      }
    }
  }
}

@Composable
fun QuestTrackerApp(viewModel: QuestViewModel = viewModel()) {
  val stats by viewModel.userStats.collectAsState()
  val activeCategoryId by viewModel.activeCategoryId.collectAsState()
  val categories by viewModel.categories.collectAsState()
  val categoryProgress by viewModel.categoryProgress.collectAsState()
  val levelUpLevel by viewModel.levelUpEvent.collectAsState()

  // State dialogs
  var showCreateCategoryDialog by remember { mutableStateOf(false) }
  var showEditCategoryDialog by remember { mutableStateOf<CategoryEntity?>(null) }
  var showInfoDialog by remember { mutableStateOf(false) }

  Scaffold(
    modifier = Modifier.fillMaxSize().testTag("main_scaffold"),
    containerColor = SoloBackground,
    topBar = {
      TopAppBarHeader(
        stats = stats,
        onBackClick = if (activeCategoryId != null) { { viewModel.closeCategory() } } else null,
        onInfoClick = { showInfoDialog = true }
      )
    },
    floatingActionButton = {
      if (activeCategoryId == null) {
        FloatingActionButton(
          onClick = { showCreateCategoryDialog = true },
          containerColor = NeonBlueGlow,
          contentColor = SoloBackground,
          shape = CutCornerShape(8.dp),
          modifier = Modifier.testTag("add_category_fab")
        ) {
          Icon(Icons.Default.Add, contentDescription = "New Sector")
        }
      }
    }
  ) { paddingValues ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(paddingValues)
    ) {
      if (activeCategoryId == null) {
        // --- Categories Screen (Home) ---
        CategoryListScreen(
          stats = stats,
          categories = categories,
          progressMap = categoryProgress,
          onCategoryClick = { viewModel.openCategory(it) },
          onCategoryEdit = { showEditCategoryDialog = it },
          onCategoryDelete = { viewModel.deleteCategory(it) }
        )
      } else {
        // --- Tasks Screen (Category Detail) ---
        val targetCatId = activeCategoryId!!
        val activeCategory = categories.find { it.id == targetCatId }
        val allTasksForCategory by viewModel.getTasksForCategory(targetCatId).collectAsState(initial = emptyList())

        if (activeCategory != null) {
          TaskDetailScreen(
            category = activeCategory,
            tasks = allTasksForCategory,
            onBack = { viewModel.closeCategory() },
            onToggle = { viewModel.toggleTaskCompletion(it) },
            onAddTask = { title, rank -> viewModel.createTask(targetCatId, title, rank) },
            onEditTask = { task, title, rank -> viewModel.editTask(task, title, rank) },
            onDeleteTask = { viewModel.deleteTask(it) }
          )
        } else {
          // Fallback if category invalid
          viewModel.closeCategory()
        }
      }

      // Dialog overlays
      if (showCreateCategoryDialog) {
        CategoryDialog(
          title = "INITIALIZE NEW SECTOR",
          onDismiss = { showCreateCategoryDialog = false },
          onSave = { name, icon ->
            viewModel.createCategory(name, icon)
            showCreateCategoryDialog = false
          }
        )
      }

      if (showEditCategoryDialog != null) {
        CategoryDialog(
          title = "RE-CONFIGURE SECTOR",
          initialName = showEditCategoryDialog!!.name,
          initialIcon = showEditCategoryDialog!!.iconName,
          onDismiss = { showEditCategoryDialog = null },
          onSave = { name, icon ->
            viewModel.editCategory(showEditCategoryDialog!!, name, icon)
            showEditCategoryDialog = null
          }
        )
      }

      if (showInfoDialog) {
        HunterCreedDialog(onDismiss = { showInfoDialog = false })
      }

      // Level up celebration dialog
      if (levelUpLevel != null) {
        LevelUpCelebrationDialog(
          level = levelUpLevel!!,
          onDismiss = { viewModel.clearLevelUpEvent() }
        )
      }
    }
  }
}

// ==========================================
// SUB-SCREENS: CATEGORY SECTOR
// ==========================================
@Composable
fun CategoryListScreen(
  stats: UserStatsEntity?,
  categories: List<CategoryEntity>,
  progressMap: Map<Long, com.example.ui.CategoryProgress>,
  onCategoryClick: (Long) -> Unit,
  onCategoryEdit: (CategoryEntity) -> Unit,
  onCategoryDelete: (CategoryEntity) -> Unit
) {
  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    contentPadding = PaddingValues(bottom = 80.dp)
  ) {
    // 1. Hunter Status Card
    item {
      HunterStatusDashboard(stats = stats)
    }

    // 2. Active sectors header
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "ACTIVE INSTANCE SECTORS",
          color = NeonBlueGlow,
          style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
          )
        )
        Text(
          text = "${categories.size} ACTIVE",
          color = TextMuted,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold
        )
      }
    }

    // 3. Category instances list
    if (categories.isEmpty()) {
      item {
        EmptyStateCard(
          title = "NO INSTANCES CREATED",
          subtitle = "Tap the glowing [+] button to initialize your first hunting gate."
        )
      }
    } else {
      items(categories, key = { it.id }) { cat ->
        val progress = progressMap[cat.id] ?: com.example.ui.CategoryProgress(0, 0, 0f)
        CategoryCard(
          category = cat,
          progress = progress,
          onClick = { onCategoryClick(cat.id) },
          onEdit = { onCategoryEdit(cat) },
          onDelete = { onCategoryDelete(cat) }
        )
      }
    }
  }
}

// ==========================================
// SUB-SCREENS: TASKS GATE DETAIL
// ==========================================
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun TaskDetailScreen(
  category: CategoryEntity,
  tasks: List<TaskEntity>,
  onBack: () -> Unit,
  onToggle: (TaskEntity) -> Unit,
  onAddTask: (String, String) -> Unit,
  onEditTask: (TaskEntity, String, String) -> Unit,
  onDeleteTask: (TaskEntity) -> Unit
) {
  var showAddTaskDialog by remember { mutableStateOf(false) }
  var showEditTaskDialog by remember { mutableStateOf<TaskEntity?>(null) }

  val total = tasks.size
  val completed = tasks.count { it.isCompleted }
  val progress = if (total > 0) completed.toFloat() / total else 0f

  Box(modifier = Modifier.fillMaxSize().testTag("task_detail_screen")) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 16.dp)
    ) {
      // Return button header
      TextButton(
        onClick = onBack,
        colors = ButtonDefaults.textButtonColors(contentColor = NeonBlueGlow),
        modifier = Modifier.padding(top = 8.dp).offset(x = (-8).dp).testTag("back_to_categories")
      ) {
        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Return")
        Text("RETURN TO HOME SECTORS", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp))
      }

      // Title Card of active category
      Card(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 8.dp)
          .border(1.dp, SoloSurfaceBorder, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = SoloSurface.copy(alpha = 0.8f)),
        shape = RoundedCornerShape(16.dp)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text(
                text = "DUNGEON SECTOR GATE",
                color = NeonPurpleGlow,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
              )
              Text(
                text = category.name.uppercase(),
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
              )
            }
            Icon(
              imageVector = getIconForName(category.iconName),
              contentDescription = category.iconName,
              tint = NeonBlueGlow,
              modifier = Modifier.size(32.dp)
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          // Progress statistics
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "QUEST CLEARANCE RATIO",
              color = TextSecondary,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 1.sp
            )
            Text(
              text = "$completed / $total QUESTS CLEANED (${(progress * 100).toInt()}%)",
              color = if (progress == 1f && total > 0) TaskCompletedGreen else NeonBlueGlow,
              fontSize = 11.sp,
              fontWeight = FontWeight.ExtraBold
            )
          }

          Spacer(modifier = Modifier.height(6.dp))

          LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
            color = if (progress == 1f && total > 0) TaskCompletedGreen else NeonBlueGlow,
            trackColor = SoloBackground,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Tasks List Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "ACTIVE MONARCH QUESTS",
          color = TextSecondary,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.5.sp
        )

        Button(
          onClick = { showAddTaskDialog = true },
          colors = ButtonDefaults.buttonColors(containerColor = NeonPurpleGlow, contentColor = TextPrimary),
          shape = CutCornerShape(6.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.height(32.dp).testTag("add_quest_button")
        ) {
          Icon(Icons.Default.Add, contentDescription = "Add", modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("NEW QUEST", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }

      // Quest checklist
      if (tasks.isEmpty()) {
        Spacer(modifier = Modifier.height(24.dp))
        EmptyStateCard(
          title = "SECTOR SECURITY IS CLEAR",
          subtitle = "No active tasks in this gate. Summon a new quest to begin leveling!"
        )
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .testTag("quest_list_column"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = PaddingValues(top = 8.dp, bottom = 100.dp)
        ) {
          items(tasks, key = { it.id }) { task ->
            QuestItemCard(
              task = task,
              onToggle = { onToggle(task) },
              onEdit = { showEditTaskDialog = task },
              onDelete = { onDeleteTask(task) }
            )
          }
        }
      }
    }

    // Dialog overlays
    if (showAddTaskDialog) {
      QuestDialog(
        title = "REGISTER SYSTEM QUEST",
        onDismiss = { showAddTaskDialog = false },
        onSave = { title, rank ->
          onAddTask(title, rank)
          showAddTaskDialog = false
        }
      )
    }

    if (showEditTaskDialog != null) {
      QuestDialog(
        title = "MODIFY ACTIVE QUEST",
        initialTitle = showEditTaskDialog!!.title,
        initialRank = showEditTaskDialog!!.rank,
        onDismiss = { showEditTaskDialog = null },
        onSave = { title, rank ->
          onEditTask(showEditTaskDialog!!, title, rank)
          showEditTaskDialog = null
        }
      )
    }
  }
}

// ==========================================
// COMPONENT: TOP APP BAR HEADER
// ==========================================
@Composable
fun TopAppBarHeader(
  stats: UserStatsEntity?,
  onBackClick: (() -> Unit)?,
  onInfoClick: () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(
        Brush.verticalGradient(
          colors = listOf(SoloSurfaceHeader, SoloBackground)
        )
      )
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (onBackClick != null) {
            IconButton(
              onClick = onBackClick,
              modifier = Modifier.padding(end = 4.dp).testTag("header_back_button")
            ) {
              Icon(Icons.Default.ArrowBack, contentDescription = "Return", tint = NeonBlueGlow)
            }
          }
          Column {
            Text(
              text = "SYSTEM ACTIVE",
              color = NeonBlueGlow,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 3.sp
            )
            Text(
              text = "QUEST COMPLETE",
              color = TextPrimary,
              fontSize = 18.sp,
              fontWeight = FontWeight.Black,
              letterSpacing = 1.sp
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          // Hunter Rank Indicator
          val rankString = getHunterRankName(stats?.level ?: 1)
          Box(
            modifier = Modifier
              .border(1.dp, NeonPurpleGlow, CutCornerShape(4.dp))
              .background(SoloSurface)
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Text(
              text = rankString.split(" ")[0], // Shows rank like "S-RANK"
              color = NeonPurpleGlow,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              letterSpacing = 1.sp
            )
          }

          Spacer(modifier = Modifier.width(8.dp))

          IconButton(
            onClick = onInfoClick,
            modifier = Modifier.testTag("info_rules_button")
          ) {
            Icon(Icons.Default.Info, contentDescription = "Rules", tint = TextSecondary)
          }
        }
      }
    }
    HorizontalDivider(color = SoloSurfaceBorder, thickness = 1.dp)
  }
}

// ==========================================
// COMPONENT: HUNTER DASHBOARD STATE (STATS)
// ==========================================
@Composable
fun HunterStatusDashboard(stats: UserStatsEntity?) {
  val level = stats?.level ?: 1
  val xp = stats?.currentXp ?: 0
  val requiredXp = stats?.requiredXp ?: 100
  val progress = if (requiredXp > 0) xp.toFloat() / requiredXp else 0f
  val streak = stats?.dailyStreak ?: 0
  val gold = stats?.totalGold ?: 0
  val completed = stats?.totalTasksCompleted ?: 0

  // Calculate stats dynamically for pure Solo Leveling immersion
  val str = level * 3 + 12
  val agi = level * 2 + 10
  val vit = level * 2 + 11
  val intel = level * 4 + 8
  val sense = level * 1 + 6

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 16.dp)
      .border(1.dp, SoloSurfaceBorder, CutCornerShape(8.dp)),
    colors = CardDefaults.cardColors(containerColor = SoloSurface),
    shape = CutCornerShape(8.dp)
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      // Identification
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "SYSTEM REGISTRY: LEVEL $level",
            color = NeonBlueGlow,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
          )
          Text(
            text = getHunterRankName(level),
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.5.sp
          )
        }

        // Streak Counter Box
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .background(SoloSurfaceHeader, RoundedCornerShape(4.dp))
            .border(1.dp, SoloSurfaceBorder, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Text("🔥", fontSize = 14.sp)
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "$streak DAY STREAK",
            color = GoldReward,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Experience Progress Bar (Styled beautifully)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "EXP STATE",
          color = TextSecondary,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "$xp / $requiredXp XP",
          color = NeonBlueGlow,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          fontFamily = FontFamily.Monospace
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(8.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(SoloBackground)
          .border(0.5.dp, Color(0x80334155), RoundedCornerShape(4.dp))
      ) {
        // Glowing animated linear indicator
        Box(
          modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
            .background(
              Brush.horizontalGradient(
                listOf(
                  Color(0xFF9333EA), // purple-600
                  Color(0xFF22D3EE), // cyan-400
                  Color(0xFF99F6E4)  // light cyan/teal
                )
              )
            )
        )
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Multi-column attributes
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        // Left Column: Core Attributes
        Column(modifier = Modifier.weight(1.2f)) {
          Text(
            text = "HUNTER STATUS COEFFICIENTS",
            color = NeonPurpleGlow,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 6.dp)
          )
          AttributeRow("STRENGTH (STR)", str)
          AttributeRow("AGILITY (AGI)", agi)
          AttributeRow("VITALITY (VIT)", vit)
          AttributeRow("INTELLIGENCE (INT)", intel)
          AttributeRow("SENSE (SEN)", sense)
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Right Column: Inventory details
        Column(
          modifier = Modifier
            .weight(0.8f)
            .background(SoloSurfaceHeader, CutCornerShape(6.dp))
            .border(0.5.dp, SoloSurfaceBorder, CutCornerShape(6.dp))
            .padding(12.dp)
        ) {
          Text(
            text = "RECOVERED SPECS",
            color = TextSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
          )
          Spacer(modifier = Modifier.height(8.dp))

          // Gold Balance representation
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🪙", fontSize = 16.sp)
            Spacer(modifier = Modifier.width(6.dp))
            Column {
              Text("GOLD CASHED", color = TextMuted, fontSize = 8.sp)
              Text(
                text = "${gold}G",
                color = GoldReward,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          // Quests complete representation
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⚔️", fontSize = 16.sp)
            Spacer(modifier = Modifier.width(6.dp))
            Column {
              Text("QUEST CLEANED", color = TextMuted, fontSize = 8.sp)
              Text(
                text = "$completed",
                color = NeonBlueGlow,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun AttributeRow(label: String, value: Int) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(label, color = TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    Text("$value pts", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
  }
}

// ==========================================
// COMPONENT: CATEGORY CARD
// ==========================================
@Composable
fun CategoryCard(
  category: CategoryEntity,
  progress: com.example.ui.CategoryProgress,
  onClick: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val accentColor = when (category.iconName) {
    "Fitness" -> NeonPurpleGlow
    "Study" -> Color(0xFFF59E0B) // Amber-500
    "Work" -> Color(0xFF3B82F6) // Blue-500
    "Chores" -> Color(0xFF10B981) // Emerald-500
    "Combat" -> NeonBlueGlow
    else -> NeonBlueGlow
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("category_card_${category.id}")
      .border(
        width = 0.5.dp,
        color = SoloSurfaceBorder,
        shape = RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 12.dp, bottomEnd = 12.dp)
      )
      .clickable { onClick() },
    colors = CardDefaults.cardColors(containerColor = SoloSurface.copy(alpha = 0.6f)),
    shape = RoundedCornerShape(topStart = 0.dp, bottomStart = 0.dp, topEnd = 12.dp, bottomEnd = 12.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
    ) {
      // Accent vertical border-l-4 on the left
      Box(
        modifier = Modifier
          .width(4.dp)
          .fillMaxHeight()
          .background(accentColor)
      )

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(16.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CutCornerShape(4.dp))
                .background(SoloSurfaceHeader)
                .border(0.5.dp, accentColor, CutCornerShape(4.dp)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = getIconForName(category.iconName),
                contentDescription = "Icon",
                tint = accentColor,
                modifier = Modifier.size(20.dp)
              )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
              Text(
                text = "INSTANCE GATE",
                color = accentColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
              )
              Text(
                text = category.name,
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                letterSpacing = 0.5.sp
              )
            }
          }

          // Inline edit / delete action icons to ensure extreme clarity & accessibility
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onEdit,
              modifier = Modifier.size(36.dp).testTag("edit_category_${category.id}")
            ) {
              Icon(Icons.Default.Edit, contentDescription = "Edit Category", tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(
              onClick = onDelete,
              modifier = Modifier.size(36.dp).testTag("delete_category_${category.id}")
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Delete Category", tint = RankS, modifier = Modifier.size(16.dp))
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Stats
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          val completedPct = (progress.percent * 100).toInt()
          Text(
            text = "CLEARANCE: $completedPct%",
            color = if (progress.percent == 1f && progress.total > 0) TaskCompletedGreen else accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp
          )
          Text(
            text = "${progress.completed} / ${progress.total} ACTIONS",
            color = TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
          progress = { progress.percent },
          modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp)),
          color = if (progress.percent == 1f && progress.total > 0) TaskCompletedGreen else accentColor,
          trackColor = SoloBackground,
        )
      }
    }
  }
}

// ==========================================
// COMPONENT: QUEST ELEMENT CARD (ITEM)
// ==========================================
@Composable
fun QuestItemCard(
  task: TaskEntity,
  onToggle: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val rankColor = getColourForRank(task.rank)

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("task_item_${task.id}")
      .border(0.5.dp, SoloSurfaceBorder, RoundedCornerShape(12.dp)),
    colors = CardDefaults.cardColors(
      containerColor = if (task.isCompleted) SoloSurfaceHeader.copy(alpha = 0.4f) else SoloSurface.copy(alpha = 0.8f)
    ),
    shape = RoundedCornerShape(12.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // stylized checkbox with glowing checkbox frame matching Solo Leveling aesthetic
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(SoloBackground)
          .border(
            width = 1.5.dp,
            color = if (task.isCompleted) TaskCompletedGreen else NeonBlueGlow,
            shape = RoundedCornerShape(4.dp)
          )
          .clickable { onToggle() },
        contentAlignment = Alignment.Center
      ) {
        if (task.isCompleted) {
          Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Cleared",
            tint = TaskCompletedGreen,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      // Task text content
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          // Rank text indicator
          Box(
            modifier = Modifier
              .border(0.5.dp, rankColor, RoundedCornerShape(2.dp))
              .background(rankColor.copy(alpha = 0.15f))
              .padding(horizontal = 4.dp, vertical = 2.dp)
          ) {
            Text(
              text = task.rank,
              color = rankColor,
              fontSize = 8.sp,
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Monospace
            )
          }

          Spacer(modifier = Modifier.width(6.dp))

          // Rewards label
          Text(
            text = "+${task.xpReward} XP / +${task.goldReward}G",
            color = if (task.isCompleted) TextMuted else GoldReward,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
          )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = task.title,
          color = if (task.isCompleted) TextMuted else TextPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }

      // Action Row: Edit & Delete buttons with sizes adhering strictly to accessibility heights
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onEdit,
          modifier = Modifier.size(36.dp).testTag("edit_quest_${task.id}")
        ) {
          Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = "Edit Quest",
            tint = TextSecondary,
            modifier = Modifier.size(16.dp)
          )
        }

        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(36.dp).testTag("delete_quest_${task.id}")
        ) {
          Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = "Delete Quest",
            tint = RankS,
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }
  }
}

// ==========================================
// UTILS & GRAPHICS MAPPINGS
// ==========================================
@Composable
fun EmptyStateCard(title: String, subtitle: String) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 12.dp)
      .border(0.5.dp, SoloSurfaceBorder, CutCornerShape(8.dp)),
    colors = CardDefaults.cardColors(containerColor = SoloSurfaceHeader),
    shape = CutCornerShape(8.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = Icons.Default.Warning,
        contentDescription = "System idle",
        tint = NeonPurpleGlow,
        modifier = Modifier.size(40.dp)
      )
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = title,
        color = TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        textAlign = TextAlign.Center
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = subtitle,
        color = TextSecondary,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp)
      )
    }
  }
}

fun getIconForName(name: String): ImageVector {
  return when (name) {
    "Fitness" -> Icons.Default.Favorite
    "Study" -> Icons.Default.Star
    "Work" -> Icons.Default.Build
    "Chores" -> Icons.Default.Refresh
    "Combat" -> Icons.Default.PlayArrow
    else -> Icons.Default.Info
  }
}

fun getColourForRank(rank: String): Color {
  return when (rank) {
    "S-Rank" -> RankS
    "A-Rank" -> RankA
    "B-Rank" -> RankB
    "C-Rank" -> RankC
    "D-Rank" -> RankD
    else -> RankE // E-Rank
  }
}

fun getHunterRankName(level: Int): String {
  return when {
    level >= 35 -> "S-RANK SHADOW MONARCH"
    level >= 26 -> "A-RANK ELITE HUNTER"
    level >= 19 -> "B-RANK RAID COMMANDER"
    level >= 12 -> "C-RANK DUNGEON VETERAN"
    level >= 6 -> "D-RANK COMBAT HUNTER"
    else -> "E-RANK NEOPHYTE HUNTER" // level 1-5
  }
}

// ==========================================
// DIALOG: CATEGORY DESIGNATOR
// ==========================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryDialog(
  title: String,
  initialName: String = "",
  initialIcon: String = "Fitness",
  onDismiss: () -> Unit,
  onSave: (String, String) -> Unit
) {
  var name by remember { mutableStateOf(initialName) }
  var selectedIcon by remember { mutableStateOf(initialIcon) }
  val iconChoices = listOf("Fitness", "Study", "Work", "Chores", "Combat")

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, NeonBlueGlow, CutCornerShape(8.dp)),
      colors = CardDefaults.cardColors(containerColor = SoloSurface),
      shape = CutCornerShape(8.dp)
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Text(
          text = title,
          color = NeonBlueGlow,
          fontSize = 16.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 1.5.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Sector Name", color = TextSecondary) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = NeonBlueGlow,
            unfocusedBorderColor = SoloSurfaceBorder,
            focusedContainerColor = SoloBackground,
            unfocusedContainerColor = SoloBackground
          ),
          modifier = Modifier.fillMaxWidth().testTag("category_name_input"),
          singleLine = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
          text = "CHOOSE SECTOR MATRIX ICON",
          color = TextSecondary,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Grid selection
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          iconChoices.forEach { iconName ->
            val isSelected = iconName == selectedIcon
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(CutCornerShape(4.dp))
                .background(if (isSelected) NeonPurpleGlow.copy(alpha = 0.3f) else SoloSurfaceHeader)
                .border(
                  width = 1.dp,
                  color = if (isSelected) NeonPurpleGlow else SoloSurfaceBorder,
                  shape = CutCornerShape(4.dp)
                )
                .clickable { selectedIcon = iconName },
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = getIconForName(iconName),
                contentDescription = iconName,
                tint = if (isSelected) NeonBlueGlow else TextSecondary,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          TextButton(onClick = onDismiss, modifier = Modifier.testTag("dialog_cancel")) {
            Text("ABORT", color = TextSecondary)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = { if (name.isNotBlank()) onSave(name, selectedIcon) },
            colors = ButtonDefaults.buttonColors(containerColor = NeonBlueGlow, contentColor = SoloBackground),
            shape = CutCornerShape(4.dp),
            modifier = Modifier.testTag("save_category_button")
          ) {
            Text("CONFIRM", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

// ==========================================
// DIALOG: QUEST DESIGNATOR
// ==========================================
@Composable
fun QuestDialog(
  title: String,
  initialTitle: String = "",
  initialRank: String = "E-Rank",
  onDismiss: () -> Unit,
  onSave: (String, String) -> Unit
) {
  var questTitle by remember { mutableStateOf(initialTitle) }
  var selectedRank by remember { mutableStateOf(initialRank) }
  val rankChoices = listOf("E-Rank", "D-Rank", "C-Rank", "B-Rank", "A-Rank", "S-Rank")

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, NeonPurpleGlow, CutCornerShape(8.dp)),
      colors = CardDefaults.cardColors(containerColor = SoloSurface),
      shape = CutCornerShape(8.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp)
      ) {
        Text(
          text = title,
          color = NeonPurpleGlow,
          fontSize = 16.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 1.5.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
          value = questTitle,
          onValueChange = { questTitle = it },
          label = { Text("Quest Mission Title", color = TextSecondary) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedBorderColor = NeonPurpleGlow,
            unfocusedBorderColor = SoloSurfaceBorder,
            focusedContainerColor = SoloBackground,
            unfocusedContainerColor = SoloBackground
          ),
          modifier = Modifier.fillMaxWidth().testTag("quest_title_input"),
          singleLine = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
          text = "ASSIGN QUEST DIFFICULITY RANK",
          color = TextSecondary,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Scrolling or Row of Rank selections
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          rankChoices.forEach { rank ->
            val isSelected = rank == selectedRank
            val rankColor = getColourForRank(rank)
            Box(
              modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(CutCornerShape(4.dp))
                .background(if (isSelected) rankColor.copy(alpha = 0.2f) else SoloSurfaceHeader)
                .border(
                  width = 1.dp,
                  color = if (isSelected) rankColor else SoloSurfaceBorder,
                  shape = CutCornerShape(4.dp)
                )
                .clickable { selectedRank = rank },
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = rank.split("-")[0],
                color = if (isSelected) rankColor else TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Dynamic rewards notification
        val rewardsText = when (selectedRank) {
          "S-Rank" -> "+150 XP / +75 Gold (Legendary Clears)"
          "A-Rank" -> "+80 XP / +40 Gold (Elite Clearance)"
          "B-Rank" -> "+50 XP / +25 Gold (Dungeon Master Clears)"
          "C-Rank" -> "+30 XP / +15 Gold (Intermediate Activity)"
          "D-Rank" -> "+20 XP / +10 Gold (Basic Challenge)"
          else -> "+10 XP / +5 Gold (Easy Objective)"
        }
        Text(
          text = "System Rewards: $rewardsText",
          color = GoldReward,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          fontFamily = FontFamily.Monospace,
          modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          TextButton(onClick = onDismiss, modifier = Modifier.testTag("dialog_quest_cancel")) {
            Text("CANCEL", color = TextSecondary)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = { if (questTitle.isNotBlank()) onSave(questTitle, selectedRank) },
            colors = ButtonDefaults.buttonColors(containerColor = NeonPurpleGlow, contentColor = TextPrimary),
            shape = CutCornerShape(4.dp),
            modifier = Modifier.testTag("save_quest_button")
          ) {
            Text("REGISTER", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

// ==========================================
// DIALOG: THE GREED DIALOG RULES / INSTRUCTIONS
// ==========================================
@Composable
fun HunterCreedDialog(onDismiss: () -> Unit) {
  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, NeonBlueGlow, CutCornerShape(8.dp)),
      colors = CardDefaults.cardColors(containerColor = SoloSurface),
      shape = CutCornerShape(8.dp)
    ) {
      Column(modifier = Modifier.padding(20.dp)) {
        Text(
          text = "HUNTER SYSTEM CODE",
          color = NeonBlueGlow,
          fontSize = 16.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 2.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
          text = "1. QUEST COMMENCEMENT\nCreate sector gates representing distinct productivity avenues: Fitness, Javascript, chores, and jobs.\n\n" +
              "2. RANK METRIC DIFFICULTITY\nDefine specific quest objectives within sectors with ascending difficulty ratings (E-Rank up to S-Rank).\n\n" +
              "3. GRADING EXPERIENCE & GOLD\nCompleted quests feed experience coordinates directly into your Hunter level register and award transaction Gold.\n\n" +
              "4. DAILY STREAK MULTIPLAYER\nMaintained active daily clears double status outputs! Missing a consecutive day resets active streaks back to null state.\n\n" +
              "5. CHARACTER COEFFICIENTS\nObserve strength, vital agility status values scale automatically based on overall cleared Hunter registry Level.",
          color = TextSecondary,
          fontSize = 12.sp,
          lineHeight = 18.sp,
          fontFamily = FontFamily.Monospace
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
          onClick = onDismiss,
          colors = ButtonDefaults.buttonColors(containerColor = NeonBlueGlow, contentColor = SoloBackground),
          shape = CutCornerShape(4.dp),
          modifier = Modifier.fillMaxWidth().testTag("rules_dismiss_button")
        ) {
          Text("ACKNOWLEDGE COMMANDS", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
      }
    }
  }
}

// ==========================================
// DIALOG: LEVEL UP EXTRAORDINARY CELEBRATION
// ==========================================
@Composable
fun LevelUpCelebrationDialog(level: Int, onDismiss: () -> Unit) {
  // Infinite scaling animation parameter
  val infiniteTransition = rememberInfiniteTransition(label = "pulse")
  val glowScale by infiniteTransition.animateFloat(
    initialValue = 0.95f,
    targetValue = 1.05f,
    animationSpec = infiniteRepeatable(
      animation = tween(1000, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "glowScale"
  )

  Dialog(onDismissRequest = onDismiss) {
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .border(2.dp, Brush.radialGradient(listOf(GoldReward, NeonPurpleGlow)), CutCornerShape(12.dp))
        .shadow(16.dp, clip = true, ambientColor = GoldReward, spotColor = NeonPurpleGlow),
      colors = CardDefaults.cardColors(containerColor = SoloSurfaceHeader),
      shape = CutCornerShape(12.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        // Glorious glowing header text
        Text(
          text = "LEVEL UP !",
          color = GoldReward,
          fontSize = 32.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 4.sp,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("levelup_celebration_title")
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
          text = "THE SYSTEM COMMENDS THE SHADOW MONARCH",
          color = NeonBlueGlow,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 2.sp,
          textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Level Sphere representation
        Box(
          modifier = Modifier
            .size(100.dp)
            .background(SoloSurface, shape = RoundedCornerShape(50.dp))
            .border(2.dp, GoldReward, shape = RoundedCornerShape(50.dp)),
          contentAlignment = Alignment.Center
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("LVL", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(
              text = "$level",
              color = GoldReward,
              fontSize = 32.sp,
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Monospace
            )
          }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Stat coefficient enhancement readout
        Text(
          text = "HUNTER ATTRIBUTE ENHANCEMENTS ASSEMBLED:",
          color = TextSecondary,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(SoloBackground, RoundedCornerShape(6.dp))
            .border(0.5.dp, SoloSurfaceBorder, RoundedCornerShape(6.dp))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          StatGlowIncreaseRow("STRENGTH (STR)", "+3")
          StatGlowIncreaseRow("AGILITY (AGI)", "+2")
          StatGlowIncreaseRow("VITALITY (VIT)", "+2")
          StatGlowIncreaseRow("INTELLIGENCE (INT)", "+4")
          StatGlowIncreaseRow("SENSE (SEN)", "+1")
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
          onClick = onDismiss,
          colors = ButtonDefaults.buttonColors(containerColor = GoldReward, contentColor = SoloBackground),
          shape = CutCornerShape(4.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("levelup_accept_button")
        ) {
          Text(
            text = "ACCESS NEW STATUS COEFFICIENTS",
            fontWeight = FontWeight.Black,
            fontSize = 11.sp,
            letterSpacing = 1.sp
          )
        }
      }
    }
  }
}

@Composable
fun StatGlowIncreaseRow(statLabel: String, valLabel: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(text = statLabel, color = TextPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(text = valLabel, color = TaskCompletedGreen, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
      Spacer(modifier = Modifier.width(4.dp))
      Text(text = "▲", color = TaskCompletedGreen, fontSize = 9.sp)
    }
  }
}
