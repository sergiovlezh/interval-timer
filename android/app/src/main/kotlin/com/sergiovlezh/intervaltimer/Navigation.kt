package com.sergiovlezh.intervaltimer

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.ui.active.ActiveTimerScreen
import com.sergiovlezh.intervaltimer.ui.active.MiniPlayerBar
import com.sergiovlezh.intervaltimer.ui.groups.EditGroupScreen
import com.sergiovlezh.intervaltimer.ui.groups.EditGroupViewModel
import com.sergiovlezh.intervaltimer.ui.groups.GroupsScreen
import com.sergiovlezh.intervaltimer.ui.menu.AboutScreen
import com.sergiovlezh.intervaltimer.ui.menu.FaqScreen
import com.sergiovlezh.intervaltimer.ui.menu.MenuScreen
import com.sergiovlezh.intervaltimer.ui.settings.SettingsScreen
import com.sergiovlezh.intervaltimer.ui.timers.TimersScreen
import com.sergiovlezh.intervaltimer.ui.timers.TimersViewModel

private data class TopLevelDestination(
  val route: AppRoute,
  @param:StringRes val labelRes: Int,
  val icon: ImageVector,
)

private val topLevelDestinations = listOf(
  TopLevelDestination(TimersTab, R.string.tab_timers, Icons.Rounded.Timer),
  TopLevelDestination(GroupsTab, R.string.tab_groups, Icons.Rounded.ViewAgenda),
  TopLevelDestination(MenuTab, R.string.tab_menu, Icons.Rounded.GridView),
)

@Composable
fun AppNavigation(
  container: AppContainer,
  openActiveTimerSignal: Int = 0,
) {
  val backStack = rememberNavBackStack(TimersTab)
  val groups by container.workoutRepository.groups
    .collectAsStateWithLifecycle(initialValue = emptyList())
  val settings by container.settingsDataStore.settings
    .collectAsStateWithLifecycle(initialValue = TimerSettings())
  val timerState by container.timerSessionController.state
    .collectAsStateWithLifecycle()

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
        Column {
          if (timerState.isActive) {
            MiniPlayerBar(
              state = timerState,
              onTogglePauseResume = container.timerSessionController::togglePauseResume,
              onExpand = ::navigateToActiveTimer,
            )
          }
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
          ) {
            topLevelDestinations.forEach { destination ->
              val selected = currentRoute == destination.route
              val label = stringResource(destination.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = {
                  if (currentRoute != destination.route) {
                    backStack.clear()
                    backStack.add(TimersTab)
                    if (destination.route != TimersTab) {
                      backStack.add(destination.route)
                    }
                  }
                },
                icon = { Icon(destination.icon, contentDescription = label) },
                label = { Text(label) },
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
            val timersViewModel: TimersViewModel = viewModel(
              factory = TimersViewModel.factory(
                workoutRepository = container.workoutRepository,
                settingsDataStore = container.settingsDataStore,
              )
            )
            TimersScreen(
              viewModel = timersViewModel,
              sessionController = container.timerSessionController,
              onNavigateToActiveTimer = ::navigateToActiveTimer,
              onEditGroup = { groupId -> pushRoute(EditGroupRoute(groupId)) },
            )
          }
          entry<GroupsTab> {
            GroupsScreen(
              groups = groups,
              skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
              workoutRepository = container.workoutRepository,
              sessionController = container.timerSessionController,
              onNavigateToActiveTimer = ::navigateToActiveTimer,
              onCreateGroup = { pushRoute(EditGroupRoute(null)) },
              onEditGroup = { groupId -> pushRoute(EditGroupRoute(groupId)) },
            )
          }
          entry<EditGroupRoute> { route ->
            val editGroupViewModel: EditGroupViewModel = viewModel(
              key = "edit_group_${route.groupId ?: "new"}",
              factory = EditGroupViewModel.factory(
                workoutRepository = container.workoutRepository,
                settingsDataStore = container.settingsDataStore,
              ),
            )
            EditGroupScreen(
              groupId = route.groupId,
              viewModel = editGroupViewModel,
              onBack = {
                if (backStack.size > 1) {
                  backStack.removeLastOrNull()
                }
              },
            )
          }
          entry<MenuTab> {
            MenuScreen(
              onSettingsClick = { pushRoute(SettingsRoute) },
              onFaqClick = { pushRoute(FaqRoute) },
              onAboutClick = { pushRoute(AboutRoute) },
            )
          }
          entry<SettingsRoute> {
            SettingsScreen(
              settings = settings,
              settingsDataStore = container.settingsDataStore,
              feedbackManager = container.timerFeedbackManager,
              onBack = {
                if (backStack.size > 1) {
                  backStack.removeLastOrNull()
                }
              },
            )
          }
          entry<FaqRoute> {
            FaqScreen(
              onBack = {
                if (backStack.size > 1) {
                  backStack.removeLastOrNull()
                }
              },
            )
          }
          entry<AboutRoute> {
            AboutScreen(
              onBack = {
                if (backStack.size > 1) {
                  backStack.removeLastOrNull()
                }
              },
            )
          }
          entry<ActiveTimerRoute> {
            ActiveTimerScreen(
              sessionController = container.timerSessionController,
              settings = settings,
              groups = groups,
              onMinimize = {
                if (backStack.size > 1) {
                  backStack.removeLastOrNull()
                }
              },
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
