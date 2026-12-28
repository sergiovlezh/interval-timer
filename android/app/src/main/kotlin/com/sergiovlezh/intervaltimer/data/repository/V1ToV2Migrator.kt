package com.sergiovlezh.intervaltimer.data.repository

import com.sergiovlezh.intervaltimer.data.local.db.ITEM_KIND_BLOCK
import com.sergiovlezh.intervaltimer.data.local.db.ITEM_KIND_EXERCISE
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupWithItems
import com.sergiovlezh.intervaltimer.data.local.db.SavedTimerEntity
import com.sergiovlezh.intervaltimer.domain.engine.getBuiltInForRole
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.engine.supportsRepsBlockType
import com.sergiovlezh.intervaltimer.domain.model.ALL_BLOCK_ICONS
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_COOLDOWN
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.BlockTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_BLOCK_ICON
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPES
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPE_EXERCISE
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_SEED_LIBRARY_BLOCKS
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.MAX_QUICK_ACCESS_TIMERS
import com.sergiovlezh.intervaltimer.domain.model.MAX_TARGET_REPS
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.V2Json
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import com.sergiovlezh.intervaltimer.domain.model.WorkoutNode
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val LEGACY_STARTER_TIMER_ID = "starter-default-3x1"
private const val LEGACY_STARTER_TIMER_NAME = "Default 3x1:00"

data class V2MigrationSnapshot(
  val groupTypes: List<GroupTypeDefinition>,
  val library: List<LibraryItem>,
  val routines: List<Routine>,
  val customBlockTypes: List<BlockTypeDefinition> = emptyList(),
  val migratedFromV1: Boolean,
)

/**
 * Pure, deterministic v1 -> v2 migrator matching `spec/rules.v2.md` §5 1:1.
 * Maps v1 timers into `WorkoutGroup`s (first 10 pinned, `tagIds = ["gt-exercise"]`),
 * v1 groups into 3-zone `Routine`s (`builtin:transition` for blocks), and seeds
 * localized Hydration/Transition blocks on clean installs.
 */
fun migrateV1ToV2(
  v1Timers: List<SavedTimerEntity>,
  v1Groups: List<RoutineGroupWithItems>,
  idGenerator: () -> String,
  nowEpochMs: () -> Long,
): V2MigrationSnapshot {
  val filteredTimers = v1Timers.filterNot {
    it.id == LEGACY_STARTER_TIMER_ID && it.name == LEGACY_STARTER_TIMER_NAME
  }
  val hasV1Data = filteredTimers.isNotEmpty() || v1Groups.any { it.items.isNotEmpty() }

  if (!hasV1Data) {
    val now = nowEpochMs()
    return V2MigrationSnapshot(
      groupTypes = DEFAULT_GROUP_TYPES,
      library = DEFAULT_SEED_LIBRARY_BLOCKS.map { it.copy(lastUsedAt = now) },
      routines = emptyList(),
      migratedFromV1 = false,
    )
  }

  val library = filteredTimers.mapIndexed { index, timer ->
    exerciseFieldsToWorkoutGroup(
      id = timer.id,
      name = timer.name,
      sets = timer.sets,
      workSeconds = timer.workSeconds,
      restSeconds = timer.restSeconds,
      prepSeconds = timer.prepSeconds,
      coolDownSeconds = timer.coolDownSeconds,
      pinnedToQuickAccess = index < MAX_QUICK_ACCESS_TIMERS,
      lastUsedAt = timer.createdAtEpochMs,
      idGenerator = idGenerator,
    )
  }

  val routines = v1Groups.mapNotNull { relation ->
    val sortedItems = relation.items.sortedBy { it.position }
    if (sortedItems.isEmpty()) return@mapNotNull null

    val mainItems = sortedItems.mapNotNull { item ->
      when (item.kind) {
        ITEM_KIND_EXERCISE -> {
          val sets = item.sets ?: return@mapNotNull null
          val workSeconds = item.workSeconds ?: return@mapNotNull null
          exerciseFieldsToWorkoutGroup(
            id = item.id,
            name = item.name,
            sets = sets,
            workSeconds = workSeconds,
            restSeconds = item.restSeconds ?: 0,
            prepSeconds = item.prepSeconds ?: 0,
            coolDownSeconds = item.coolDownSeconds ?: 0,
            pinnedToQuickAccess = false,
            lastUsedAt = null,
            idGenerator = idGenerator,
          )
        }
        ITEM_KIND_BLOCK -> {
          val durationSeconds = item.durationSeconds ?: return@mapNotNull null
          val safeIcon = item.iconName.takeIf { it in ALL_BLOCK_ICONS } ?: DEFAULT_BLOCK_ICON
          TimeBlockV2(
            id = item.id,
            name = item.name,
            typeId = BUILTIN_BLOCK_TYPE_TRANSITION,
            durationSeconds = durationSeconds.coerceIn(1, 3599),
            iconName = safeIcon,
          )
        }
        else -> null
      }
    }
    if (mainItems.isEmpty()) return@mapNotNull null

    Routine(
      id = relation.group.id,
      name = relation.group.name,
      rounds = relation.group.rounds.coerceIn(1, 99),
      tagIds = emptyList(),
      startItems = emptyList(),
      mainItems = mainItems,
      endItems = emptyList(),
    )
  }

  return V2MigrationSnapshot(
    groupTypes = DEFAULT_GROUP_TYPES,
    library = library,
    routines = routines,
    migratedFromV1 = true,
  )
}

private fun exerciseFieldsToWorkoutGroup(
  id: String,
  name: String,
  sets: Int,
  workSeconds: Int,
  restSeconds: Int,
  prepSeconds: Int,
  coolDownSeconds: Int,
  pinnedToQuickAccess: Boolean,
  lastUsedAt: Long?,
  idGenerator: () -> String,
): WorkoutGroup {
  val items = buildList<WorkoutNode> {
    add(
      TimeBlockV2(
        id = idGenerator(),
        name = "",
        typeId = BUILTIN_BLOCK_TYPE_WORK,
        durationSeconds = workSeconds.coerceIn(1, 3599),
        iconName = DEFAULT_BLOCK_ICON,
      ),
    )
    if (restSeconds > 0) {
      add(
        TimeBlockV2(
          id = idGenerator(),
          name = "",
          typeId = BUILTIN_BLOCK_TYPE_REST,
          durationSeconds = restSeconds.coerceIn(1, 3599),
          iconName = DEFAULT_BLOCK_ICON,
        ),
      )
    }
  }
  return WorkoutGroup(
    id = id,
    name = name,
    tagIds = listOf(DEFAULT_GROUP_TYPE_EXERCISE),
    sets = sets.coerceIn(1, 99),
    startBlock = if (prepSeconds > 0) {
      TimeBlockV2(
        id = idGenerator(),
        name = "",
        typeId = BUILTIN_BLOCK_TYPE_PREP,
        durationSeconds = prepSeconds.coerceIn(1, 3599),
        iconName = DEFAULT_BLOCK_ICON,
      )
    } else {
      null
    },
    items = items,
    endBlock = if (coolDownSeconds > 0) {
      TimeBlockV2(
        id = idGenerator(),
        name = "",
        typeId = BUILTIN_BLOCK_TYPE_COOLDOWN,
        durationSeconds = coolDownSeconds.coerceIn(1, 3599),
        iconName = DEFAULT_BLOCK_ICON,
      )
    } else {
      null
    },
    pinnedToQuickAccess = pinnedToQuickAccess,
    lastUsedAt = lastUsedAt,
  )
}

/**
 * Decodes a persisted `WorkoutNode` JSON string, transparently migrating legacy single
 * `groupTypeId` -> `tagIds[]` and sanitizing rep/manualAdvance invariants.
 */
fun decodeAndSanitizeLibraryItem(rawJson: String): LibraryItem {
  val element = V2Json.parseToJsonElement(rawJson).jsonObject
  val sanitized = sanitizeNodeJson(element)
  return sanitizeNode(V2Json.decodeFromJsonElement(WorkoutNode.serializer(), sanitized))
}

fun encodeLibraryItem(item: LibraryItem): String {
  val elem = ensureRequiredGroupNulls(
    V2Json.encodeToJsonElement(WorkoutNode.serializer(), sanitizeNode(item)).jsonObject,
  )
  return V2Json.encodeToString(JsonObject.serializer(), elem)
}

private fun ensureRequiredGroupNulls(obj: JsonObject): JsonObject {
  if (obj["kind"]?.jsonPrimitive?.contentOrNull != "group") return obj
  return buildJsonObject {
    obj.forEach { (key, value) ->
      if (key == "items" && value is JsonArray) {
        put(
          key,
          JsonArray(
            value.map { child ->
              if (child is JsonObject) ensureRequiredGroupNulls(child) else child
            },
          ),
        )
      } else {
        put(key, value)
      }
    }
    if (!obj.containsKey("startBlock")) put("startBlock", JsonNull)
    if (!obj.containsKey("endBlock")) put("endBlock", JsonNull)
  }
}

fun decodeAndSanitizeRoutine(rawJson: String): Routine {
  val element = V2Json.parseToJsonElement(rawJson).jsonObject
  val sanitized = buildJsonObject {
    element.forEach { (key, value) ->
      when (key) {
        "startItems", "mainItems", "endItems" -> {
          val arr = (value as? JsonArray)?.mapNotNull { entry ->
            (entry as? JsonObject)?.let(::sanitizeNodeJson)
          }.orEmpty()
          put(key, JsonArray(arr))
        }
        else -> put(key, value)
      }
    }
  }
  val decoded = V2Json.decodeFromJsonElement(Routine.serializer(), sanitized)
  return decoded.copy(
    tagIds = decoded.tagIds.orEmpty().filter { it.isNotBlank() }.distinct(),
    iconName = decoded.iconName?.takeIf { it in ALL_BLOCK_ICONS },
    iconEmoji = decoded.iconEmoji?.trim()?.takeIf { it.isNotEmpty() }?.take(8),
    startItems = decoded.startItems.map(::sanitizeNode),
    mainItems = decoded.mainItems.map(::sanitizeNode),
    endItems = decoded.endItems.map(::sanitizeNode),
  )
}

fun encodeRoutine(routine: Routine): String {
  val clean = routine.copy(
    rounds = routine.rounds.coerceIn(1, 99),
    tagIds = routine.tagIds?.filter { it.isNotBlank() }?.distinct(),
    iconName = routine.iconName?.takeIf { it in ALL_BLOCK_ICONS },
    iconEmoji = routine.iconEmoji?.trim()?.takeIf { it.isNotEmpty() }?.take(8),
    startItems = routine.startItems.map(::sanitizeNode),
    mainItems = routine.mainItems.map(::sanitizeNode),
    endItems = routine.endItems.map(::sanitizeNode),
  )
  val raw = V2Json.encodeToJsonElement(Routine.serializer(), clean).jsonObject
  val fixed = buildJsonObject {
    raw.forEach { (key, value) ->
      if (key in setOf("startItems", "mainItems", "endItems") && value is JsonArray) {
        put(
          key,
          JsonArray(
            value.map { entry ->
              if (entry is JsonObject) ensureRequiredGroupNulls(entry) else entry
            },
          ),
        )
      } else {
        put(key, value)
      }
    }
  }
  return V2Json.encodeToString(JsonObject.serializer(), fixed)
}

private fun sanitizeNodeJson(obj: JsonObject): JsonObject {
  val kind = obj["kind"]?.jsonPrimitive?.contentOrNull
  if (kind != "group") return obj

  return buildJsonObject {
    var hasTagIds = false
    obj.forEach { (key, value) ->
      when (key) {
        "tagIds" -> {
          hasTagIds = true
          put(key, value)
        }
        "groupTypeId" -> {
          // Handled below if tagIds is absent
        }
        "items" -> {
          val arr = (value as? JsonArray)?.mapNotNull { child ->
            (child as? JsonObject)?.let(::sanitizeNodeJson)
          }.orEmpty()
          put(key, JsonArray(arr))
        }
        else -> put(key, value)
      }
    }
    if (!hasTagIds) {
      val legacyId = obj["groupTypeId"]?.let { it as? JsonPrimitive }?.contentOrNull
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
      put("tagIds", if (legacyId != null) JsonArray(listOf(JsonPrimitive(legacyId))) else JsonArray(emptyList()))
    }
  }
}

fun sanitizeNode(node: WorkoutNode): WorkoutNode = when (node) {
  is TimeBlockV2 -> {
    val cleanIcon = node.iconName.takeIf { it in ALL_BLOCK_ICONS } ?: DEFAULT_BLOCK_ICON
    val cleanEmoji = node.iconEmoji?.trim()?.takeIf { it.isNotEmpty() }?.take(8)
    val repsAllowed = supportsRepsBlockType(node.typeId)
    val cleanReps = if (repsAllowed) {
      node.targetReps?.takeIf { it >= 1 }?.coerceAtMost(MAX_TARGET_REPS)
    } else {
      null
    }
    val cleanManual = if (repsAllowed && cleanReps != null && node.manualAdvance == true) true else null
    val cleanDefaultNameKey = if (node.name.trim().isNotEmpty()) null else node.defaultNameKey
    val cleanTags = node.tagIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    node.copy(
      tagIds = cleanTags,
      durationSeconds = node.durationSeconds.coerceIn(1, 3599),
      iconName = cleanIcon,
      iconEmoji = cleanEmoji,
      targetReps = cleanReps,
      manualAdvance = cleanManual,
      defaultNameKey = cleanDefaultNameKey,
    )
  }
  is WorkoutGroup -> node.copy(
    tagIds = node.tagIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
    iconName = node.iconName?.takeIf { it in ALL_BLOCK_ICONS },
    iconEmoji = node.iconEmoji?.trim()?.takeIf { it.isNotEmpty() }?.take(8),
    sets = node.sets.coerceIn(1, 99),
    startBlock = node.startBlock?.let { sanitizeNode(it) as TimeBlockV2 },
    endBlock = node.endBlock?.let { sanitizeNode(it) as TimeBlockV2 },
    items = node.items.map(::sanitizeNode),
  )
}

data class TagCascadeResult(
  val groupTypes: List<GroupTypeDefinition>,
  val library: List<LibraryItem>,
  val routines: List<Routine>,
)

private fun removeTagFromNode(node: WorkoutNode, removedId: String): WorkoutNode = when (node) {
  is TimeBlockV2 -> if (removedId in node.tagIds) {
    node.copy(tagIds = node.tagIds.filterNot { it == removedId })
  } else {
    node
  }
  is WorkoutGroup -> node.copy(
    tagIds = node.tagIds.filterNot { it == removedId },
    items = node.items.map { removeTagFromNode(it, removedId) },
  )
}

/** Removes only `removedId` from every group and routine tagIds list, preserving all other tags. */
fun deleteGroupTypeAndCascade(
  removedId: String,
  groupTypes: List<GroupTypeDefinition>,
  library: List<LibraryItem>,
  routines: List<Routine>,
): TagCascadeResult = TagCascadeResult(
  groupTypes = groupTypes.filterNot { it.id == removedId },
  library = library.map { removeTagFromNode(it, removedId) },
  routines = routines.map { routine ->
    routine.copy(
      tagIds = routine.tagIds?.filterNot { it == removedId },
      startItems = routine.startItems.map { removeTagFromNode(it, removedId) },
      mainItems = routine.mainItems.map { removeTagFromNode(it, removedId) },
      endItems = routine.endItems.map { removeTagFromNode(it, removedId) },
    )
  },
)

data class BlockTypeDeleteResult(
  val customBlockTypes: List<BlockTypeDefinition>,
  val library: List<LibraryItem>,
  val routines: List<Routine>,
  val replacementId: String,
)

private fun reassignBlockTypeInNode(
  node: WorkoutNode,
  removedId: String,
  replacementId: String,
): WorkoutNode = when (node) {
  is TimeBlockV2 -> if (node.typeId == removedId) node.copy(typeId = replacementId) else node
  is WorkoutGroup -> node.copy(
    startBlock = node.startBlock?.let { if (it.typeId == removedId) it.copy(typeId = replacementId) else it },
    endBlock = node.endBlock?.let { if (it.typeId == removedId) it.copy(typeId = replacementId) else it },
    items = node.items.map { reassignBlockTypeInNode(it, removedId, replacementId) },
  )
}

fun deleteBlockTypeAndReassign(
  removedId: String,
  customBlockTypes: List<BlockTypeDefinition>,
  library: List<LibraryItem>,
  routines: List<Routine>,
): BlockTypeDeleteResult {
  val target = resolveBlockType(removedId, customBlockTypes)
  val replacementId = getBuiltInForRole(target.role).id
  return BlockTypeDeleteResult(
    customBlockTypes = customBlockTypes.filterNot { it.id == removedId },
    library = library.map { reassignBlockTypeInNode(it, removedId, replacementId) },
    routines = routines.map { routine ->
      routine.copy(
        startItems = routine.startItems.map { reassignBlockTypeInNode(it, removedId, replacementId) },
        mainItems = routine.mainItems.map { reassignBlockTypeInNode(it, removedId, replacementId) },
        endItems = routine.endItems.map { reassignBlockTypeInNode(it, removedId, replacementId) },
      )
    },
    replacementId = replacementId,
  )
}
