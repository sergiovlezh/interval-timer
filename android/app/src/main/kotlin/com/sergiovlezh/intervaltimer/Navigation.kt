package com.sergiovlezh.intervaltimer

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPE_EXERCISE
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPE_WARMUP
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import com.sergiovlezh.intervaltimer.ui.active.ActiveTimerScreen
import com.sergiovlezh.intervaltimer.ui.editors.GroupNodeEditorScreen
import com.sergiovlezh.intervaltimer.ui.editors.SimpleBlockEditorScreen
import com.sergiovlezh.intervaltimer.ui.menu.AboutScreen
import com.sergiovlezh.intervaltimer.ui.menu.FaqScreen
import com.sergiovlezh.intervaltimer.ui.menu.MenuScreen
import com.sergiovlezh.intervaltimer.ui.menu.TagsScreen
import com.sergiovlezh.intervaltimer.ui.routines.EditRoutineScreen
import com.sergiovlezh.intervaltimer.ui.routines.RoutinesScreen
import com.sergiovlezh.intervaltimer.ui.saved.SavedScreen
import com.sergiovlezh.intervaltimer.ui.settings.SettingsScreen
import com.sergiovlezh.intervaltimer.ui.timers.TimersScreenV2
import java.util.UUID
import kotlinx.coroutines.launch

private data class TopLevelDestination(
  val route: AppRoute,
  @param:StringRes val labelRes: Int,
  val icon: ImageVector,
)

private val topLevelDestinations = listOf(
  TopLevelDestination(TimersTab, R.string.tab_timers, Icons.Rounded.Timer),
  TopLevelDestination(SavedTab, R.string.tab_saved, Icons.Rounded.Bookmarks),
  TopLevelDestination(RoutinesTab, R.string.tab_groups, Icons.Rounded.ViewAgenda),
  TopLevelDestination(MenuTab, R.string.tab_menu, Icons.Rounded.GridView),
)

@Composable
fun AppNavigation(
  container: AppContainer,
  openActiveTimerSignal: Int = 0,
) {
  val backStack = rememberNavBackStack(TimersTab)
  val settings by container.settingsState.collectAsStateWithLifecycle()
  val tags by container.workoutRepositoryV2.groupTypes.collectAsStateWithLifecycle(initialValue = emptyList())
  val scope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    container.workoutRepositoryV2.ensureMigratedAndSeeded()
  }

  fun navigateToActiveTimer() {
    if (backStack.lastOrNull() != ActiveTimerRoute) {
      backStack.add(ActiveTimerRoute)
    }
  }

  fun pushRoute(route: AppRoute) {
    if (backStack.lastOrNull() != route) {
      backStack.add(route)
    }
  }

  fun switchToTab(route: AppRoute) {
    if (backStack.lastOrNull() != route) {
      backStack.clear()
      backStack.add(TimersTab)
      if (route != TimersTab) {
        backStack.add(route)
      }
    }
  }

  LaunchedEffect(openActiveTimerSignal) {
    if (openActiveTimerSignal > 0 && container.timerSessionController.state.value.isActive) {
      navigateToActiveTimer()
    }
  }

  val currentRoute = backStack.lastOrNull()
  val showBottomBar = topLevelDestinations.any { it.route == currentRoute }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      if (showBottomBar) {
        NavigationBar(
          containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          topLevelDestinations.forEach { destination ->
            val selected = currentRoute == destination.route
            val label = stringResource(destination.labelRes)
            NavigationBarItem(
              selected = selected,
              onClick = { switchToTab(destination.route) },
              icon = { Icon(destination.icon, contentDescription = label) },
              label = { Text(label, maxLines = 1) },
              colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
              ),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
          entry<TimersTab> {
            TimersScreenV2(
              repository = container.workoutRepositoryV2,
              settings = settings,
              sessionController = container.timerSessionController,
              onNavigateToActiveTimer = ::navigateToActiveTimer,
              onNavigateToSaved = { switchToTab(SavedTab) },
            )
          }
          entry<SavedTab> {
            SavedScreen(
              repository = container.workoutRepositoryV2,
              settings = settings,
              sessionController = container.timerSessionController,
              onNavigateToActiveTimer = ::navigateToActiveTimer,
              onCreateSimpleBlock = { pushRoute(EditSavedBlockRoute(null)) },
              onEditSimpleBlock = { id -> pushRoute(EditSavedBlockRoute(id)) },
              onCreateGroup = { isCompound -> pushRoute(EditSavedGroupRoute(null, isCompound)) },
              onEditGroup = { id -> pushRoute(EditSavedGroupRoute(id, false)) },
            )
          }
          entry<EditSavedBlockRoute> { route ->
            var initialBlock by remember(route.blockId) { mutableStateOf<TimeBlockV2?>(null) }
            LaunchedEffect(route.blockId) {
              initialBlock = if (route.blockId != null) {
                container.workoutRepositoryV2.getLibraryItem(route.blockId) as? TimeBlockV2
              } else {
                TimeBlockV2(
                  id = UUID.randomUUID().toString(),
                  name = "",
                  typeId = BUILTIN_BLOCK_TYPE_TRANSITION,
                  durationSeconds = 60,
                )
              }
            }
            initialBlock?.let { block ->
              SimpleBlockEditorScreen(
                initialBlock = block,
                isNew = route.blockId == null,
                onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                onSave = { saved ->
                  scope.launch {
                    container.workoutRepositoryV2.saveLibraryItem(saved)
                    if (backStack.size > 1) backStack.removeLastOrNull()
                  }
                },
              )
            }
          }
          entry<EditSavedGroupRoute> { route ->
            var group by remember(route.groupId, route.isCompoundNew) { mutableStateOf<WorkoutGroup?>(null) }
            var drillSubId by remember(route.groupId) { mutableStateOf<String?>(null) }

            LaunchedEffect(route.groupId, route.isCompoundNew) {
              group = if (route.groupId != null) {
                container.workoutRepositoryV2.getLibraryItem(route.groupId) as? WorkoutGroup
              } else if (route.isCompoundNew) {
                val defaultTag = if (tags.any { it.id == DEFAULT_GROUP_TYPE_WARMUP }) {
                  listOf(DEFAULT_GROUP_TYPE_WARMUP)
                } else {
                  emptyList()
                }
                WorkoutGroup(
                  id = UUID.randomUUID().toString(),
                  name = "",
                  tagIds = defaultTag,
                  isCompound = true,
                  sets = 1,
                  items = listOf(
                    TimeBlockV2(id = UUID.randomUUID().toString(), name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 45),
                  ),
                )
              } else {
                val defaultTag = if (tags.any { it.id == DEFAULT_GROUP_TYPE_EXERCISE }) {
                  listOf(DEFAULT_GROUP_TYPE_EXERCISE)
                } else {
                  emptyList()
                }
                WorkoutGroup(
                  id = UUID.randomUUID().toString(),
                  name = "",
                  tagIds = defaultTag,
                  sets = 3,
                  items = listOf(
                    TimeBlockV2(id = UUID.randomUUID().toString(), name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 60),
                    TimeBlockV2(id = UUID.randomUUID().toString(), name = "", typeId = BUILTIN_BLOCK_TYPE_REST, durationSeconds = 60),
                  ),
                )
              }
            }

            BackHandler(enabled = drillSubId != null) {
              drillSubId = null
            }

            group?.let { currentGroup ->
              val activeSub = drillSubId?.let { sid ->
                currentGroup.items.firstOrNull { it.id == sid } as? WorkoutGroup
              }
              if (activeSub != null) {
                GroupNodeEditorScreen(
                  group = activeSub,
                  depth = 2,
                  parentName = currentGroup.name,
                  allTags = tags,
                  skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
                  skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
                  onChange = { updatedSub ->
                    group = currentGroup.copy(
                      items = currentGroup.items.map { if (it.id == updatedSub.id) updatedSub else it },
                    )
                  },
                  onBack = { drillSubId = null },
                  onSave = { drillSubId = null },
                  onDrillIntoSubGroup = {},
                  onAddSubGroup = {},
                )
              } else {
                GroupNodeEditorScreen(
                  group = currentGroup,
                  depth = 1,
                  parentName = null,
                  allTags = tags,
                  skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
                  skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
                  onChange = { group = it },
                  onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                  onSave = {
                    scope.launch {
                      container.workoutRepositoryV2.saveLibraryItem(currentGroup.copy(name = currentGroup.name.trim()))
                      if (backStack.size > 1) backStack.removeLastOrNull()
                    }
                  },
                  onDrillIntoSubGroup = { sid -> drillSubId = sid },
                  onAddSubGroup = {
                    val newSub = WorkoutGroup(
                      id = UUID.randomUUID().toString(),
                      name = "",
                      sets = 1,
                      items = listOf(
                        TimeBlockV2(id = UUID.randomUUID().toString(), name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 30),
                      ),
                    )
                    group = currentGroup.copy(items = currentGroup.items + newSub)
                    drillSubId = newSub.id
                  },
                )
              }
            }
          }
          entry<RoutinesTab> {
            RoutinesScreen(
              repository = container.workoutRepositoryV2,
              settings = settings,
              sessionController = container.timerSessionController,
              onNavigateToActiveTimer = ::navigateToActiveTimer,
              onCreateRoutine = { pushRoute(EditRoutineRoute(null)) },
              onEditRoutine = { id -> pushRoute(EditRoutineRoute(id)) },
            )
          }
          entry<EditRoutineRoute> { route ->
            EditRoutineScreen(
              routineId = route.routineId,
              repository = container.workoutRepositoryV2,
              settings = settings,
              onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            )
          }
          entry<MenuTab> {
            MenuScreen(
              onTagsClick = { pushRoute(TagsRoute) },
              onSettingsClick = { pushRoute(SettingsRoute) },
              onFaqClick = { pushRoute(FaqRoute) },
              onAboutClick = { pushRoute(AboutRoute) },
            )
          }
          entry<TagsRoute> {
            TagsScreen(
              repository = container.workoutRepositoryV2,
              onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            )
          }
          entry<SettingsRoute> {
            SettingsScreen(
              settings = settings,
              settingsDataStore = container.settingsDataStore,
              feedbackManager = container.timerFeedbackManager,
              onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            )
          }
          entry<FaqRoute> {
            FaqScreen(
              onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            )
          }
          entry<AboutRoute> {
            AboutScreen(
              onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            )
          }
          entry<ActiveTimerRoute> {
            ActiveTimerScreen(
              sessionController = container.timerSessionController,
              settings = settings,
              onExitedOrDone = {
                while (backStack.lastOrNull() == ActiveTimerRoute && backStack.size > 1) {
                  backStack.removeLastOrNull()
                }
              },
            )
          }
        },
      )
    }
  }
}
