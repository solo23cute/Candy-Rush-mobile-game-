package com.example.engine

import com.example.audio.CandyAudio
import com.example.data.CandyWeather
import com.example.data.GameCatalog
import com.example.data.GameMode
import com.example.data.PhysicsConfig
import com.example.data.SaveData
import com.example.data.collectCandyCrystal
import com.example.data.recordPlayTime
import com.example.data.recordRunProgress
import com.example.data.RushFeatures
import com.example.data.TrailKind
import com.example.data.TreeKind
import com.example.data.UnlockRuleType
import java.util.EnumMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class ObstacleKind {
    FENCE, MACARON, LOLLIPOP, CHOCOLATE, CITRUS, CLOUD, BAR, DONUT, PEPPERMINT, GUMMY_BEAR,
    CARAMEL_CUBE, MARSHMALLOW, SOUR_WORM, HARD_CANDY,
    // Candy city obstacles from Candy City Dash: barriers, delivery vans, jellybean taxis,
    // chocolate turtles, overhead neon sign gates and rolling jawbreakers.
    TRAFFIC_BARRIER, DELIVERY_VAN, JELLYBEAN_TAXI, CHOCO_TURTLE, NEON_GATE, JAWBREAKER, CANDY_BOSS
}

/** Distinct obstacle families for the eight rebuilt Candy Kingdom level groups. */
internal fun kingdomObstaclePool(style: Int): Array<ObstacleKind>? = when (style) {
    0 -> arrayOf(ObstacleKind.DONUT, ObstacleKind.CITRUS, ObstacleKind.JELLYBEAN_TAXI, ObstacleKind.PEPPERMINT)
    1 -> arrayOf(ObstacleKind.CHOCOLATE, ObstacleKind.CARAMEL_CUBE, ObstacleKind.MARSHMALLOW, ObstacleKind.DONUT)
    2 -> arrayOf(ObstacleKind.NEON_GATE, ObstacleKind.CLOUD, ObstacleKind.JAWBREAKER)
    3 -> arrayOf(ObstacleKind.PEPPERMINT, ObstacleKind.HARD_CANDY, ObstacleKind.CARAMEL_CUBE, ObstacleKind.LOLLIPOP)
    4 -> arrayOf(ObstacleKind.GUMMY_BEAR, ObstacleKind.JAWBREAKER, ObstacleKind.SOUR_WORM, ObstacleKind.MARSHMALLOW)
    5 -> arrayOf(ObstacleKind.MACARON, ObstacleKind.DONUT, ObstacleKind.MARSHMALLOW)
    6 -> arrayOf(ObstacleKind.LOLLIPOP, ObstacleKind.PEPPERMINT, ObstacleKind.CLOUD, ObstacleKind.CITRUS)
    7 -> arrayOf(ObstacleKind.MARSHMALLOW, ObstacleKind.CLOUD, ObstacleKind.CARAMEL_CUBE, ObstacleKind.JELLYBEAN_TAXI)
    else -> null
}

/** Each new Prism Route stage has its own hazard family, not just a palette swap. */
internal fun expansionObstaclePool(style: Int): Array<ObstacleKind>? = when (style) {
    0 -> arrayOf(ObstacleKind.NEON_GATE, ObstacleKind.HARD_CANDY, ObstacleKind.JAWBREAKER)
    1 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.CITRUS, ObstacleKind.DONUT)
    2 -> arrayOf(ObstacleKind.GUMMY_BEAR, ObstacleKind.SOUR_WORM, ObstacleKind.MARSHMALLOW)
    3 -> arrayOf(ObstacleKind.JELLYBEAN_TAXI, ObstacleKind.TRAFFIC_BARRIER, ObstacleKind.DELIVERY_VAN)
    4 -> arrayOf(ObstacleKind.LOLLIPOP, ObstacleKind.JAWBREAKER, ObstacleKind.PEPPERMINT)
    5 -> arrayOf(ObstacleKind.FENCE, ObstacleKind.CARAMEL_CUBE, ObstacleKind.DONUT)
    6 -> arrayOf(ObstacleKind.CHOCO_TURTLE, ObstacleKind.JAWBREAKER, ObstacleKind.SOUR_WORM)
    7 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.NEON_GATE, ObstacleKind.PEPPERMINT)
    8 -> arrayOf(ObstacleKind.DELIVERY_VAN, ObstacleKind.NEON_GATE, ObstacleKind.JELLYBEAN_TAXI)
    9 -> arrayOf(ObstacleKind.GUMMY_BEAR, ObstacleKind.CITRUS, ObstacleKind.LOLLIPOP)
    10 -> arrayOf(ObstacleKind.JAWBREAKER, ObstacleKind.HARD_CANDY, ObstacleKind.CARAMEL_CUBE)
    11 -> arrayOf(ObstacleKind.MACARON, ObstacleKind.CLOUD, ObstacleKind.MARSHMALLOW)
    12 -> arrayOf(ObstacleKind.PEPPERMINT, ObstacleKind.FENCE, ObstacleKind.NEON_GATE)
    13 -> arrayOf(ObstacleKind.CITRUS, ObstacleKind.SOUR_WORM, ObstacleKind.JELLYBEAN_TAXI)
    14 -> arrayOf(ObstacleKind.PEPPERMINT, ObstacleKind.JAWBREAKER, ObstacleKind.HARD_CANDY)
    15 -> arrayOf(ObstacleKind.GUMMY_BEAR, ObstacleKind.LOLLIPOP, ObstacleKind.CARAMEL_CUBE)
    16 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.JAWBREAKER, ObstacleKind.DONUT)
    17 -> arrayOf(ObstacleKind.CANDY_BOSS, ObstacleKind.NEON_GATE, ObstacleKind.PEPPERMINT)
    else -> null
}

/** Each design-picture world (85-96) has its own hazard family inside the playable level. */
internal fun designObstaclePool(style: Int): Array<ObstacleKind>? = when (style) {
    0 -> arrayOf(ObstacleKind.LOLLIPOP, ObstacleKind.MARSHMALLOW, ObstacleKind.FENCE, ObstacleKind.MACARON) // Marigold
    1 -> arrayOf(ObstacleKind.NEON_GATE, ObstacleKind.LOLLIPOP, ObstacleKind.BAR, ObstacleKind.MACARON) // Lantern
    2 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.PEPPERMINT, ObstacleKind.JAWBREAKER, ObstacleKind.FENCE) // Ice Castle
    3 -> arrayOf(ObstacleKind.CARAMEL_CUBE, ObstacleKind.DONUT, ObstacleKind.JAWBREAKER, ObstacleKind.HARD_CANDY) // Toy Workshop
    4 -> arrayOf(ObstacleKind.BAR, ObstacleKind.FENCE, ObstacleKind.PEPPERMINT, ObstacleKind.CARAMEL_CUBE) // Holiday Train
    5 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.MACARON, ObstacleKind.LOLLIPOP, ObstacleKind.BAR) // Storybook Sky
    6 -> arrayOf(ObstacleKind.FENCE, ObstacleKind.SOUR_WORM, ObstacleKind.MARSHMALLOW, ObstacleKind.BAR) // Bamboo
    7 -> arrayOf(ObstacleKind.CARAMEL_CUBE, ObstacleKind.CHOCOLATE, ObstacleKind.JAWBREAKER, ObstacleKind.FENCE) // Desert Oasis
    8 -> arrayOf(ObstacleKind.FENCE, ObstacleKind.MARSHMALLOW, ObstacleKind.LOLLIPOP, ObstacleKind.SOUR_WORM) // Autumn Maple
    9 -> arrayOf(ObstacleKind.BAR, ObstacleKind.CARAMEL_CUBE, ObstacleKind.DONUT, ObstacleKind.FENCE) // Pirate Cove
    10 -> arrayOf(ObstacleKind.MARSHMALLOW, ObstacleKind.PEPPERMINT, ObstacleKind.CLOUD, ObstacleKind.FENCE) // Snowy Hills
    11 -> arrayOf(ObstacleKind.NEON_GATE, ObstacleKind.JAWBREAKER, ObstacleKind.BAR, ObstacleKind.TRAFFIC_BARRIER) // Neon City
    else -> null
}

/** Each food-and-candy world (97-108) has its own hazard family. */
internal fun foodObstaclePool(style: Int): Array<ObstacleKind>? = when (style) {
    0 -> arrayOf(ObstacleKind.CITRUS, ObstacleKind.CARAMEL_CUBE, ObstacleKind.FENCE, ObstacleKind.BAR) // Pizza
    1 -> arrayOf(ObstacleKind.SOUR_WORM, ObstacleKind.MARSHMALLOW, ObstacleKind.BAR, ObstacleKind.FENCE) // Sushi
    2 -> arrayOf(ObstacleKind.CITRUS, ObstacleKind.FENCE, ObstacleKind.CARAMEL_CUBE, ObstacleKind.BAR) // Taco
    3 -> arrayOf(ObstacleKind.MARSHMALLOW, ObstacleKind.DONUT, ObstacleKind.BAR, ObstacleKind.NEON_GATE) // Popcorn
    4 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.MARSHMALLOW, ObstacleKind.LOLLIPOP, ObstacleKind.BAR) // Bubble Gum
    5 -> arrayOf(ObstacleKind.SOUR_WORM, ObstacleKind.HARD_CANDY, ObstacleKind.JAWBREAKER, ObstacleKind.FENCE) // Sour
    6 -> arrayOf(ObstacleKind.HARD_CANDY, ObstacleKind.JAWBREAKER, ObstacleKind.CARAMEL_CUBE, ObstacleKind.BAR) // Rock Candy
    7 -> arrayOf(ObstacleKind.GUMMY_BEAR, ObstacleKind.DONUT, ObstacleKind.MACARON, ObstacleKind.LOLLIPOP) // Jellybean
    8 -> arrayOf(ObstacleKind.LOLLIPOP, ObstacleKind.PEPPERMINT, ObstacleKind.MACARON, ObstacleKind.BAR) // Lollipop
    9 -> arrayOf(ObstacleKind.CARAMEL_CUBE, ObstacleKind.CHOCOLATE, ObstacleKind.MARSHMALLOW, ObstacleKind.BAR) // Caramel
    10 -> arrayOf(ObstacleKind.FENCE, ObstacleKind.CARAMEL_CUBE, ObstacleKind.BAR, ObstacleKind.HARD_CANDY) // Pretzel
    11 -> arrayOf(ObstacleKind.MARSHMALLOW, ObstacleKind.GUMMY_BEAR, ObstacleKind.FENCE, ObstacleKind.LOLLIPOP) // Honeycomb
    else -> null
}

/** Candies that reward a random power-up when crushed during candy crush. */
val CRUSH_POWER_CANDIES = setOf(
    ObstacleKind.CARAMEL_CUBE, ObstacleKind.MARSHMALLOW, ObstacleKind.SOUR_WORM, ObstacleKind.HARD_CANDY
)
enum class BoosterKind { PAD, RAMP, BOUNCY, SUGAR_RAIL, SPRING_COIL }
enum class PickupKind { COIN, SPARK, JELLYBEAN, POWERUP, BOOSTER, CRYSTAL }

/** Base wallet payout by collectible type, before temporary score/reward multipliers. */
internal fun collectibleCurrencyValue(kind: PickupKind): Int = when (kind) {
    PickupKind.COIN -> 3
    PickupKind.SPARK -> 6
    PickupKind.JELLYBEAN -> 1
    PickupKind.POWERUP, PickupKind.BOOSTER, PickupKind.CRYSTAL -> 0
}

internal fun collectibleScoreValue(kind: PickupKind): Int = when (kind) {
    PickupKind.COIN -> 15
    PickupKind.SPARK -> 30
    PickupKind.JELLYBEAN -> 8
    PickupKind.POWERUP, PickupKind.BOOSTER, PickupKind.CRYSTAL -> 0
}

/** One-time gem payouts for crossing increasingly demanding single-run combo milestones. */
internal fun comboMilestoneReward(previousStreak: Int, currentStreak: Int): Int {
    require(previousStreak >= 0 && currentStreak >= 0)
    if (currentStreak <= previousStreak) return 0
    val milestones = listOf(7 to 5, 12 to 8, 18 to 12, 25 to 20)
    return milestones.sumOf { (threshold, reward) ->
        if (previousStreak < threshold && currentStreak >= threshold) reward else 0
    }
}

enum class PowerUpKind(
    val label: String,
    val shortLabel: String,
    val durationSec: Float,
    val accentHex: Long,
    val secondaryHex: Long
) {
    MAGNET("CANDY MAGNET!", "MAGNET", 9.5f, 0xFFFF3E8E, 0xFF5EE8FF),
    SHIELD("BUBBLEGUM SHIELD!", "SHIELD", 14.0f, 0xFFFF7AE0, 0xFF9DFBFF),
    DOUBLE_SCORE("2X SUGAR FEVER!", "2X SUGAR", 10.0f, 0xFFFFD84D, 0xFFFF8833),
    DOUBLE_COINS("2X COINS!", "2X COINS", 10.0f, 0xFFFFE94D, 0xFFFFB02E),
    SUPER_JUMP("GUMMY BOUNCE!", "BOUNCE+", 10.0f, 0xFF6EF5A8, 0xFFFFF066),
    SUGAR_RUSH("SUGAR RUSH!", "RUSH", 6.5f, 0xFFFF4D9E, 0xFF6EFAFF),
    CANDY_RAIN("CANDY RAIN!", "RAIN", 7.0f, 0xFFB366FF, 0xFFFFD84D),
    PEPPERMINT_FREEZE("MINT CHILL!", "CHILL", 8.0f, 0xFF6BE8FF, 0xFFFFFFFF),
    JAWBREAKER("JAWBREAKER CRUSH!", "CRUSH", 7.5f, 0xFF3D7BFF, 0xFFE8F4FF),
    CARAMEL_GLIDE("CARAMEL GLIDE!", "GLIDE", 8.0f, 0xFFFFB347, 0xFFFFF3C4),
    TRIPLE_SPRINKLE("3X SPRINKLE FEVER!", "3X SPRINKLE", 8.0f, 0xFFFF6FD8, 0xFFFFE066),
    CANE_COMBO_LOCK("CANE COMBO LOCK!", "COMBO LOCK", 9.0f, 0xFFFF4D6D, 0xFFFFFFFF),
    TURBO_TAFFY("TAFFY TURBO!", "TURBO", 6.0f, 0xFFFF9A3C, 0xFFFFF0A0),
    CANDY_COMET("CANDY COMET!", "COMET", 5.0f, 0xFF7AF0FF, 0xFFFFFFFF),
    SUGAR_WINGS("SUGAR WINGS!", "WINGS", 4.0f, 0xFFB8F0FF, 0xFFFFD6F5),
    BERRY_BONUS("BERRY BONANZA!", "BERRY 3X", 10.0f, 0xFFFF477E, 0xFFFFB0C8),
    STAR_STOMP("STAR STOMP!", "STOMP", 7.0f, 0xFF9B7BFF, 0xFFFFF2A6),
    MARSHMALLOW_FLOAT("MARSHMALLOW FLOAT!", "FLOAT", 9.0f, 0xFFFFDDF2, 0xFFFFFFFF),
    CARAMEL_TIME("CARAMEL SLOWDOWN!", "SLOW-MO", 7.5f, 0xFFB97842, 0xFFFFD49A)
}

data class ActivePowerUpHud(
    val kind: PowerUpKind,
    val remainingSec: Float,
    val ratio: Float
)

enum class SceneryKind {
    SIDE_WALK, DECK_RAMP, TERRACE, SHELF, CANDY_HILL, GINGER_HOUSE,
    CANDY_TREE, ICE_CREAM, CRYSTAL_CLUSTER, CUPCAKE, GUMMY_BEAR,
    CAKE_ISLET, CANDY_CANE, CANE_COLUMN, BUSH, POSTER, GATE,
    MACARON_DECOR, LOLLIPOP_DECOR, GUMDROP_DECOR, MARSHMALLOW_DECOR,
    ARCHWAY, BANK_CLIFF, WATERFALL, MARSHMALLOW_CLUSTER, WAFFLE_MOUNTAIN, WINDMILL,
    CHICK, HEN_NEST, GOLDEN_EGG, CANDY_EGG, FAST_FOOD, VEGGIE, CUPCAKE_HOUSE,
    FAIRY_LIGHTS, SPRINKLE_TREE, LOLLIPOP_TREE, CANDY_BUILDING, COTTON_CLOUD,
    SKYSCRAPER, STREET_LAMP, TRAFFIC_LIGHT, CITY_PROP,
    CRITTER_TREE, CRITTER, MONORAIL,
    ICE_CREAM_SUNDAE, BALLOON, CHERRY_DECOR, BOBA_STALL, BOBA_CUP, LANTERN_STRING,
    MARSHMALLOW_GEYSER, GRAHAM_ROCK, VOLCANO, CRYSTAL_CAVE_WALL, CRYSTAL_CEILING,
    GINGER_COTTAGE, SNOW_PINE, GIANT_LOLLIPOP, CANDY_FENCE, SNOW_MOUND,
    ARCADE_CABINET, NEON_CANE, WIRE_MOUNTAIN, ARCADE_PAD, NEON_LOLLIPOP,
    GUMMY_TREE, GUMMY_BEAR_STATUE, JELLO_HILL, JUNGLE_MUSHROOM, JELLY_BEAN_ROW, JUNGLE_FALLS,
    CHURRO_CACTUS, CHURRO_COLUMN, CHURRO_STAR, WAFFLE_FENCE, CHURRO_PILE,
    PANCAKE_STACK, AUTUMN_TREE, BUTTER_CUBE, BLUEBERRY_BUSH,
    CANDY_SWIRL_POST, COTTON_TREE, CARNIVAL_TENT, CARNIVAL_LIGHTS, SWIRL_PUFF,
    CORAL_ARCH, CORAL_ROCK, JELLYFISH, PEARL_CLUSTER, BEACH_UMBRELLA, PALM_TREE, SEA_ISLAND, SWIM_RING,
    FACTORY_GEAR, MIXING_BOWL, CONVEYOR_BELT, ICING_TANK, DONUT_OVEN, FACTORY_LAMP, FACTORY_PIPE, DONUT_PILE,
    PASTRY_BUILDING, MACARON_TOWER, CREAM_TOWER, PASTRY_LAMP, MACARON_PILE, WAFFLE_KIOSK, PASTRY_SKYSCRAPER,
    FROST_ICE_SPIRE, FROST_LANTERN_POST, FROST_CRYSTAL_CLUSTER, FROST_SNOW_PINE, FROST_ICE_ARCH,
    CLOUD_ISLAND, CLOUD_RAINBOW_ARCH, CLOUD_STAR_PILLAR, CLOUD_BALLOON, CLOUD_PALACE,
    MUSHROOM_GIANT, MUSHROOM_LANTERN, MUSHROOM_LOG, MUSHROOM_WATERFALL, MUSHROOM_TREE,
    FALLS_CRYSTAL_SPIRE, FALLS_RAINBOW_FALL, FALLS_CRYSTAL_CLUSTER, FALLS_BRIDGE, FALLS_ISLAND,
    STAR_CLOUD_CASTLE, STAR_MOON_ARCH, STAR_PILLAR, STAR_SLEEP_CLOUD, STAR_HANGING_STAR,
    TEMPLE_GUARDIAN, TEMPLE_ARCH, TEMPLE_RUNE_BLOCK, TEMPLE_LANTERN, TEMPLE_ISLAND, TEMPLE_PORTAL,
    RUN_TUNNEL_FRAME, RUN_CAVE_ROCK, RUN_BRIDGE_SUPPORT,
    PRISM_CRYSTAL_TOWER, GUMMY_GEAR_ORBIT, RAINBOW_FOUNTAIN,
    CANDY_UFO, SUGAR_PLANET, SPACE_CANDY_CRYSTAL, ALIEN_PUFFLE_STATUE
}

data class ObstacleObj(
    val kind: ObstacleKind,
    var x: Float,
    val z: Float,
    val hitRadius: Float,
    val top: Float,
    val variant: Int = 0,
    var rotY: Float = 0f,
    var spinZ: Float = 0f,
    var cleared: Boolean = false,
    val baseX: Float = x,
    val movementAmplitude: Float = 0f,
    val movementSpeed: Float = 0f,
    var movementPhase: Float = 0f
)

data class BoosterObj(
    val kind: BoosterKind,
    val x: Float,
    val z: Float,
    val scale: Float = 1f
)

data class PickupObj(
    val kind: PickupKind,
    var x: Float,
    var y: Float,
    var z: Float,
    var visible: Boolean = true,
    var rotZ: Float = 0f,
    val variant: Int = 0,
    val powerUpKind: PowerUpKind? = null,
    var magnetized: Boolean = false,
    /** Candy crystal type id when [kind] is [PickupKind.CRYSTAL], else "". */
    val crystalId: String = ""
)

/** True when a grounded runner reaches the playable launch surface of a ramp. */
internal fun rampContactReady(dx: Float, dz: Float, runnerY: Float): Boolean =
    dx * dx + dz * dz < 2.8f * 2.8f && runnerY < 1.65f

/** Ramp launches are intentionally lower than a full hop, with a modest themed-run bonus. */
internal fun rampLaunchVelocity(jumpScale: Float, rainbowRun: Boolean): Float {
    require(jumpScale > 0f)
    return PhysicsConfig.RAMP_VY * jumpScale * if (rainbowRun) 1.15f else 1f
}

/** Small, deterministic motion accents for floating world scenery. */
data class SceneryMotion(val vertical: Float = 0f, val lateral: Float = 0f)

internal fun sceneryMotion(kind: SceneryKind, timeSeconds: Float, phase: Float): SceneryMotion {
    val wave = sin(timeSeconds * 1.35f + phase)
    val drift = sin(timeSeconds * 0.72f + phase * 0.8f)
    return when (kind) {
        SceneryKind.BALLOON, SceneryKind.CLOUD_BALLOON -> SceneryMotion(
            vertical = wave * 0.28f,
            lateral = drift * 0.22f
        )
        SceneryKind.COTTON_CLOUD, SceneryKind.CLOUD_ISLAND,
        SceneryKind.STAR_SLEEP_CLOUD -> SceneryMotion(
            vertical = wave * 0.16f,
            lateral = drift * 0.34f
        )
        SceneryKind.STAR_HANGING_STAR, SceneryKind.CLOUD_STAR_PILLAR,
        SceneryKind.PEARL_CLUSTER -> SceneryMotion(vertical = wave * 0.12f)
        else -> SceneryMotion()
    }
}

data class SceneryObj(
    val kind: SceneryKind,
    val x: Float,
    val y: Float,
    val z: Float,
    val scale: Float = 1f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val side: Int = 1,
    val variant: Int = 0,
    val treeKind: TreeKind = TreeKind.MACARON
)

class TrackSegment(var z: Float) {
    val obstacles = mutableListOf<ObstacleObj>()
    val boosters = mutableListOf<BoosterObj>()
    val pickups = mutableListOf<PickupObj>()
    val scenery = mutableListOf<SceneryObj>()
}

/** Reusable gameplay archetypes keep long level runs varied without changing the core controls. */
internal enum class LevelDesignArchetype {
    SLALOM, JUMP_ARC, FULL_LANE_SWEEP, SIDE_SWITCH, CURVED_WEAVE, DOUBLE_DASH, CENTER_REWARD,
    RISK_REWARD, LOW_HIGH_MIX, DOUBLE_JUMP, MOVING_GATE, PLATFORM_HOP, WINDING_RUSH, SECRET_SWEEP
}

internal fun levelTraversalBoosterKind(archetype: LevelDesignArchetype): BoosterKind? = when (archetype) {
    LevelDesignArchetype.MOVING_GATE -> BoosterKind.PAD
    LevelDesignArchetype.PLATFORM_HOP -> BoosterKind.RAMP
    LevelDesignArchetype.WINDING_RUSH -> BoosterKind.SUGAR_RAIL
    LevelDesignArchetype.SECRET_SWEEP -> BoosterKind.BOUNCY
    else -> null
}

internal data class LandmarkSetPiecePlan(
    val kind: SceneryKind,
    val xPositions: List<Float>,
    val zOffsets: List<Float>,
    val scale: Float,
    val variant: Int
)

/**
 * Authored landmark beats give each world a recognizable skyline rhythm.
 * A beat appears every third segment and alternates paired, staggered, and solo silhouettes.
 */
internal fun landmarkSetPiecePlan(levelIndex: Int, segmentIndex: Int): LandmarkSetPiecePlan? {
    if (segmentIndex < 0 || Math.floorMod(segmentIndex, 3) != 1) return null
    val beat = Math.floorMod(levelIndex + Math.floorDiv(segmentIndex, 3), 6)
    val kind = when (beat / 2) {
        0 -> SceneryKind.PRISM_CRYSTAL_TOWER
        1 -> SceneryKind.GUMMY_GEAR_ORBIT
        else -> SceneryKind.RAINBOW_FOUNTAIN
    }
    val layout = when (beat % 3) {
        0 -> listOf(-18f, 18f) to listOf(-2f, 2f)
        1 -> listOf(-21f, 16f) to listOf(2.5f, -2.5f)
        else -> listOf(if (levelIndex % 2 == 0) -19f else 19f) to listOf(0f)
    }
    return LandmarkSetPiecePlan(
        kind = kind,
        xPositions = layout.first,
        zOffsets = layout.second,
        scale = when (beat % 3) { 0 -> 1.12f; 1 -> 0.96f; else -> 1.28f },
        variant = Math.floorMod(levelIndex * 2 + segmentIndex / 3, 4)
    )
}

internal fun movingObstacleX(baseX: Float, phase: Float, amplitude: Float): Float {
    require(amplitude >= 0f)
    return baseX + kotlin.math.sin(phase) * amplitude
}

internal fun preferredObstacleLaneIndex(
    archetype: LevelDesignArchetype,
    levelIndex: Int,
    segmentIndex: Int,
    obstacleIndex: Int,
    laneCount: Int
): Int {
    require(laneCount >= 3)
    val mid = laneCount / 2
    return when (archetype) {
        LevelDesignArchetype.SLALOM ->
            Math.floorMod(mid + if (obstacleIndex % 2 == 0) -1 else 1, laneCount)
        LevelDesignArchetype.JUMP_ARC ->
            Math.floorMod(levelIndex + segmentIndex / 4 + obstacleIndex * 2, laneCount)
        LevelDesignArchetype.FULL_LANE_SWEEP ->
            Math.floorMod(segmentIndex / 4 + obstacleIndex * 2, laneCount)
        LevelDesignArchetype.SIDE_SWITCH ->
            if (obstacleIndex % 2 == 0) 0 else laneCount - 1
        LevelDesignArchetype.CURVED_WEAVE ->
            (mid + kotlin.math.round(kotlin.math.sin((segmentIndex + obstacleIndex * 3) * 0.42f) * (mid - 1)).toInt())
                .coerceIn(0, laneCount - 1)
        LevelDesignArchetype.DOUBLE_DASH ->
            if (obstacleIndex % 2 == 0) 1 else laneCount - 2
        LevelDesignArchetype.CENTER_REWARD ->
            if (obstacleIndex % 2 == 0) 0 else laneCount - 1
        LevelDesignArchetype.RISK_REWARD ->
            Math.floorMod(mid + if (obstacleIndex % 2 == 0) -2 else 2, laneCount)
        LevelDesignArchetype.LOW_HIGH_MIX ->
            Math.floorMod(mid + if ((segmentIndex / 4 + obstacleIndex) % 2 == 0) -1 else 1, laneCount)
        LevelDesignArchetype.DOUBLE_JUMP ->
            Math.floorMod(levelIndex + segmentIndex / 8 + obstacleIndex * 3, laneCount)
        LevelDesignArchetype.MOVING_GATE ->
            Math.floorMod(mid + if ((segmentIndex / 3 + obstacleIndex) % 2 == 0) -1 else 1, laneCount)
        LevelDesignArchetype.PLATFORM_HOP ->
            Math.floorMod(levelIndex * 2 + segmentIndex / 6 + obstacleIndex * 2, laneCount)
        LevelDesignArchetype.WINDING_RUSH ->
            (mid + kotlin.math.round(kotlin.math.sin((segmentIndex * 0.31f) + obstacleIndex * 1.7f) * (mid - 1)).toInt()).coerceIn(0, laneCount - 1)
        LevelDesignArchetype.SECRET_SWEEP ->
            Math.floorMod(if (obstacleIndex % 2 == 0) 1 else laneCount - 2 + segmentIndex / 12, laneCount)
    }
}


/**
 * Depth choreography for multi-obstacle formations. Each archetype gets a distinct
 * approach rhythm while keeping every obstacle inside the segment's spawn window.
 */

/** Returns a refreshed jump buffer only for a valid airborne jump input. */
internal fun queuedJumpBuffer(
    isPlaying: Boolean,
    isAirborne: Boolean,
    currentBuffer: Float,
    bufferDuration: Float
): Float? {
    if (!isPlaying || !isAirborne) return null
    return max(currentBuffer, bufferDuration.coerceAtLeast(0f))
}

internal fun obstacleFormationDepthOffset(
    archetype: LevelDesignArchetype,
    obstacleIndex: Int,
    obstacleCount: Int,
    maxOffset: Float
): Float {
    require(obstacleCount in 1..3)
    require(obstacleIndex in 0 until obstacleCount)
    require(maxOffset >= 0f)
    if (obstacleCount == 1) return 0f
    val rhythm = when (archetype) {
        LevelDesignArchetype.SLALOM -> floatArrayOf(-1f, 0f, 1f)
        LevelDesignArchetype.JUMP_ARC -> floatArrayOf(0f, -1f, 1f)
        LevelDesignArchetype.FULL_LANE_SWEEP -> floatArrayOf(-1f, 1f, 0f)
        LevelDesignArchetype.SIDE_SWITCH -> floatArrayOf(-1f, 1f, 0f)
        LevelDesignArchetype.CURVED_WEAVE -> floatArrayOf(0f, 1f, -1f)
        LevelDesignArchetype.DOUBLE_DASH -> floatArrayOf(-0.72f, 0.72f, 0f)
        LevelDesignArchetype.CENTER_REWARD -> floatArrayOf(0f, -1f, 1f)
        LevelDesignArchetype.RISK_REWARD -> floatArrayOf(-1f, 1f, 0f)
        LevelDesignArchetype.LOW_HIGH_MIX -> floatArrayOf(0f, 1f, -1f)
        LevelDesignArchetype.DOUBLE_JUMP -> floatArrayOf(-1f, 0f, 1f)
        LevelDesignArchetype.MOVING_GATE -> floatArrayOf(0f, -1f, 1f)
        LevelDesignArchetype.PLATFORM_HOP -> floatArrayOf(-1f, 1f, 0f)
        LevelDesignArchetype.WINDING_RUSH -> floatArrayOf(-1f, 0f, 1f)
        LevelDesignArchetype.SECRET_SWEEP -> floatArrayOf(1f, -1f, 0f)
    }
    return rhythm[obstacleIndex] * maxOffset
}

internal data class LevelDesignProfile(
    val archetype: LevelDesignArchetype,
    val coinPattern: Int,
    val jumpHeightScale: Float,
    val trailCountBonus: Int
)

/** Stable by level and segment: the same stage has a readable authored rhythm on every run. */
internal fun levelDesignProfile(levelIndex: Int, segmentIndex: Int): LevelDesignProfile {
    val style = Math.floorMod(levelIndex * 3 + segmentIndex / 4, LevelDesignArchetype.entries.size)
    return when (LevelDesignArchetype.entries[style]) {
        LevelDesignArchetype.SLALOM -> LevelDesignProfile(LevelDesignArchetype.SLALOM, 0, 1f, 0)
        LevelDesignArchetype.JUMP_ARC -> LevelDesignProfile(LevelDesignArchetype.JUMP_ARC, 1, 1.08f, 1)
        LevelDesignArchetype.FULL_LANE_SWEEP -> LevelDesignProfile(LevelDesignArchetype.FULL_LANE_SWEEP, 2, 0.96f, 0)
        LevelDesignArchetype.SIDE_SWITCH -> LevelDesignProfile(LevelDesignArchetype.SIDE_SWITCH, 3, 1f, 0)
        LevelDesignArchetype.CURVED_WEAVE -> LevelDesignProfile(LevelDesignArchetype.CURVED_WEAVE, 4, 1.02f, 1)
        LevelDesignArchetype.DOUBLE_DASH -> LevelDesignProfile(LevelDesignArchetype.DOUBLE_DASH, 5, 1.04f, 1)
        LevelDesignArchetype.CENTER_REWARD -> LevelDesignProfile(LevelDesignArchetype.CENTER_REWARD, 6, 0.92f, 0)
        LevelDesignArchetype.RISK_REWARD -> LevelDesignProfile(LevelDesignArchetype.RISK_REWARD, 7, 1.06f, 1)
        LevelDesignArchetype.LOW_HIGH_MIX -> LevelDesignProfile(LevelDesignArchetype.LOW_HIGH_MIX, 8, 1.02f, 1)
        LevelDesignArchetype.DOUBLE_JUMP -> LevelDesignProfile(LevelDesignArchetype.DOUBLE_JUMP, 9, 1.08f, 1)
        LevelDesignArchetype.MOVING_GATE -> LevelDesignProfile(LevelDesignArchetype.MOVING_GATE, 10, 1.04f, 1)
        LevelDesignArchetype.PLATFORM_HOP -> LevelDesignProfile(LevelDesignArchetype.PLATFORM_HOP, 11, 1.1f, 1)
        LevelDesignArchetype.WINDING_RUSH -> LevelDesignProfile(LevelDesignArchetype.WINDING_RUSH, 12, 1.08f, 1)
        LevelDesignArchetype.SECRET_SWEEP -> LevelDesignProfile(LevelDesignArchetype.SECRET_SWEEP, 13, 1.02f, 2)
    }
}

/** A quick, occasional eyelid squeeze keeps the hero expressive without affecting gameplay. */
internal fun heroBlinkScale(timeSeconds: Float): Float {
    val phase = (timeSeconds.coerceAtLeast(0f) % 4.8f) / 0.14f
    if (phase >= 1f) return 1f
    return 0.12f + 0.88f * kotlin.math.abs(phase * 2f - 1f)
}

/** Deterministic branch junction plan shared by obstacle, reward, and renderer logic. */
internal data class BranchRouteReward(val kind: PickupKind, val height: Float)

/** Route identity shapes the reward trail: bonus sparkles, jump arcs, and hidden-lane rewards. */
internal fun branchRouteReward(
    routeIndex: Int,
    plan: BranchRoutePlan,
    progress: Float
): BranchRouteReward {
    require(routeIndex in plan.openLaneIndices.indices)
    val t = progress.coerceIn(0f, 1f)
    // Clamp tiny negative floating-point residue at sin(PI) so trail endpoints stay exact.
    val arc = sin(t * PI.toFloat()).coerceAtLeast(0f)
    return when (routeIndex) {
        plan.bonusRouteIndex -> BranchRouteReward(PickupKind.SPARK, 1.42f + arc * 0.34f)
        plan.airborneRouteIndex -> BranchRouteReward(PickupKind.COIN, 1.18f + arc * 1.48f)
        plan.secretRouteIndex -> BranchRouteReward(PickupKind.SPARK, 1.32f + arc * 0.62f)
        else -> BranchRouteReward(PickupKind.COIN, 1.2f)
    }
}

internal data class BranchRoutePlan(
    val blockedLaneIndex: Int,
    val openLaneIndices: List<Int>,
    val bonusRouteIndex: Int,
    val airborneRouteIndex: Int,
    val secretRouteIndex: Int
)

internal fun createBranchRoutePlan(
    levelIndex: Int,
    segmentIndex: Int,
    laneCount: Int = PhysicsConfig.RUNNER_LANE_COUNT
): BranchRoutePlan? {
    if (laneCount < 3 || segmentIndex < 12 || Math.floorMod(segmentIndex, 18) != 8) return null
    val blocked = Math.floorMod(levelIndex + segmentIndex / 18, laneCount)
    val open = (0 until laneCount).filter { it != blocked }
    val bonus = Math.floorMod(segmentIndex / 18 + levelIndex * 3, open.size)
    val airborne = (bonus + 1 + Math.floorMod(levelIndex, open.size - 1)) % open.size
    val secret = if (open.size >= 3) (0 until open.size).first { it != bonus && it != airborne } else -1
    return BranchRoutePlan(blocked, open, bonus, airborne, secret)
}

data class CoinTrailPoint(val x: Float, val y: Float, val z: Float)

/** Five collectible rewards guide the runner through a traversal booster. */
internal fun buildBoosterRewardTrail(
    x: Float,
    boosterZ: Float,
    kind: BoosterKind,
    count: Int = 5
): List<CoinTrailPoint> {
    require(count >= 2)
    return (0 until count).map { index ->
        val progress = index / (count - 1f)
        val height = if (kind == BoosterKind.SPRING_COIL) {
            1.18f + sin(progress * PI.toFloat()) * 1.72f
        } else {
            1.22f + sin(progress * PI.toFloat()) * 0.42f
        }
        CoinTrailPoint(
            x = x,
            y = height,
            z = boosterZ + 2.8f - index * 1.3f
        )
    }
}

/** Skill-based collectible patterns: ground slaloms, lane changes, and jump-height arcs. */
internal fun buildCoinTrail(laneCenters: List<Float>, pattern: Int, phase: Float = 0f, count: Int = 8, jumpHeightScale: Float = 1f): List<CoinTrailPoint> {
    require(laneCenters.size >= 3)
    val lanes = laneCenters.size
    val mid = lanes / 2
    return (0 until count.coerceAtLeast(1)).map { index ->
        val t = index / (count - 1f).coerceAtLeast(1f)
        val lane = when (Math.floorMod(pattern, 14)) {
            0 -> Math.floorMod(mid + if (index % 2 == 0) -(index + 1) / 2 else (index + 1) / 2, lanes)
            1 -> Math.floorMod(mid + index, lanes)
            2 -> Math.floorMod((t * (lanes - 1)).toInt(), lanes)
            3 -> if (index % 2 == 0) 1 else lanes - 2
            4 -> (mid + kotlin.math.round(kotlin.math.sin(index * 0.78f + phase) * (mid - 1)).toInt()).coerceIn(0, lanes - 1)
            5 -> if (index < count / 2) 1 else lanes - 2
            7 -> if (index % 2 == 0) 1 else lanes - 2
            8 -> (mid + kotlin.math.round(kotlin.math.sin(index * 0.52f + phase) * (mid - 1)).toInt()).coerceIn(0, lanes - 1)
            9 -> Math.floorMod(mid + if (index % 3 == 0) -2 else if (index % 3 == 1) 2 else 0, lanes)
            10 -> Math.floorMod(if (index % 2 == 0) 0 else lanes - 1, lanes)
            11 -> Math.floorMod(mid + if (index % 4 < 2) -1 else 1, lanes)
            12 -> Math.floorMod(mid + if (index % 3 == 0) -2 else if (index % 3 == 1) 0 else 2, lanes)
            13 -> (mid + kotlin.math.round(kotlin.math.sin(index * 0.94f + phase * 1.7f) * (mid - 1)).toInt()).coerceIn(0, lanes - 1)
            else -> mid
        }
        val jumpArc = kotlin.math.sin(t * PI.toFloat())
        val height = when (Math.floorMod(pattern, 14)) {
            1, 5 -> 1.15f + jumpArc * 2.55f
            2 -> 1.05f + (index % 4) * 0.55f
            4 -> 1.2f + jumpArc * 1.25f
            7 -> 1.18f + jumpArc * 1.9f
            8 -> 1.12f + (index % 3) * 0.42f
            9 -> 1.15f + jumpArc * 1.6f
            10 -> 1.1f + jumpArc * 2.1f
            11 -> 1.0f + (index % 4) * 0.38f
            12 -> 1.12f + jumpArc * 2.35f
            13 -> 1.08f + (0.5f + 0.5f * kotlin.math.sin(index * 0.7f + phase)) * 1.25f
            else -> 1.08f + (index % 2) * 0.16f
        }
        CoinTrailPoint(laneCenters[lane], height * jumpHeightScale.coerceIn(0.9f, 1.12f), 7f - index * (14f / (count - 1f).coerceAtLeast(1f)))
    }
}

/** Move low collectible trails out of obstacle hit zones while preserving high jump rewards. */
internal fun coinLaneAvoidingObstacles(
    targetX: Float,
    coinY: Float,
    coinZ: Float,
    laneCenters: List<Float>,
    obstacles: List<ObstacleObj>
): Float {
    val blocked = obstacles.filter { obstacle ->
        abs(coinZ - obstacle.z) < 1.8f &&
            coinY - PhysicsConfig.BALL_R <= obstacle.top + 0.25f
    }
    if (blocked.none { abs(targetX - it.x) < PhysicsConfig.obstacleCollisionRadius(it.hitRadius) + 0.55f }) {
        return targetX
    }
    return laneCenters
        .filter { laneX ->
            blocked.none { obstacle ->
                abs(laneX - obstacle.x) < PhysicsConfig.obstacleCollisionRadius(obstacle.hitRadius) + 0.55f
            }
        }
        .minByOrNull { abs(it - targetX) }
        ?: targetX
}

/** X position of a branch reward along the same fan-out centerline drawn by the renderer. */
/** Pick a playable branch by the lane the runner is aiming for at the junction. */
internal fun chooseBranchRouteIndex(
    desiredX: Float,
    plan: BranchRoutePlan,
    laneCenters: FloatArray
): Int {
    require(laneCenters.size > plan.blockedLaneIndex)
    return plan.openLaneIndices.indices.minByOrNull { routeIndex ->
        abs(laneCenters[plan.openLaneIndices[routeIndex]] - desiredX)
    } ?: 0
}

/** World-space player target on a curved branch, with a small local steering allowance. */
internal fun branchRoutePlayerX(
    targetLaneX: Float,
    steeringOffset: Float,
    progress: Float,
    levelIndex: Int,
    segmentIndex: Int,
    routeIndex: Int
): Float {
    val center = branchRouteCenterX(targetLaneX, progress, levelIndex, segmentIndex, routeIndex)
    return (center + steeringOffset.coerceIn(-1.15f, 1.15f))
        .coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
}

/** Keep at least one full runner lane clear after each obstacle is proposed. */
internal fun hasSafeRunnerLane(
    laneCenters: FloatArray,
    blockers: List<Pair<Float, Float>>,
    candidate: Pair<Float, Float>? = null
): Boolean {
    val occupied = if (candidate == null) blockers else blockers + candidate
    val runnerClearance = PhysicsConfig.BALL_R * 0.9f + 0.2f
    return laneCenters.any { laneX ->
        occupied.none { (blockerX, radius) ->
            abs(laneX - blockerX) <= radius + runnerClearance
        }
    }
}

/** Shared world-space collision check for the runner and track objects. */
internal fun runnerCollisionOverlaps(
    playerX: Float,
    playerZ: Float,
    objectX: Float,
    objectZ: Float,
    radius: Float
): Boolean {
    require(radius >= 0f)
    val dx = objectX - playerX
    val dz = objectZ - playerZ
    return dx * dx + dz * dz < radius * radius
}

internal fun branchRoutePickupX(
    targetLaneX: Float,
    sampleIndex: Int,
    levelIndex: Int,
    segmentIndex: Int,
    routeIndex: Int
): Float {
    val sample = sampleIndex.coerceIn(0, 6)
    // Pickups occupy z=+6..-6 while the rendered route deck spans z=+9..-9.
    val routeProgress = 1f / 6f + sample / 9f
    return branchRouteCenterX(targetLaneX, routeProgress, levelIndex, segmentIndex, routeIndex)
}

/** Smooth, deterministic lateral bend shared by route-deck meshes and their pickups. */
internal fun branchRouteCenterX(
    targetLaneX: Float,
    progress: Float,
    levelIndex: Int,
    segmentIndex: Int,
    routeIndex: Int
): Float {
    val t = progress.coerceIn(0f, 1f)
    val routePhase = Math.floorMod(levelIndex * 7 + segmentIndex / 18 * 3 + routeIndex * 5, 4)
    val direction = if (routePhase % 2 == 0) 1f else -1f
    val wave = when (routePhase) {
        0 -> kotlin.math.sin(t * PI.toFloat())
        1 -> kotlin.math.sin(t * PI.toFloat()) * kotlin.math.cos(t * PI.toFloat())
        2 -> kotlin.math.sin(t * 2f * PI.toFloat())
        else -> kotlin.math.sin(t * 2f * PI.toFloat()) * kotlin.math.cos(t * PI.toFloat())
    }
    // Smoothstep gives the branch zero lateral velocity at both joins. The curve,
    // player, pickups and collision checks all share this exact world-space centerline.
    val easedProgress = t * t * (3f - 2f * t)
    val bendEnvelope = sin(t * PI.toFloat()).let { it * it }
    return targetLaneX * easedProgress + direction * 0.22f * wave * bendEnvelope
}

/** A third, theme-specific landmark used to enrich each later illustrated world. */
/** Signature 3D landmarks for the original worlds, so their scenery is not generic. */
internal fun classicThemeAccentKind(themeIndex: Int): SceneryKind? = when (themeIndex) {
    0 -> SceneryKind.CANDY_TREE
    1 -> SceneryKind.CHERRY_DECOR
    2 -> SceneryKind.GRAHAM_ROCK
    3 -> SceneryKind.STAR_PILLAR
    4 -> SceneryKind.CARNIVAL_LIGHTS
    5 -> SceneryKind.SWIRL_PUFF
    6 -> SceneryKind.CUPCAKE
    7 -> SceneryKind.CRITTER_TREE
    8 -> SceneryKind.CRYSTAL_CLUSTER
    9 -> SceneryKind.LOLLIPOP_DECOR
    10 -> SceneryKind.NEON_CANE
    11 -> SceneryKind.COTTON_CLOUD
    12 -> SceneryKind.STAR_SLEEP_CLOUD
    13 -> SceneryKind.BALLOON
    14 -> SceneryKind.CLOUD_ISLAND
    15 -> SceneryKind.DONUT_OVEN
    16 -> SceneryKind.CUPCAKE_HOUSE
    17 -> SceneryKind.PASTRY_BUILDING
    18 -> SceneryKind.COTTON_TREE
    19 -> SceneryKind.FROST_LANTERN_POST
    20 -> SceneryKind.CHICK
    21 -> SceneryKind.GUMMY_BEAR_STATUE
    22 -> SceneryKind.BEACH_UMBRELLA
    23 -> SceneryKind.JUNGLE_FALLS
    24 -> SceneryKind.CUPCAKE_HOUSE
    25 -> SceneryKind.FAST_FOOD
    26 -> SceneryKind.STREET_LAMP
    27 -> SceneryKind.FAST_FOOD
    28 -> SceneryKind.GOLDEN_EGG
    29 -> SceneryKind.GUMMY_BEAR_STATUE
    30 -> SceneryKind.CRYSTAL_CLUSTER
    31 -> SceneryKind.CANDY_BUILDING
    32 -> SceneryKind.SKYSCRAPER
    33 -> SceneryKind.CRITTER_TREE
    34 -> SceneryKind.ICE_CREAM_SUNDAE
    35 -> SceneryKind.LANTERN_STRING
    36 -> SceneryKind.MARSHMALLOW_GEYSER
    37 -> SceneryKind.CRYSTAL_CAVE_WALL
    38 -> SceneryKind.GINGER_COTTAGE
    39 -> SceneryKind.ARCADE_CABINET
    40 -> SceneryKind.GUMMY_TREE
    41 -> SceneryKind.CHURRO_CACTUS
    42 -> SceneryKind.PANCAKE_STACK
    43 -> SceneryKind.CARNIVAL_TENT
    44 -> SceneryKind.PALM_TREE
    45 -> SceneryKind.DONUT_OVEN
    46 -> SceneryKind.MACARON_TOWER
    47 -> SceneryKind.FROST_ICE_SPIRE
    48 -> SceneryKind.CLOUD_PALACE
    49 -> SceneryKind.MUSHROOM_GIANT
    50 -> SceneryKind.FALLS_RAINBOW_FALL
    51 -> SceneryKind.STAR_MOON_ARCH
    52 -> SceneryKind.TEMPLE_GUARDIAN
    else -> null
}

internal fun newSetAccentKind(themeIndex: Int): SceneryKind? = when (themeIndex) {
    53 -> SceneryKind.DONUT_OVEN
    54 -> SceneryKind.STAR_SLEEP_CLOUD
    55 -> SceneryKind.TEMPLE_RUNE_BLOCK
    56 -> SceneryKind.GUMMY_BEAR_STATUE
    57 -> SceneryKind.FALLS_CRYSTAL_CLUSTER
    58 -> SceneryKind.NEON_CANE
    59 -> SceneryKind.SWIRL_PUFF
    60 -> SceneryKind.CARNIVAL_LIGHTS
    61 -> SceneryKind.MARSHMALLOW_GEYSER
    62 -> SceneryKind.CORAL_ROCK
    63 -> SceneryKind.JUNGLE_FALLS
    64 -> SceneryKind.STAR_PILLAR
    65 -> SceneryKind.CRYSTAL_CLUSTER
    66 -> SceneryKind.FROST_LANTERN_POST
    67 -> SceneryKind.TEMPLE_ISLAND
    68 -> SceneryKind.PEARL_CLUSTER
    69 -> SceneryKind.TEMPLE_LANTERN
    70 -> SceneryKind.GRAHAM_ROCK
    71 -> SceneryKind.TEMPLE_PORTAL
    72 -> SceneryKind.STAR_HANGING_STAR
    73 -> SceneryKind.FALLS_ISLAND
    74 -> SceneryKind.MUSHROOM_LOG
    75 -> SceneryKind.CLOUD_BALLOON
    76 -> SceneryKind.CANDY_BUILDING
    77 -> SceneryKind.GIANT_LOLLIPOP
    78 -> SceneryKind.TEMPLE_GUARDIAN
    79 -> SceneryKind.FROST_CRYSTAL_CLUSTER
    80 -> SceneryKind.STAR_CLOUD_CASTLE
    else -> null
}

data class TrailParticle(
    var active: Boolean = false,
    var kind: TrailKind = TrailKind.DOT,
    var color: Int = 0xFFFFFF,
    var opacity: Float = 1f,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var size: Float = 0.6f,
    var rotZ: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.7f,
    var rise: Float = 0.35f,
    /** Ground-following cosmetic particles stay just above the local track surface. */
    var groundLocked: Boolean = false,
    /** Small world-space drift makes particles flow backward with runner momentum. */
    var driftX: Float = 0f,
    var driftZ: Float = 0f,
    /** Per-particle phase prevents synchronized pulsing. */
    var pulsePhase: Float = 0f,
    /** Surface contact offset is re-sampled against the track every frame. */
    var groundOffset: Float = 0.075f,
    /** Width and length of the visible ground stamp, scaled by contact pressure. */
    var contactWidth: Float = 1f,
    var contactLength: Float = 1f,
    /** Direction of the skid/glide mark in the ground plane, in radians. */
    var contactAngle: Float = 0f,
    /** 0..1 pressure controls the extra surface imprint/glow. */
    var contactPressure: Float = 0f
)

internal data class TrailContactShape(
    val pressure: Float,
    val width: Float,
    val length: Float,
    val angle: Float,
    val lateralDriftX: Float
)

/** Visual-only steering pose keeps the hero's turn lean predictable at every frame rate. */
internal data class HeroSteeringPose(val bodyYaw: Float, val groupLean: Float)

internal fun heroSteeringPose(lateralDelta: Float, deltaSeconds: Float): HeroSteeringPose {
    val safeDelta = lateralDelta.coerceIn(-2.5f, 2.5f)
    val frameTime = deltaSeconds.coerceAtLeast(0.001f)
    val lateralVelocity = -safeDelta / frameTime
    return HeroSteeringPose(
        bodyYaw = (lateralVelocity * 0.008f).coerceIn(-0.22f, 0.22f),
        groupLean = (lateralVelocity * 0.012f).coerceIn(-0.4f, 0.4f)
    )
}

/** Pure contact-stamp sizing so ground, slide, roll, steering and boost behavior can be regression-tested. */
internal fun buildTrailContactShape(
    groundLocked: Boolean,
    slidePressure: Float,
    rollPressure: Float,
    speedRatio: Float,
    boostActive: Boolean,
    lateralDelta: Float
): TrailContactShape {
    val pressure = if (groundLocked) {
        max(slidePressure.coerceIn(0f, 1f), rollPressure.coerceIn(0f, 1f) * 0.82f)
    } else 0f
    val speedPressure = speedRatio.coerceIn(0.65f, 1.8f)
    return TrailContactShape(
        pressure = pressure,
        width = 0.72f + pressure * 1.15f,
        length = (0.9f + abs(lateralDelta) * 1.8f + pressure * 1.1f) *
            speedPressure * (if (boostActive) 1.35f else 1f),
        angle = (-lateralDelta * 0.22f).coerceIn(-0.7f, 0.7f),
        lateralDriftX = lateralDelta * -0.65f
    )
}

data class PlinkoPeg(val x: Float, val y: Float, val z: Float)
data class PlinkoSlot(val x: Float, val y: Float, val z: Float, val rotZ: Float)

enum class PlinkoPhase { BOARD, DROP, DONE }

data class HudSnapshot(
    val mode: GameMode = GameMode.MENU,
    val score: Int = 0,
    val best: Int = 0,
    val crowns: Int = 0,
    val gemsDisplay: Int = 0,
    val runGems: Int = 0,
    val boostPct: Int = 0,
    val distanceMeters: Int = 0,
    val multiplier: Int = 1,
    val multiplierCandies: Int = 0,
    val comboStreak: Int = 0,
    val maxComboStreak: Int = 0,
    val comboRank: String = "",
    val streakTimerRatio: Float = 0f,
    val obstaclesCleared: Int = 0,
    val candiesCrushed: Int = 0,
    val powerUpsCollected: Int = 0,
    val activePowerUps: List<ActivePowerUpHud> = emptyList(),
    val candyCrushActive: Boolean = false,
    val comboCalloutText: String? = null,
    val comboCalloutId: Long = 0L,
    val progressRatio: Float = 0f,
    val overTitle: String = "Crash!",
    /** Name of the level this run opened, or empty when no new level opened. */
    val unlockedLevelName: String = "",
    val toastText: String? = null,
    val toastId: Long = 0L,
    val plinkoActive: Boolean = false,
    val plinkoPhase: PlinkoPhase = PlinkoPhase.BOARD,
    val plinkoSlotsHit: List<Boolean> = listOf(false, false, false, false),
    val plinkoResult: String = "",
    /** Day and night clock in [0, 1): 0 is sunrise, 0.25 noon, 0.5 sunset and 0.75 midnight. */
    val dayCycle: Float = 0.16f,
    /** True on levels that always keep their own night look (night themes, Boba, Crystal Cavern). */
    val fixedNight: Boolean = false
)

interface EngineEventListener {
    fun onHudUpdated(snapshot: HudSnapshot)
    fun onRunEnded(score: Int, runGems: Int, isNewBest: Boolean)
    fun onSaveMutated(newSave: SaveData)
    fun onVibrate(ms: Long)
    fun onToast(message: String)
}

class CandyRushEngine(
    private val audio: CandyAudio,
    private val listener: EngineEventListener
) {
    private val queue = ConcurrentLinkedQueue<() -> Unit>()

    var save = SaveData()
        private set

    var mode = GameMode.MENU
    var score = 0f
    var runGems = 0
    var speed = PhysicsConfig.BASE_SPEED
    private var activeForwardSpeed = PhysicsConfig.BASE_SPEED
    var boost = 0f
    var boostMeter = 0f
    var multiplier = 1
    var multiplierCandies = 0
    var comboStreak = 0
    var maxComboStreak = 0
    var obstaclesCleared = 0
    var candiesCrushed = 0
    var powerUpsCollected = 0
    private val powerUpTimers = EnumMap<PowerUpKind, Float>(PowerUpKind::class.java)
    private var candyRainTick = 0f
    private var powerUpSpawnSeq = 0
    private var streakDecayT = 0f
    private val maxStreakWindow = 4.5f
    private val maxBoostDuration = 4.5f
    private var comboCalloutText: String? = null
    private var comboCalloutTimer = 0f
    private var comboCalloutSeq = 0L
    var tier = 0
    /** True while playing a Rainbow Candy level: rainbow bounces, rainbow jellybeans, extra points. */
    var rainbowRun = false
    /** Set by Sugar Wings when the next level is unlocked: the flight ends by warping into it. */
    private var warpPending = false
    var gravMult = 1f
    var jumpMult = 1f

    fun isPowerUpActive(kind: PowerUpKind): Boolean = (powerUpTimers[kind] ?: 0f) > 0.05f
    /** Point multiplier from timed score power-ups: 2x Sugar Fever and 3x Sprinkle Fever stack. */
    private fun scoreMultiplierInt(): Int =
        (if (isPowerUpActive(PowerUpKind.DOUBLE_SCORE)) 2 else 1) *
            (if (isPowerUpActive(PowerUpKind.TRIPLE_SPRINKLE)) 3 else 1) *
            (if (isPowerUpActive(PowerUpKind.BERRY_BONUS)) 3 else 1)
    fun powerUpRatio(kind: PowerUpKind): Float = ((powerUpTimers[kind] ?: 0f) / kind.durationSec).coerceIn(0f, 1f)
    var t = 0f
    var runT = 0f
    var introT = 0f
    var crashT = 0f
    var lockTheme = false

    // Ball state
    var ballX = 0f
    var ballY = PhysicsConfig.BALL_R
    var ballZ = 0f
    /** Pet companion follow position (lags beside/behind the runner). */
    var petX = 2.2f
    var petY = 0.6f
    var petZ = 2.5f
    val activePet get() = GameCatalog.petById(save.pet)
    /** Spin-dash roll pose for the pet companion (visual only). */
    private val petSpin = PetSpinDashState()
    var petSpinPose: PetSpinPose = PetSpinPose.IDLE
        private set
    var ballVy = 0f
    var ballAir = false
    var ballSlam = false
    var ballSquash = 0f
    var ballDuck = 0f

    // Puffle roll controller visual state
    var heroScaleX = 1f
    var heroScaleY = 1f
    var heroScaleZ = 1f
    var heroRotX = 0f
    var heroRotY = 0f
    var heroRotZ = 0f
    var heroGroupRotY = 0f
    var heroGroupRotZ = 0f
    var heroRenderY = PhysicsConfig.BALL_R
    var heroBobY = 0f
    var puffleSpin = 0f
    var puffleCurl = 0f
    var curlRotZ = 0f
    var emoteT = 0f
    var emoteName = ""

    // Input & timers
    private var targetX = 0f
    // Active branch state is shared by player steering, collision coordinates and camera follow.
    private var activeBranchSegmentZ: Float? = null
    private var activeBranchRouteIndex = -1
    private var activeBranchLaneX = 0f
    private var activeBranchLevelIndex = -1
    private var activeBranchSegmentIndex = -1
    /** Phone tilt from the TiltController: -1 full left, 1 full right. */
    private var tiltX = 0f
    private var rearZ = 0f
    private var slamCooldown = 0f
    private var coyoteT = 0f
    private var jumpBufT = 0f
    private var hopCooldown = 0f
    private var sugarRailTimer = 0f
    private var duckTimer = 0f

    private var pointerDown = false
    private var dragging = false
    private var fingerOn = false
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var touchDownNs = 0L
    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var viewWidth = 1080f
    private var viewHeight = 1920f
    private var swipeThresholdPx = 90f
    private var tapSlopPx = 24f
    private var swipeUsed = false

    // Dust ring
    var dustLife = 0f
    var dustX = 0f
    var dustZ = 0f

    // Camera
    val camPos = floatArrayOf(0f, 16f, 26f)
    val camLook = floatArrayOf(0f, 1.2f, -8f)

    // Blended biome colors (0..1 RGB)
    val fogRgb = floatArrayOf(0.957f, 0.804f, 0.910f)
    val fogTargetRgb = floatArrayOf(0.957f, 0.804f, 0.910f)
    val waterRgb = floatArrayOf(0.961f, 0.722f, 0.855f)
    val waterTargetRgb = floatArrayOf(0.961f, 0.722f, 0.855f)
    val skyTintRgb = floatArrayOf(1f, 1f, 1f)
    val skyTintTargetRgb = floatArrayOf(1f, 1f, 1f)
    val hurdleRgb = floatArrayOf(1f, 0.494f, 0.702f)
    val hurdleTargetRgb = floatArrayOf(1f, 0.494f, 0.702f)
    private val worldSkyRgb = floatArrayOf(1f, 1f, 1f)

    var activeThemeIndex = 0
    var activeLevelIndex = 0
        private set
    private var lastBonusEnvironmentBand = -1

    /**
     * Day and night cycle clock in [0, 1): 0 is sunrise, 0.25 is noon, 0.5 is sunset and
     * 0.75 is midnight. It moves forward during a run, so the sky changes from day to
     * sunset, to night, to sunrise, like an endless candy road.
     */
    var dayCycle = 0.16f
        private set

    // World segments & trails
    val segments = List(PhysicsConfig.SEG_COUNT) { TrackSegment(0f) }
    val trailPool = Array(192) { TrailParticle() }
    private var trailTimer = 0f
    private var trailIndex = 0
    // Lateral movement since the previous simulation tick, used to angle ground trails.
    private var trailLateralDelta = 0f

    // Plinko state
    var plinkoPending = false
    var plinkoActive = false
    var plinkoPhase = PlinkoPhase.BOARD
    var plinkoDropT = 0f
    var plinkoSlotT = 0f
    var plinkoSlotsHit = booleanArrayOf(false, false, false, false)
    var plinkoResult = ""
    var plinkoBallX = 0f
    var plinkoBallY = 7.1f
    var plinkoBallZ = 0f
    var plinkoBallVisible = false
    var plinkoBallRotX = 0f
    var plinkoBallRotZ = 0f
    var plinkoVx = 0f
    var plinkoVy = 0f
    var plinkoSlamT = 0f
    val plinkoPegs = mutableListOf<PlinkoPeg>()
    val plinkoSlots = mutableListOf<PlinkoSlot>()

    private var overTitle = "Crash!"
    private var unlockedLevelName = ""
    private var hudEmitTimer = 0f
    private var toastSeq = 0L

    init {
        buildPlinkoBoard()
        applyTheme(0, silent = true)
        resetWorld()
    }

    fun post(action: () -> Unit) {
        queue.add(action)
    }

    fun syncSave(newSave: SaveData, resetTheme: Boolean = false) {
        post {
            save = newSave
            dayCycle = 0.16f
            val sky = GameCatalog.WORLD_SKY.find { it.id == save.sky } ?: GameCatalog.WORLD_SKY[0]
            hexToRgb(sky.tint, worldSkyRgb)
            if (resetTheme || mode == GameMode.MENU) {
                applyTheme(save.currentLevel().themeIndex, silent = true)
            } else {
                applyTheme(tier, silent = true)
            }
            emitHud(force = true)
        }
    }

    fun setViewport(w: Float, h: Float, density: Float) {
        viewWidth = max(1f, w)
        viewHeight = max(1f, h)
        swipeThresholdPx = 42f * max(1f, density)
        tapSlopPx = 18f * max(1f, density)
    }

    fun onTilt(value: Float) {
        tiltX = value.coerceIn(-1f, 1f)
    }

    fun onTouchDown(x: Float, y: Float) {
        post {
            pointerDown = true
            touchDownNs = System.nanoTime()
            lastPointerX = x
            lastPointerY = y
            fingerOn = true
            if (plinkoActive) {
                onPlinkoTap()
                return@post
            }
            if (mode == GameMode.MENU) {
                startGameInternal()
                dragging = true
                dragStartX = x
                dragStartY = y
                swipeUsed = false
                return@post
            }
            if (mode != GameMode.PLAYING) return@post
            dragging = true
            swipeUsed = false
            dragStartX = x
            dragStartY = y
            targetX = worldXUnderFinger(x)
        }
    }

    fun onTouchMove(x: Float, y: Float) {
        post {
            lastPointerX = x
            lastPointerY = y
            if (!dragging || mode != GameMode.PLAYING) return@post
            val dy = y - dragStartY
            if (!swipeUsed && dy < -swipeThresholdPx) {
                swipeUsed = true
                hop()
            }
            if (!swipeUsed && dy > swipeThresholdPx * 1.2f) {
                swipeUsed = true
                if (ballAir) slam()
                else {
                    duck()
                    slam()
                }
            }
            targetX = worldXUnderFinger(x)
            val pad = padUnderFinger(x, y)
            if (pad != null && !ballAir) {
                val dz = pad.second - ballZ
                if (dz > 0f && dz < 14f) {
                    targetX = pad.first.x.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
                    if (abs(ballX - pad.first.x) < 2.2f && dz < 9f) launch(BoosterKind.PAD)
                }
            }
        }
    }

    fun onTouchUp() {
        post {
            val quickTap = pointerDown && mode == GameMode.PLAYING && !swipeUsed &&
                (System.nanoTime() - touchDownNs) < 200_000_000L &&
                abs(lastPointerX - dragStartX) < tapSlopPx &&
                abs(lastPointerY - dragStartY) < tapSlopPx
            pointerDown = false
            dragging = false
            fingerOn = false
            if (quickTap) {
                hop()
            }
        }
    }

    fun startGame() = post { startGameInternal() }
    fun startPlinkoRun() = post {
        plinkoPending = true
        startGameInternal()
    }
    fun dropPlinko() = post { dropPlinkoBall() }

    fun togglePause() = post {
        if (plinkoActive) return@post
        if (mode == GameMode.PLAYING) {
            mode = GameMode.PAUSED
            dragging = false
            targetX = ballX.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
            emitHud(force = true)
        } else if (mode == GameMode.PAUSED) {
            mode = GameMode.PLAYING
            if (pointerDown) {
                dragging = true
                dragStartX = lastPointerX
            }
            emitHud(force = true)
        }
    }

    fun pauseIfPlaying() = post {
        if (mode == GameMode.PLAYING) {
            mode = GameMode.PAUSED
            dragging = false
            targetX = ballX.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
            emitHud(force = true)
        }
    }

    fun returnToMenu() = post {
        plinkoActive = false
        mode = GameMode.MENU
        dragging = false
        speed = PhysicsConfig.BASE_SPEED
        sugarRailTimer = 0f
        boost = 0f
        petSpin.reset(); petSpinPose = PetSpinPose.IDLE
        ballX = 0f; ballY = PhysicsConfig.BALL_R; ballZ = 0f
        ballVy = 0f; ballAir = false; ballSlam = false
        clearBranchRouteState()
        heroGroupRotY = 0f; heroGroupRotZ = 0f
        heroRotX = 0f; heroRotY = 0f; heroRotZ = 0f
        applyTheme(save.currentLevel().themeIndex, silent = true)
        resetWorld()
        emitHud(force = true)
    }

    private fun startGameInternal() {
        plinkoActive = false
        plinkoPhase = PlinkoPhase.BOARD
        plinkoSlotsHit.fill(false)
        plinkoResult = ""
        plinkoBallVisible = false

        val lv = save.currentLevel()
        mode = GameMode.INTRO
        introT = 0f
        score = 0f
        runGems = 0
        val startSpeed = (PhysicsConfig.BASE_SPEED + (lv.index * 0.45f).coerceAtMost(8f)) *
            if (save.rushMode) RushFeatures.SPEED_RUSH_MULTIPLIER else 1f
        speed = startSpeed
        activeForwardSpeed = startSpeed
        sugarRailTimer = 0f
        boost = 0f
        petSpin.reset(); petSpinPose = PetSpinPose.IDLE
        boostMeter = 0f
        multiplier = 1
        multiplierCandies = 0
        comboStreak = 0
        maxComboStreak = 0
        obstaclesCleared = 0
        candiesCrushed = 0
        powerUpsCollected = 0
        powerUpTimers.clear()
        candyRainTick = 0f
        powerUpSpawnSeq = 0
        streakDecayT = 0f
        comboCalloutText = null
        comboCalloutTimer = 0f
        tier = lv.themeIndex
        lastBonusEnvironmentBand = -1
        rainbowRun = lv.isRainbow
        warpPending = false
        crashT = 0f
        runT = 0f
        lockTheme = true
        unlockedLevelName = ""

        applyTheme(lv.themeIndex, silent = true)

        ballX = 0f; ballY = PhysicsConfig.BALL_R; ballZ = 0f
        ballVy = 0f; ballAir = false; ballSlam = false; ballSquash = 0f; ballDuck = 0f
        slamCooldown = 0f; hopCooldown = 0f; duckTimer = 0f; coyoteT = 0f; jumpBufT = 0f
        targetX = 0f
        clearBranchRouteState()
        heroGroupRotY = 0f; heroGroupRotZ = 0f
        heroRotX = 0f; heroRotY = 0f; heroRotZ = 0f
        puffleSpin = 0f; puffleCurl = 0f; emoteT = 0f
        heroRenderY = PhysicsConfig.BALL_R
        dayCycle = 0.16f

        resetWorld()
        emitHud(force = true)
    }

    private fun beginRun() {
        mode = GameMode.PLAYING
        speed = 0f
        heroGroupRotY = PI.toFloat()
        heroRenderY = PhysicsConfig.BALL_R
    }

    fun step(dtRaw: Float) {
        while (true) {
            val cmd = queue.poll() ?: break
            cmd()
        }
        val dt = min(dtRaw, 0.05f)
        t += dt
        if (mode == GameMode.PLAYING || mode == GameMode.INTRO || mode == GameMode.MENU) {
            dayCycle = (dayCycle + dt * DAY_CYCLE_SPEED) % 1f
        }

        val blend = 1f - exp(-1.6f * dt)
        lerpRgb(fogRgb, fogTargetRgb, blend)
        lerpRgb(waterRgb, waterTargetRgb, blend)
        lerpRgb(hurdleRgb, hurdleTargetRgb, blend)
        lerpRgb(skyTintRgb, skyTintTargetRgb, blend)

        when (mode) {
            GameMode.INTRO -> introStep(dt)
            GameMode.PLAYING -> playStep(dt)
            GameMode.FALLING -> fallStep(dt)
            GameMode.MENU -> menuStep(dt)
            GameMode.PLINKO -> stepPlinko(dt)
            GameMode.OVER, GameMode.PAUSED -> {}
        }

        spinGems(dt)
        spinObstacles(dt)
        updateTrail(dt)
        updateDust(dt)
        updateCamera(dt)

        hudEmitTimer += dt
        if (hudEmitTimer >= 0.06f) {
            hudEmitTimer = 0f
            emitHud(force = false)
        }
    }

    private fun introStep(dt: Float) {
        introT += dt
        val turn = ((introT - PhysicsConfig.INTRO_LOOK) / PhysicsConfig.INTRO_TURN).coerceIn(0f, 1f)
        val e = turn * turn * (3f - 2f * turn)
        heroGroupRotY = PI.toFloat() * e
        val bob = sin(introT * 6f) * 0.05f * (1f - e)
        val hopArc = sin((introT / PhysicsConfig.INTRO_TOTAL).coerceIn(0f, 1f) * PI.toFloat()) * 0.18f
        heroRenderY = PhysicsConfig.BALL_R + bob + hopArc
        heroGroupRotZ = sin(introT * 3f) * 0.06f * (1f - e)
        if (fingerOn && mode == GameMode.INTRO) {
            targetX = worldXUnderFinger(lastPointerX)
        }
        if (introT > PhysicsConfig.INTRO_TOTAL) {
            if (plinkoPending) {
                plinkoPending = false
                beginRun()
                mode = GameMode.PLINKO
                showPlinko()
                return
            }
            beginRun()
        }
    }

    private fun playStep(dt: Float) {
        val currentTier = (score / PhysicsConfig.TIER_DIST).toInt()
        val levelBonus = (save.currentLevel().index * 0.45f).coerceAtMost(8f)
        val tierBonus = (currentTier * 1.15f).coerceAtMost(8f)
        val comboBonus = (multiplier - 1) * 0.65f
        runT += dt
        // Speed Rush rotates frosty -> volcanic -> jungle -> crystal ... biomes
        // every band; bonus levels shift through their mixed-biome palette.
        if (save.rushMode) {
            val band = (-ballZ / RushFeatures.BIOME_BAND_METERS).toInt().coerceAtLeast(0)
            if (band != lastBonusEnvironmentBand) {
                val keepGravity = gravMult; val keepJump = jumpMult
                applyTheme(RushFeatures.rushBiomeThemeIndex(-ballZ), silent = band == 0,
                    toast = "Speed Rush: ${RushFeatures.rushBiomeForDistance(-ballZ).label} biome!")
                gravMult = keepGravity; jumpMult = keepJump
                lastBonusEnvironmentBand = band
            }
        } else if (GameCatalog.isBonusLevel(save.currentLevel().index)) {
            val environmentBand = (-ballZ / 260f).toInt().coerceAtLeast(0)
            if (environmentBand != lastBonusEnvironmentBand) {
                val palette = intArrayOf(
                    save.currentLevel().themeIndex,
                    GameCatalog.LAVA_CAVERNS_THEME_INDEX,
                    GameCatalog.GUMMY_JUNGLE_THEME_INDEX,
                    GameCatalog.CRYSTAL_CAVE_THEME_INDEX
                )
                val dayOffset = Math.floorMod(GameCatalog.dailyChallengeSeed(), palette.size)
                val selectedTheme = palette[Math.floorMod(environmentBand + dayOffset, palette.size)]
                val keepGravity = gravMult
                val keepJump = jumpMult
                applyTheme(selectedTheme, silent = true)
                gravMult = keepGravity
                jumpMult = keepJump
                lastBonusEnvironmentBand = environmentBand
            }
        }
        sugarRailTimer = max(0f, sugarRailTimer - dt)
        val goalSpeed = min(
            PhysicsConfig.MAX_SPEED + levelBonus * 0.5f,
            PhysicsConfig.BASE_SPEED + levelBonus + tierBonus + comboBonus + runT * PhysicsConfig.SPEED_INCREASE_RATE
        ) * (if (sugarRailTimer > 0f) 1.28f else 1f) *
            if (save.rushMode) RushFeatures.SPEED_RUSH_MULTIPLIER else 1f
        val rate = if (goalSpeed > speed) PhysicsConfig.ACCELERATION else PhysicsConfig.DECELERATION
        speed = if (goalSpeed > speed) min(goalSpeed, speed + rate * dt) else max(goalSpeed, speed - rate * dt)

        val wasBoostActive = boost > 0f
        boost = max(0f, boost - dt)
        if (wasBoostActive && boost <= 0f) {
            boostMeter = 0f
        }

        // Tick all active Candy Power-Ups
        val pIter = powerUpTimers.entries.iterator()
        while (pIter.hasNext()) {
            val entry = pIter.next()
            val rem = entry.value - dt
            if (rem <= 0f) {
                pIter.remove()
            } else {
                entry.setValue(rem)
            }
        }

        if (comboCalloutTimer > 0f) {
            comboCalloutTimer = max(0f, comboCalloutTimer - dt)
            if (comboCalloutTimer <= 0f) comboCalloutText = null
        }

        if (streakDecayT > 0f && !isPowerUpActive(PowerUpKind.CANE_COMBO_LOCK)) {
            val decayRate = if (isPowerUpActive(PowerUpKind.PEPPERMINT_FREEZE)) 0.55f else 1f
            streakDecayT -= dt * decayRate
            if (streakDecayT <= 0f) {
                streakDecayT = 0f
                comboStreak = 0
                multiplier = 1
                multiplierCandies = 0
            }
        }

        val onDeck = abs(ballX) > PhysicsConfig.DECK_EDGE
        val chillScale = when {
            isPowerUpActive(PowerUpKind.PEPPERMINT_FREEZE) -> 0.68f
            isPowerUpActive(PowerUpKind.CARAMEL_TIME) -> 0.78f
            else -> 1f
        }
        val rushActive = boost > 0f || isPowerUpActive(PowerUpKind.SUGAR_RUSH)
        val turboK = when {
            isPowerUpActive(PowerUpKind.TURBO_TAFFY) -> 1.6f
            isPowerUpActive(PowerUpKind.CANDY_COMET) -> 1.45f
            isPowerUpActive(PowerUpKind.SUGAR_WINGS) -> 1.3f
            else -> 1f
        }
        val spd = speed * (if (rushActive) 1.32f else 1f) * (if (onDeck) PhysicsConfig.DECK_SLOW else 1f) * chillScale * turboK
        if (warpPending && !isPowerUpActive(PowerUpKind.SUGAR_WINGS)) {
            // Flight is over: land in the next level
            warpPending = false
            warpToNextLevel()
        }
        activeForwardSpeed = spd
        val scoreDouble = scoreMultiplierInt().toFloat()
        score += spd * dt * (1f + (multiplier - 1) * 0.25f) * scoreDouble *
            if (save.rushMode) RushFeatures.SPEED_RUSH_SCORE_MULTIPLIER else 1f
        ballZ -= spd * dt

        if (isPowerUpActive(PowerUpKind.CANDY_RAIN)) {
            candyRainTick -= dt
            if (candyRainTick <= 0f) {
                candyRainTick = 0.42f
                spawnCandyRainWave(count = 3, spreadAhead = 22f)
            }
        }
        if (isPowerUpActive(PowerUpKind.MAGNET)) {
            attractNearbyPickups(dt)
        } else if (GameCatalog.isCrystalCharacter(save.skin)) {
            // Crystal-gummy trait: nearby candy crystals drift toward you.
            attractNearbyPickups(dt, crystalsOnly = true, range = 9f)
        }

        // Unlock custom characters with a SCORE milestone as the player passes them
        val curScore = score.toInt()
        if (save.customCharacters.any { !it.unlocked && it.unlockType == UnlockRuleType.SCORE && curScore >= it.unlockTarget }) {
            val newlyUnlocked = mutableListOf<String>()
            val updatedChars = save.customCharacters.map { ch ->
                if (!ch.unlocked && ch.unlockType == UnlockRuleType.SCORE && curScore >= ch.unlockTarget) {
                    newlyUnlocked.add(ch.name)
                    ch.copy(unlocked = true)
                } else {
                    ch
                }
            }
            if (newlyUnlocked.isNotEmpty()) {
                save = save.copy(customCharacters = updatedChars)
                listener.onSaveMutated(save)
                audio.sfxPlinkoWin()
                listener.onVibrate(35L)
                listener.onToast("Unlocked ${newlyUnlocked.joinToString(", ")}!")
            }
        }

        if (!lockTheme && currentTier != tier) {
            tier = currentTier
            applyTheme(currentTier, silent = false)
        }

        // Read tilt before integrating movement so steering responds on this simulation tick.
        if (!fingerOn && mode == GameMode.PLAYING) {
            val tilt = if (abs(tiltX) < 0.035f) 0f else tiltX
            targetX = (tilt * PhysicsConfig.STEER_LIMIT).coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
        }

        // When the runner is already heading toward a nearby ramp or pad, gently guide
        // them onto its centre. This is assistive, not an automatic lane change.
        if (!ballAir && mode == GameMode.PLAYING) {
            for (seg in segments) {
                for (booster in seg.boosters) {
                    if (booster.kind == BoosterKind.BOUNCY) continue
                    val ahead = seg.z + booster.z - ballZ
                    val lateralGap = abs(booster.x - ballX)
                    if (ahead in 1f..10f && lateralGap < 4.2f &&
                        abs(targetX - booster.x) < 3.8f) {
                        targetX = damp(targetX, booster.x, 3.2f, dt)
                    }
                }
            }
        }

        val prevX = ballX
        val airK = min(PhysicsConfig.AIR_TURN_SPEED, PhysicsConfig.TURN_SPEED * PhysicsConfig.AIR_CONTROL_PERCENT)
        val weather = GameCatalog.weatherForLevel(activeLevelIndex)
        val steerWeather = if (weather == CandyWeather.SNOW || weather == CandyWeather.RAIN) 0.86f else 1f
        val gust = if (weather == CandyWeather.WIND || weather == CandyWeather.THUNDER) {
            sin(runT * 1.7f + activeLevelIndex * 0.73f) * if (weather == CandyWeather.THUNDER) 1.35f else 0.85f
        } else if (weather == CandyWeather.SANDSTORM) {
            sin(runT * 2.4f + activeLevelIndex) * 0.55f
        } else 0f
        val steerK = (if (ballAir) airK else PhysicsConfig.TURN_SPEED) * 0.108f * steerWeather
        val branchTargetX = branchPathSteeringTarget(targetX)
        val steeringTargetX = (branchTargetX ?: targetX) + gust
        ballX = damp(
            ballX,
            steeringTargetX.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT),
            if (branchTargetX != null) max(steerK, 4.8f) else steerK,
            dt
        )
        trailLateralDelta = ballX - prevX
        // Pet companion follows with lag, bobbing beside the runner.
        val pet = activePet
        petX = damp(petX, ballX + pet.followSide * 2.2f, 3.2f, dt)
        petZ = damp(petZ, ballZ + 2.5f, 3.2f, dt)
        petY = PhysicsConfig.groundY(petX) + pet.scale * petSpinPose.scaleY +
            abs(sin(runT * pet.bobSpeed)) * 0.45f * (1f - petSpinPose.curl * 0.9f)
        if (!ballAir) ballY = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R

        slamCooldown = max(0f, slamCooldown - dt)
        hopCooldown = max(0f, hopCooldown - dt)
        duckTimer = max(0f, duckTimer - dt)
        coyoteT = max(0f, coyoteT - dt)
        if (jumpBufT > 0f) jumpBufT = max(0f, jumpBufT - dt)

        checkBoosters()
        // A held touch can deliberately line up with a boost pad; normal steering
        // remains fully available when the player is not aiming at one.
        if (fingerOn && !ballAir && mode == GameMode.PLAYING) {
            val pad = padUnderFinger(lastPointerX, lastPointerY)
            if (pad != null) {
                val dz = pad.second - ballZ
                if (dz > -2f && dz < 12f) {
                    targetX = pad.first.x.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
                    if (abs(ballX - pad.first.x) < 2.6f && dz < 9f) launch(BoosterKind.PAD)
                }
            }
        }

        updateVertical(dt)
        animateBall(dt, ballX - prevX)

        trailTimer -= dt
        if (trailTimer <= 0f) {
            val def = currentTrail()
            val interval = def.rate * (PhysicsConfig.BASE_SPEED / max(speed, 1f))
            trailTimer = min(interval, trailTimer + interval)
            val burst = if (duckTimer > 0f || boost > 0f || ballSlam) 2 else 1
            repeat(burst) { spawnTrailDot() }
        }

        recycle()
        checkHits()
    }

    private fun fallStep(dt: Float) {
        ballVy -= 26f * dt
        ballY += ballVy * dt
        val floor = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R
        if (ballY <= floor) {
            ballY = floor
            ballVy = if (ballVy < -1.8f) -ballVy * PhysicsConfig.BOUNCE_MULTIPLIER else 0f
        }
        ballX = damp(ballX, targetX, 6f, dt)
        ballSquash = max(ballSquash, 0f)
        heroRenderY = ballY
        heroRotX = damp(heroRotX, 0f, 6f, dt)
        heroRotY = damp(heroRotY, 0f, 6f, dt)
        crashT += dt
        if (crashT > 0.8f) endRun()
    }

    private fun menuStep(dt: Float) {
        ballX = 0f; ballZ = 0f
        heroRenderY = PhysicsConfig.BALL_R + sin(t * 2f) * 0.04f
        heroGroupRotY = sin(t * 0.7f) * 0.18f
        heroGroupRotZ = 0f
        heroRotX = damp(heroRotX, 0f, 6f, dt)
        heroRotY = damp(heroRotY, 0f, 6f, dt)
        heroScaleX = 1f; heroScaleY = 1f; heroScaleZ = 1f
        heroBobY = 0f

        trailTimer -= dt
        if (trailTimer <= 0f) {
            val def = currentTrail()
            val interval = def.rate * (PhysicsConfig.BASE_SPEED / max(speed, 1f))
            trailTimer = min(interval, trailTimer + interval)
            val burst = if (boost > 0f) 2 else 1
            repeat(burst) { spawnTrailDot() }
        }
    }

    private fun animateBall(dt: Float, dx: Float) {
        ballSquash = max(0f, ballSquash - dt)
        ballDuck = damp(ballDuck, if (duckTimer > 0f) 1f else 0f, 16f, dt)

        val pop = if (ballSquash > 0f) sin((ballSquash / 0.2f) * PI.toFloat()) * 0.22f else 0f
        // Stretch follows vertical speed for clearer take-off and landing motion.
        val stretch = if (ballAir) (0.05f + abs(ballVy) * 0.006f).coerceIn(0.05f, 0.16f) else 0f
        val low = 1f - 0.45f * ballDuck
        heroScaleX = 1f + pop * 0.6f + ballDuck * 0.18f
        heroScaleY = (1f - pop + stretch) * low
        heroScaleZ = 1f + pop * 0.6f + ballDuck * 0.18f

        puffleCurl = max(0f, puffleCurl - dt * 1.8f)
        val spinSpeed = if (mode == GameMode.PLAYING) activeForwardSpeed else speed
        if (spinSpeed > 0.1f) {
            val mul = PhysicsConfig.ANGULAR_SPEED_MULT * PhysicsConfig.VISUAL_SPIN_MULT
            puffleSpin -= (spinSpeed * dt * mul) / PhysicsConfig.BALL_R
        }
        heroRotX = puffleSpin
        // Pet curls up and spin-dashes alongside: roll rate follows the
        // runner's speed, faster while boosting or sliding/dashing.
        petSpinPose = petSpin.update(
            dt = dt,
            speed = activeForwardSpeed,
            baseSpeed = PhysicsConfig.BASE_SPEED,
            radius = activePet.scale,
            boosting = boost > 0f || isPowerUpActive(PowerUpKind.SUGAR_RUSH),
            sliding = duckTimer > 0f || ballSlam
        )
        heroRotZ = -dx / PhysicsConfig.BALL_R
        val steeringPose = heroSteeringPose(dx, dt)
        heroRotY = damp(heroRotY, steeringPose.bodyYaw, 7f, dt)
        heroBobY = abs(sin(t * 10f)) * 0.035f

        heroGroupRotZ = damp(heroGroupRotZ, steeringPose.groupLean, 8f, dt)

        emoteT = max(0f, emoteT - dt)
        heroRenderY = if (emoteT > 0f && emoteName == "celebrate") {
            ballY + abs(sin(emoteT * 8f)) * 0.6f
        } else {
            ballY
        }
        curlRotZ += dt * 6f
    }

    private fun hop() {
        if (mode != GameMode.PLAYING) return
        queuedJumpBuffer(
            isPlaying = mode == GameMode.PLAYING,
            isAirborne = ballAir,
            currentBuffer = jumpBufT,
            bufferDuration = PhysicsConfig.JUMP_BUFFER
        )?.let { buffered ->
            jumpBufT = buffered
            return
        }
        if (hopCooldown > 0f) return
        hopCooldown = 0.22f
        val effJump = jumpMult * (if (isPowerUpActive(PowerUpKind.SUPER_JUMP)) 1.38f else 1f)
        ballAir = true
        ballSlam = false
        ballVy = PhysicsConfig.HOP_VY * effJump
        ballSquash = 0f
        dustBurst()
        audio.sfxHop()
        listener.onVibrate(15L)
    }

    private fun duck() {
        if (mode != GameMode.PLAYING) return
        duckTimer = PhysicsConfig.DUCK_TIME
        ballSquash = 0.18f
        puffleCurl = (puffleCurl + 0.4f * 0.8f).coerceIn(0f, 1f)
        audio.sfxDuck()
    }

    private fun launch(kind: BoosterKind) {
        val effJump = jumpMult * (if (isPowerUpActive(PowerUpKind.SUPER_JUMP)) 1.38f else 1f)
        ballAir = true
        ballSlam = false
        ballVy = when (kind) {
            BoosterKind.PAD -> PhysicsConfig.PAD_VY * effJump
            BoosterKind.SPRING_COIL -> PhysicsConfig.PAD_VY * 1.62f * effJump
            else -> PhysicsConfig.RAMP_VY * effJump
        }
        ballSquash = 0f
        if (kind == BoosterKind.PAD) {
            activateCandyCrushBoost(full = true)
            registerComboAction(
                streakGain = 2,
                basePoints = 50,
                boostGain = 0f,
                calloutLabel = "BOOST PAD! +${50 * multiplier}",
                spawnBurst = true
            )
        } else if (kind == BoosterKind.SPRING_COIL) {
            registerComboAction(2, 70, 0.12f, "SPRING COIL! MEGA BOUNCE!", true)
            spawnComboBurst(8)
        } else {
            registerComboAction(
                streakGain = 1,
                basePoints = 25,
                boostGain = 0.08f,
                calloutLabel = "RAMP LAUNCH! +${25 * multiplier}",
                spawnBurst = true
            )
        }
        audio.sfxLaunch(kind == BoosterKind.PAD)
    }

    private fun smashNearby() {
        for (seg in segments) {
            if (abs(seg.z - ballZ) > 9f) continue
            val iter = seg.obstacles.iterator()
            while (iter.hasNext()) {
                val o = iter.next()
                val dx = o.x - ballX
                val dz = seg.z + o.z - ballZ
                if (dx * dx + dz * dz <= 4.5f * 4.5f) {
                    iter.remove()
                    candiesCrushed += 1
                    registerComboAction(
                        streakGain = 2,
                        basePoints = 50,
                        boostGain = 0.10f,
                        calloutLabel = "SLAM CRUSH! +${50 * multiplier}",
                        spawnBurst = true
                    )
                }
            }
        }
    }

    private fun slam() {
        if (mode != GameMode.PLAYING || ballSlam || slamCooldown > 0f) return
        slamCooldown = 0.8f
        if (ballAir) {
            ballSlam = true
            ballVy = min(ballVy, -PhysicsConfig.SLAM_VY)
            puffleCurl = (puffleCurl + 0.4f).coerceIn(0f, 1f)
            return
        }
        ballSquash = 0.2f
        puffleCurl = (puffleCurl + 0.4f).coerceIn(0f, 1f)
        smashNearby()
        dustBurst()
        audio.sfxSmash()
        listener.onVibrate(30L)
    }

    private fun clearBranchRouteState() {
        activeBranchSegmentZ = null
        activeBranchRouteIndex = -1
        activeBranchLaneX = 0f
        activeBranchLevelIndex = -1
        activeBranchSegmentIndex = -1
    }

    /**
     * Convert ordinary steering into a route-local target while the runner is on a branch.
     * The returned X is world-space, so the existing obstacle/pickup hit tests, renderer and
     * camera all consume the same curved-path coordinate without separate correction offsets.
     */
    private fun branchPathSteeringTarget(rawTargetX: Float): Float? {
        val levelIndex = save.currentLevel().index
        val laneCenters = PhysicsConfig.RUNNER_LANE_CENTERS
        var branchSegment: TrackSegment? = null
        var branchSegmentIndex = -1
        var branchPlan: BranchRoutePlan? = null
        for (seg in segments) {
            val segmentIndex = ((-seg.z) / PhysicsConfig.SEG_LEN).roundToInt()
            val plan = createBranchRoutePlan(levelIndex, segmentIndex, laneCenters.size) ?: continue
            val progress = (seg.z + 9f - ballZ) / 18f
            if (progress in 0f..1f) {
                branchSegment = seg
                branchSegmentIndex = segmentIndex
                branchPlan = plan
                break
            }
        }

        if (branchSegment == null || branchPlan == null) {
            if (activeBranchSegmentZ != null) {
                // Rebase normal steering at the branch exit to avoid a lateral snap.
                targetX = if (fingerOn) ballX else (ballX + tiltX * PhysicsConfig.STEER_LIMIT)
                    .coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
                clearBranchRouteState()
            }
            return null
        }

        val segment = branchSegment ?: return null
        val segmentIndex = branchSegmentIndex
        val plan = branchPlan ?: return null
        if (activeBranchSegmentZ != segment.z || activeBranchLevelIndex != levelIndex ||
            activeBranchSegmentIndex != segmentIndex) {
            activeBranchSegmentZ = segment.z
            activeBranchLevelIndex = levelIndex
            activeBranchSegmentIndex = segmentIndex
            activeBranchRouteIndex = chooseBranchRouteIndex(rawTargetX, plan, laneCenters)
            activeBranchLaneX = laneCenters[plan.openLaneIndices[activeBranchRouteIndex]]
        }

        val progress = ((segment.z + 9f - ballZ) / 18f).coerceIn(0f, 1f)
        // Touch steering is relative to the camera/player center; tilt is already a local offset.
        val steeringOffset = if (fingerOn) rawTargetX - ballX * 0.85f else rawTargetX
        return branchRoutePlayerX(
            activeBranchLaneX,
            steeringOffset,
            progress,
            levelIndex,
            segmentIndex,
            activeBranchRouteIndex
        )
    }

    private fun updateVertical(dt: Float) {
        if (isPowerUpActive(PowerUpKind.SUGAR_WINGS)) {
            // Sugar Wings: glide high above the track, smoothly rising and steering
            ballAir = true
            ballSlam = false
            ballVy = 0f
            ballY += (6.0f - ballY) * min(1f, dt * 5f)
            return
        }
        if (!ballAir) return
        val gliding = isPowerUpActive(PowerUpKind.CARAMEL_GLIDE) || isPowerUpActive(PowerUpKind.MARSHMALLOW_FLOAT)
        val effGrav = gravMult *
            (if (isPowerUpActive(PowerUpKind.SUPER_JUMP)) 0.78f else 1f) *
            (if (gliding) 0.42f else 1f)
        val fallCap = if (gliding) -8f else PhysicsConfig.MAX_FALL_SPEED
        ballVy = max(fallCap, ballVy - PhysicsConfig.GRAVITY * effGrav * dt)
        ballY += ballVy * dt
        val floor = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R
        if (ballY > floor) return

        val impact = -ballVy
        ballY = floor
        ballVy = 0f
        ballAir = false
        coyoteT = PhysicsConfig.COYOTE_TIME
        ballSquash = 0.2f
        if (jumpBufT > 0f) {
            jumpBufT = 0f
            hop()
        }
        val slammed = ballSlam
        ballSlam = false
        if (slammed) {
            smashNearby()
            dustBurst()
            puffleCurl = (puffleCurl + 0.4f).coerceIn(0f, 1f)
            audio.sfxSmash()
            listener.onVibrate(40L)
        } else if (impact > 4f) {
            audio.sfxLand(impact)
            if (rainbowRun && impact > 8f) spawnComboBurst(6)
        }
    }

    private fun checkBoosters() {
        if (ballAir || mode != GameMode.PLAYING) return
        for (seg in segments) {
            if (abs(seg.z - ballZ) > 20f) continue
            for (b in seg.boosters) {
                if (b.kind == BoosterKind.BOUNCY) continue
                if (hits(b.x, seg.z + b.z, 1.5f)) {
                    when (b.kind) {
                        BoosterKind.SUGAR_RAIL -> {
                            sugarRailTimer = 3.8f
                            registerComboAction(2, 90, 0.14f, "SUGAR RAIL! SPEED UP!", true)
                            spawnComboBurst(10)
                            audio.sfxBoostFull()
                        }
                        else -> launch(b.kind)
                    }
                    return
                }
            }
        }
    }

    private fun checkHits() {
        val crushActive = boost > 0.05f || ballSlam || isPowerUpActive(PowerUpKind.STAR_STOMP) || isPowerUpActive(PowerUpKind.SUGAR_RUSH) ||
            isPowerUpActive(PowerUpKind.JAWBREAKER) || isPowerUpActive(PowerUpKind.CANDY_COMET) ||
            isPowerUpActive(PowerUpKind.SUGAR_WINGS)
        val effJump = jumpMult * (if (isPowerUpActive(PowerUpKind.SUPER_JUMP)) 1.38f else 1f)
        val scoreDouble = scoreMultiplierInt()
        for (seg in segments) {
            if (abs(seg.z - ballZ) > 34f) continue
            for (b in seg.boosters) {
                val dz = seg.z + b.z - ballZ
                val dx = b.x - ballX
                when (b.kind) {
                    BoosterKind.BOUNCY -> {
                        if (ballY > 2.4f || !rampContactReady(dx, dz, ballY)) continue
                        ballAir = true
                        ballSlam = false
                        // Rainbow Candy levels bounce higher and pay more.
                        val rainbowK = if (rainbowRun) 1.3f else 1f
                        ballVy = PhysicsConfig.PAD_VY * effJump * 1.35f * rainbowK
                        ballSquash = 0f
                        dustBurst()
                        registerComboAction(
                            streakGain = 1,
                            basePoints = if (rainbowRun) 40 else 25,
                            boostGain = 0.08f,
                            calloutLabel = if (rainbowRun) "RAINBOW BOUNCE!" else "CUPCAKE BOUNCE!",
                            spawnBurst = true
                        )
                        audio.sfxLaunch(true)
                    }
                    BoosterKind.RAMP -> {
                        if (ballAir || !rampContactReady(dx, dz, ballY)) continue
                        ballAir = true
                        ballSlam = false
                        ballVy = rampLaunchVelocity(effJump, rainbowRun)
                        ballSquash = 0f
                        dustBurst()
                        registerComboAction(
                            streakGain = 1,
                            basePoints = if (rainbowRun) 45 else 30,
                            boostGain = 0.10f,
                            calloutLabel = if (rainbowRun) "RAINBOW RAMP!" else "RAMP LAUNCH!",
                            spawnBurst = true
                        )
                        audio.sfxLaunch(true)
                    }
                    else -> Unit
                }
            }
            val obsIter = seg.obstacles.iterator()
            while (obsIter.hasNext()) {
                val o = obsIter.next()
                val oz = seg.z + o.z
                val isSlideGate = o.kind == ObstacleKind.BAR || o.kind == ObstacleKind.NEON_GATE
                // The delivery van is too tall to jump and the neon gate hangs from its posts,
                // so a jump never clears them: steer around the van and slide under the gate.
                val cannotJump = o.kind == ObstacleKind.DELIVERY_VAN || o.kind == ObstacleKind.NEON_GATE
                val verticalOverlap = !(isSlideGate && duckTimer > 0f) && (cannotJump || ballY - PhysicsConfig.BALL_R <= o.top)
                if (verticalOverlap && hits(o.x, oz, PhysicsConfig.obstacleCollisionRadius(o.hitRadius))) {
                    if (crushActive) {
                        obsIter.remove()
                        candiesCrushed += 1
                        if (o.kind in CRUSH_POWER_CANDIES && Random.nextFloat() < 0.5f) {
                            activatePowerUp(PowerUpKind.values().random())
                        }
                        registerComboAction(
                            streakGain = 3,
                            basePoints = 60,
                            boostGain = 0f,
                            calloutLabel = "CRUSHED! +${60 * multiplier * scoreDouble}",
                            spawnBurst = true
                        )
                        audio.sfxCrush(multiplier)
                        listener.onVibrate(28L)
                        dustBurst()
                        continue
                    } else if (isPowerUpActive(PowerUpKind.SHIELD)) {
                        powerUpTimers.remove(PowerUpKind.SHIELD)
                        obsIter.remove()
                        candiesCrushed += 1
                        if (o.kind in CRUSH_POWER_CANDIES && Random.nextFloat() < 0.5f) {
                            activatePowerUp(PowerUpKind.values().random())
                        }
                        ballAir = true
                        ballSlam = false
                        ballVy = 9.5f
                        registerComboAction(
                            streakGain = 3,
                            basePoints = 80,
                            boostGain = 0.10f,
                            calloutLabel = "SHIELD POP! +${80 * multiplier * scoreDouble}",
                            spawnBurst = true
                        )
                        audio.sfxShieldPop()
                        listener.onVibrate(45L)
                        dustBurst()
                        continue
                    } else {
                        crash()
                        return
                    }
                }

                // Reward consecutive successful obstacle jumps & slide clears!
                if (!o.cleared && oz >= ballZ - 0.6f && oz <= ballZ + o.hitRadius + 2.4f) {
                    val overObstacleX = abs(o.x - ballX) <= o.hitRadius + PhysicsConfig.BALL_R * 2.4f
                    val jumpedOver = ballAir && ballY > o.top * 0.6f && overObstacleX
                    val slidUnderBar = (o.kind == ObstacleKind.BAR || o.kind == ObstacleKind.NEON_GATE) && duckTimer > 0f && abs(o.x - ballX) <= o.hitRadius + PhysicsConfig.BALL_R * 1.5f
                    if (jumpedOver || slidUnderBar) {
                        o.cleared = true
                        obstaclesCleared += 1
                        val tag = if (slidUnderBar) "SLIDE CLEAR!" else "JUMP CLEAR!"
                        registerComboAction(
                            streakGain = 2,
                            basePoints = 35,
                            boostGain = 0.12f,
                            calloutLabel = "$tag +${35 * multiplier * scoreDouble}",
                            spawnBurst = true
                        )
                        audio.sfxComboClear(multiplier)
                    }
                }
            }
            for (p in seg.pickups) {
                if (!p.visible) continue
                if (p.kind == PickupKind.BOOSTER) {
                    if (abs(p.y - ballY) > 1.9f) continue
                    if (hits(p.x, seg.z + p.z, PhysicsConfig.PICK_R * 1.25f)) {
                        p.visible = false
                        boostMeter += 0.4f
                        if (boost <= 0f && boostMeter >= 1f) {
                            activateCandyCrushBoost(full = true)
                            showComboCallout("SUGAR BOOSTER!")
                        }
                    }
                    continue
                }
                if (p.kind == PickupKind.POWERUP && p.powerUpKind != null) {
                    if (abs(p.y - ballY) > 1.9f) continue
                    if (hits(p.x, seg.z + p.z, PhysicsConfig.PICK_R * 1.25f)) {
                        p.visible = false
                        activatePowerUp(p.powerUpKind)
                    }
                    continue
                }
                if (p.kind == PickupKind.CRYSTAL) {
                    val vertTolC = if (p.magnetized) 2.0f else 1.5f
                    if (abs(p.y - ballY) > vertTolC) continue
                    val pickTolC = if (p.magnetized) PhysicsConfig.PICK_R * 1.25f else PhysicsConfig.PICK_R
                    if (hits(p.x, seg.z + p.z, pickTolC)) {
                        p.visible = false
                        val result = save.collectCandyCrystal(p.crystalId)
                        if (result != null) {
                            save = result.save
                            runGems += result.gemsAwarded
                            val rarity = result.crystal.rarity
                            registerComboAction(
                                streakGain = when (rarity) {
                                    com.example.data.CrystalRarity.LEGENDARY -> 4
                                    com.example.data.CrystalRarity.EPIC -> 3
                                    else -> 2
                                },
                                basePoints = result.crystal.scoreReward,
                                boostGain = 0.16f,
                                calloutLabel = if (result.firstOfType) {
                                    "NEW ${result.crystal.name.uppercase()} +${result.gemsAwarded}!"
                                } else {
                                    "${result.crystal.name.uppercase()} +${result.gemsAwarded}!"
                                },
                                spawnBurst = true
                            )
                            audio.sfxGem()
                            listener.onSaveMutated(save)
                        }
                    }
                    continue
                }
                val vertTol = if (p.magnetized) 2.0f else 1.5f
                val pickTol = if (p.magnetized) PhysicsConfig.PICK_R * 1.25f else PhysicsConfig.PICK_R
                if (abs(p.y - ballY) > vertTol) continue
                if (hits(p.x, seg.z + p.z, pickTol)) {
                    p.visible = false
                    val isSpark = p.kind == PickupKind.SPARK
                    // Coins now feel like the primary wallet collectible; jellybeans remain
                    // common combo fuel while rare sparks deliver a premium payout.
                    val berryBonus = if (isPowerUpActive(PowerUpKind.BERRY_BONUS)) 3 else 1
                    val coinBonus = if (p.kind == PickupKind.COIN &&
                        isPowerUpActive(PowerUpKind.DOUBLE_COINS)) 2 else 1
                    val petBonus = when {
                        activePet.ability == com.example.data.PetAbility.COIN_BONUS && p.kind == PickupKind.COIN -> 1
                        activePet.ability == com.example.data.PetAbility.SPARK_BONUS && p.kind == PickupKind.SPARK -> 2
                        else -> 0
                    }
                    val value = (collectibleCurrencyValue(p.kind) + petBonus) * scoreDouble * berryBonus * coinBonus
                    runGems += value
                    val streakInc = if (isSpark) 2 else 1
                    val boostInc = when (p.kind) {
                        PickupKind.SPARK -> 0.14f
                        PickupKind.COIN -> 0.085f
                        else -> 0.045f
                    }
                    val pts = collectibleScoreValue(p.kind)
                    val prevMult = multiplier
                    registerComboAction(
                        streakGain = streakInc,
                        basePoints = pts,
                        boostGain = boostInc,
                        calloutLabel = when {
                            isSpark -> "SUGAR GEM +$value!"
                            p.kind == PickupKind.COIN -> "COIN +$value!"
                            multiplier >= 3 -> "CANDY +$value! x$multiplier"
                            else -> "CANDY +$value!"
                        },
                        spawnBurst = isSpark
                    )
                    save = save.copy(gems = save.gems + value)
                    if (isSpark) {
                        audio.sfxGem()
                    } else {
                        audio.sfxCoin(comboStreak - 1)
                    }
                    if (multiplier == prevMult && isSpark && comboStreak >= 3) {
                        audio.sfxComboClear(multiplier)
                    }
                }
            }
        }
    }

    /** Bonus power-ups are selected from the current level's theme so biomes feel distinct. */
    private fun themedPowerUpsForCurrentLevel(): List<PowerUpKind> {
        val name = save.currentLevel().name.lowercase()
        return when {
            listOf("berry", "strawberry", "garden", "sakura", "fruit").any(name::contains) ->
                listOf(PowerUpKind.BERRY_BONUS, PowerUpKind.MAGNET)
            listOf("crystal", "cosmic", "galaxy", "star", "celestial", "nebula").any(name::contains) ->
                listOf(PowerUpKind.STAR_STOMP, PowerUpKind.TRIPLE_SPRINKLE)
            listOf("marshmallow", "frost", "ice", "snow", "cloud").any(name::contains) ->
                listOf(PowerUpKind.MARSHMALLOW_FLOAT, PowerUpKind.PEPPERMINT_FREEZE)
            listOf("chocolate", "caramel", "volcano", "factory", "waffle").any(name::contains) ->
                listOf(PowerUpKind.CARAMEL_TIME, PowerUpKind.CARAMEL_GLIDE)
            else -> emptyList()
        }
    }

    private fun activatePowerUp(kind: PowerUpKind) {
        powerUpsCollected += 1
        val wasActive = isPowerUpActive(kind)
        powerUpTimers[kind] = kind.durationSec
        when (kind) {
            PowerUpKind.MAGNET -> audio.sfxMagnet()
            PowerUpKind.SUGAR_WINGS -> {
                warpPending = nextLevelUnlocked()
                audio.sfxPowerUp(kind.ordinal)
            }
            PowerUpKind.SUGAR_RUSH -> {
                boost = max(boost, kind.durationSec)
                boostMeter = 0f
                audio.sfxBoostFull()
            }
            PowerUpKind.CANDY_RAIN -> {
                candyRainTick = 0.25f
                spawnCandyRainWave(count = 8, spreadAhead = 24f)
                audio.sfxPowerUp(kind.ordinal)
            }
            else -> audio.sfxPowerUp(kind.ordinal)
        }
        registerComboAction(
            streakGain = 2,
            basePoints = 80,
            boostGain = if (kind == PowerUpKind.SUGAR_RUSH) 0f else 0.12f,
            calloutLabel = if (wasActive) "${kind.shortLabel} MAX!" else kind.label,
            spawnBurst = true
        )
        spawnComboBurst(12)
        listener.onVibrate(28L)
    }

    private fun attractNearbyPickups(dt: Float, crystalsOnly: Boolean = false, range: Float = 24f) {
        val rangeSq = range * range
        for (seg in segments) {
            if (abs(seg.z - ballZ) > 36f) continue
            for (p in seg.pickups) {
                if (!p.visible || p.kind == PickupKind.POWERUP) continue
                if (crystalsOnly && p.kind != PickupKind.CRYSTAL) continue
                val wz = seg.z + p.z
                val dx = ballX - p.x
                val dy = ballY - p.y
                val dz = ballZ - wz
                val dSq = dx * dx + dy * dy + dz * dz
                if (dSq > rangeSq) continue
                p.magnetized = true
                val dist = sqrt(dSq).coerceAtLeast(0.05f)
                val pullSpeed = 28f + speed * 1.15f + (range - dist) * 1.4f
                val stepDist = min(dist, pullSpeed * dt)
                val k = stepDist / dist
                p.x += dx * k
                p.y += dy * k
                p.z += dz * k
            }
        }
    }

    private fun nextLevelUnlocked(): Boolean {
        val cur = save.currentLevel()
        val next = GameCatalog.LEVELS.getOrNull(cur.index + 1) ?: return false
        // A new high score earned in THIS run counts immediately, so hitting
        // the goal mid-run can warp/unlock instead of soft-locking until the
        // run ends and the best score is saved.
        return maxOf(save.best, score.toInt()) >= next.goal
    }

    /** Moves the run into the next level without ending it: new biome, new track, same score. */
    private fun warpToNextLevel() {
        if (!nextLevelUnlocked()) return
        val next = GameCatalog.LEVELS[save.currentLevel().index + 1]
        save = save.copy(level = next.id)
        rainbowRun = next.isRainbow
        tier = next.themeIndex
        applyTheme(next.themeIndex, silent = false, toast = "Level ${next.index + 1}: ${next.name}")
        ballX = 0f; ballY = PhysicsConfig.BALL_R; ballZ = 0f
        ballVy = 0f; ballAir = false; ballSlam = false
        targetX = 0f
        resetWorld()
        listener.onVibrate(45L)
        spawnComboBurst(14)
    }

    private fun spawnCandyRainWave(count: Int, spreadAhead: Float) {
        val targetZStart = ballZ - 14f
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS
        for (i in 0 until count) {
            val wz = targetZStart - (i.toFloat() / count.coerceAtLeast(1)) * spreadAhead
            val seg = segments.minByOrNull { abs(it.z - wz) } ?: continue
            val wx = lanes[Random.nextInt(lanes.size)] + rand(-0.6f, 0.6f)
            val wy = rand(1.1f, 2.6f)
            val pKind = if (i % 3 == 0) PickupKind.COIN else PickupKind.JELLYBEAN
            seg.pickups.add(
                PickupObj(
                    kind = pKind,
                    x = wx.coerceIn(-PhysicsConfig.SPAWN_MARGIN, PhysicsConfig.SPAWN_MARGIN),
                    y = wy,
                    z = wz - seg.z,
                    variant = Random.nextInt(6)
                )
            )
        }
    }

    private fun activateCandyCrushBoost(full: Boolean = true) {
        val wasActive = boost > 0.05f
        boost = maxBoostDuration
        boostMeter = 0f
        if (full && !wasActive) {
            audio.sfxBoostFull()
            spawnComboBurst(14)
        }
    }

    private fun registerComboAction(
        streakGain: Int,
        basePoints: Int,
        boostGain: Float,
        calloutLabel: String?,
        spawnBurst: Boolean
    ) {
        val prevMult = multiplier
        val previousStreak = comboStreak
        comboStreak += streakGain
        if (comboStreak > maxComboStreak) maxComboStreak = comboStreak
        streakDecayT = maxStreakWindow
        val milestoneGems = comboMilestoneReward(previousStreak, comboStreak)
        if (milestoneGems > 0) {
            runGems += milestoneGems
            save = save.copy(gems = save.gems + milestoneGems)
            listener.onSaveMutated(save)
        }

        multiplier = multiplierForStreak(comboStreak)
        multiplierCandies = candiesForStreak(comboStreak)
        val scoreDouble = scoreMultiplierInt()
        score += (basePoints * multiplier * scoreDouble).toFloat()

        if (boost <= 0f && boostGain > 0f) {
            boostMeter += boostGain * (1f + (multiplier - 1) * 0.08f)
            if (boostMeter >= 1f) {
                activateCandyCrushBoost(full = true)
                showComboCallout("CANDY CRUSH BOOST! x${multiplier * scoreDouble}")
            }
        }

        if (multiplier > prevMult) {
            audio.sfxMultiplierUp(multiplier)
            showComboCallout("${comboRankLabel(multiplier)} x${multiplier * scoreDouble}")
            spawnComboBurst(12)
        } else if (calloutLabel != null) {
            showComboCallout(calloutLabel)
        }

        if (spawnBurst) {
            spawnComboBurst(if (multiplier >= 4) 10 else 6)
        }
        if (milestoneGems > 0) {
            showComboCallout("SUGAR STREAK BONUS +$milestoneGems!")
            spawnComboBurst(10)
        }
    }

    private fun showComboCallout(text: String) {
        comboCalloutText = text
        comboCalloutTimer = 1.35f
        comboCalloutSeq += 1L
    }

    private fun spawnComboBurst(count: Int) {
        val burstColors = intArrayOf(0xFF4D8D, 0xFFD93D, 0x5EE8FF, 0xB07CFF, 0x5CE07A)
        repeat(count) { idx ->
            val dot = trailPool[trailIndex++ % trailPool.size]
            dot.kind = if (idx % 2 == 0) TrailKind.STAR else TrailKind.FIREWORK
            dot.color = burstColors[idx % burstColors.size]
            dot.opacity = 1f
            dot.rotZ = rand(0f, (2.0 * PI).toFloat())
            dot.x = ballX + rand(-1.3f, 1.3f)
            dot.y = ballY + rand(-0.4f, 1.2f)
            dot.z = ballZ + rand(-0.8f, 0.8f)
            dot.size = rand(0.65f, 1.15f)
            dot.life = 0.55f
            dot.maxLife = 0.55f
            dot.rise = rand(1.1f, 2.4f)
            dot.groundLocked = false
            dot.active = true
        }
    }

    private fun crash() {
        if (mode != GameMode.PLAYING) return
        comboStreak = 0
        multiplier = 1
        multiplierCandies = 0
        streakDecayT = 0f
        comboCalloutText = null
        powerUpTimers.clear()
        candyRainTick = 0f
        mode = GameMode.FALLING
        crashT = 0f
        dragging = false
        targetX = ballX.coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
        ballVy = 3.2f * (PhysicsConfig.BOUNCE_MULTIPLIER / 0.3f)
        listener.onVibrate(110L)
        audio.sfxCrash()
    }

    private fun endRun() {
        mode = GameMode.OVER
        val finalScore = score.toInt()
        val isBest = finalScore > save.best
        // Settle records and unlocks in one pure progression operation. This keeps
        // replaying a previously selected level from ever reducing lifetime progress.
        val progress = save.recordRunProgress(finalScore, maxComboStreak)
            .let { it.copy(save = it.save.recordPlayTime(runT.toLong())) }
        unlockedLevelName = progress.newlyUnlockedLevel?.name ?: ""
        save = progress.save
        overTitle = if (isBest) "New best!" else "Crash!"
        if (isBest) {
            emoteName = "celebrate"
            emoteT = 1.8f
        }
        listener.onSaveMutated(save)
        listener.onRunEnded(finalScore, runGems, isBest)
        emitHud(force = true)
    }

    companion object {
        /** One full day and night takes 60 seconds of play. */
        const val DAY_CYCLE_SPEED = 1f / 60f

        fun multiplierForStreak(streak: Int): Int = when {
            streak >= 25 -> 6
            streak >= 18 -> 5
            streak >= 12 -> 4
            streak >= 7 -> 3
            streak >= 3 -> 2
            else -> 1
        }

        fun candiesForStreak(streak: Int): Int = when {
            streak >= 25 -> 4
            streak >= 18 -> ((streak - 18) * 4 / 7 + 1).coerceIn(1, 4)
            streak >= 12 -> ((streak - 12) * 4 / 6 + 1).coerceIn(1, 4)
            streak >= 7 -> ((streak - 7) * 4 / 5 + 1).coerceIn(1, 4)
            streak >= 3 -> (streak - 3 + 1).coerceIn(1, 4)
            else -> streak.coerceIn(0, 3)
        }

        fun comboRankLabel(multiplier: Int): String = when {
            multiplier >= 6 -> "CANDY CRUSH!"
            multiplier == 5 -> "SUGAR RUSH!"
            multiplier == 4 -> "DELICIOUS!"
            multiplier == 3 -> "TASTY!"
            multiplier == 2 -> "SWEET!"
            else -> ""
        }
    }

    private fun hits(ox: Float, oz: Float, radius: Float): Boolean {
        val dx = ox - ballX
        val dz = oz - ballZ
        return dx * dx + dz * dz < radius * radius
    }

    private fun dustBurst() {
        dustX = ballX
        dustZ = ballZ
        dustLife = 0.4f
    }

    private fun updateDust(dt: Float) {
        if (dustLife <= 0f) return
        dustLife = max(0f, dustLife - dt)
        dustX = ballX
        dustZ = ballZ
    }

    private fun currentTrail() = GameCatalog.TRAILS.find { it.id == save.trail } ?: GameCatalog.TRAILS[0]

    private fun spawnTrailDot() {
        val def = currentTrail()
        if (def.colors.isEmpty()) return
        val dot = trailPool[trailIndex++ % trailPool.size]
        val kind = def.kind
        dot.kind = kind
        // Ribbon/fire/lightning cycle their palette in order along the path,
        // so rainbow variants paint a real rainbow sequence on the ground.
        dot.color = when (kind) {
            TrailKind.GROUND_RIBBON, TrailKind.FIRE, TrailKind.LIGHTNING ->
                def.colors[Math.floorMod(trailIndex, def.colors.size)]
            else -> def.colors[Random.nextInt(def.colors.size)]
        }
        dot.opacity = when (kind) {
            TrailKind.BUBBLE -> 0.80f
            TrailKind.DRIZZLE -> 0.85f
            TrailKind.GROUND_RIBBON, TrailKind.FIRE, TrailKind.LIGHTNING -> 0.98f
            else -> 0.95f
        }
        dot.rotZ = when (kind) {
            TrailKind.HEART -> rand(-0.25f, 0.25f)
            TrailKind.DRIZZLE, TrailKind.GROUND_RIBBON, TrailKind.FIRE, TrailKind.LIGHTNING -> 0f
            TrailKind.FIREWORK -> rand(0f, (2.0 * PI).toFloat())
            else -> rand(0f, PI.toFloat())
        }
        // Painted ground trail: every trail kind is stamped ON the track
        // surface at the runner's actual path position (tight jitter for the
        // ribbon/fire/lightning styles so the line stays smooth through lane
        // changes, looser scatter for sprinkle-style stamps). Nothing floats
        // at body height and nothing scrapes below the surface: the stamp
        // sits a hair above the local ground profile, even while jumping,
        // where it paints the path projection on the track below.
        val jitter = when (kind) {
            TrailKind.GROUND_RIBBON, TrailKind.FIRE, TrailKind.LIGHTNING -> 0.10f
            else -> 0.42f
        }
        dot.x = ballX + rand(-jitter, jitter)
        dot.z = ballZ + rand(0.55f, 0.85f)
        dot.groundLocked = true
        dot.groundOffset = when (kind) {
            TrailKind.DRIZZLE -> 0.095f
            TrailKind.GROUND_RIBBON, TrailKind.FIRE, TrailKind.LIGHTNING -> 0.055f
            else -> 0.045f
        }
        dot.y = PhysicsConfig.groundY(dot.x) + dot.groundOffset
        dot.size = def.size * rand(0.92f, 1.08f)
        dot.life = def.life
        dot.maxLife = def.life
        dot.pulsePhase = rand(0f, (2f * PI).toFloat())
        val contact = buildTrailContactShape(
            groundLocked = true,
            slidePressure = duckTimer,
            rollPressure = puffleCurl,
            speedRatio = speed / max(PhysicsConfig.BASE_SPEED, 1f),
            boostActive = boost > 0f,
            lateralDelta = trailLateralDelta
        )
        // Painted trails always press visibly into the track; steering, roll
        // and boost press harder and stretch the stamp along the path.
        dot.contactPressure = max(contact.pressure, 0.62f)
        dot.contactWidth = contact.width
        dot.contactLength = contact.length
        dot.contactAngle = contact.angle
        dot.driftX = contact.lateralDriftX * 0.35f
        dot.driftZ = rand(0.05f, 0.16f)
        dot.rise = 0f
        dot.active = true
    }

    private fun updateTrail(dt: Float) {
        for (dot in trailPool) {
            if (!dot.active) continue
            dot.life -= dt
            if (dot.life <= 0f) {
                dot.active = false
                continue
            }
            dot.x += dot.driftX * dt
            dot.z += dot.driftZ * dt
            dot.pulsePhase = (dot.pulsePhase + dt * 5.2f) % (2f * PI.toFloat())
            if (dot.groundLocked) {
                // Painted on the track: re-sample the ground profile every
                // frame so the stamp hugs slopes/curbs and never clips or
                // floats as it tapers and fades behind the runner.
                dot.y = PhysicsConfig.groundY(dot.x) + dot.groundOffset
                dot.contactPressure = max(0.35f, dot.contactPressure - dt * 0.30f)
            } else {
                // Combo bursts only (not trails) float and rise.
                dot.y += dt * dot.rise
            }
        }
    }

    private fun spinObstacles(dt: Float) {
        for (seg in segments) {
            for (o in seg.obstacles) {
                if (o.spinZ != 0f) o.rotY += o.spinZ * dt
                if ((mode == GameMode.PLAYING || mode == GameMode.INTRO) &&
                    o.movementAmplitude > 0f && o.movementSpeed > 0f
                ) {
                    o.movementPhase += dt * o.movementSpeed
                    o.x = movingObstacleX(o.baseX, o.movementPhase, o.movementAmplitude)
                        .coerceIn(-PhysicsConfig.SPAWN_MARGIN, PhysicsConfig.SPAWN_MARGIN)
                }
            }
        }
    }

    private fun spinGems(dt: Float) {
        for (seg in segments) {
            for (p in seg.pickups) {
                if (p.visible) p.rotZ += dt * 1.1f
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val wx: Float; val wy: Float; val wz: Float
        val lx: Float; val ly: Float; val lz: Float
        if (mode == GameMode.PLINKO) {
            wx = 0f; wy = 15.5f; wz = 13.5f
            lx = 0f; ly = 5.4f; lz = -4f
        } else if (mode == GameMode.MENU || (mode == GameMode.INTRO && introT < PhysicsConfig.INTRO_LOOK)) {
            wx = sin(t * 0.35f) * 1.8f; wy = 4.2f; wz = 10.5f
            lx = 0f; ly = 1.1f; lz = -1f
        } else if (mode == GameMode.FALLING || mode == GameMode.OVER) {
            val base = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R
            wx = ballX * 0.55f
            wy = base + PhysicsConfig.CAM_FOLLOW_HEIGHT + PhysicsConfig.groundY(ballX) * 0.9f
            wz = ballZ + PhysicsConfig.CAM_FOLLOW_DISTANCE
            lx = ballX * 0.85f; ly = base + 0.6f; lz = ballZ - 8f
        } else {
            val base = PhysicsConfig.groundY(ballX) + PhysicsConfig.BALL_R
            val rise = max(0f, ballY - base)
            wx = ballX * 0.55f
            wy = base + PhysicsConfig.CAM_FOLLOW_HEIGHT + PhysicsConfig.groundY(ballX) * 0.9f + rise * 0.45f
            wz = ballZ + PhysicsConfig.CAM_FOLLOW_DISTANCE
            lx = ballX * 0.85f; ly = base + 0.6f + rise * 0.55f; lz = ballZ - 8f
        }
        val ease = 1f - exp(-dt / max(PhysicsConfig.CAM_SMOOTHING, 0.02f))
        camPos[0] += (wx - camPos[0]) * ease
        camPos[1] += (wy - camPos[1]) * ease
        camPos[2] += (wz - camPos[2]) * ease
        camLook[0] += (lx - camLook[0]) * ease
        camLook[1] += (ly - camLook[1]) * ease
        camLook[2] += (lz - camLook[2]) * ease
    }

    private fun worldXUnderFinger(clientX: Float): Float {
        val viewX = ballX * 0.85f
        val halfSpan = PhysicsConfig.STEER_LIMIT * 1.45f
        val u = (clientX / viewWidth - 0.5f) * 2f
        return (viewX + u * halfSpan).coerceIn(-PhysicsConfig.STEER_LIMIT, PhysicsConfig.STEER_LIMIT)
    }

    private fun padUnderFinger(clientX: Float, clientY: Float): Pair<BoosterObj, Float>? {
        val wantX = worldXUnderFinger(clientX)
        var best: Pair<BoosterObj, Float>? = null
        var bestD = 81f
        for (seg in segments) {
            for (b in seg.boosters) {
                if (b.kind != BoosterKind.PAD) continue
                val worldZ = seg.z + b.z
                val dz = worldZ - ballZ
                if (dz < -4f || dz > 26f) continue
                val dx = b.x - wantX
                val dz2 = dz - 6f
                val d = dx * dx + dz2 * dz2
                if (d < bestD) {
                    bestD = d
                    best = b to worldZ
                }
            }
        }
        return best
    }

    private fun applyTheme(index: Int, silent: Boolean, toast: String? = null) {
        val safeIdx = ((index % GameCatalog.THEMES.size) + GameCatalog.THEMES.size) % GameCatalog.THEMES.size
        activeThemeIndex = safeIdx
        activeLevelIndex = save.currentLevel().index
        audio.setMusicTheme(save.currentLevel().index)
        val th = GameCatalog.THEMES[safeIdx]
        hexToRgb(th.fogColor, fogTargetRgb)
        hexToRgb(th.waterColor, waterTargetRgb)
        hexToRgb(th.hurdle, hurdleTargetRgb)
        hexToRgb(th.skyTint, skyTintTargetRgb)
        skyTintTargetRgb[0] *= worldSkyRgb[0]
        skyTintTargetRgb[1] *= worldSkyRgb[1]
        skyTintTargetRgb[2] *= worldSkyRgb[2]
        gravMult = th.grav
        jumpMult = th.jump

        if (silent) {
            fogTargetRgb.copyInto(fogRgb)
            waterTargetRgb.copyInto(waterRgb)
            hurdleTargetRgb.copyInto(hurdleRgb)
            skyTintTargetRgb.copyInto(skyTintRgb)
        } else {
            audio.sfxStageClear()
            listener.onToast(toast ?: "Stage ${safeIdx + 1}: ${th.name}")
        }
    }

    private fun resetWorld() {
        var z = PhysicsConfig.WORLD_START_Z
        for (seg in segments) {
            seg.z = z
            fillSegment(seg)
            z -= PhysicsConfig.SEG_LEN
        }
        rearZ = PhysicsConfig.WORLD_START_Z - (PhysicsConfig.SEG_COUNT - 1) * PhysicsConfig.SEG_LEN
    }

    private fun recycle() {
        for (seg in segments) {
            if (seg.z <= ballZ + 28f) continue
            seg.z = rearZ - PhysicsConfig.SEG_LEN
            rearZ = seg.z
            fillSegment(seg)
        }
    }

    private fun fillSegment(seg: TrackSegment) {
        seg.obstacles.clear()
        seg.boosters.clear()
        seg.pickups.clear()
        seg.scenery.clear()

        val lv = save.currentLevel()
        val treeKind = GameCatalog.LEVEL_TREES[lv.themeIndex % GameCatalog.LEVEL_TREES.size]
        val halfW = PhysicsConfig.HALF_W

        // Sugar Boulevard, Sugar Metropolis and Candy Critter Kingdom are daytime candy cities.
        // Their own props replace the river village scenery, so the skyline and the street stay clean.
        val cityTheme = GameCatalog.isCityTheme(lv.themeIndex)
        val newTheme = GameCatalog.isPictureTheme(lv.themeIndex) || GameCatalog.isFestivalLevel(lv.index)

        // Authored 3D landmark set pieces create paired, staggered, and solo skyline beats.
        val segmentBeat = Math.floorDiv(seg.z.toInt(), PhysicsConfig.SEG_LEN.toInt())
        landmarkSetPiecePlan(lv.index, Math.abs(segmentBeat))?.let { setPiece ->
            setPiece.xPositions.forEachIndexed { index, x ->
                val side = if (x < 0f) -1 else 1
                seg.scenery.add(
                    SceneryObj(
                        setPiece.kind,
                        x,
                        0f,
                        setPiece.zOffsets[index],
                        setPiece.scale,
                        variant = Math.floorMod(setPiece.variant + index, 4),
                        side = side
                    )
                )
            }
        }

        // New traversal mechanics appear in later level bands and rotate by biome.
        if (lv.index >= 12 && Math.floorMod(seg.z.toInt() / PhysicsConfig.SEG_LEN.toInt(), 5) == 2) {
            val railX = PhysicsConfig.RUNNER_LANE_CENTERS.random()
            val railZ = -4.5f
            seg.boosters.add(BoosterObj(BoosterKind.SUGAR_RAIL, railX, railZ, 1.0f))
            buildBoosterRewardTrail(railX, railZ, BoosterKind.SUGAR_RAIL).forEachIndexed { index, point ->
                seg.pickups.add(PickupObj(PickupKind.COIN, point.x, point.y, point.z, variant = index % 6))
            }
        }
        if (lv.index >= 24 && Math.floorMod(seg.z.toInt() / PhysicsConfig.SEG_LEN.toInt(), 7) == 4) {
            val springX = PhysicsConfig.RUNNER_LANE_CENTERS.random()
            val springZ = -3.5f
            seg.boosters.add(BoosterObj(BoosterKind.SPRING_COIL, springX, springZ, 1.05f))
            buildBoosterRewardTrail(springX, springZ, BoosterKind.SPRING_COIL).forEachIndexed { index, point ->
                seg.pickups.add(PickupObj(PickupKind.SPARK, point.x, point.y, point.z, variant = index % 6))
            }
        }

        // Raised pink-frosted riverbanks + chocolate waterfalls + marshmallows in the river
        for (s in intArrayOf(-1, 1)) {
            // Candy Critter Kingdom has no riverbanks: it uses the mint meadow and tiled sidewalks.
            // The four newest picture levels also build their own ground and scenery.
            if (lv.themeIndex != GameCatalog.CRITTER_KINGDOM_THEME_INDEX && !newTheme) {
                seg.scenery.add(SceneryObj(SceneryKind.BANK_CLIFF, s * 22f, 0f, 0f, side = s))
            }
            if (!cityTheme && !newTheme) {
                if (Random.nextFloat() < 0.32f) {
                    seg.scenery.add(SceneryObj(SceneryKind.WATERFALL, s * 17.8f, 0f, rand(-6f, 6f), side = s))
                }
                if (Random.nextFloat() < 0.72f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MARSHMALLOW_CLUSTER, s * rand(11.5f, 15.8f), -0.95f, rand(-8f, 8f), rand(0.85f, 1.35f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, s * rand(17.5f, 21f), 2.4f, rand(-7f, 7f), rand(1.0f, 1.45f), variant = if (s < 0) 0 else 1))
                }
                if (Random.nextFloat() < 0.75f) {
                    seg.scenery.add(SceneryObj(SceneryKind.LOLLIPOP_DECOR, s * rand(18.5f, 24f), 2.4f, rand(-8f, 8f), rand(0.95f, 1.35f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.5f) {
                    seg.scenery.add(SceneryObj(SceneryKind.GUMDROP_DECOR, s * rand(18f, 23f), 2.4f, rand(-8f, 8f), rand(0.75f, 1.1f), variant = Random.nextInt(5)))
                }
            }
        }

        if (!cityTheme && !newTheme) {
            // Far candy & waffle cone mountains
            if (Random.nextFloat() < 0.85f) {
                seg.scenery.add(SceneryObj(SceneryKind.WAFFLE_MOUNTAIN, sideSign() * rand(28f, 44f), 0f, rand(-8f, 8f), rand(1.0f, 1.55f), variant = Random.nextInt(3)))
            }
            if (Random.nextFloat() < 0.6f) {
                seg.scenery.add(SceneryObj(SceneryKind.CANDY_HILL, sideSign() * rand(36f, 52f), 0f, rand(-8f, 8f), rand(9f, 15f), variant = Random.nextInt(3)))
            }

            // Riverbank villages: Gingerbread Houses, Cupcake Cottage, Windmills, Cotton Candy Trees
            if (Random.nextFloat() < 0.65f) {
                seg.scenery.add(SceneryObj(SceneryKind.GINGER_HOUSE, 22.5f + rand(0f, 5f), 2.4f, rand(-7f, 7f), rand(1.05f, 1.4f), rotY = rand(-0.35f, -0.1f)))
            }
            if (Random.nextFloat() < 0.45f) {
                seg.scenery.add(SceneryObj(SceneryKind.CUPCAKE, -21.5f - rand(0f, 4f), 2.4f, rand(-7f, 7f), rand(1.25f, 1.65f)))
            }
            if (Random.nextFloat() < 0.35f) {
                seg.scenery.add(SceneryObj(SceneryKind.WINDMILL, sideSign() * rand(23f, 29f), 2.4f, rand(-6f, 6f), rand(1.0f, 1.25f)))
            }
            if (Random.nextFloat() < 0.9f) {
                val s = sideSign()
                seg.scenery.add(SceneryObj(SceneryKind.CANDY_TREE, s * rand(19f, 27f), 2.4f, rand(-8.5f, 8.5f), rand(1.05f, 1.5f), treeKind = treeKind))
            }
            if (Random.nextFloat() < 0.55f) {
                val s = sideSign()
                seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(18.5f, 22f), 2.4f, rand(-8f, 8f), rand(1.0f, 1.35f), rotY = -s * 0.3f))
            }
        }

        // Midnight Candy Cane level: gummy bears, glowing crystals, fluffy white trees and ice
        // cream cone hills stand on the pink ground on both sides of the road, as in the picture.
        // The pink ground is the top of the frosted bank: the frosting box sits at y 2.32 with a
        // height of 0.65, so its top is y 2.645 and it runs from x 16.5 out to x 34. The props
        // stand a hair above that top, so they are not sunk into the bank.
        if (lv.themeIndex == GameCatalog.MIDNIGHT_THEME_INDEX) {
            val bankTop = 2.64f
            for (s in intArrayOf(-1, 1)) {
                // A gummy bear beside the road, on every part of the track.
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.GUMMY_BEAR, s * rand(17.2f, 19.6f), bankTop, rand(-8f, 8f),
                        rand(1.2f, 1.6f), rotY = -s * 0.35f, variant = Random.nextInt(5)
                    )
                )
                // Big glowing crystals.
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.CRYSTAL_CLUSTER, s * rand(20.2f, 23f), bankTop, rand(-8f, 8f),
                        rand(1.3f, 1.8f), variant = if (s < 0) 0 else 1
                    )
                )
                // Fluffy white trees.
                if (Random.nextFloat() < 0.85f) {
                    seg.scenery.add(
                        SceneryObj(
                            SceneryKind.CANDY_TREE, s * rand(23.2f, 26.5f), bankTop, rand(-8f, 8f),
                            rand(1.0f, 1.4f), variant = 1
                        )
                    )
                }
            }
            // Ice cream cone hills behind the bank, tall enough to stand over it.
            if (Random.nextFloat() < 0.9f) {
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.WAFFLE_MOUNTAIN, sideSign() * rand(30f, 42f), 0f, rand(-8f, 8f),
                        rand(1.5f, 2.1f), variant = 0
                    )
                )
            }
        }

        // Night picture levels (241-251): each one adds its own props on the pink bank.
        if (lv.themeIndex in GameCatalog.CHICK_THEME_INDEX..GameCatalog.CRYSTAL_NEST_THEME_INDEX) {
            val bankTop = 2.64f
            val t = lv.themeIndex
            for (s in intArrayOf(-1, 1)) {
                when (t) {
                    GameCatalog.CHICK_THEME_INDEX -> {
                        // Chicks and white hens in nests, and big golden eggs.
                        seg.scenery.add(SceneryObj(SceneryKind.HEN_NEST, s * rand(17.3f, 19.2f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.25f, variant = 0))
                        seg.scenery.add(SceneryObj(SceneryKind.CHICK, s * rand(17.5f, 20.5f), bankTop, rand(-8f, 8f), rand(1.0f, 1.35f), rotY = -s * 0.3f, variant = 0))
                        if (Random.nextFloat() < 0.8f) {
                            seg.scenery.add(SceneryObj(SceneryKind.GOLDEN_EGG, s * rand(16.8f, 18.2f), bankTop, rand(-8f, 8f), rand(1.1f, 1.5f)))
                        }
                        if (Random.nextFloat() < 0.35f) {
                            seg.scenery.add(SceneryObj(SceneryKind.CHICK, s * rand(11.2f, 14.4f), -0.95f, rand(-8f, 8f), rand(0.95f, 1.2f), rotY = -s * 0.4f))
                        }
                    }
                    GameCatalog.GUMMY_EGG_THEME_INDEX -> {
                        // Bright gummy bears, golden eggs and pastel candy eggs.
                        seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(17.2f, 19.4f), bankTop, rand(-8f, 8f), rand(1.25f, 1.65f), rotY = -s * 0.35f, variant = Random.nextInt(5)))
                        seg.scenery.add(SceneryObj(SceneryKind.CANDY_EGG, s * rand(18.2f, 20.6f), bankTop, rand(-8f, 8f), rand(1.05f, 1.5f), variant = Random.nextInt(4)))
                        if (Random.nextFloat() < 0.85f) {
                            seg.scenery.add(SceneryObj(SceneryKind.GOLDEN_EGG, s * rand(19.4f, 22f), bankTop, rand(-8f, 8f), rand(1.15f, 1.55f)))
                        }
                    }
                    GameCatalog.RAINY_THEME_INDEX -> {
                        // Chicks with umbrellas, hens in nests and golden eggs in the rain.
                        seg.scenery.add(SceneryObj(SceneryKind.HEN_NEST, s * rand(17.4f, 19.6f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.25f, variant = 0))
                        seg.scenery.add(SceneryObj(SceneryKind.CHICK, s * rand(18f, 21f), bankTop, rand(-8f, 8f), rand(1.1f, 1.4f), rotY = -s * 0.3f, variant = 1))
                        seg.scenery.add(SceneryObj(SceneryKind.GOLDEN_EGG, s * rand(16.8f, 18.4f), bankTop, rand(-8f, 8f), rand(1.05f, 1.45f)))
                        if (Random.nextFloat() < 0.45f) {
                            seg.scenery.add(SceneryObj(SceneryKind.CANDY_EGG, s * rand(20f, 22.5f), bankTop, rand(-8f, 8f), rand(1.0f, 1.4f), variant = Random.nextInt(4)))
                        }
                    }
                    GameCatalog.GARDEN_THEME_INDEX -> {
                        // Gummy bears, corn and carrots, and chicks by a nest.
                        seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(17.2f, 19.4f), bankTop, rand(-8f, 8f), rand(1.2f, 1.6f), rotY = -s * 0.35f, variant = Random.nextInt(5)))
                        seg.scenery.add(SceneryObj(SceneryKind.VEGGIE, s * rand(18.2f, 20.8f), bankTop, rand(-8f, 8f), rand(1.15f, 1.55f), variant = if (s < 0) 0 else 1))
                        if (Random.nextFloat() < 0.8f) {
                            seg.scenery.add(SceneryObj(SceneryKind.CHICK, s * rand(17.4f, 19.8f), bankTop, rand(-8f, 8f), rand(1.0f, 1.3f), rotY = -s * 0.3f))
                        }
                        if (Random.nextFloat() < 0.55f) {
                            seg.scenery.add(SceneryObj(SceneryKind.HEN_NEST, s * rand(20.4f, 22.6f), bankTop, rand(-8f, 8f), rand(1.05f, 1.35f), rotY = -s * 0.25f, variant = 1))
                        }
                    }
                    GameCatalog.CUPCAKE_HOUSE_THEME_INDEX -> {
                        // A cupcake cottage on one bank, with a chick nest and eggs in front.
                        val houseSide = if (Random.nextBoolean()) 1 else -1
                        seg.scenery.add(SceneryObj(SceneryKind.CUPCAKE_HOUSE, houseSide * rand(20.8f, 23.2f), bankTop, rand(-7f, 7f), rand(1.15f, 1.45f), rotY = -houseSide * 0.35f))
                        seg.scenery.add(SceneryObj(SceneryKind.HEN_NEST, s * rand(17.4f, 19.4f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.25f, variant = 0))
                        seg.scenery.add(SceneryObj(SceneryKind.CHICK, s * rand(17.2f, 20.2f), bankTop, rand(-8f, 8f), rand(1.05f, 1.35f), rotY = -s * 0.3f))
                        if (Random.nextFloat() < 0.8f) {
                            seg.scenery.add(SceneryObj(SceneryKind.GOLDEN_EGG, s * rand(16.8f, 18.2f), bankTop, rand(-8f, 8f), rand(1.1f, 1.45f)))
                        }
                        if (Random.nextFloat() < 0.6f) {
                            seg.scenery.add(SceneryObj(SceneryKind.MARSHMALLOW_CLUSTER, s * rand(11.5f, 15.5f), -0.95f, rand(-8f, 8f), rand(0.9f, 1.3f), variant = Random.nextInt(3)))
                        }
                    }
                    GameCatalog.RUNWAY_THEME_INDEX -> {
                        // Candy Runway: gummy bears, glowing crystals, sprinkle trees and fairy lights.
                        seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(17.2f, 19.4f), bankTop, rand(-8f, 8f), rand(1.2f, 1.6f), rotY = -s * 0.35f, variant = Random.nextInt(5)))
                        seg.scenery.add(SceneryObj(SceneryKind.SPRINKLE_TREE, s * rand(20.2f, 23f), bankTop, rand(-8f, 8f), rand(1.1f, 1.5f), variant = Random.nextInt(3)))
                        seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, s * rand(18.2f, 20.2f), bankTop, rand(-8f, 8f), rand(1.15f, 1.55f), variant = Random.nextInt(4)))
                        if (Random.nextFloat() < 0.8f) {
                            seg.scenery.add(SceneryObj(SceneryKind.FAIRY_LIGHTS, s * rand(19.6f, 21.6f), bankTop, rand(-7f, 7f), rand(1.0f, 1.25f), variant = Random.nextInt(4)))
                        }
                        if (Random.nextFloat() < 0.35f) {
                            seg.scenery.add(SceneryObj(SceneryKind.LOLLIPOP_DECOR, s * rand(21.6f, 24f), bankTop, rand(-8f, 8f), rand(1.0f, 1.35f), variant = Random.nextInt(3)))
                        }
                    }
                    GameCatalog.BURGER_THEME_INDEX -> {
                        // Burger Boulevard: burgers, fries, hot dogs, soda cups and pretzels.
                        seg.scenery.add(SceneryObj(SceneryKind.FAST_FOOD, s * rand(17.4f, 19.6f), bankTop, rand(-8f, 8f), rand(1.25f, 1.65f), rotY = -s * 0.30f, variant = if (s < 0) 0 else 1))
                        seg.scenery.add(SceneryObj(SceneryKind.FAST_FOOD, s * rand(19.8f, 22.4f), bankTop, rand(-8f, 8f), rand(1.15f, 1.55f), rotY = -s * 0.30f, variant = if (s < 0) 2 else 4))
                        if (Random.nextFloat() < 0.75f) {
                            seg.scenery.add(SceneryObj(SceneryKind.FAST_FOOD, s * rand(21.6f, 24f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.30f, variant = 3))
                        }
                        if (Random.nextFloat() < 0.7f) {
                            seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(17.2f, 18.6f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.35f, variant = Random.nextInt(5)))
                        }
                    }
                    GameCatalog.GOLDEN_COOP_THEME_INDEX -> {
                        // Golden Coop: the coop cottage, hens and chicks in nests, golden eggs and fairy lights.
                        val houseSide = if (Random.nextBoolean()) 1 else -1
                        seg.scenery.add(SceneryObj(SceneryKind.CUPCAKE_HOUSE, houseSide * rand(20.4f, 22.8f), bankTop, rand(-7f, 7f), rand(1.1f, 1.4f), rotY = -houseSide * 0.35f))
                        seg.scenery.add(SceneryObj(SceneryKind.HEN_NEST, s * rand(17.2f, 19.2f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.25f, variant = 0))
                        seg.scenery.add(SceneryObj(SceneryKind.CHICK, s * rand(17.2f, 20.2f), bankTop, rand(-8f, 8f), rand(1.05f, 1.35f), rotY = -s * 0.3f))
                        if (Random.nextFloat() < 0.8f) {
                            seg.scenery.add(SceneryObj(SceneryKind.GOLDEN_EGG, s * rand(16.8f, 18.2f), bankTop, rand(-8f, 8f), rand(1.1f, 1.45f)))
                        }
                        if (Random.nextFloat() < 0.7f) {
                            seg.scenery.add(SceneryObj(SceneryKind.FAIRY_LIGHTS, s * rand(19.6f, 21.8f), bankTop, rand(-7f, 7f), rand(1.0f, 1.25f), variant = Random.nextInt(4)))
                        }
                        if (Random.nextFloat() < 0.6f) {
                            seg.scenery.add(SceneryObj(SceneryKind.CANDY_TREE, s * rand(23f, 26f), bankTop, rand(-8f, 8f), rand(1.0f, 1.3f), variant = 1))
                        }
                    }
                    GameCatalog.GUMMY_PARADE_THEME_INDEX -> {
                        // Gummy Bear Parade: a crowd of bright gummy bears, candy eggs, crystals and sprinkle trees.
                        seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(17.2f, 19.2f), bankTop, rand(-8f, 8f), rand(1.25f, 1.65f), rotY = -s * 0.35f, variant = Random.nextInt(5)))
                        seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(19.6f, 21.8f), bankTop, rand(-8f, 8f), rand(1.1f, 1.45f), rotY = -s * 0.35f, variant = Random.nextInt(5)))
                        seg.scenery.add(SceneryObj(SceneryKind.CANDY_EGG, s * rand(18.2f, 20.4f), bankTop, rand(-8f, 8f), rand(1.05f, 1.5f), variant = Random.nextInt(4)))
                        seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, s * rand(20.4f, 22.4f), bankTop, rand(-8f, 8f), rand(1.1f, 1.5f), variant = Random.nextInt(4)))
                        if (Random.nextFloat() < 0.8f) {
                            seg.scenery.add(SceneryObj(SceneryKind.SPRINKLE_TREE, s * rand(22f, 25f), bankTop, rand(-8f, 8f), rand(1.1f, 1.5f), variant = Random.nextInt(3)))
                        }
                    }
                    GameCatalog.CRYSTAL_NEST_THEME_INDEX -> {
                        // Crystal Nest Circuit: nests with hens and chicks, gummy bears, crystals and sprinkle trees.
                        seg.scenery.add(SceneryObj(SceneryKind.HEN_NEST, s * rand(17.4f, 19.4f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.25f, variant = 0))
                        seg.scenery.add(SceneryObj(SceneryKind.CHICK, s * rand(17.2f, 20f), bankTop, rand(-8f, 8f), rand(1.05f, 1.35f), rotY = -s * 0.3f))
                        seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(18.2f, 20.2f), bankTop, rand(-8f, 8f), rand(1.05f, 1.4f), rotY = -s * 0.35f, variant = Random.nextInt(5)))
                        seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, s * rand(20.2f, 22.2f), bankTop, rand(-8f, 8f), rand(1.1f, 1.5f), variant = Random.nextInt(4)))
                        if (Random.nextFloat() < 0.8f) {
                            seg.scenery.add(SceneryObj(SceneryKind.GOLDEN_EGG, s * rand(16.8f, 18.2f), bankTop, rand(-8f, 8f), rand(1.05f, 1.4f)))
                        }
                        if (Random.nextFloat() < 0.7f) {
                            seg.scenery.add(SceneryObj(SceneryKind.SPRINKLE_TREE, s * rand(22f, 25f), bankTop, rand(-8f, 8f), rand(1.1f, 1.45f), variant = Random.nextInt(3)))
                        }
                    }
                    GameCatalog.SNACK_THEME_INDEX -> {
                        // Midnight Fast Food Rush: burgers, fries, hot dogs, soda cups and pretzels.
                        seg.scenery.add(SceneryObj(SceneryKind.FAST_FOOD, s * rand(17.4f, 19.6f), bankTop, rand(-8f, 8f), rand(1.25f, 1.65f), rotY = -s * 0.30f, variant = if (s < 0) 0 else 1))
                        seg.scenery.add(SceneryObj(SceneryKind.FAST_FOOD, s * rand(19.8f, 22.4f), bankTop, rand(-8f, 8f), rand(1.15f, 1.55f), rotY = -s * 0.30f, variant = if (s < 0) 2 else 4))
                        if (Random.nextFloat() < 0.7f) {
                            seg.scenery.add(SceneryObj(SceneryKind.FAST_FOOD, s * rand(21.6f, 24f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.30f, variant = 3))
                        }
                        if (Random.nextFloat() < 0.6f) {
                            seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR, s * rand(17.2f, 18.6f), bankTop, rand(-8f, 8f), rand(1.15f, 1.5f), rotY = -s * 0.35f, variant = Random.nextInt(5)))
                        }
                    }
                    else -> {}
                }
            }
            // Ice cream cone hills behind the bank, tall enough to stand over it.
            if (Random.nextFloat() < 0.9f) {
                seg.scenery.add(SceneryObj(SceneryKind.WAFFLE_MOUNTAIN, sideSign() * rand(30f, 42f), 0f, rand(-8f, 8f), rand(1.5f, 2.1f), variant = 0))
            }
        }

        // Sugar Boulevard (level 253): a pastel candy city with swirl lollipop trees, wafer
        // buildings with cream cone roofs and cherries, and cotton candy clouds in the sky.
        if (lv.themeIndex == GameCatalog.SUGAR_BOULEVARD_THEME_INDEX) {
            val bankTop = 2.64f
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.LOLLIPOP_TREE, s * rand(17.1f, 18.2f), bankTop, rand(-8f, 8f),
                        rand(1.25f, 1.65f), variant = Random.nextInt(3)
                    )
                )
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.CANDY_BUILDING, s * rand(22.4f, 25.4f), bankTop, rand(-6.5f, 6.5f),
                        rand(1.0f, 1.35f), variant = Random.nextInt(5)
                    )
                )
                if (Random.nextFloat() < 0.35f) {
                    seg.scenery.add(
                        SceneryObj(
                            SceneryKind.LOLLIPOP_TREE, s * rand(19.2f, 20.6f), bankTop, rand(-8f, 8f),
                            rand(0.95f, 1.2f), variant = Random.nextInt(3)
                        )
                    )
                }
            }
            // Cotton candy clouds drift above the buildings.
            if (Random.nextFloat() < 0.85f) {
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.COTTON_CLOUD, sideSign() * rand(20f, 34f), rand(14f, 20f), rand(-8f, 8f),
                        rand(1.0f, 1.6f), variant = Random.nextInt(2)
                    )
                )
            }
        }

        // Sugar Metropolis (level 254): a golden-hour candy city with towering skyscrapers,
        // glowing billboards, candy cane street lamps, lollipop traffic lights and street props.
        if (lv.themeIndex == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX) {
            val bankTop = 2.64f
            for (s in intArrayOf(-1, 1)) {
                // Street lamp and a lollipop traffic light beside the road.
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.STREET_LAMP, s * rand(16.9f, 17.5f), bankTop, rand(-8f, 8f),
                        rand(0.95f, 1.15f), side = s
                    )
                )
                if (Random.nextFloat() < 0.45f) {
                    seg.scenery.add(
                        SceneryObj(
                            SceneryKind.TRAFFIC_LIGHT, s * rand(17.0f, 17.4f), bankTop, rand(-7f, 7f),
                            rand(1.30f, 1.50f), side = s
                        )
                    )
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(
                        SceneryObj(
                            SceneryKind.CITY_PROP, s * rand(19.1f, 20.3f), bankTop, rand(-8f, 8f),
                            rand(0.95f, 1.25f), variant = if (Random.nextFloat() < 0.5f) 0 else 1, side = s
                        )
                    )
                }
                // Front row of skyscrapers, then the tall back row of the skyline.
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.SKYSCRAPER, s * rand(23f, 25.8f), bankTop, rand(-6.5f, 6.5f),
                        rand(1.0f, 1.3f), variant = Random.nextInt(4)
                    )
                )
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(
                        SceneryObj(
                            SceneryKind.SKYSCRAPER, s * rand(28.4f, 31f), bankTop, rand(-7.5f, 7.5f),
                            rand(1.25f, 1.6f), variant = Random.nextInt(4)
                        )
                    )
                }
            }
        }

        // Candy Critter Kingdom (level 255): the sunny critter city from Candy City Dash, with
        // tiled sidewalks, cotton-candy trees, hopping sidewalk critters, critter towers, candy cane
        // street lamps, a monorail bridge and a candy blimp in the sky.
        if (lv.themeIndex == GameCatalog.CRITTER_KINGDOM_THEME_INDEX) {
            // The tiled sidewalk top is at y 0.28; the mint meadow beside it is at y -0.55.
            val sidewalkTop = 0.28f
            val meadowTop = -0.55f
            for (s in intArrayOf(-1, 1)) {
                // Hopping gummy critter (frog or bunny) on the tiled sidewalk beside the road.
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.CRITTER, s * rand(13.8f, 14.4f), sidewalkTop, rand(-7f, 7f),
                        rand(0.95f, 1.2f), rotY = -s * 1.35f, variant = if (s < 0) 0 else 1, side = s
                    )
                )
                // Candy-cane street lamp and (sometimes) a lollipop traffic light.
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.STREET_LAMP, s * rand(14.7f, 15.2f), sidewalkTop, rand(-8f, 8f),
                        rand(0.95f, 1.1f), side = s
                    )
                )
                if (Random.nextFloat() < 0.4f) {
                    seg.scenery.add(
                        SceneryObj(
                            SceneryKind.TRAFFIC_LIGHT, s * rand(14.4f, 14.8f), sidewalkTop, rand(-6.5f, 6.5f),
                            rand(0.92f, 1.05f), side = s
                        )
                    )
                }
                // Cotton-candy woodland tree with a wafer trunk on the mint meadow.
                if (Random.nextFloat() < 0.72f) {
                    seg.scenery.add(
                        SceneryObj(
                            SceneryKind.CRITTER_TREE, s * rand(16.6f, 18.4f), meadowTop, rand(-8f, 8f),
                            rand(0.95f, 1.3f), variant = Random.nextInt(4)
                        )
                    )
                }
                // Front row of critter towers, then the tall back row of the skyline.
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.SKYSCRAPER, s * rand(23.2f, 25.4f), meadowTop, rand(-6.5f, 6.5f),
                        rand(0.95f, 1.2f), variant = Random.nextInt(4)
                    )
                )
                if (Random.nextFloat() < 0.6f) {
                    seg.scenery.add(
                        SceneryObj(
                            SceneryKind.SKYSCRAPER, s * rand(27.8f, 30.4f), meadowTop, rand(-7.5f, 7.5f),
                            rand(1.2f, 1.5f), variant = Random.nextInt(4)
                        )
                    )
                }
            }
            // Elevated candy monorail bridge crosses the avenue every fourth block.
            val critterSeg = ((-seg.z) / PhysicsConfig.SEG_LEN).roundToInt()
            if (critterSeg % 4 == 1) {
                seg.scenery.add(SceneryObj(SceneryKind.MONORAIL, 0f, 0f, 0f))
            }
        }

        // Ice Cream Cloudland (level 256): giant ice cream cones, cherries and balloons in the clouds.
        if (lv.themeIndex == GameCatalog.ICE_CREAM_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.ICE_CREAM_SUNDAE, s * rand(19.5f, 22.5f), 0f, rand(-7f, 7f), rand(1.15f, 1.55f), rotY = -s * 0.25f, variant = Random.nextInt(3)))
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CHERRY_DECOR, s * rand(14.2f, 15.6f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.BALLOON, s * rand(16f, 26f), rand(11f, 18f), rand(-8f, 8f), rand(1.0f, 1.5f), variant = Random.nextInt(3)))
                }
            }
        }

        // Boba Lantern Lane (level 257): wooden stalls, giant boba cups and strings of lanterns.
        if (lv.themeIndex == GameCatalog.BOBA_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.BOBA_STALL, s * rand(18.2f, 20.2f), 0f, rand(-7f, 7f), rand(1.0f, 1.25f), rotY = -s * 0.35f, variant = Random.nextInt(3)))
                if (Random.nextFloat() < 0.75f) {
                    seg.scenery.add(SceneryObj(SceneryKind.BOBA_CUP, s * rand(23.5f, 26.5f), 0f, rand(-6f, 6f), rand(1.1f, 1.5f), variant = Random.nextInt(3)))
                }
            }
            val segIdxB = ((-seg.z) / PhysicsConfig.SEG_LEN).roundToInt()
            if (segIdxB % 2 == 0) {
                seg.scenery.add(SceneryObj(SceneryKind.LANTERN_STRING, 0f, 0f, 0f))
            }
        }

        // Marshmallow Meltdown (level 258): pink lava geysers, marshmallows and graham rocks.
        if (lv.themeIndex == GameCatalog.MARSHMALLOW_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.MARSHMALLOW_GEYSER, s * rand(18.5f, 21.5f), 0f, rand(-7f, 7f), rand(1.05f, 1.5f), variant = Random.nextInt(2)))
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.GRAHAM_ROCK, s * rand(14.2f, 16.2f), 0f, rand(-8f, 8f), rand(0.9f, 1.25f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.6f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MARSHMALLOW_CLUSTER, s * rand(22.5f, 25f), 0f, rand(-7f, 7f), rand(1.1f, 1.5f), variant = Random.nextInt(3)))
                }
            }
        }

        // Crystal Cavern (level 259): crystal cave walls, glowing clusters and hanging stalactites.
        if (lv.themeIndex == GameCatalog.CRYSTAL_CAVE_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CAVE_WALL, s * rand(21.5f, 24f), 0f, rand(-6f, 6f), rand(1.1f, 1.5f), variant = Random.nextInt(4)))
                seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, s * rand(14.6f, 16.8f), 0f, rand(-8f, 8f), rand(1.1f, 1.55f), variant = Random.nextInt(4)))
            }
            seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CEILING, 0f, 0f, 0f))
        }

        // Candy-alien worlds (themes 113-116): in-level UFOs, ringed sugar
        // planets, glowing space-candy crystals and alien puffle statues,
        // all in Candy Rush frosting/sprinkle style.
        if (GameCatalog.isSpaceCandyLevel(lv.index)) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.CANDY_UFO, s * rand(17f, 23f), rand(7f, 11f), rand(-8f, 8f), rand(1.0f, 1.45f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.85f) seg.scenery.add(SceneryObj(SceneryKind.SPACE_CANDY_CRYSTAL, s * rand(12.5f, 16f), 0f, rand(-8f, 8f), rand(0.95f, 1.4f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.65f) seg.scenery.add(SceneryObj(SceneryKind.ALIEN_PUFFLE_STATUE, s * rand(13f, 15.5f), 0f, rand(-8f, 8f), rand(0.9f, 1.25f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.55f) seg.scenery.add(SceneryObj(SceneryKind.GIANT_LOLLIPOP, s * rand(19f, 24f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), variant = Random.nextInt(3), side = s))
            }
            val segIdxA = ((-seg.z) / PhysicsConfig.SEG_LEN).roundToInt()
            if (segIdxA % 2 == 0) {
                seg.scenery.add(SceneryObj(SceneryKind.SUGAR_PLANET, if (segIdxA % 4 == 0) -26f else 26f, rand(13f, 18f), rand(-6f, 6f), rand(1.2f, 1.7f), variant = Random.nextInt(4)))
            }
        }

        // Gingerbread Aurora (level 260): a snowy village at night with icing-roofed gingerbread
        // cottages, frosted pines, giant lollipops, candy cane fences and gumdrop snow mounds.
        if (lv.themeIndex == GameCatalog.GINGERBREAD_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.GINGER_COTTAGE, s * rand(19.2f, 21.8f), 0f, rand(-7.5f, 7.5f),
                        rand(1.0f, 1.28f), rotY = -s * 0.32f, variant = Random.nextInt(3), side = s
                    )
                )
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.SNOW_PINE, s * rand(15.8f, 18.4f), 0f, rand(-8f, 8f), rand(0.9f, 1.3f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.GIANT_LOLLIPOP, s * rand(15.4f, 17.8f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CANDY_FENCE, s * rand(12.6f, 13.6f), 0f, rand(-8f, 8f), rand(0.95f, 1.2f)))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.SNOW_MOUND, s * rand(13.8f, 15.6f), 0f, rand(-8f, 8f), rand(0.95f, 1.35f), variant = Random.nextInt(4)))
                }
                if (Random.nextFloat() < 0.35f) {
                    seg.scenery.add(SceneryObj(SceneryKind.SNOW_MOUND, s * rand(22f, 24.5f), 0f, rand(-7f, 7f), rand(1.4f, 1.9f), variant = Random.nextInt(4)))
                }
            }
        }

        // Neon Candy Arcade (level 261): a synthwave arcade with glowing cabinets, neon candy
        // canes, wireframe mountains, arcade floor buttons and glowing lollipops.
        if (lv.themeIndex == GameCatalog.NEON_ARCADE_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.ARCADE_CABINET, s * rand(15.6f, 17.8f), 0f, rand(-8f, 8f),
                        rand(1.0f, 1.3f), rotY = -s * 0.5f, variant = Random.nextInt(4), side = s
                    )
                )
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.NEON_CANE, s * rand(14.2f, 15.4f), 0f, rand(-8f, 8f), rand(0.95f, 1.25f)))
                }
                if (Random.nextFloat() < 0.85f) {
                    seg.scenery.add(SceneryObj(SceneryKind.WIRE_MOUNTAIN, s * rand(21f, 24.5f), 0f, rand(-8f, 8f), rand(1.0f, 1.45f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.ARCADE_PAD, s * rand(11.9f, 13.4f), 0f, rand(-8f, 8f), rand(0.95f, 1.25f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.NEON_LOLLIPOP, s * rand(13.4f, 15.2f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3)))
                }
            }
        }

        // Gummy Jungle (level 262): gummy bear statues, jellybean jungle trees, jello hills,
        // spotted mushrooms, jellybean border piles and a chocolate waterfall cliff.
        if (lv.themeIndex == GameCatalog.GUMMY_JUNGLE_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                if (Random.nextFloat() < 0.85f) {
                    seg.scenery.add(SceneryObj(SceneryKind.GUMMY_TREE, s * rand(16.8f, 19.6f), 0f, rand(-8f, 8f), rand(0.95f, 1.35f), rotY = -s * 0.2f, variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR_STATUE, s * rand(12.6f, 14.0f), 0f, rand(-8f, 8f), rand(1.05f, 1.35f), rotY = -s * 0.45f, variant = Random.nextInt(4), side = s))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.JELLO_HILL, s * rand(15.0f, 16.4f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.6f) {
                    seg.scenery.add(SceneryObj(SceneryKind.JUNGLE_MUSHROOM, s * rand(12.2f, 13.4f), 0f, rand(-8f, 8f), rand(0.85f, 1.2f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.45f) {
                    seg.scenery.add(SceneryObj(SceneryKind.JELLY_BEAN_ROW, s * 12.0f, 0f, rand(-6f, 6f), rand(0.9f, 1.15f), variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.3f) {
                    seg.scenery.add(SceneryObj(SceneryKind.JELLO_HILL, s * rand(21f, 23.5f), 0f, rand(-6f, 6f), rand(1.7f, 2.3f), variant = Random.nextInt(3)))
                }
            }
            if (Random.nextFloat() < 0.3f) {
                seg.scenery.add(SceneryObj(SceneryKind.JUNGLE_FALLS, 23f, 0f, rand(-4f, 4f), rand(1.1f, 1.45f), variant = Random.nextInt(2)))
            }
        }

        // Churro Canyon (level 263): churro cacti and columns, churro star sculptures, waffle
        // sandwich fences, churro stick piles and sugar-dusted canyon rocks.
        if (lv.themeIndex == GameCatalog.CHURRO_CANYON_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CHURRO_COLUMN, s * rand(18.2f, 22.5f), 0f, rand(-8f, 8f), rand(1.0f, 1.7f), variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CHURRO_CACTUS, s * rand(14.2f, 16.0f), 0f, rand(-8f, 8f), rand(0.95f, 1.3f), rotY = -s * 0.3f, variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.5f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CHURRO_STAR, s * rand(15.8f, 18.6f), 0f, rand(-8f, 8f), rand(1.1f, 1.6f), rotY = -s * 0.2f, variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.75f) {
                    seg.scenery.add(SceneryObj(SceneryKind.WAFFLE_FENCE, s * rand(11.9f, 12.8f), 0f, rand(-8f, 8f), rand(0.95f, 1.2f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CHURRO_PILE, s * rand(12.9f, 14.0f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(2)))
                }
                if (Random.nextFloat() < 0.6f) {
                    seg.scenery.add(SceneryObj(SceneryKind.GRAHAM_ROCK, s * rand(23f, 26f), 0f, rand(-6f, 6f), rand(1.3f, 1.9f), variant = Random.nextInt(3)))
                }
            }
        }

        // Pancake Hills (level 264): pancake stacks with syrup and butter, autumn trees, butter and
        // milk cubes, blueberry bushes and waffle fences.
        if (lv.themeIndex == GameCatalog.PANCAKE_HILLS_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.PANCAKE_STACK, s * rand(15.8f, 18.6f), 0f, rand(-8f, 8f), rand(1.0f, 1.5f), rotY = -s * 0.25f, variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.75f) {
                    seg.scenery.add(SceneryObj(SceneryKind.AUTUMN_TREE, s * rand(17.2f, 20.4f), 0f, rand(-8f, 8f), rand(0.95f, 1.35f), variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.WAFFLE_FENCE, s * rand(11.9f, 12.8f), 0f, rand(-8f, 8f), rand(0.9f, 1.15f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.BUTTER_CUBE, s * rand(12.9f, 14.3f), 0f, rand(-8f, 8f), rand(0.9f, 1.25f), variant = Random.nextInt(2)))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.BLUEBERRY_BUSH, s * rand(13.2f, 14.6f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(2)))
                }
                if (Random.nextFloat() < 0.5f) {
                    seg.scenery.add(SceneryObj(SceneryKind.PANCAKE_STACK, s * rand(22f, 25f), 0f, rand(-6f, 6f), rand(1.7f, 2.2f), variant = Random.nextInt(3), side = s))
                }
            }
        }

        // Cotton Candy Carnival (level 265): candy swirl posts, cotton candy trees, striped tents,
        // strings of fairy lights and swirled frosting puffs above pink and blue cloud banks.
        if (lv.themeIndex == GameCatalog.COTTON_CARNIVAL_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CANDY_SWIRL_POST, s * rand(11.6f, 12.3f), 0f, rand(-8f, 8f), rand(0.95f, 1.2f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.COTTON_TREE, s * rand(13.8f, 16.0f), 0f, rand(-8f, 8f), rand(0.95f, 1.35f), variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.5f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_TENT, s * rand(18f, 21f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), rotY = -s * 0.3f, variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_LIGHTS, s * rand(12.8f, 13.6f), 0f, rand(-8f, 8f), 1f, variant = 0, side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.COTTON_CLOUD, s * rand(14.6f, 19.5f), 0f, rand(-8f, 8f), rand(1.1f, 1.9f), variant = Random.nextInt(4)))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.SWIRL_PUFF, s * rand(12.9f, 13.9f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3)))
                }
            }
        }

        // Candy Cove Boardwalk (level 266): sandy islands with coral rocks, palm trees, pearls,
        // rock arches, jellyfish, beach umbrellas and striped swim rings on a turquoise sea.
        if (lv.themeIndex == GameCatalog.COVE_BOARDWALK_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.SEA_ISLAND, s * rand(14.6f, 16.4f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), rotY = -s * 0.15f, variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CORAL_ROCK, s * rand(16.2f, 18.4f), 0f, rand(-8f, 8f), rand(1.0f, 1.45f), rotY = -s * 0.25f, variant = Random.nextInt(4), side = s))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.PALM_TREE, s * rand(16.8f, 19.2f), 0f, rand(-8f, 8f), rand(1.0f, 1.5f), rotY = -s * 0.2f, variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.45f) {
                    seg.scenery.add(SceneryObj(SceneryKind.BEACH_UMBRELLA, s * rand(13.8f, 15.0f), 0f, rand(-8f, 8f), rand(0.95f, 1.2f), rotY = -s * 0.35f, variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.5f) {
                    seg.scenery.add(SceneryObj(SceneryKind.SWIM_RING, s * rand(10.2f, 12.2f), 0.1f, rand(-8f, 8f), rand(0.95f, 1.2f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.PEARL_CLUSTER, s * rand(13.2f, 14.4f), 0f, rand(-8f, 8f), rand(0.95f, 1.25f), variant = Random.nextInt(2), side = s))
                }
            }
            if (Random.nextFloat() < 0.28f) {
                seg.scenery.add(SceneryObj(SceneryKind.CORAL_ARCH, (if (Random.nextBoolean()) -1 else 1) * rand(19f, 22f), 0f, rand(-6f, 6f), rand(1.15f, 1.45f), rotY = 0.3f, side = 1))
            }
        }

        // Donut Factory (level 267): conveyor belts of donuts, mixing bowls with pink icing, donut
        // gears, icing tanks, glowing ovens, ceiling lamps, pipes and donut piles.
        if (lv.themeIndex == GameCatalog.DONUT_FACTORY_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.CONVEYOR_BELT, s * rand(13.6f, 15.2f), 0f, rand(-8f, 8f), rand(1.0f, 1.25f), rotY = 0f, variant = Random.nextInt(2), side = s))
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MIXING_BOWL, s * rand(15.8f, 17.4f), 0f, rand(-8f, 8f), rand(1.0f, 1.35f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.6f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FACTORY_GEAR, s * rand(18.2f, 20.6f), 0f, rand(-8f, 8f), rand(1.05f, 1.5f), rotY = -s * 0.3f, variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.ICING_TANK, s * rand(16.4f, 18.2f), 0f, rand(-8f, 8f), rand(1.0f, 1.35f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.45f) {
                    seg.scenery.add(SceneryObj(SceneryKind.DONUT_OVEN, s * rand(17.6f, 19.4f), 0f, rand(-8f, 8f), rand(1.1f, 1.45f), rotY = -s * 0.35f, variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.5f) {
                    seg.scenery.add(SceneryObj(SceneryKind.DONUT_PILE, s * rand(12.7f, 13.6f), 0f, rand(-8f, 8f), rand(0.9f, 1.15f), variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FACTORY_PIPE, s * rand(20.4f, 22.4f), 0f, rand(-6f, 6f), rand(1.0f, 1.45f), variant = Random.nextInt(2), side = s))
                }
            }
            seg.scenery.add(SceneryObj(SceneryKind.FACTORY_LAMP, 0f, 0f, 0f))
        }

        // Patisserie City (level 268): pastel townhouses, macaron towers, cream towers, teal street
        // lamps, macaron piles, waffle kiosks and distant pastry skyscrapers.
        if (lv.themeIndex == GameCatalog.PATISSERIE_CITY_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.PASTRY_BUILDING, s * rand(18.6f, 20.4f), 0f, rand(-8f, 8f), rand(1.0f, 1.35f), rotY = -s * 0.28f, variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.75f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MACARON_TOWER, s * rand(16.4f, 18.0f), 0f, rand(-8f, 8f), rand(1.0f, 1.45f), rotY = -s * 0.2f, variant = Random.nextInt(4), side = s))
                }
                if (Random.nextFloat() < 0.6f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CREAM_TOWER, s * rand(17.8f, 19.6f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.WAFFLE_KIOSK, s * rand(15.2f, 16.6f), 0f, rand(-8f, 8f), rand(0.95f, 1.25f), rotY = -s * 0.3f, variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.PASTRY_LAMP, s * rand(9.9f, 10.4f), 0f, rand(-8f, 8f), rand(0.95f, 1.1f), variant = 0, side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MACARON_PILE, s * rand(9.2f, 9.9f), 0f, rand(-8f, 8f), rand(0.95f, 1.15f), variant = Random.nextInt(4), side = s))
                }
                if (Random.nextFloat() < 0.4f) {
                    seg.scenery.add(SceneryObj(SceneryKind.PASTRY_SKYSCRAPER, s * rand(25f, 29f), 0f, rand(-8f, 8f), rand(1.2f, 1.7f), rotY = -s * 0.2f, variant = Random.nextInt(4), side = s))
                }
            }
        }


        // Frost Crystal Grotto (level 269): ice spires, lantern posts, snow pines, crystal clusters
        // and snowy ice arches along a frozen blue snowflake track.
        if (lv.themeIndex == GameCatalog.FROST_GROTTO_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.FROST_ICE_SPIRE, s * rand(18.5f, 21.5f), 0f, rand(-8f, 8f), rand(1.0f, 1.45f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FROST_SNOW_PINE, s * rand(15.8f, 18.2f), 0f, rand(-8f, 8f), rand(0.95f, 1.35f), variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.75f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FROST_CRYSTAL_CLUSTER, s * rand(13.2f, 15.0f), 0f, rand(-8f, 8f), rand(1.0f, 1.45f), variant = Random.nextInt(4)))
                }
                if (Random.nextFloat() < 0.75f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FROST_LANTERN_POST, s * rand(10.6f, 11.4f), 0f, rand(-8f, 8f), rand(0.95f, 1.1f), side = s))
                }
                if (Random.nextFloat() < 0.3f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FROST_ICE_ARCH, s * rand(22f, 25f), 0f, rand(-5f, 5f), rand(1.2f, 1.6f), rotY = -s * 0.25f))
                }
            }
        }

        // Cloud Kingdom (level 270): floating grass islands with waterfalls, rainbow arches, gold
        // star pillars, pastel balloons and a distant white-blue palace.
        if (lv.themeIndex == GameCatalog.CLOUD_KINGDOM_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.CLOUD_ISLAND, s * rand(20f, 23.5f), 0f, rand(-8f, 8f), rand(1.05f, 1.5f), rotY = -s * 0.2f, variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CLOUD_STAR_PILLAR, s * rand(10.8f, 11.6f), 0f, rand(-8f, 8f), rand(0.95f, 1.15f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CLOUD_RAINBOW_ARCH, s * rand(15.5f, 17.5f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), rotY = -s * 0.3f, variant = Random.nextInt(2)))
                }
                if (Random.nextFloat() < 0.5f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CLOUD_BALLOON, s * rand(16f, 22f), 8f + rand(0f, 5f), rand(-6f, 6f), rand(0.9f, 1.3f), variant = Random.nextInt(4)))
                }
                if (Random.nextFloat() < 0.3f) {
                    seg.scenery.add(SceneryObj(SceneryKind.CLOUD_PALACE, s * rand(24f, 28f), 0f, rand(-6f, 6f), rand(1.1f, 1.5f), variant = Random.nextInt(2)))
                }
            }
        }

        // Glowing Mushroom Grove (level 271): giant glowing mushrooms, lanterns, mossy logs,
        // waterfall cliffs and tall glowing forest trees.
        if (lv.themeIndex == GameCatalog.MUSHROOM_GROVE_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.MUSHROOM_GIANT, s * rand(14.5f, 17.5f), 0f, rand(-8f, 8f), rand(1.0f, 1.5f), variant = Random.nextInt(4)))
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MUSHROOM_TREE, s * rand(18f, 21f), 0f, rand(-8f, 8f), rand(1.0f, 1.45f), rotY = -s * 0.2f, variant = Random.nextInt(3)))
                }
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MUSHROOM_LANTERN, s * rand(10.8f, 11.6f), 0f, rand(-8f, 8f), rand(0.95f, 1.15f), side = s))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MUSHROOM_LOG, s * rand(12.6f, 14.2f), 0f, rand(-8f, 8f), rand(0.95f, 1.2f), rotY = -s * 0.25f, variant = Random.nextInt(2)))
                }
                if (Random.nextFloat() < 0.35f) {
                    seg.scenery.add(SceneryObj(SceneryKind.MUSHROOM_WATERFALL, s * rand(21f, 24f), 0f, rand(-5f, 5f), rand(1.1f, 1.5f), side = s))
                }
            }
        }

        // Rainbow Crystal Falls (level 272): crystal spires, floating islands with rainbow
        // waterfalls, crystal clusters and arched bridges.
        if (lv.themeIndex == GameCatalog.RAINBOW_FALLS_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.FALLS_CRYSTAL_SPIRE, s * rand(17.5f, 21f), 0f, rand(-8f, 8f), rand(1.05f, 1.5f), variant = Random.nextInt(4)))
                if (Random.nextFloat() < 0.8f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FALLS_CRYSTAL_CLUSTER, s * rand(13.0f, 15.2f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), variant = Random.nextInt(4)))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FALLS_ISLAND, s * rand(20f, 23.5f), 0f, rand(-7f, 7f), rand(1.05f, 1.45f), variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.55f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FALLS_RAINBOW_FALL, s * rand(22f, 25f), 0f, rand(-5f, 5f), rand(1.15f, 1.55f), side = s))
                }
                if (Random.nextFloat() < 0.3f) {
                    seg.scenery.add(SceneryObj(SceneryKind.FALLS_BRIDGE, s * rand(18f, 21f), 7f, rand(-6f, 6f), rand(1.0f, 1.3f), rotY = -s * 0.35f))
                }
            }
        }

        // Starlight Dreamland (level 273): cloud castles, moon gates, gold star pillars, sleeping
        // clouds and hanging golden stars in a pastel night sky.
        if (lv.themeIndex == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.STAR_CLOUD_CASTLE, s * rand(20f, 23.5f), 0f, rand(-8f, 8f), rand(1.05f, 1.5f), variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.85f) {
                    seg.scenery.add(SceneryObj(SceneryKind.STAR_PILLAR, s * rand(10.6f, 11.4f), 0f, rand(-8f, 8f), rand(0.95f, 1.15f), side = s))
                }
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.STAR_MOON_ARCH, s * rand(15.5f, 17.5f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), rotY = -s * 0.3f, variant = Random.nextInt(2)))
                }
                if (Random.nextFloat() < 0.6f) {
                    seg.scenery.add(SceneryObj(SceneryKind.STAR_SLEEP_CLOUD, s * rand(15f, 18f), 0f, rand(-7f, 7f), rand(1.0f, 1.35f), variant = Random.nextInt(2)))
                }
                if (Random.nextFloat() < 0.6f) {
                    seg.scenery.add(SceneryObj(SceneryKind.STAR_HANGING_STAR, s * rand(12.5f, 14.8f), 6f + rand(0f, 3f), rand(-8f, 8f), rand(0.85f, 1.15f), variant = Random.nextInt(3)))
                }
            }
        }

        // Celestial Guardian Temple (level 274): stone winged cat guardians, golden arches, glowing
        // rune blocks, hanging lanterns and floating temple ruins with waterfalls.
        if (lv.themeIndex == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX) {
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.TEMPLE_GUARDIAN, s * rand(18.5f, 21f), 0f, rand(-7f, 7f),
                        rand(1.05f, 1.4f), rotY = -s * 0.4f, variant = Random.nextInt(2), side = s
                    )
                )
                if (Random.nextFloat() < 0.7f) {
                    seg.scenery.add(SceneryObj(SceneryKind.TEMPLE_ARCH, s * rand(15.2f, 17.2f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), rotY = -s * 0.3f, variant = Random.nextInt(2)))
                }
                if (Random.nextFloat() < 0.75f) {
                    seg.scenery.add(SceneryObj(SceneryKind.TEMPLE_RUNE_BLOCK, s * rand(11.2f, 12.4f), 0f, rand(-8f, 8f), rand(0.95f, 1.15f), variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.65f) {
                    seg.scenery.add(SceneryObj(SceneryKind.TEMPLE_LANTERN, s * rand(13.2f, 14.6f), 3.2f + rand(0f, 2f), rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(2), side = s))
                }
                if (Random.nextFloat() < 0.45f) {
                    seg.scenery.add(SceneryObj(SceneryKind.TEMPLE_ISLAND, s * rand(22f, 25.5f), 0f, rand(-6f, 6f), rand(1.1f, 1.5f), variant = Random.nextInt(3), side = s))
                }
                if (Random.nextFloat() < 0.25f) {
                    seg.scenery.add(SceneryObj(SceneryKind.TEMPLE_PORTAL, s * rand(23f, 26f), 3f, rand(-4f, 4f), rand(1.1f, 1.4f), rotY = -s * 0.25f))
                }
            }
        }

        // The 28 illustrated worlds added in the later level sets need their own 3D landmarks.
        // Festival routes below have a separate art direction, so they are intentionally excluded.
        if (lv.themeIndex in GameCatalog.NEW_SETS_THEME_FIRST..80 && !GameCatalog.isFestivalLevel(lv.index)) {
            for (s in intArrayOf(-1, 1)) {
                fun addLandmark(
                    kind: SceneryKind,
                    near: Float,
                    far: Float,
                    y: Float = 0f,
                    minScale: Float = 0.9f,
                    maxScale: Float = 1.3f,
                    variants: Int = 4
                ) {
                    seg.scenery.add(
                        SceneryObj(
                            kind,
                            s * rand(near, far),
                            y,
                            rand(-7f, 7f),
                            rand(minScale, maxScale),
                            variant = Random.nextInt(variants),
                            side = s
                        )
                    )
                }

                when (lv.themeIndex) {
                    53 -> { // Chocolate Factory
                        addLandmark(SceneryKind.FACTORY_GEAR, 17f, 21f, 3f, 1.0f, 1.35f, 3)
                        addLandmark(SceneryKind.CONVEYOR_BELT, 12f, 15f, 0f, 0.9f, 1.2f, 2)
                        addLandmark(SceneryKind.ICING_TANK, 22f, 25f, 0f, 0.9f, 1.2f, 2)
                    }
                    54 -> { // Gingerbread Galaxy
                        addLandmark(SceneryKind.GINGER_COTTAGE, 18f, 22f, 0f, 1.0f, 1.35f, 3)
                        addLandmark(SceneryKind.STAR_HANGING_STAR, 11f, 15f, 6f, 0.9f, 1.2f, 3)
                    }
                    55 -> { // Golden Dragon Palace
                        addLandmark(SceneryKind.TEMPLE_GUARDIAN, 18f, 22f, 0f, 1.0f, 1.3f, 3)
                        addLandmark(SceneryKind.TEMPLE_ARCH, 11f, 15f, 0f, 1.0f, 1.3f, 2)
                    }
                    56 -> { // Gummy Rainbow Road
                        addLandmark(SceneryKind.GUMMY_TREE, 17f, 21f, 0f, 1.0f, 1.4f, 4)
                        addLandmark(SceneryKind.CANDY_SWIRL_POST, 11f, 15f, 0f, 0.9f, 1.2f, 2)
                    }
                    57 -> { // Crystal Kingdom
                        addLandmark(SceneryKind.CRYSTAL_CAVE_WALL, 19f, 23f, 0f, 1.0f, 1.35f, 4)
                        addLandmark(SceneryKind.CRYSTAL_CLUSTER, 12f, 16f, 0f, 1.0f, 1.4f, 4)
                    }
                    58 -> { // Neon Star Road
                        addLandmark(SceneryKind.ARCADE_CABINET, 17f, 21f, 0f, 1.0f, 1.35f, 4)
                        addLandmark(SceneryKind.NEON_LOLLIPOP, 11f, 15f, 0f, 0.9f, 1.2f, 4)
                    }
                    59 -> { // Ice Cream Sundae
                        addLandmark(SceneryKind.ICE_CREAM_SUNDAE, 18f, 22f, 0f, 1.0f, 1.35f, 3)
                        addLandmark(SceneryKind.BALLOON, 11f, 15f, 9f, 0.9f, 1.25f, 3)
                    }
                    60 -> { // Carnival Pier
                        addLandmark(SceneryKind.CARNIVAL_TENT, 18f, 22f, 0f, 1.0f, 1.35f, 4)
                        addLandmark(SceneryKind.CARNIVAL_LIGHTS, 11f, 15f, 5f, 0.9f, 1.25f, 3)
                    }
                    61 -> { // Lava Caverns
                        addLandmark(SceneryKind.VOLCANO, 18f, 22f, 0f, 0.9f, 1.2f, 3)
                        addLandmark(SceneryKind.GRAHAM_ROCK, 11f, 15f, 0f, 0.9f, 1.2f, 3)
                    }
                    62 -> { // Coral Reef Palace
                        addLandmark(SceneryKind.CORAL_ARCH, 18f, 22f, 0f, 1.0f, 1.35f, 3)
                        addLandmark(SceneryKind.PEARL_CLUSTER, 11f, 15f, 0f, 0.9f, 1.2f, 3)
                    }
                    63 -> { // Jungle Temple
                        addLandmark(SceneryKind.JUNGLE_MUSHROOM, 17f, 21f, 0f, 0.9f, 1.25f, 3)
                        addLandmark(SceneryKind.TEMPLE_ARCH, 11f, 15f, 0f, 0.95f, 1.25f, 2)
                    }
                    64 -> { // Starlit Sky Islands
                        addLandmark(SceneryKind.STAR_CLOUD_CASTLE, 18f, 22f, 2f, 1.0f, 1.3f, 3)
                        addLandmark(SceneryKind.STAR_HANGING_STAR, 11f, 15f, 6f, 0.9f, 1.2f, 3)
                    }
                    65 -> { // Amethyst Caverns
                        addLandmark(SceneryKind.CRYSTAL_CAVE_WALL, 19f, 23f, 0f, 1.0f, 1.4f, 4)
                        addLandmark(SceneryKind.CRYSTAL_CLUSTER, 12f, 16f, 0f, 1.0f, 1.4f, 4)
                    }
                    66 -> { // Frozen Aurora Bridge
                        addLandmark(SceneryKind.FROST_ICE_SPIRE, 18f, 22f, 0f, 1.0f, 1.4f, 4)
                        addLandmark(SceneryKind.FROST_ICE_ARCH, 11f, 15f, 0f, 0.9f, 1.25f, 3)
                    }
                    67 -> { // Jungle Waterfall Temple
                        addLandmark(SceneryKind.JUNGLE_FALLS, 19f, 23f, 0f, 1.1f, 1.45f, 2)
                        addLandmark(SceneryKind.TEMPLE_GUARDIAN, 12f, 16f, 0f, 0.9f, 1.25f, 3)
                    }
                    68 -> { // Sunken Pearl Palace
                        addLandmark(SceneryKind.CORAL_ARCH, 18f, 22f, 0f, 1.0f, 1.35f, 3)
                        addLandmark(SceneryKind.JELLYFISH, 11f, 15f, 4f, 0.9f, 1.2f, 3)
                    }
                    69 -> { // Sakura Shrine Bridge
                        addLandmark(SceneryKind.CHERRY_DECOR, 14f, 18f, 1f, 1.0f, 1.35f, 4)
                        addLandmark(SceneryKind.TEMPLE_ARCH, 20f, 23f, 0f, 0.9f, 1.2f, 2)
                    }
                    70 -> { // Dragonfire Lava Bridge
                        addLandmark(SceneryKind.VOLCANO, 18f, 22f, 0f, 0.9f, 1.2f, 3)
                        addLandmark(SceneryKind.RUN_BRIDGE_SUPPORT, 11f, 15f, 0f, 0.9f, 1.2f, 3)
                    }
                    71 -> { // Golden Sky Temple
                        addLandmark(SceneryKind.TEMPLE_GUARDIAN, 18f, 22f, 0f, 1.0f, 1.35f, 3)
                        addLandmark(SceneryKind.TEMPLE_PORTAL, 11f, 15f, 2f, 0.9f, 1.25f, 3)
                    }
                    72 -> { // Moonlit Star Stairway
                        addLandmark(SceneryKind.STAR_MOON_ARCH, 18f, 22f, 3f, 1.0f, 1.3f, 3)
                        addLandmark(SceneryKind.STAR_PILLAR, 11f, 15f, 0f, 0.9f, 1.2f, 2)
                    }
                    73 -> { // Rainbow Crystal Falls
                        addLandmark(SceneryKind.FALLS_CRYSTAL_SPIRE, 18f, 22f, 0f, 1.0f, 1.4f, 4)
                        addLandmark(SceneryKind.FALLS_RAINBOW_FALL, 11f, 15f, 0f, 1.0f, 1.3f, 2)
                    }
                    74 -> { // Glowing Mushroom Grove
                        addLandmark(SceneryKind.MUSHROOM_GIANT, 17f, 21f, 0f, 1.0f, 1.4f, 4)
                        addLandmark(SceneryKind.MUSHROOM_WATERFALL, 11f, 15f, 0f, 1.0f, 1.3f, 2)
                    }
                    75 -> { // Rainbow Arch Clouds
                        addLandmark(SceneryKind.CLOUD_RAINBOW_ARCH, 18f, 22f, 3f, 1.0f, 1.3f, 3)
                        addLandmark(SceneryKind.CLOUD_ISLAND, 11f, 15f, 0f, 1.0f, 1.35f, 3)
                    }
                    76 -> { // Pink Crystal Castle
                        addLandmark(SceneryKind.CRYSTAL_CLUSTER, 17f, 21f, 0f, 1.0f, 1.4f, 4)
                        addLandmark(SceneryKind.CANDY_BUILDING, 11f, 15f, 0f, 1.0f, 1.35f, 4)
                    }
                    77 -> { // Candy Rainbow Road
                        addLandmark(SceneryKind.GIANT_LOLLIPOP, 17f, 21f, 0f, 1.0f, 1.4f, 3)
                        addLandmark(SceneryKind.CANDY_SWIRL_POST, 11f, 15f, 0f, 0.9f, 1.2f, 2)
                    }
                    78 -> { // Golden Dragon Gate
                        addLandmark(SceneryKind.TEMPLE_ARCH, 18f, 22f, 0f, 1.0f, 1.3f, 2)
                        addLandmark(SceneryKind.TEMPLE_PORTAL, 11f, 15f, 2f, 0.9f, 1.25f, 3)
                    }
                    79 -> { // Violet Crystal Cavern
                        addLandmark(SceneryKind.CRYSTAL_CAVE_WALL, 19f, 23f, 0f, 1.0f, 1.4f, 4)
                        addLandmark(SceneryKind.FROST_CRYSTAL_CLUSTER, 12f, 16f, 0f, 0.95f, 1.35f, 4)
                    }
                    80 -> { // Ringed Galaxy Planets
                        addLandmark(SceneryKind.STAR_MOON_ARCH, 18f, 22f, 3f, 1.0f, 1.3f, 3)
                        addLandmark(SceneryKind.STAR_CLOUD_CASTLE, 11f, 15f, 2f, 0.9f, 1.25f, 3)
                    }
                }

                // Add one extra signature prop on alternating segments. This raises the
                // landmark variety without doubling the scenery workload on every segment.
                val segmentOrdinal = Math.round(-seg.z / PhysicsConfig.SEG_LEN)
                if (Math.floorMod(segmentOrdinal, 2) == 0) {
                    newSetAccentKind(lv.themeIndex)?.let { accent ->
                        addLandmark(accent, 10f, 14f, 0f, 0.85f, 1.1f, 3)
                    }
                }
            }
        }

        // Original worlds receive a restrained signature landmark every fourth segment.
        // This gives every older level a recognizable silhouette without crowding the road.
        if (!newTheme && !GameCatalog.isHalloweenLevel(lv.index) && !GameCatalog.isChristmasLevel(lv.index)) {
            val segmentOrdinal = Math.round(-seg.z / PhysicsConfig.SEG_LEN)
            if (Math.floorMod(segmentOrdinal, 4) == 0) {
                classicThemeAccentKind(lv.themeIndex)?.let { accent ->
                    val side = sideSign()
                    seg.scenery.add(
                        SceneryObj(
                            accent,
                            side * rand(18.5f, 22f),
                            2.4f,
                            rand(-7f, 7f),
                            rand(0.78f, 0.98f),
                            side = side,
                            variant = Math.floorMod(lv.themeIndex, 4)
                        )
                    )
                }
            }
        }

        // Halloween environments use dedicated renderer-supported 3D props on the route edges.
        // The graveyard has crooked gingerbread mausoleums, fences and moonlit candy trees.
        when (lv.themeIndex) {
            GameCatalog.GRAVEYARD_THEME_INDEX -> {
                for (s in intArrayOf(-1, 1)) {
                    seg.scenery.add(SceneryObj(SceneryKind.GINGER_HOUSE, s * rand(18f, 22f), 0f, rand(-8f, 8f), rand(1.0f, 1.35f), rotY = -s * 0.25f, variant = Random.nextInt(3), side = s))
                    if (Random.nextFloat() < 0.8f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_FENCE, s * rand(11f, 14f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                    if (Random.nextFloat() < 0.7f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_TREE, s * rand(15f, 18f), 0f, rand(-8f, 8f), rand(0.9f, 1.25f), variant = Random.nextInt(3), side = s))
                    if (Random.nextFloat() < 0.55f) seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR_STATUE, s * rand(20f, 23f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                }
            }
            // Ghoul village: glowing slime hills, crooked candy houses and lollipop-tree silhouettes.
            GameCatalog.GHOUL_VILLAGE_THEME_INDEX -> {
                for (s in intArrayOf(-1, 1)) {
                    seg.scenery.add(SceneryObj(SceneryKind.GINGER_HOUSE, s * rand(17f, 21f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), rotY = -s * 0.3f, variant = Random.nextInt(4), side = s))
                    if (Random.nextFloat() < 0.85f) seg.scenery.add(SceneryObj(SceneryKind.LOLLIPOP_TREE, s * rand(12f, 16f), 0f, rand(-8f, 8f), rand(0.9f, 1.3f), variant = Random.nextInt(4), side = s))
                    if (Random.nextFloat() < 0.65f) seg.scenery.add(SceneryObj(SceneryKind.JELLO_HILL, s * rand(10f, 13f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                    if (Random.nextFloat() < 0.5f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_FENCE, s * rand(20f, 23f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                }
            }
            // Phantom carnival: striped big tops, string lights and moving fairground decorations.
            GameCatalog.PHANTOM_CARNIVAL_THEME_INDEX -> {
                for (s in intArrayOf(-1, 1)) {
                    seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_TENT, s * rand(19f, 23f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), rotY = -s * 0.25f, variant = Random.nextInt(4), side = s))
                    if (Random.nextFloat() < 0.9f) seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_LIGHTS, s * rand(11f, 15f), 4f + rand(0f, 2f), rand(-8f, 8f), rand(0.9f, 1.25f), variant = Random.nextInt(3), side = s))
                    if (Random.nextFloat() < 0.65f) seg.scenery.add(SceneryObj(SceneryKind.FAIRY_LIGHTS, s * rand(15f, 18f), 6f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                    if (Random.nextFloat() < 0.45f) seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR_STATUE, s * rand(22f, 25f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                }
            }
            // Crystal crypt mine: glowing cave walls, crystal clusters, mine machinery and railside lamps.
            GameCatalog.CRYSTAL_CRYPT_THEME_INDEX -> {
                for (s in intArrayOf(-1, 1)) {
                    seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CAVE_WALL, s * rand(19f, 23f), 0f, rand(-8f, 8f), rand(1.0f, 1.35f), variant = Random.nextInt(4), side = s))
                    if (Random.nextFloat() < 0.9f) seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, s * rand(12f, 16f), 0f, rand(-8f, 8f), rand(1.0f, 1.4f), variant = Random.nextInt(4), side = s))
                    if (Random.nextFloat() < 0.55f) seg.scenery.add(SceneryObj(SceneryKind.FACTORY_GEAR, s * rand(17f, 20f), 2f + rand(0f, 3f), rand(-8f, 8f), rand(0.9f, 1.25f), variant = Random.nextInt(3), side = s))
                    if (Random.nextFloat() < 0.5f) seg.scenery.add(SceneryObj(SceneryKind.CONVEYOR_BELT, s * rand(14f, 17f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(2), side = s))
                }
            }
        }

        // Design-picture worlds (themes 85-96): scenery inside the playable level matches
        // Solo's design images, built from renderer-supported 3D props, not banner pictures.
        if (lv.themeIndex in GameCatalog.DESIGN_THEME_FIRST until (GameCatalog.FOOD_THEME_FIRST + GameCatalog.FOOD_THEME_COUNT)) {
            val designProps: List<SceneryKind> = when (lv.themeIndex) {
                GameCatalog.MARIGOLD_FESTIVAL_THEME_INDEX -> listOf(SceneryKind.LANTERN_STRING, SceneryKind.CANDY_TREE, SceneryKind.FAIRY_LIGHTS, SceneryKind.CANDY_FENCE)
                GameCatalog.LANTERN_FESTIVAL_THEME_INDEX -> listOf(SceneryKind.LANTERN_STRING, SceneryKind.FAIRY_LIGHTS, SceneryKind.TEMPLE_LANTERN, SceneryKind.CANDY_BUILDING)
                GameCatalog.ICE_CASTLE_THEME_INDEX -> listOf(SceneryKind.FROST_ICE_SPIRE, SceneryKind.FROST_ICE_ARCH, SceneryKind.SNOW_PINE, SceneryKind.FROST_CRYSTAL_CLUSTER)
                GameCatalog.TOY_WORKSHOP_THEME_INDEX -> listOf(SceneryKind.FACTORY_GEAR, SceneryKind.CONVEYOR_BELT, SceneryKind.GINGER_COTTAGE, SceneryKind.GIANT_LOLLIPOP)
                GameCatalog.HOLIDAY_TRAIN_THEME_INDEX -> listOf(SceneryKind.MONORAIL, SceneryKind.SNOW_PINE, SceneryKind.GINGER_COTTAGE, SceneryKind.FAIRY_LIGHTS)
                GameCatalog.STORYBOOK_SKY_THEME_INDEX -> listOf(SceneryKind.CLOUD_ISLAND, SceneryKind.STAR_HANGING_STAR, SceneryKind.CLOUD_PALACE, SceneryKind.BALLOON)
                GameCatalog.BAMBOO_FOREST_THEME_INDEX -> listOf(SceneryKind.GUMMY_TREE, SceneryKind.TEMPLE_LANTERN, SceneryKind.JUNGLE_MUSHROOM, SceneryKind.CANDY_FENCE)
                GameCatalog.DESERT_OASIS_THEME_INDEX -> listOf(SceneryKind.PALM_TREE, SceneryKind.CHURRO_CACTUS, SceneryKind.SEA_ISLAND, SceneryKind.GRAHAM_ROCK)
                GameCatalog.AUTUMN_MAPLE_THEME_INDEX -> listOf(SceneryKind.AUTUMN_TREE, SceneryKind.PANCAKE_STACK, SceneryKind.CANDY_FENCE, SceneryKind.BLUEBERRY_BUSH)
                GameCatalog.PIRATE_COVE_THEME_INDEX -> listOf(SceneryKind.PALM_TREE, SceneryKind.CORAL_ROCK, SceneryKind.SEA_ISLAND, SceneryKind.BEACH_UMBRELLA)
                GameCatalog.SNOWY_HILLS_THEME_INDEX -> listOf(SceneryKind.SNOW_PINE, SceneryKind.SNOW_MOUND, SceneryKind.GINGER_COTTAGE, SceneryKind.GIANT_LOLLIPOP)
                GameCatalog.NEON_CITY_THEME_INDEX -> listOf(SceneryKind.SKYSCRAPER, SceneryKind.NEON_CANE, SceneryKind.STREET_LAMP, SceneryKind.ARCADE_CABINET)
                97 -> listOf(SceneryKind.FAST_FOOD, SceneryKind.CANDY_BUILDING, SceneryKind.STREET_LAMP, SceneryKind.CANDY_FENCE) // Pizza Party
                98 -> listOf(SceneryKind.BOBA_STALL, SceneryKind.LANTERN_STRING, SceneryKind.CORAL_ROCK, SceneryKind.CANDY_FENCE) // Sushi Roll
                99 -> listOf(SceneryKind.CHURRO_CACTUS, SceneryKind.CARNIVAL_LIGHTS, SceneryKind.CANDY_BUILDING, SceneryKind.CANDY_FENCE) // Taco Fiesta
                100 -> listOf(SceneryKind.ARCADE_CABINET, SceneryKind.FAIRY_LIGHTS, SceneryKind.CANDY_BUILDING, SceneryKind.GIANT_LOLLIPOP) // Popcorn Movie
                101 -> listOf(SceneryKind.BALLOON, SceneryKind.COTTON_TREE, SceneryKind.SWIRL_PUFF, SceneryKind.CANDY_SWIRL_POST) // Bubble Gum
                102 -> listOf(SceneryKind.GUMMY_TREE, SceneryKind.JELLO_HILL, SceneryKind.JUNGLE_MUSHROOM, SceneryKind.CANDY_FENCE) // Sour Candy
                103 -> listOf(SceneryKind.CRYSTAL_CLUSTER, SceneryKind.CRYSTAL_CAVE_WALL, SceneryKind.FROST_CRYSTAL_CLUSTER, SceneryKind.GIANT_LOLLIPOP) // Rock Candy
                104 -> listOf(SceneryKind.JELLY_BEAN_ROW, SceneryKind.GUMMY_BEAR_STATUE, SceneryKind.WATERFALL, SceneryKind.GUMMY_TREE) // Jellybean
                105 -> listOf(SceneryKind.GIANT_LOLLIPOP, SceneryKind.LOLLIPOP_TREE, SceneryKind.CANDY_SWIRL_POST, SceneryKind.LOLLIPOP_DECOR) // Lollipop
                106 -> listOf(SceneryKind.WATERFALL, SceneryKind.GRAHAM_ROCK, SceneryKind.CANDY_TREE, SceneryKind.CANDY_FENCE) // Caramel
                107 -> listOf(SceneryKind.WAFFLE_FENCE, SceneryKind.GRAHAM_ROCK, SceneryKind.CANDY_FENCE, SceneryKind.CANDY_TREE) // Pretzel
                else -> listOf(SceneryKind.CANDY_TREE, SceneryKind.GUMMY_BEAR_STATUE, SceneryKind.FAIRY_LIGHTS, SceneryKind.CANDY_FENCE) // Honeycomb Hive
            }
            for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(designProps[0], s * rand(17f, 21f), if (designProps[0] == SceneryKind.LANTERN_STRING || designProps[0] == SceneryKind.CLOUD_ISLAND) 4f else 0f, rand(-8f, 8f), rand(1.0f, 1.35f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.85f) seg.scenery.add(SceneryObj(designProps[1], s * rand(12f, 16f), 0f, rand(-8f, 8f), rand(0.9f, 1.3f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.65f) seg.scenery.add(SceneryObj(designProps[2], s * rand(20f, 24f), 0f, rand(-8f, 8f), rand(0.9f, 1.25f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.5f) seg.scenery.add(SceneryObj(designProps[3], s * rand(11f, 14f), 0f, rand(-8f, 8f), rand(0.85f, 1.15f), variant = Random.nextInt(4), side = s))
            }
        }

        // Wonderland sequel stages add distinct route-side set dressing using renderer-supported meshes.
        when (GameCatalog.halloweenStyle(lv.index)) {
            4 -> for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.CUPCAKE_HOUSE, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.35f), rotY = -s * 0.3f, variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.8f) seg.scenery.add(SceneryObj(SceneryKind.FAIRY_LIGHTS, s * rand(12f, 16f), 5f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.55f) seg.scenery.add(SceneryObj(SceneryKind.CUPCAKE, s * rand(10f, 13f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
            }
            5 -> for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.CANDY_TREE, s * rand(17f, 21f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.8f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_FENCE, s * rand(12f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.6f) seg.scenery.add(SceneryObj(SceneryKind.JUNGLE_MUSHROOM, s * rand(20f, 23f), 0f, rand(-7f, 7f), rand(0.9f, 1.3f), variant = Random.nextInt(3), side = s))
            }
            6 -> for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.FACTORY_GEAR, s * rand(16f, 20f), 2f + rand(0f, 3f), rand(-7f, 7f), rand(1.0f, 1.35f), variant = Random.nextInt(3), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.CONVEYOR_BELT, s * rand(12f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(2), side = s))
                if (Random.nextFloat() < 0.65f) seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_LIGHTS, s * rand(20f, 23f), 4f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
            }
            7 -> for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CAVE_WALL, s * rand(19f, 23f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = Random.nextInt(4), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, s * rand(12f, 16f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.5f) seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR_STATUE, s * rand(22f, 25f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
            }
        }

        // Christmas picture stages: each route has its own landmark silhouettes and snow dressing.
        when (GameCatalog.christmasStyle(lv.index)) {
            0 -> for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.GINGER_COTTAGE, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.05f, 1.4f), rotY = -s * 0.3f, variant = Random.nextInt(3), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.SNOW_PINE, s * rand(14f, 18f), 0f, rand(-8f, 8f), rand(0.9f, 1.35f), variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.8f) seg.scenery.add(SceneryObj(SceneryKind.CANDY_FENCE, s * rand(11f, 14f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.7f) seg.scenery.add(SceneryObj(SceneryKind.FAIRY_LIGHTS, s * rand(20f, 23f), 5f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
            }
            1 -> for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.MONORAIL, s * rand(20f, 23f), 2.5f, rand(-8f, 8f), rand(1.0f, 1.35f), rotY = -s * 0.18f, variant = Random.nextInt(3), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.SNOW_PINE, s * rand(14f, 17f), 0f, rand(-8f, 8f), rand(0.9f, 1.25f), variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.7f) seg.scenery.add(SceneryObj(SceneryKind.GIANT_LOLLIPOP, s * rand(11f, 14f), 0f, rand(-8f, 8f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.5f) seg.scenery.add(SceneryObj(SceneryKind.GINGER_COTTAGE, s * rand(22f, 24f), 0f, rand(-7f, 7f), rand(0.9f, 1.15f), variant = Random.nextInt(3), side = s))
            }
            2 -> for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.FACTORY_GEAR, s * rand(16f, 19f), 2f + rand(0f, 3f), rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.CONVEYOR_BELT, s * rand(12f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(2), side = s))
                if (Random.nextFloat() < 0.7f) seg.scenery.add(SceneryObj(SceneryKind.MIXING_BOWL, s * rand(20f, 23f), 0f, rand(-7f, 7f), rand(0.9f, 1.25f), variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.6f) seg.scenery.add(SceneryObj(SceneryKind.ICING_TANK, s * rand(21f, 24f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(2), side = s))
            }
            3 -> for (s in intArrayOf(-1, 1)) {
                seg.scenery.add(SceneryObj(SceneryKind.FROST_ICE_SPIRE, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = Random.nextInt(4), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.FROST_CRYSTAL_CLUSTER, s * rand(12f, 16f), 0f, rand(-7f, 7f), rand(0.95f, 1.35f), variant = Random.nextInt(4), side = s))
                if (Random.nextFloat() < 0.7f) seg.scenery.add(SceneryObj(SceneryKind.FROST_SNOW_PINE, s * rand(21f, 24f), 0f, rand(-7f, 7f), rand(0.9f, 1.25f), variant = Random.nextInt(3), side = s))
                if (Random.nextFloat() < 0.5f) seg.scenery.add(SceneryObj(SceneryKind.FROST_LANTERN_POST, s * rand(10f, 13f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
            }
        }

        // New themed routes: use renderer-supported landmark meshes and route-side props.
        when (GameCatalog.festivalStyle(lv.index)) {
            in 0..19 -> {
                val style = GameCatalog.festivalStyle(lv.index)
                for (s in intArrayOf(-1, 1)) {
                    when (style) {
                        0 -> { // Rainbow Gummy Galaxy
                            seg.scenery.add(SceneryObj(SceneryKind.STAR_CLOUD_CASTLE, s * rand(18f, 22f), 2f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.STAR_HANGING_STAR, s * rand(11f, 15f), 4f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        1 -> { // Chocolate Volcano
                            seg.scenery.add(SceneryObj(SceneryKind.VOLCANO, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.GRAHAM_ROCK, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        2 -> { // Donut Dreamland
                            seg.scenery.add(SceneryObj(SceneryKind.DONUT_OVEN, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.DONUT_PILE, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        3 -> { // Cupcake Castle
                            seg.scenery.add(SceneryObj(SceneryKind.CUPCAKE_HOUSE, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.35f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.CUPCAKE, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
                        }
                        4 -> { // Strawberry Paradise
                            seg.scenery.add(SceneryObj(SceneryKind.CHERRY_DECOR, s * rand(14f, 19f), 1f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.JELLO_HILL, s * rand(20f, 23f), 0f, rand(-7f, 7f), rand(0.8f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        5 -> { // Crystal Candy Kingdom
                            seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, s * rand(14f, 18f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CAVE_WALL, s * rand(20f, 23f), 0f, rand(-7f, 7f), rand(0.9f, 1.3f), variant = Random.nextInt(4), side = s))
                        }
                        6 -> { // Midnight Candy City
                            seg.scenery.add(SceneryObj(SceneryKind.SKYSCRAPER, s * rand(19f, 23f), 0f, rand(-7f, 7f), rand(1.0f, 1.35f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.STREET_LAMP, s * rand(11f, 14f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), side = s))
                        }
                        7 -> { // Haunted Pumpkin Valley
                            seg.scenery.add(SceneryObj(SceneryKind.AUTUMN_TREE, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.CRITTER, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
                        }
                        8 -> { // Frozen Marshmallow Mountain
                            seg.scenery.add(SceneryObj(SceneryKind.MARSHMALLOW_GEYSER, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.FROST_SNOW_PINE, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        9 -> { // Rainbow Sky Highway
                            seg.scenery.add(SceneryObj(SceneryKind.CLOUD_RAINBOW_ARCH, s * rand(18f, 22f), 3f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.CLOUD_BALLOON, s * rand(11f, 15f), 3f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        10 -> { // Lollipop Wonderland
                            seg.scenery.add(SceneryObj(SceneryKind.GIANT_LOLLIPOP, s * rand(17f, 21f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.LOLLIPOP_TREE, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
                        }
                        11 -> { // Gummy Bear Kingdom
                            seg.scenery.add(SceneryObj(SceneryKind.GUMMY_BEAR_STATUE, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.GUMMY_TREE, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
                        }
                        12 -> { // Radioactive Candy Wasteland
                            seg.scenery.add(SceneryObj(SceneryKind.WIRE_MOUNTAIN, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.NEON_CANE, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        13 -> { // Pirate Candy Islands
                            seg.scenery.add(SceneryObj(SceneryKind.SEA_ISLAND, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.PALM_TREE, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        14 -> { // Cosmic Sugar Nebula
                            seg.scenery.add(SceneryObj(SceneryKind.STAR_MOON_ARCH, s * rand(18f, 22f), 3f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.STAR_HANGING_STAR, s * rand(11f, 15f), 4f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        15 -> { // Sakura Candy Garden
                            seg.scenery.add(SceneryObj(SceneryKind.CHERRY_DECOR, s * rand(14f, 19f), 1f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.AUTUMN_TREE, s * rand(20f, 23f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = 1, side = s))
                        }
                        16 -> { // Royal Sugar Palace
                            seg.scenery.add(SceneryObj(SceneryKind.CANDY_BUILDING, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.35f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.GATE, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = 78, side = s))
                        }
                        17 -> { // Frozen Crystal Labyrinth
                            seg.scenery.add(SceneryObj(SceneryKind.FROST_CRYSTAL_CLUSTER, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.FROST_ICE_ARCH, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                        18 -> { // Candy Carnival Extreme
                            seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_TENT, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(4), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_LIGHTS, s * rand(11f, 15f), 4f, rand(-7f, 7f), rand(0.9f, 1.2f), side = s))
                        }
                        else -> { // Celestial Candy Paradise
                            seg.scenery.add(SceneryObj(SceneryKind.TEMPLE_GUARDIAN, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.3f), variant = Random.nextInt(3), side = s))
                            seg.scenery.add(SceneryObj(SceneryKind.TEMPLE_PORTAL, s * rand(11f, 15f), 2f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(3), side = s))
                        }
                    }
                }
            }
            20 -> for (s in intArrayOf(-1, 1)) {
                // Lantern festival: red lantern strings, dragon-palace silhouettes and lucky-gold decor.
                seg.scenery.add(SceneryObj(SceneryKind.LANTERN_STRING, s * 12f, 5f, rand(-7f, 7f), rand(0.9f, 1.2f), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.CANDY_BUILDING, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.35f), variant = Random.nextInt(4), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.CHERRY_DECOR, s * rand(11f, 15f), 1f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = Random.nextInt(4), side = s))
            }
            21 -> for (s in intArrayOf(-1, 1)) {
                // Marigold fiesta: papel-picado colour, flower arches and sugar-skull-like candy props.
                seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_LIGHTS, s * 12f, 5f, rand(-7f, 7f), rand(0.9f, 1.2f), side = s))
                seg.scenery.add(SceneryObj(SceneryKind.AUTUMN_TREE, s * rand(18f, 22f), 0f, rand(-7f, 7f), rand(1.0f, 1.4f), variant = 3, side = s))
                seg.scenery.add(SceneryObj(SceneryKind.CRITTER, s * rand(11f, 15f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = 2, side = s))
                if (Random.nextFloat() < 0.65f) seg.scenery.add(SceneryObj(SceneryKind.CARNIVAL_TENT, s * rand(21f, 24f), 0f, rand(-7f, 7f), rand(0.9f, 1.2f), variant = 2, side = s))
            }
        }

        // Mixed-biome set dressing: each segment can borrow props from a neighboring world.
        // These use existing renderer-supported scenery pieces, so no placeholder art is needed.
        // The 22 art-directed stages keep their own scenery set; do not inject unrelated biome props.
        if (!GameCatalog.isFestivalLevel(lv.index) && Random.nextFloat() < 0.48f) {
            when (Random.nextInt(6)) {
                0 -> seg.scenery.add(SceneryObj(SceneryKind.VOLCANO, sideSign() * rand(17f, 22f), 0f, rand(-7f, 7f), rand(0.75f, 1.15f), variant = Random.nextInt(3)))
                1 -> seg.scenery.add(SceneryObj(SceneryKind.JUNGLE_MUSHROOM, sideSign() * rand(13f, 18f), 0f, rand(-7f, 7f), rand(0.8f, 1.2f), variant = Random.nextInt(3)))
                2 -> seg.scenery.add(SceneryObj(SceneryKind.CRYSTAL_CLUSTER, sideSign() * rand(13f, 19f), 0f, rand(-7f, 7f), rand(0.8f, 1.3f), variant = Random.nextInt(4)))
                3 -> seg.scenery.add(SceneryObj(SceneryKind.CORAL_ROCK, sideSign() * rand(14f, 20f), 0f, rand(-7f, 7f), rand(0.8f, 1.2f), variant = Random.nextInt(3)))
                4 -> seg.scenery.add(SceneryObj(SceneryKind.MUSHROOM_GIANT, sideSign() * rand(14f, 19f), 0f, rand(-7f, 7f), rand(0.75f, 1.15f), variant = Random.nextInt(4)))
                else -> seg.scenery.add(SceneryObj(SceneryKind.CLOUD_ISLAND, sideSign() * rand(17f, 22f), 0f, rand(-7f, 7f), rand(0.75f, 1.1f), variant = Random.nextInt(3)))
            }
        }

        // Periodic iconic Candy Cane Archways spanning the 3-lane track with rainbow jellybean & coin arc above
        val segIndex = ((-seg.z) / PhysicsConfig.SEG_LEN).roundToInt()
        val d0 = -seg.z
        val k = ceil(d0 / PhysicsConfig.TIER_DIST).toInt()
        if (!newTheme) {
            var hasGate = false
            if (k >= 1) {
                val bigK = k * PhysicsConfig.TIER_DIST
                if (bigK > d0 && bigK <= d0 + PhysicsConfig.SEG_LEN) {
                    seg.scenery.add(SceneryObj(SceneryKind.GATE, 0f, 0f, d0 - bigK, variant = lv.themeIndex))
                    hasGate = true
                }
            }
            if (!hasGate && (segIndex % 2 == 1 || abs(seg.z + 28f) < 12f)) {
                seg.scenery.add(SceneryObj(SceneryKind.ARCHWAY, 0f, 0f, 0f))
                // Decorative / high-jump rainbow jellybeans & center gold coin hovering over arch
                val arcX = floatArrayOf(-8.4f, -5.6f, -2.8f, 0f, 2.8f, 5.6f, 8.4f)
                val arcY = floatArrayOf(1.2f, 2.1f, 3.1f, 3.8f, 3.1f, 2.1f, 1.2f)
                for (idx in arcX.indices) {
                    val pKind = if (idx == 3) PickupKind.COIN else PickupKind.JELLYBEAN
                    seg.pickups.add(PickupObj(pKind, arcX[idx], arcY[idx], 0f, variant = idx))
                }
            }
        }

        // Seven full-width steering lanes feed varied collectible patterns.
        // High trails are deliberate jump rewards; zig-zags and forks reward fast lane changes.
        val laneOptions = PhysicsConfig.RUNNER_LANE_CENTERS
        val design = levelDesignProfile(lv.index, segIndex)
        val pattern = design.coinPattern
        // Candy density rises with speed and selected level archetype, but remains bounded.
        val trailCount = (when {
            speed >= 44f -> 9
            speed >= 32f -> 8
            else -> 7
        } + design.trailCountBonus).coerceAtMost(10)
        val trail = buildCoinTrail(
            laneOptions.toList(),
            pattern,
            lv.index * 0.17f,
            trailCount,
            design.jumpHeightScale
        )
        trail.forEachIndexed { index, point ->
            seg.pickups.add(
                PickupObj(
                    kind = if (lv.isRainbow) PickupKind.JELLYBEAN else PickupKind.COIN,
                    x = point.x,
                    y = point.y,
                    z = point.z,
                    variant = index % 6
                )
            )
        }

        // Each new traversal-focused archetype now carries a matching, functional track booster.
        // The booster uses the same deterministic lane rhythm as the level's obstacle design.
        levelTraversalBoosterKind(design.archetype)?.let { boosterKind ->
            val boosterLane = preferredObstacleLaneIndex(
                design.archetype, lv.index, segIndex, 0, laneOptions.size
            )
            seg.boosters.add(
                BoosterObj(boosterKind, laneOptions[boosterLane], -4.5f, 1.0f)
            )
        }

        // Bonus-stage collectible formations: each style has a recognizable reward pattern.
        val bonusPickupStyle = GameCatalog.bonusLevelStyle(lv.index)
        when (bonusPickupStyle) {
            0 -> { // Galaxy: a sparkling zig-zag star trail.
                for (i in 0 until 5) seg.pickups.add(PickupObj(PickupKind.SPARK, if (i % 2 == 0) -3.6f else 3.6f, 1.35f + (i % 2) * 0.25f, 5f - i * 2.2f))
            }
            1 -> { // Chocolate river: a generous center-lane coin trail.
                for (i in 0 until 6) seg.pickups.add(PickupObj(PickupKind.COIN, 0f, 1.15f, 5f - i * 1.8f))
            }
            2 -> { // Toy-box style: colorful jellybeans across three lanes.
                for (i in 0 until 6) seg.pickups.add(PickupObj(PickupKind.JELLYBEAN, laneOptions[i % 3], 1.25f, 4f - i * 1.8f, variant = i % 6))
            }
            3 -> { // Volcano and dragon: a high jump arc of sparks.
                for (i in 0 until 5) {
                    val u = i / 4f
                    seg.pickups.add(PickupObj(PickupKind.SPARK, (u - 0.5f) * 7f, 1.2f + kotlin.math.sin(u * PI.toFloat()) * 2.2f, 4f - i * 2f))
                }
            }
            4 -> { // Cloud and waterpark: alternating side-to-side jellybeans.
                for (i in 0 until 6) seg.pickups.add(PickupObj(PickupKind.JELLYBEAN, if (i % 2 == 0) -5.3f else 5.3f, 1.4f, 4f - i * 1.9f, variant = (i + 2) % 6))
            }
            5 -> { // Arcade and space: a compact center reward line.
                for (i in 0 until 4) seg.pickups.add(PickupObj(PickupKind.COIN, 0f, 1.3f, 3f - i * 2.1f))
            }
            6 -> { // Tea party: alternating side-lane sparkle trails.
                for (i in 0 until 6) seg.pickups.add(PickupObj(PickupKind.SPARK, if (i % 2 == 0) -5.3f else 5.3f, 1.5f, 4f - i * 1.8f))
            }
            7 -> { // Dragon chase: a rising center-lane coin arc.
                for (i in 0 until 6) { val u = i / 5f; seg.pickups.add(PickupObj(PickupKind.COIN, 0f, 1.1f + sin(u * PI.toFloat()) * 2.4f, 5f - i * 1.8f)) }
            }
        }

        // Every world gets recurring branching choices. The blocked lane rotates by level,
        // so the open paths and the safer / higher-reward side vary as players progress.
        // The main road remains continuous, but each branch is a distinct playable lane route.
        val branchPlan = createBranchRoutePlan(lv.index, segIndex, laneOptions.size)
        if (branchPlan != null) {
            val blockedLaneIndex = branchPlan.blockedLaneIndex
            val blockedX = laneOptions[blockedLaneIndex]
            // The red-marked lane is a real blocked route, not just a painted warning stripe.
            // Its compact hitbox leaves the neighboring route lanes clear.
            seg.obstacles.add(
                ObstacleObj(
                    kind = ObstacleKind.FENCE,
                    x = blockedX,
                    z = 0f,
                    hitRadius = 1.05f,
                    top = 2.0f,
                    variant = 2
                )
            )
            val routeXs = branchPlan.openLaneIndices.map { laneOptions[it] }
            val bonusRouteIndex = branchPlan.bonusRouteIndex
            // Reward trails follow the exact fan-out centerlines of the 3D route decks.
            // This keeps the collectible paths aligned with the visible branches instead of
            // leaving rewards on the old straight lane centers.
            for (i in 0 until 7) {
                val routeZ = 6.0f - i * 2.0f
                routeXs.forEachIndexed { routeIndex, routeX ->
                    val pathProgress = i / 6f
                    val pathX = branchRouteCenterX(routeX, 1f / 6f + i / 9f, lv.index, segIndex, routeIndex)
                    val reward = branchRouteReward(routeIndex, branchPlan, pathProgress)
                    seg.pickups.add(
                        PickupObj(
                            reward.kind,
                            pathX,
                            reward.height,
                            routeZ,
                            variant = (i + routeIndex + lv.index) % 6
                        )
                    )
                }
            }
            // The airborne route has its own launch ramp, so its elevated reward trail
            // is a deliberate jump choice rather than an unreachable decoration.
            seg.boosters.add(
                BoosterObj(
                    BoosterKind.RAMP,
                    routeXs[branchPlan.airborneRouteIndex],
                    -1.5f,
                    1.0f
                )
            )
            // The reward and secret routes have different movement mechanics, not just paint.
            seg.boosters.add(
                BoosterObj(BoosterKind.BOUNCY, routeXs[branchPlan.bonusRouteIndex], -1.5f, 1.0f)
            )
            if (branchPlan.secretRouteIndex >= 0) {
                seg.boosters.add(
                    BoosterObj(BoosterKind.PAD, routeXs[branchPlan.secretRouteIndex], -2.5f, 1.05f)
                )
            }
            // A short zig-zag lead-in guides runners toward the route split.
            for (i in 0 until 4) {
                val leadLane = (blockedLaneIndex + i + 1) % laneOptions.size
                seg.pickups.add(
                    PickupObj(
                        PickupKind.JELLYBEAN,
                        laneOptions[leadLane],
                        1.25f,
                        10f - i * 2.0f,
                        variant = (i + lv.index) % 6
                    )
                )
            }
            // Distinct entry arches make the two available routes obvious from a distance.
            routeXs.forEachIndexed { routeIndex, routeX ->
                seg.scenery.add(
                    SceneryObj(
                        SceneryKind.ARCHWAY,
                        routeX * 1.43f,
                        0f,
                        0f,
                        0.72f,
                        variant = routeIndex + 1
                    )
                )
            }
            // The closed lane is blocked; six alternate routes remain open and collectible.
            seg.obstacles.add(ObstacleObj(ObstacleKind.BAR, blockedX, 0f, 2.35f, 2.8f, variant = 1))
        }

        // Center lollipop coin / collectible
        if (Random.nextFloat() < 0.5f) {
            seg.pickups.add(PickupObj(PickupKind.SPARK, 0f, 1.35f, rand(-6f, 6f)))
            if (Random.nextFloat() < 0.14f) {
                seg.pickups.add(PickupObj(PickupKind.BOOSTER, rand(-5f, 5f), 1.35f, rand(-6f, 6f)))
            }
        }

        if (seg.z > -PhysicsConfig.SPAWN_SAFE_ZONE) return

        // Candy crystal collectibles: rarity-weighted type, richer in the
        // crystal worlds (and a possible second crystal there).
        val crystalLevel = GameCatalog.isCrystalLevel(lv.index)
        val crystalChance = if (crystalLevel) 0.65f else 0.30f
        if (Random.nextFloat() < crystalChance) {
            val crystal = GameCatalog.pickCandyCrystal(Random.nextInt(GameCatalog.CANDY_CRYSTAL_TOTAL_WEIGHT))
            seg.pickups.add(
                PickupObj(
                    kind = PickupKind.CRYSTAL,
                    x = laneOptions[Random.nextInt(laneOptions.size)],
                    y = 1.35f,
                    z = rand(-6f, 6f),
                    crystalId = crystal.id
                )
            )
            if (crystalLevel && Random.nextFloat() < 0.25f) {
                val second = GameCatalog.pickCandyCrystal(Random.nextInt(GameCatalog.CANDY_CRYSTAL_TOTAL_WEIGHT))
                seg.pickups.add(
                    PickupObj(
                        kind = PickupKind.CRYSTAL,
                        x = laneOptions[Random.nextInt(laneOptions.size)],
                        y = 1.5f,
                        z = rand(-6f, 6f),
                        crystalId = second.id
                    )
                )
            }
        }

        // Center lane Chevron Boost Pad or Ramp
        var avoidX: Float? = null
        if (Random.nextFloat() <= 0.45f) {
            val bx = if (Random.nextFloat() < 0.65f) 0f else laneOptions[Random.nextInt(laneOptions.size)]
            val bz = rand(-3f, 3f)
            val kind = if (Random.nextFloat() < 0.65f) BoosterKind.PAD else BoosterKind.RAMP
            seg.boosters.add(BoosterObj(kind, bx, bz))
            val n = 5
            for (i in 0 until n) {
                val u = i.toFloat() / (n - 1)
                val py = 1.2f + sin(u * PI.toFloat()) * 2.4f
                val gz = bz - (i - (n - 1) / 2f) * 2f
                seg.pickups.add(PickupObj(PickupKind.SPARK, bx, py, gz))
            }
            avoidX = bx
        }

        // Spawn all 7 Candy Power-Ups regularly across segments (guaranteed early Magnet, then cycling through all power-ups)
        if (segIndex == 2 || segIndex % 2 == 0) {
            val allKinds = PowerUpKind.entries
            val themedKinds = themedPowerUpsForCurrentLevel()
            val coreKinds = listOf(
                PowerUpKind.MAGNET, PowerUpKind.SHIELD,
                PowerUpKind.SUGAR_RUSH, PowerUpKind.DOUBLE_COINS
            )
            val pKind = if (powerUpSpawnSeq < coreKinds.size) {
                coreKinds[powerUpSpawnSeq]
            } else if (themedKinds.isNotEmpty() && Random.nextFloat() < 0.48f) {
                themedKinds[(powerUpSpawnSeq + Random.nextInt(themedKinds.size)) % themedKinds.size]
            } else {
                val idx = (powerUpSpawnSeq + Random.nextInt(2)) % allKinds.size
                allKinds[idx]
            }
            powerUpSpawnSeq += 1
            val px = if (avoidX != null) {
                laneOptions.filter { abs(it - avoidX) > 2f }.random()
            } else {
                laneOptions[Random.nextInt(laneOptions.size)]
            }
            val pz = rand(-4.5f, 4.5f)
            seg.pickups.add(
                PickupObj(
                    kind = PickupKind.POWERUP,
                    x = px,
                    y = 1.45f,
                    z = pz,
                    powerUpKind = pKind
                )
            )
            if (avoidX == null) avoidX = px
        }

        // Endless-runner set pieces: tunnel frames, cave ribs and elevated bridge supports.
        // These are spaced independently of hazards so they change the route's atmosphere
        // without making the opening unfair or narrowing the playable road.
        val routeBeat = Math.floorMod(segIndex + lv.index * 3, 12)
        val caveLevel = lv.name.contains("Cave", true) || lv.name.contains("Cavern", true) ||
            lv.name.contains("Crypt", true) || lv.name.contains("Mine", true) ||
            lv.themeIndex == GameCatalog.CRYSTAL_CAVE_THEME_INDEX ||
            lv.themeIndex == GameCatalog.FROST_GROTTO_THEME_INDEX
        if (segIndex > 5 && routeBeat == 4) {
            seg.scenery.add(
                SceneryObj(
                    if (caveLevel) SceneryKind.RUN_CAVE_ROCK else SceneryKind.RUN_TUNNEL_FRAME,
                    0f, 0f, 0f, scale = if (caveLevel) 1.0f else 0.92f,
                    variant = Math.floorMod(lv.themeIndex + segIndex / 12, 4)
                )
            )
        } else if (segIndex > 8 && routeBeat == 9) {
            seg.scenery.add(SceneryObj(SceneryKind.RUN_BRIDGE_SUPPORT, 0f, 0f, 0f, variant = Math.floorMod(lv.index, 3)))
        }

        // Obstacles. Branch segments already contain a deliberate center divider.
        addObstacles(seg, avoidX, segIndex)

        // Make the set pieces playable: tunnel ceilings require a slide, cave rubble
        // closes selected lanes, and bridge approaches offer a real launch ramp.
        val runnerSetPieceBeat = Math.floorMod(segIndex + lv.index * 3, 12)
        if (segIndex > 8 && runnerSetPieceBeat == 4) {
            if (caveLevel) {
                val firstBlocked = Math.floorMod(lv.index + segIndex / 12, laneOptions.size)
                val secondBlocked = Math.floorMod(firstBlocked + 1, laneOptions.size)
                for (blocked in intArrayOf(firstBlocked, secondBlocked)) {
                    seg.obstacles.add(
                        ObstacleObj(
                            ObstacleKind.FENCE,
                            laneOptions[blocked],
                            rand(-1.2f, 1.2f),
                            2.0f,
                            1.75f,
                            variant = 2
                        )
                    )
                }
                // A bright center trail marks the safest passage through the cave.
                for (i in 0 until 5) {
                    seg.pickups.add(PickupObj(PickupKind.SPARK, 0f, 1.25f, 5f - i * 2.2f))
                }
            } else {
                val gateLane = laneOptions[Math.floorMod(segIndex / 12 + lv.index, laneOptions.size)]
                seg.obstacles.add(
                    ObstacleObj(ObstacleKind.BAR, gateLane, 0f, 2.25f, 2.2f, variant = 2)
                )
                val safeLane = laneOptions[(Math.floorMod(segIndex / 12 + lv.index, laneOptions.size) + 2) % laneOptions.size]
                for (i in 0 until 4) {
                    seg.pickups.add(PickupObj(PickupKind.COIN, safeLane, 1.15f, 4f - i * 2.1f))
                }
            }
        } else if (segIndex > 8 && runnerSetPieceBeat == 9) {
            val rampLane = laneOptions[Math.floorMod(segIndex / 12 + lv.index * 2, laneOptions.size)]
            seg.boosters.add(BoosterObj(BoosterKind.RAMP, rampLane, -1.5f, 1.15f))
            for (i in 0 until 6) {
                val u = i / 5f
                seg.pickups.add(
                    PickupObj(
                        PickupKind.SPARK,
                        rampLane,
                        1.25f + sin(u * PI.toFloat()) * 2.6f,
                        5f - i * 1.8f,
                        variant = i % 6
                    )
                )
            }
        }

        // Entry bouncy cupcakes
        if (seg.z > -PhysicsConfig.SPAWN_SAFE_ZONE - 40f && seg.z < -PhysicsConfig.SPAWN_SAFE_ZONE + 40f) {
            seg.boosters.add(BoosterObj(BoosterKind.BOUNCY, rand(-3f, 3f), rand(-5f, -1f), rand(0.9f, 1.2f)))
            if (Random.nextFloat() < 0.8f) {
                seg.boosters.add(BoosterObj(BoosterKind.PAD, 0f, rand(-9f, -6f)))
            }
            seg.boosters.add(BoosterObj(BoosterKind.BOUNCY, rand(-3f, 3f), rand(-12f, -9f), rand(0.9f, 1.2f)))
        }

        // Keep ordinary coin/candy trails out of low obstacle hitboxes. The branch
        // junction planner owns its own route-aligned rewards, so those stay on their decks.
        if (createBranchRoutePlan(lv.index, segIndex, laneOptions.size) == null) {
            val laneCenters = laneOptions.toList()
            seg.pickups.filter { it.kind == PickupKind.COIN || it.kind == PickupKind.JELLYBEAN || it.kind == PickupKind.SPARK || it.kind == PickupKind.CRYSTAL }
                .forEach { pickup ->
                    pickup.x = coinLaneAvoidingObstacles(
                        pickup.x, pickup.y, pickup.z, laneCenters, seg.obstacles
                    )
                }
        }
    }

    private fun addObstacles(seg: TrackSegment, avoidX: Float?, segIndex: Int) {
        val lv = save.currentLevel()
        val design = levelDesignProfile(lv.index, segIndex)
        val laneOptions = PhysicsConfig.RUNNER_LANE_CENTERS
        // Boss encounter segments must still reach the obstacle setup below.
        val bossRun = (GameCatalog.isBonusLevel(save.currentLevel().index) ||
            GameCatalog.isHalloweenLevel(save.currentLevel().index)) &&
            segIndex > 0 && Math.floorMod(segIndex, 28) == 0
        // Give new runs a gentle opening and preserve a readable reaction window between hazards.
        // Alternate obstacle rows with clear rows; the first 6 segments remain a tutorial runway.
        val branchRouteSegment = createBranchRoutePlan(save.currentLevel().index, segIndex) != null
        if ((segIndex < 6 || segIndex % 2 == 1 || branchRouteSegment) && !bossRun) return
        val diff = (score / 4200f).coerceIn(0f, 1f)
        // Start with one obstacle; add a second only occasionally as difficulty rises.
        // A third obstacle is reserved for later high-score runs and remains lane-separated.
        val count = 1 +
            (if (Random.nextFloat() < 0.12f + diff * 0.28f) 1 else 0) +
            (if (diff > 0.72f && Random.nextFloat() < 0.08f) 1 else 0)
        val blockers = mutableListOf<Pair<Float, Float>>()
        // Keep this after the baseline count/blocker markers so tools/spawn_sim.py
        // can parse the original count expression independently of bonus-stage rules.
        val bonusStyle = GameCatalog.bonusLevelStyle(save.currentLevel().index)

        // A large gummy boss occupies one outer lane; reserve its space so regular obstacles
        // cannot overlap it or make the encounter impossible to read.
        if (bossRun) {
            val bossX = if (Random.nextBoolean()) -5.3f else 5.3f
            seg.obstacles.add(
                ObstacleObj(
                    ObstacleKind.CANDY_BOSS,
                    bossX,
                    rand(-2f, 2f),
                    2.35f,
                    5.4f,
                    variant = Random.nextInt(3)
                )
            )
            blockers.add(bossX to 2.35f)
        }

        // The three candy city levels have their own obstacle sets, so each city plays differently.
        // Sugar Boulevard: mostly low traffic barriers and jellybean taxis to jump, plus a few vans.
        // Sugar Metropolis: tall delivery vans and neon sign gates to steer or slide around, plus taxis.
        // Candy Critter Kingdom: chocolate turtles, jawbreakers, neon gates, gummy bears and vans.
        val cityPool = when (save.currentLevel().themeIndex) {
            GameCatalog.SUGAR_BOULEVARD_THEME_INDEX -> arrayOf(
                ObstacleKind.TRAFFIC_BARRIER,
                ObstacleKind.TRAFFIC_BARRIER,
                ObstacleKind.JELLYBEAN_TAXI,
                ObstacleKind.JELLYBEAN_TAXI,
                ObstacleKind.TRAFFIC_BARRIER,
                ObstacleKind.DELIVERY_VAN
            )
            GameCatalog.SUGAR_METROPOLIS_THEME_INDEX -> arrayOf(
                ObstacleKind.DELIVERY_VAN,
                ObstacleKind.DELIVERY_VAN,
                ObstacleKind.JELLYBEAN_TAXI,
                ObstacleKind.JELLYBEAN_TAXI,
                ObstacleKind.TRAFFIC_BARRIER,
                ObstacleKind.NEON_GATE
            )
            GameCatalog.CRITTER_KINGDOM_THEME_INDEX -> arrayOf(
                ObstacleKind.CHOCO_TURTLE,
                ObstacleKind.CHOCO_TURTLE,
                ObstacleKind.JAWBREAKER,
                ObstacleKind.JELLYBEAN_TAXI,
                ObstacleKind.NEON_GATE,
                ObstacleKind.GUMMY_BEAR,
                ObstacleKind.DELIVERY_VAN
            )
            // New exploration worlds each get a distinct obstacle family.
            62 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.JAWBREAKER, ObstacleKind.CITRUS, ObstacleKind.PEPPERMINT, ObstacleKind.BAR)
            63 -> arrayOf(ObstacleKind.FENCE, ObstacleKind.SOUR_WORM, ObstacleKind.GUMMY_BEAR, ObstacleKind.LOLLIPOP, ObstacleKind.BAR)
            64 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.PEPPERMINT, ObstacleKind.HARD_CANDY, ObstacleKind.LOLLIPOP, ObstacleKind.BAR)
            65 -> arrayOf(ObstacleKind.FENCE, ObstacleKind.HARD_CANDY, ObstacleKind.JAWBREAKER, ObstacleKind.CHOCOLATE, ObstacleKind.BAR)
            66 -> arrayOf(ObstacleKind.PEPPERMINT, ObstacleKind.CLOUD, ObstacleKind.MARSHMALLOW, ObstacleKind.FENCE, ObstacleKind.BAR)
            // Ice Cream Cloudland: ice cream scoops, wafer blocks, rainbow candy gates and cherry lollipops.
            GameCatalog.ICE_CREAM_THEME_INDEX -> arrayOf(
                ObstacleKind.MACARON,
                ObstacleKind.MACARON,
                ObstacleKind.CHOCOLATE,
                ObstacleKind.BAR,
                ObstacleKind.LOLLIPOP,
                ObstacleKind.CHOCOLATE
            )
            // Boba Lantern Lane: wooden crates, lantern gates, tapioca pearls and giant boba cups.
            GameCatalog.BOBA_THEME_INDEX -> arrayOf(
                ObstacleKind.CHOCOLATE,
                ObstacleKind.CHOCOLATE,
                ObstacleKind.NEON_GATE,
                ObstacleKind.JAWBREAKER,
                ObstacleKind.DELIVERY_VAN,
                ObstacleKind.JAWBREAKER
            )
            // Marshmallow Meltdown: marshmallow cubes, graham cracker blocks, candy cane gates and cookie blocks.
            GameCatalog.MARSHMALLOW_THEME_INDEX -> arrayOf(
                ObstacleKind.MARSHMALLOW,
                ObstacleKind.MARSHMALLOW,
                ObstacleKind.CARAMEL_CUBE,
                ObstacleKind.BAR,
                ObstacleKind.CHOCOLATE,
                ObstacleKind.MARSHMALLOW
            )
            // Crystal Cavern: crystal spires, crystal fences, crystal gates, gem blocks and crystal discs.
            GameCatalog.CRYSTAL_CAVE_THEME_INDEX -> arrayOf(
                ObstacleKind.LOLLIPOP,
                ObstacleKind.FENCE,
                ObstacleKind.BAR,
                ObstacleKind.CARAMEL_CUBE,
                ObstacleKind.PEPPERMINT,
                ObstacleKind.MACARON
            )
            // Gingerbread Aurora: candy cane slide gates, snowballs, gingerbread men, lollipops and fences.
            GameCatalog.GINGERBREAD_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.MACARON,
                ObstacleKind.GUMMY_BEAR,
                ObstacleKind.BAR,
                ObstacleKind.MACARON,
                ObstacleKind.LOLLIPOP,
                ObstacleKind.FENCE
            )
            // Neon Candy Arcade: neon slide gates, glowing rings and domes, orb balls and lollipops.
            GameCatalog.NEON_ARCADE_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.BAR,
                ObstacleKind.PEPPERMINT,
                ObstacleKind.MACARON,
                ObstacleKind.JAWBREAKER,
                ObstacleKind.LOLLIPOP
            )
            // Gummy Jungle: striped slide gates, black hurdles, gummy bears, jellybean clusters and lollipops.
            GameCatalog.GUMMY_JUNGLE_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.GUMMY_BEAR,
                ObstacleKind.MACARON,
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.LOLLIPOP
            )
            // Churro Canyon: red-white gate, waffle fence, cinnamon star cookie, chocolate puddle, churro bundle.
            GameCatalog.CHURRO_CANYON_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.CHOCOLATE,
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.CARAMEL_CUBE
            )
            // Pancake Hills: spatula gates, waffle fences, blueberries, syrup puddles and butter pats.
            GameCatalog.PANCAKE_HILLS_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.CHOCOLATE,
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.CARAMEL_CUBE
            )
            // Cotton Candy Carnival: pastel gates, candy cane fences, cotton candy puffs, lollipops and gummies.
            GameCatalog.COTTON_CARNIVAL_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.PEPPERMINT,
                ObstacleKind.GUMMY_BEAR,
                ObstacleKind.BAR,
                ObstacleKind.FENCE
            )
            // Candy Cove Boardwalk: candy arch gates, wooden rope fences, starfish, pearls and gates.
            GameCatalog.COVE_BOARDWALK_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.CARAMEL_CUBE,
                ObstacleKind.BAR,
                ObstacleKind.FENCE
            )
            // Donut Factory: striped metal gates, striped hurdles, ring donuts, pink icing puddles and donut arches.
            GameCatalog.DONUT_FACTORY_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.CHOCOLATE,
                ObstacleKind.DONUT,
                ObstacleKind.BAR,
                ObstacleKind.FENCE
            )
            // Patisserie City: striped gates and hurdles, macaron arches, macaron stacks, wafer blocks and cream pastries.
            GameCatalog.PATISSERIE_CITY_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.DONUT,
                ObstacleKind.MACARON,
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.CARAMEL_CUBE
            )
            // Frost Crystal Grotto: crystal fences, ice blocks, glowing gems, snowflake gates and snow orbs.
            GameCatalog.FROST_GROTTO_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.CARAMEL_CUBE,
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.JAWBREAKER
            )
            // Cloud Kingdom: rainbow cloud arches, cloud banks, star gems, cloud hurdles and gummy stars.
            GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.DONUT,
                ObstacleKind.GUMMY_BEAR,
                ObstacleKind.BAR,
                ObstacleKind.FENCE
            )
            // Glowing Mushroom Grove: log hurdles, mossy log blocks, glowing mushrooms, crystal clusters and gates.
            GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.CARAMEL_CUBE,
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.GUMMY_BEAR
            )
            // Rainbow Crystal Falls: crystal arch gates, crystal fences, crystal clusters, gems and crystal blocks.
            GameCatalog.RAINBOW_FALLS_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.JAWBREAKER,
                ObstacleKind.CARAMEL_CUBE,
                ObstacleKind.BAR,
                ObstacleKind.FENCE
            )
            // Starlight Dreamland: moon gates, star gates, cloud hurdles, cloud arches, pink gems and cloud puffs.
            GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.DONUT,
                ObstacleKind.GUMMY_BEAR,
                ObstacleKind.BAR,
                ObstacleKind.FENCE
            )
            // Celestial Guardian Temple: gold rune gates, gold fences, rune blocks, floating gems and guardian stones.
            GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX -> arrayOf(
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.MACARON,
                ObstacleKind.CARAMEL_CUBE,
                ObstacleKind.BAR,
                ObstacleKind.FENCE,
                ObstacleKind.JAWBREAKER
            )
            else -> null
        }
        // Rainbow Candy levels follow the new level design: rainbow gummy bears and donut arches
        val basePool = if (cityPool != null) cityPool else if (save.currentLevel().isRainbow) arrayOf(
            ObstacleKind.GUMMY_BEAR,
            ObstacleKind.DONUT,
            ObstacleKind.GUMMY_BEAR,
            ObstacleKind.DONUT,
            ObstacleKind.GUMMY_BEAR,
            ObstacleKind.LOLLIPOP,
            ObstacleKind.MACARON
        ) else arrayOf(
            // Favor signature obstacles matching the images: Donut arch, Peppermint disc, Pink Gummy Bear, Lollipop, Macaron
            ObstacleKind.DONUT,
            ObstacleKind.PEPPERMINT,
            ObstacleKind.GUMMY_BEAR,
            ObstacleKind.LOLLIPOP,
            ObstacleKind.DONUT,
            ObstacleKind.PEPPERMINT,
            ObstacleKind.MACARON,
            ObstacleKind.CHOCOLATE,
            ObstacleKind.CITRUS,
            ObstacleKind.CLOUD,
            ObstacleKind.FENCE,
            ObstacleKind.BAR,
            ObstacleKind.CARAMEL_CUBE,
            ObstacleKind.MARSHMALLOW,
            ObstacleKind.SOUR_WORM,
            ObstacleKind.HARD_CANDY
        )

        val halloweenStyle = GameCatalog.halloweenStyle(save.currentLevel().index)
        val christmasStyle = GameCatalog.christmasStyle(save.currentLevel().index)
        val weatherType = GameCatalog.weatherForLevel(save.currentLevel().index)
        val kingdomStyle = GameCatalog.kingdomStyle(save.currentLevel().index)
        val kingdomPool = kingdomObstaclePool(kingdomStyle)
        val expansionStyle = GameCatalog.expansionStyle(save.currentLevel().index)
        val expansionPool = expansionObstaclePool(expansionStyle)
        val designStyle = GameCatalog.designStyle(save.currentLevel().index)
        val designPool = designObstaclePool(designStyle)
        val foodStyle = GameCatalog.foodStyle(save.currentLevel().index)
        val foodPool = foodObstaclePool(foodStyle)
        val crystalStyle = GameCatalog.crystalStyle(save.currentLevel().index)
        // Crystal worlds: shard fences, geode gates, crystal chunks/discs/orbs.
        val crystalPool = if (crystalStyle >= 0) arrayOf(
            ObstacleKind.FENCE, ObstacleKind.BAR, ObstacleKind.HARD_CANDY,
            ObstacleKind.PEPPERMINT, ObstacleKind.JAWBREAKER, ObstacleKind.NEON_GATE
        ) else null
        val weatherPool = when (weatherType) {
            CandyWeather.RAIN -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.FENCE, ObstacleKind.SOUR_WORM, ObstacleKind.BAR)
            CandyWeather.SNOW -> arrayOf(ObstacleKind.MARSHMALLOW, ObstacleKind.PEPPERMINT, ObstacleKind.FENCE, ObstacleKind.CLOUD)
            CandyWeather.THUNDER -> arrayOf(ObstacleKind.NEON_GATE, ObstacleKind.JAWBREAKER, ObstacleKind.BAR, ObstacleKind.CLOUD)
            CandyWeather.WIND -> arrayOf(ObstacleKind.PEPPERMINT, ObstacleKind.CLOUD, ObstacleKind.LOLLIPOP, ObstacleKind.BAR)
            CandyWeather.SANDSTORM -> arrayOf(ObstacleKind.CARAMEL_CUBE, ObstacleKind.CHOCOLATE, ObstacleKind.FENCE, ObstacleKind.JAWBREAKER)
            CandyWeather.METEOR -> arrayOf(ObstacleKind.JAWBREAKER, ObstacleKind.NEON_GATE, ObstacleKind.BAR, ObstacleKind.CARAMEL_CUBE)
            CandyWeather.CLEAR -> null
        }
        val pool = when {
            weatherPool != null -> weatherPool
            kingdomPool != null -> kingdomPool
            expansionPool != null -> expansionPool
            crystalPool != null -> crystalPool
            designPool != null -> designPool
            foodPool != null -> foodPool
            christmasStyle == 0 -> arrayOf(ObstacleKind.PEPPERMINT, ObstacleKind.LOLLIPOP, ObstacleKind.FENCE, ObstacleKind.MARSHMALLOW, ObstacleKind.BAR)
            christmasStyle == 1 -> arrayOf(ObstacleKind.BAR, ObstacleKind.FENCE, ObstacleKind.PEPPERMINT, ObstacleKind.CARAMEL_CUBE, ObstacleKind.NEON_GATE)
            christmasStyle == 2 -> arrayOf(ObstacleKind.CARAMEL_CUBE, ObstacleKind.JAWBREAKER, ObstacleKind.BAR, ObstacleKind.DONUT, ObstacleKind.HARD_CANDY)
            christmasStyle == 3 -> arrayOf(ObstacleKind.CLOUD, ObstacleKind.PEPPERMINT, ObstacleKind.JAWBREAKER, ObstacleKind.FENCE, ObstacleKind.MARSHMALLOW)
            halloweenStyle == 0 -> arrayOf(ObstacleKind.SOUR_WORM, ObstacleKind.HARD_CANDY, ObstacleKind.GUMMY_BEAR, ObstacleKind.FENCE, ObstacleKind.BAR, ObstacleKind.LOLLIPOP)
            halloweenStyle == 1 -> arrayOf(ObstacleKind.MARSHMALLOW, ObstacleKind.SOUR_WORM, ObstacleKind.GUMMY_BEAR, ObstacleKind.CARAMEL_CUBE, ObstacleKind.BAR, ObstacleKind.FENCE)
            halloweenStyle == 2 -> arrayOf(ObstacleKind.PEPPERMINT, ObstacleKind.LOLLIPOP, ObstacleKind.DONUT, ObstacleKind.BAR, ObstacleKind.FENCE, ObstacleKind.HARD_CANDY)
            halloweenStyle == 3 -> arrayOf(ObstacleKind.JAWBREAKER, ObstacleKind.CARAMEL_CUBE, ObstacleKind.HARD_CANDY, ObstacleKind.BAR, ObstacleKind.FENCE, ObstacleKind.PEPPERMINT)
            halloweenStyle == 4 -> arrayOf(ObstacleKind.MARSHMALLOW, ObstacleKind.DONUT, ObstacleKind.CLOUD, ObstacleKind.LOLLIPOP, ObstacleKind.BAR)
            halloweenStyle == 5 -> arrayOf(ObstacleKind.SOUR_WORM, ObstacleKind.FENCE, ObstacleKind.HARD_CANDY, ObstacleKind.GUMMY_BEAR, ObstacleKind.PEPPERMINT)
            halloweenStyle == 6 -> arrayOf(ObstacleKind.CARAMEL_CUBE, ObstacleKind.JAWBREAKER, ObstacleKind.BAR, ObstacleKind.NEON_GATE, ObstacleKind.DONUT)
            halloweenStyle == 7 -> arrayOf(ObstacleKind.HARD_CANDY, ObstacleKind.GUMMY_BEAR, ObstacleKind.FENCE, ObstacleKind.JAWBREAKER, ObstacleKind.PEPPERMINT)
            bonusStyle == 0 -> arrayOf(ObstacleKind.GUMMY_BEAR, ObstacleKind.DONUT, ObstacleKind.LOLLIPOP, ObstacleKind.MACARON)
            bonusStyle == 1 -> arrayOf(ObstacleKind.CHOCOLATE, ObstacleKind.CARAMEL_CUBE, ObstacleKind.MARSHMALLOW, ObstacleKind.DONUT)
            bonusStyle == 2 -> arrayOf(ObstacleKind.MACARON, ObstacleKind.DONUT, ObstacleKind.LOLLIPOP, ObstacleKind.GUMMY_BEAR)
            bonusStyle == 3 -> arrayOf(ObstacleKind.PEPPERMINT, ObstacleKind.JAWBREAKER, ObstacleKind.CARAMEL_CUBE, ObstacleKind.DONUT)
            bonusStyle == 4 -> arrayOf(ObstacleKind.FENCE, ObstacleKind.BAR, ObstacleKind.LOLLIPOP, ObstacleKind.MACARON)
            bonusStyle == 5 -> arrayOf(ObstacleKind.NEON_GATE, ObstacleKind.JAWBREAKER, ObstacleKind.PEPPERMINT, ObstacleKind.CLOUD)
            else -> basePool
        }
        // Bonus stages use four distinct obstacle-density tiers without changing the
        // baseline count expression consumed by the spawn-safety simulation.
        val difficultyTier = when {
            crystalStyle >= 0 -> crystalStyle.coerceAtMost(3)
            foodStyle >= 0 -> (foodStyle / 4).coerceAtMost(3)
            designStyle >= 0 -> (designStyle / 4).coerceAtMost(3)
            expansionStyle >= 0 -> (expansionStyle / 5).coerceAtMost(3)
            christmasStyle >= 0 -> christmasStyle
            halloweenStyle >= 0 -> halloweenStyle
            else -> Math.floorMod(save.currentLevel().index - GameCatalog.BONUS_LEVEL_FIRST_INDEX, 4)
        }
        val obstacleCount = when {
            bonusStyle < 0 && halloweenStyle < 0 && christmasStyle < 0 && expansionStyle < 0 && designStyle < 0 && foodStyle < 0 && crystalStyle < 0 -> count
            difficultyTier == 0 -> 1
            difficultyTier == 1 -> count.coerceAtMost(2)
            difficultyTier == 2 -> (count + 1).coerceAtMost(3)
            else -> (count + 1).coerceAtMost(3)
        }

        for (i in 0 until obstacleCount) {
            val preferredLane = preferredObstacleLaneIndex(
                design.archetype, lv.index, segIndex, i, laneOptions.size
            )
            val x = freeSpot(blockers, avoidX, laneOptions[preferredLane]) ?: break
            val kind = pool[Random.nextInt(pool.size)]
            // Moving Gate stages use a real sliding gate that sweeps laterally while approaching.
            val obstacleKind = if (design.archetype == LevelDesignArchetype.MOVING_GATE && i == 0) {
                ObstacleKind.BAR
            } else {
                kind
            }
            val (hitR, top) = when (obstacleKind) {
                ObstacleKind.FENCE -> 1.72f to 1.9f
                ObstacleKind.MACARON -> 1.02f to 1.7f
                ObstacleKind.LOLLIPOP -> 0.95f to 3.8f
                ObstacleKind.CHOCOLATE -> 1.45f to 1.95f
                ObstacleKind.CITRUS -> 0.98f to 1.95f
                ObstacleKind.CLOUD -> 1.05f to 1.6f
                ObstacleKind.BAR -> 1.60f to 2.0f
                ObstacleKind.CARAMEL_CUBE -> 1.05f to 1.25f
                ObstacleKind.MARSHMALLOW -> 1.0f to 1.0f
                ObstacleKind.SOUR_WORM -> 0.9f to 0.9f
                ObstacleKind.HARD_CANDY -> 1.15f to 1.5f
                ObstacleKind.DONUT -> 1.38f to 2.25f
                ObstacleKind.PEPPERMINT -> 1.25f to 2.75f
                ObstacleKind.GUMMY_BEAR -> 1.10f to 3.1f
                ObstacleKind.TRAFFIC_BARRIER -> 1.48f to 1.78f
                ObstacleKind.DELIVERY_VAN -> 1.50f to 3.10f
                ObstacleKind.JELLYBEAN_TAXI -> 1.48f to 1.85f
                ObstacleKind.CHOCO_TURTLE -> 1.25f to 1.62f
                ObstacleKind.NEON_GATE -> 1.62f to 2.75f
                ObstacleKind.JAWBREAKER -> 1.28f to 2.56f
                ObstacleKind.CANDY_BOSS -> 2.35f to 5.4f
            }
            // Single hazards keep their full randomized depth. Multi-hazard groups use
            // authored archetype rhythms with small jitter, never leaving the spawn window.
            val oz = if (obstacleCount == 1) {
                rand(-PhysicsConfig.SPAWN_Z_RANGE, PhysicsConfig.SPAWN_Z_RANGE)
            } else {
                rand(-0.4f, 0.4f) + obstacleFormationDepthOffset(
                    design.archetype,
                    i,
                    obstacleCount,
                    PhysicsConfig.SPAWN_Z_RANGE - 0.4f
                )
            }
            val rotY = when (obstacleKind) {
                ObstacleKind.MACARON -> rand(0f, PI.toFloat())
                ObstacleKind.CHOCOLATE -> rand(-0.22f, 0.22f)
                ObstacleKind.CLOUD -> rand(-0.3f, 0.3f)
                ObstacleKind.DONUT -> rand(-0.18f, 0.18f)
                ObstacleKind.GUMMY_BEAR -> rand(-0.22f, 0.22f)
                else -> 0f
            }
            val spinZ = if (kind == ObstacleKind.CITRUS || kind == ObstacleKind.PEPPERMINT) 1.6f else 0f
            seg.obstacles.add(
                ObstacleObj(
                    kind = obstacleKind,
                    x = x,
                    z = oz,
                    hitRadius = hitR,
                    top = top,
                    variant = Random.nextInt(3),
                    rotY = rotY,
                    spinZ = spinZ,
                    movementAmplitude = if (design.archetype == LevelDesignArchetype.MOVING_GATE && i == 0) 1.65f else 0f,
                    movementSpeed = if (design.archetype == LevelDesignArchetype.MOVING_GATE && i == 0) 1.35f else 0f,
                    movementPhase = segIndex * 0.43f
                )
            )
            blockers.add(x to hitR)
        }

        while (seg.obstacles.size > 1 && freeLaneWidth(blockers) < PhysicsConfig.SPAWN_LANE) {
            seg.obstacles.removeAt(seg.obstacles.lastIndex)
            blockers.removeAt(blockers.lastIndex)
        }
    }

    private fun freeSpot(
        blockers: List<Pair<Float, Float>>,
        avoidX: Float?,
        preferredX: Float? = null
    ): Float? {
        if (preferredX != null) {
            val offsets = floatArrayOf(0f, -0.45f, 0.45f, -0.9f, 0.9f)
            for (offset in offsets) {
                val candidate = preferredX + offset
                if (abs(candidate) > PhysicsConfig.SPAWN_MARGIN) continue
                if (blockers.any { abs(it.first - candidate) <= PhysicsConfig.SPAWN_GAP }) continue
                if (avoidX != null && abs(avoidX - candidate) <= 3f) continue
                // Use the largest regular obstacle radius so the fallback lane stays genuinely traversable.
                if (!hasSafeRunnerLane(PhysicsConfig.RUNNER_LANE_CENTERS, blockers, candidate to 1.72f)) continue
                return candidate
            }
        }
        for (i in 0 until 14) {
            val x = rand(-PhysicsConfig.SPAWN_MARGIN, PhysicsConfig.SPAWN_MARGIN)
            if (blockers.any { abs(it.first - x) <= PhysicsConfig.SPAWN_GAP }) continue
            if (avoidX != null && abs(avoidX - x) <= 3f) continue
            if (!hasSafeRunnerLane(PhysicsConfig.RUNNER_LANE_CENTERS, blockers, x to 1.72f)) continue
            return x
        }
        return null
    }

    private fun freeLaneWidth(blockers: List<Pair<Float, Float>>): Float {
        val blocked = blockers.map { (bx, br) ->
            (bx - (br + PhysicsConfig.BALL_R * 0.9f)) to (bx + (br + PhysicsConfig.BALL_R * 0.9f))
        }.sortedBy { it.first }
        var cursor = -PhysicsConfig.HALF_W
        var best = 0f
        for ((a, b) in blocked) {
            if (a > cursor) best = max(best, a - cursor)
            cursor = max(cursor, b)
        }
        return max(best, PhysicsConfig.HALF_W - cursor)
    }

    // ------------------------------------------------------------------
    // Plinko Board & Physics
    // ------------------------------------------------------------------
    private fun buildPlinkoBoard() {
        plinkoPegs.clear()
        plinkoSlots.clear()
        // Full triangle: each row adds one peg, so the pegs widen evenly down to the slots
        val rows = 7
        for (row in 0 until rows) {
            val count = 3 + row
            val y = 6.8f - row * 0.85f
            for (i in 0 until count) {
                val x = (i - (count - 1) / 2f) * 1.5f
                plinkoPegs.add(PlinkoPeg(x, y, -6f + (row % 2) * 0.9f))
            }
        }
        for (i in 0 until 4) {
            val x = (i - 1.5f) * 3.2f
            plinkoSlots.add(PlinkoSlot(x, 0.55f, 1.6f, (i - 1.5f) * 0.12f))
        }
    }

    private fun showPlinko() {
        plinkoActive = true
        plinkoPhase = PlinkoPhase.BOARD
        plinkoDropT = 0f
        plinkoSlotT = 0f
        plinkoResult = ""
        plinkoSlotsHit.fill(false)
        plinkoVx = 0f; plinkoVy = 0f; plinkoSlamT = 0f
        plinkoBallX = 0f; plinkoBallY = 7.1f; plinkoBallZ = 0f
        plinkoBallVisible = false
        emitHud(force = true)
    }

    private fun dropPlinkoBall() {
        if (!plinkoActive || plinkoPhase != PlinkoPhase.BOARD) return
        plinkoPhase = PlinkoPhase.DROP
        plinkoDropT = 0f
        plinkoVx = rand(-0.6f, 0.6f)
        plinkoVy = 0f
        plinkoSlamT = 0f
        plinkoBallX = 0f; plinkoBallY = 7.1f; plinkoBallZ = 0f
        plinkoBallVisible = true
        audio.sfxPlinkoDrop()
        emitHud(force = true)
    }

    private fun onPlinkoTap() {
        if (!plinkoActive) return
        if (plinkoPhase == PlinkoPhase.BOARD) {
            dropPlinkoBall()
        } else if (plinkoPhase == PlinkoPhase.DROP && plinkoVy < 0f && plinkoSlamT <= 0f) {
            plinkoSlamT = 0.35f
            plinkoVy = -PhysicsConfig.SLAM_VY * 0.8f
            audio.sfxPlinkoSlam()
        }
    }

    private fun stepPlinko(dt: Float) {
        if (!plinkoActive) return
        plinkoBallRotX += plinkoVx * dt * 1.2f
        plinkoBallRotZ += plinkoVx * dt * 0.6f

        if (plinkoPhase == PlinkoPhase.DROP) {
            plinkoDropT += dt
            plinkoVy = max(PhysicsConfig.MAX_FALL_SPEED, plinkoVy - PhysicsConfig.GRAVITY * gravMult * dt)
            if (plinkoSlamT > 0f) {
                plinkoSlamT -= dt
                plinkoVy = min(plinkoVy, -PhysicsConfig.SLAM_VY * 0.8f)
            }
            plinkoBallY += plinkoVy * dt
            plinkoBallX = (plinkoBallX + plinkoVx * dt).coerceIn(-8.4f, 8.4f)
            plinkoBallZ = plinkoBallZ.coerceIn(-10.5f, 2.5f)

            for (peg in plinkoPegs) {
                val dx = plinkoBallX - peg.x
                val dy = plinkoBallY - peg.y
                val dz = plinkoBallZ - peg.z
                val d2 = dx * dx + dy * dy + dz * dz
                val r = 1.05f
                if (d2 < r * r && d2 > 0.0001f) {
                    val d = sqrt(d2)
                    val nx = dx / d; val ny = dy / d; val nz = dz / d
                    plinkoBallX += nx * (r - d) * 1.6f
                    plinkoBallY += ny * (r - d) * 1.6f
                    plinkoBallZ += nz * (r - d) * 1.6f
                    val dot = plinkoVx * nx + plinkoVy * ny
                    plinkoVx = (plinkoVx - 1.9f * dot * nx).coerceIn(-9f, 9f)
                    plinkoVy = min(plinkoVy - 1.9f * dot * ny, 2.5f)
                    audio.sfxPlinkoPeg()
                }
            }

            if (plinkoVy < -0.5f) {
                for (i in 0 until 4) {
                    val s = plinkoSlots[i]
                    if (abs(plinkoBallX - s.x) < 1.7f && abs(plinkoBallZ - s.z) < 2.2f && plinkoBallY < 1.4f) {
                        plinkoPhase = PlinkoPhase.DONE
                        plinkoSlotT = 0f
                        plinkoBallVisible = false
                        resolvePlinkoSlot(i)
                        audio.sfxPlinkoWin()
                        emitHud(force = true)
                        return
                    }
                }
            }

            if (plinkoBallY < -1f) {
                plinkoPhase = PlinkoPhase.BOARD
                plinkoBallVisible = false
                plinkoResult = "The ball missed. Tap to drop again."
                plinkoVx = 0f; plinkoVy = 0f; plinkoSlamT = 0f
                plinkoBallX = 0f; plinkoBallY = 7.1f; plinkoBallZ = 0f
                emitHud(force = true)
            }
        } else if (plinkoPhase == PlinkoPhase.DONE) {
            plinkoSlotT += dt
            if (plinkoSlotT > 2.6f) {
                plinkoActive = false
                plinkoPhase = PlinkoPhase.BOARD
                startGameInternal()
            }
        }
    }

    private fun resolvePlinkoSlot(index: Int) {
        plinkoSlotsHit[index] = true
        val owned = save.skins.toSet()
        val prize = save.customCharacters.firstOrNull { it.asPrize && !it.unlocked }
        if (prize != null) {
            save = save.copy(
                customCharacters = save.customCharacters.map {
                    if (it.id == prize.id) it.copy(unlocked = true) else it
                }
            )
            plinkoResult = "Prize skin: ${prize.name}"
        } else if (GameCatalog.PLINKO_SKINS.all { it in owned }) {
            save = save.copy(gems = save.gems + GameCatalog.PLINKO_GEMS)
            plinkoResult = "All four skins owned. +${GameCatalog.PLINKO_GEMS} gems"
        } else {
            val pool = GameCatalog.PLINKO_SKINS.filter { it !in owned }
            val pick = pool[Random.nextInt(pool.size)]
            save = save.copy(skins = (save.skins + pick).distinct())
            plinkoResult = "New skin: ${GameCatalog.PLINKO_SKIN_NAMES[pick] ?: pick}"
        }
        listener.onSaveMutated(save)
    }

    private fun emitHud(force: Boolean) {
        val nextGoal = GameCatalog.LEVELS.map { it.goal }.firstOrNull { it > save.best } ?: 0
        val span = if (nextGoal > 0) nextGoal.toFloat() else PhysicsConfig.TIER_DIST
        val pct = if (boost > 0.05f) {
            ((boost / maxBoostDuration).coerceIn(0f, 1f) * 100f).roundToInt()
        } else {
            (boostMeter.coerceIn(0f, 1f) * 100f).roundToInt()
        }
        val distMeters = (-ballZ).toInt().coerceAtLeast(0)
        val activePowers = PowerUpKind.entries.mapNotNull { kind ->
            val rem = powerUpTimers[kind] ?: 0f
            if (rem > 0.05f) {
                ActivePowerUpHud(
                    kind = kind,
                    remainingSec = rem,
                    ratio = (rem / kind.durationSec).coerceIn(0f, 1f)
                )
            } else {
                null
            }
        }
        listener.onHudUpdated(
            HudSnapshot(
                mode = mode,
                score = score.toInt(),
                best = save.best,
                crowns = save.crowns,
                gemsDisplay = if (mode == GameMode.MENU) save.gems else runGems,
                runGems = runGems,
                boostPct = pct,
                distanceMeters = distMeters,
                multiplier = multiplier,
                multiplierCandies = multiplierCandies,
                comboStreak = comboStreak,
                maxComboStreak = maxComboStreak,
                comboRank = comboRankLabel(multiplier),
                streakTimerRatio = if (streakDecayT > 0f) (streakDecayT / maxStreakWindow).coerceIn(0f, 1f) else 0f,
                obstaclesCleared = obstaclesCleared,
                candiesCrushed = candiesCrushed,
                powerUpsCollected = powerUpsCollected,
                activePowerUps = activePowers,
                candyCrushActive = boost > 0.05f || isPowerUpActive(PowerUpKind.SUGAR_RUSH),
                comboCalloutText = comboCalloutText,
                comboCalloutId = comboCalloutSeq,
                progressRatio = (score / span).coerceIn(0f, 1f),
                overTitle = overTitle,
                unlockedLevelName = unlockedLevelName,
                toastId = toastSeq,
                plinkoActive = plinkoActive,
                plinkoPhase = plinkoPhase,
                plinkoSlotsHit = plinkoSlotsHit.toList(),
                plinkoResult = plinkoResult,
                dayCycle = dayCycle,
                fixedNight = GameCatalog.isFixedNightTheme(activeThemeIndex)
            )
        )
    }

    private fun rand(a: Float, b: Float) = a + Random.nextFloat() * (b - a)
    private fun sideSign() = if (Random.nextBoolean()) 1 else -1
    private fun damp(cur: Float, target: Float, lambda: Float, dt: Float) =
        cur + (target - cur) * (1f - exp(-lambda * dt))

    private fun hexToRgb(hex: Int, out: FloatArray) {
        out[0] = ((hex shr 16) and 0xFF) / 255f
        out[1] = ((hex shr 8) and 0xFF) / 255f
        out[2] = (hex and 0xFF) / 255f
    }

    private fun lerpRgb(cur: FloatArray, target: FloatArray, k: Float) {
        cur[0] += (target[0] - cur[0]) * k
        cur[1] += (target[1] - cur[1]) * k
        cur[2] += (target[2] - cur[2]) * k
    }
}
