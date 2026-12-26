package com.sergiovlezh.intervaltimer

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Type-safe routes for Navigation 3 across the 4 v2.0 tabs and full-screen editors. */
@Serializable
sealed interface AppRoute : NavKey

@Serializable data object TimersTab : AppRoute

@Serializable data object SavedTab : AppRoute

@Serializable data object RoutinesTab : AppRoute

@Serializable data object MenuTab : AppRoute

@Serializable data object ActiveTimerRoute : AppRoute

@Serializable data class EditRoutineRoute(val routineId: String? = null) : AppRoute

@Serializable data class EditSavedBlockRoute(val blockId: String? = null) : AppRoute

@Serializable data class EditSavedGroupRoute(
  val groupId: String? = null,
  val isCompoundNew: Boolean = false,
) : AppRoute

@Serializable data object TagsRoute : AppRoute

@Serializable data object SettingsRoute : AppRoute

@Serializable data object FaqRoute : AppRoute

@Serializable data object AboutRoute : AppRoute
