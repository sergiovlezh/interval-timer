package com.sergiovlezh.intervaltimer

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sergiovlezh.intervaltimer.ui.groups.GroupsScreen
import com.sergiovlezh.intervaltimer.ui.menu.MenuScreen
import com.sergiovlezh.intervaltimer.ui.timers.TimersScreen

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
fun AppNavigation(container: AppContainer) {
  val backStack = rememberNavBackStack(TimersTab)
  val savedTimers by container.workoutRepository.savedTimers
    .collectAsStateWithLifecycle(initialValue = emptyList())
  val groups by container.workoutRepository.groups
    .collectAsStateWithLifecycle(initialValue = emptyList())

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
            TimersScreen(
              savedTimers = savedTimers,
              groups = groups,
            )
          }
          entry<GroupsTab> {
            GroupsScreen(groups = groups)
          }
          entry<MenuTab> {
            MenuScreen()
          }
        },
      )
    }
  }
}
