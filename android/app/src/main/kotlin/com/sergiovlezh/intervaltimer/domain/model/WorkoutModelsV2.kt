package com.sergiovlezh.intervaltimer.domain.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonClassDiscriminator

const val MAX_EXPANDED_STEPS = 5_000
const val MAX_QUICK_ACCESS_TIMERS = 10
const val ESTIMATED_SECONDS_PER_REP = 6
const val MAX_TARGET_REPS = 999

const val DEFAULT_BLOCK_ICON = "timer"
const val DEFAULT_GROUP_ICON = "fitness_center"
const val DEFAULT_COMPOUND_ICON = "layers"
const val DEFAULT_ROUTINE_ICON = "layers"

val VALID_BLOCK_ICONS: List<String> = listOf(
  "timer",
  "water_drop",
  "self_improvement",
  "fitness_center",
  "bolt",
  "pause_circle",
  "layers",
)

val ALL_BLOCK_ICONS: List<String> = VALID_BLOCK_ICONS + "none"

const val BUILTIN_BLOCK_TYPE_WORK = "builtin:work"
const val BUILTIN_BLOCK_TYPE_REST = "builtin:rest"
const val BUILTIN_BLOCK_TYPE_PREP = "builtin:prep"
const val BUILTIN_BLOCK_TYPE_COOLDOWN = "builtin:cooldown"
const val BUILTIN_BLOCK_TYPE_TRANSITION = "builtin:transition"

const val DEFAULT_GROUP_TYPE_EXERCISE = "gt-exercise"
const val DEFAULT_GROUP_TYPE_WARMUP = "gt-warmup"
const val DEFAULT_GROUP_TYPE_STRETCH = "gt-stretch"
const val DEFAULT_GROUP_TYPE_SUPERSET = "gt-superset"

const val SEED_BLOCK_HYDRATION_KEY = "preset_hydration_name"
const val SEED_BLOCK_TRANSITION_KEY = "preset_transition_name"

/** Closed palette of 8 Material 3 adaptive semantic color tokens. */
@Serializable
enum class SemanticColorKey {
  MINT_TEAL,
  SKY_BLUE,
  AMBER,
  LAVENDER,
  SLATE,
  CORAL,
  CYAN,
  MONO,
}

@Serializable
enum class BlockRole {
  WORK,
  REST,
  TRANSITION,
}

@Serializable
enum class SoundCueProfile {
  WORK,
  REST,
  NEUTRAL,
}

@Serializable
enum class RoutineZone {
  START,
  MAIN,
  END,
}

/** Semantic block type definition (5 immutable built-ins plus legacy custom `bt:*` support). */
@Serializable
data class BlockTypeDefinition(
  val id: String,
  val name: String,
  val role: BlockRole,
  val soundProfile: SoundCueProfile,
  val colorKey: SemanticColorKey,
  val isBuiltIn: Boolean,
)

val BUILTIN_BLOCK_TYPES: List<BlockTypeDefinition> = listOf(
  BlockTypeDefinition(
    id = BUILTIN_BLOCK_TYPE_WORK,
    name = "",
    role = BlockRole.WORK,
    soundProfile = SoundCueProfile.WORK,
    colorKey = SemanticColorKey.MINT_TEAL,
    isBuiltIn = true,
  ),
  BlockTypeDefinition(
    id = BUILTIN_BLOCK_TYPE_REST,
    name = "",
    role = BlockRole.REST,
    soundProfile = SoundCueProfile.REST,
    colorKey = SemanticColorKey.SKY_BLUE,
    isBuiltIn = true,
  ),
  BlockTypeDefinition(
    id = BUILTIN_BLOCK_TYPE_PREP,
    name = "",
    role = BlockRole.TRANSITION,
    soundProfile = SoundCueProfile.NEUTRAL,
    colorKey = SemanticColorKey.AMBER,
    isBuiltIn = true,
  ),
  BlockTypeDefinition(
    id = BUILTIN_BLOCK_TYPE_COOLDOWN,
    name = "",
    role = BlockRole.TRANSITION,
    soundProfile = SoundCueProfile.REST,
    colorKey = SemanticColorKey.LAVENDER,
    isBuiltIn = true,
  ),
  BlockTypeDefinition(
    id = BUILTIN_BLOCK_TYPE_TRANSITION,
    name = "",
    role = BlockRole.TRANSITION,
    soundProfile = SoundCueProfile.NEUTRAL,
    colorKey = SemanticColorKey.SLATE,
    isBuiltIn = true,
  ),
)

/** Editable, deletable organizational tag attached (many per item) to groups and routines. */
@Serializable
data class GroupTypeDefinition(
  val id: String,
  val name: String,
  val defaultNameKey: String? = null,
  val colorKey: SemanticColorKey,
)

val DEFAULT_GROUP_TYPES: List<GroupTypeDefinition> = listOf(
  GroupTypeDefinition(
    id = DEFAULT_GROUP_TYPE_EXERCISE,
    name = "",
    defaultNameKey = "group_type_exercise",
    colorKey = SemanticColorKey.MINT_TEAL,
  ),
  GroupTypeDefinition(
    id = DEFAULT_GROUP_TYPE_WARMUP,
    name = "",
    defaultNameKey = "group_type_warmup",
    colorKey = SemanticColorKey.AMBER,
  ),
  GroupTypeDefinition(
    id = DEFAULT_GROUP_TYPE_STRETCH,
    name = "",
    defaultNameKey = "group_type_stretch",
    colorKey = SemanticColorKey.LAVENDER,
  ),
  GroupTypeDefinition(
    id = DEFAULT_GROUP_TYPE_SUPERSET,
    name = "",
    defaultNameKey = "group_type_superset",
    colorKey = SemanticColorKey.CORAL,
  ),
)

/** Polymorphic node shared across Library, Routine zones, and WorkoutGroup children (max depth 2). */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("kind")
sealed interface WorkoutNode {
  val id: String
  val name: String
}

typealias LibraryItem = WorkoutNode
typealias RoutineEntry = WorkoutNode
typealias GroupChildItem = WorkoutNode

/** Atomic single-duration interval block matching `spec/routine.v2.schema.json`. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("block")
data class TimeBlockV2(
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  override val id: String,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  override val name: String,
  val defaultNameKey: String? = null,
  val tagIds: List<String> = emptyList(),
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val typeId: String = BUILTIN_BLOCK_TYPE_TRANSITION,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val durationSeconds: Int,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val iconName: String = DEFAULT_BLOCK_ICON,
  val iconEmoji: String? = null,
  val targetReps: Int? = null,
  val manualAdvance: Boolean? = null,
  val lastUsedAt: Long? = null,
) : WorkoutNode

/** Repeatable container with optional one-shot start/end blocks and up to 2 nesting levels. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("group")
data class WorkoutGroup(
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  override val id: String,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  override val name: String,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val tagIds: List<String> = emptyList(),
  val iconName: String? = null,
  val iconEmoji: String? = null,
  val isCompound: Boolean? = null,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val sets: Int = 1,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val startBlock: TimeBlockV2? = null,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val items: List<WorkoutNode> = emptyList(),
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val endBlock: TimeBlockV2? = null,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val pinnedToQuickAccess: Boolean = false,
  val lastUsedAt: Long? = null,
) : WorkoutNode

/** Three-zone workout routine (`startItems` once, `mainItems` × rounds, `endItems` once). */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Routine(
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val id: String,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val name: String,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val rounds: Int = 1,
  val tagIds: List<String>? = null,
  val iconName: String? = null,
  val iconEmoji: String? = null,
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val startItems: List<WorkoutNode> = emptyList(),
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val mainItems: List<WorkoutNode> = emptyList(),
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val endItems: List<WorkoutNode> = emptyList(),
)

/** Export bundle matching `spec/routine.v2.schema.json`. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class IntervalTimerExportBundleV2(
  @EncodeDefault(EncodeDefault.Mode.ALWAYS)
  val schemaVersion: Int = 2,
  val blockTypes: List<BlockTypeDefinition>? = null,
  val groupTypes: List<GroupTypeDefinition>? = null,
  val library: List<WorkoutNode>? = null,
  val routines: List<Routine>? = null,
)

/** Clean-install localized seed blocks for the Saved Library. */
val DEFAULT_SEED_LIBRARY_BLOCKS: List<TimeBlockV2> = listOf(
  TimeBlockV2(
    id = "seed-hydration",
    name = "",
    defaultNameKey = SEED_BLOCK_HYDRATION_KEY,
    typeId = BUILTIN_BLOCK_TYPE_TRANSITION,
    durationSeconds = 90,
    iconName = "water_drop",
  ),
  TimeBlockV2(
    id = "seed-transition",
    name = "",
    defaultNameKey = SEED_BLOCK_TRANSITION_KEY,
    typeId = BUILTIN_BLOCK_TYPE_TRANSITION,
    durationSeconds = 60,
    iconName = "fitness_center",
  ),
)

/** Shared JSON codec conforming strictly to `spec/routine.v2.schema.json`. */
@OptIn(ExperimentalSerializationApi::class)
val V2Json: Json = Json {
  classDiscriminator = "kind"
  ignoreUnknownKeys = true
  encodeDefaults = true
  explicitNulls = false
}
