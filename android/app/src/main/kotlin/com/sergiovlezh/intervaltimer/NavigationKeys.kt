package com.sergiovlezh.intervaltimer

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Type-safe routes for Navigation 3 across tabs and detail destinations. */
@Serializable
sealed interface AppRoute : NavKey

@Serializable data object TimersTab : AppRoute

@Serializable data object GroupsTab : AppRoute

@Serializable data object MenuTab : AppRoute

@Serializable data object ActiveTimerRoute : AppRoute

@Serializable data class EditGroupRoute(val groupId: String? = null) : AppRoute

@Serializable data object SettingsRoute : AppRoute

@Serializable data object FaqRoute : AppRoute

@Serializable data object AboutRoute : AppRoute
