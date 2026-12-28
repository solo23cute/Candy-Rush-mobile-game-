package com.example.data

import kotlin.math.abs

enum class GameMode {
    MENU, INTRO, PLAYING, PAUSED, FALLING, OVER, PLINKO
}

enum class TreeKind {
    MACARON, CANE, GUM, CUPCAKE, LOLLIPOP
}

data class BiomeTheme(
    val name: String,
    val fogColor: Int,
    val waterColor: Int,
    val grassBase: Int,
    val stripeColor: Int,
    val sprinkles: List<Int>,
    val sponge: Int,
    val spongeLight: Int,
    val spongeDark: Int,
    val skyTint: Int,
    val rail: Int,
    val hurdle: Int,
    val grav: Float,
    val jump: Float
)

data class GameLevel(
    val id: String,
    val index: Int,
    val name: String,
    val themeIndex: Int,
    val goal: Int,
    val tintColor: Int,
    val isRainbow: Boolean = false
)

data class SkinDef(
    val id: String,
    val name: String,
    val price: Int,
    val color: Int,
    val emissive: Int = 0,
    val isCustom: Boolean = false
)

/** Original crystal shard / crown design worn by one crystal-gummy character. */
enum class CrystalCrownKind {
    MOHAWK, GEM_CROWN, FIN_CREST, HORNS, STAR_ANTENNA,
    BLOOM, BUBBLES, BACK_SPIKES, HALO, DIAMOND_CROWN
}

/**
 * One original crystal-gummy playable character: a translucent gummy-crystal
 * body with a glowing inner core, faceted shard hair/crown and sparkles.
 * Characters ride the existing skin shop/save system (their [id] is also a
 * [SkinDef] id in [GameCatalog.BASE_SKINS]), so buying, equipping and saving
 * them uses the shared shop transaction with no double-charge. The renderer
 * builds a distinct procedural 3D model per [crown] instead of the Puff mesh.
 * [crystalBonus] is the small trait: extra gems for every candy crystal
 * collectible picked up while this character is equipped (they also gently
 * attract nearby candy crystals). Classic skins stay purely cosmetic.
 */
data class CrystalCharacterDef(
    val id: String,
    val name: String,
    val price: Int,
    val flavor: String,
    val bodyColor: Int,
    val coreColor: Int,
    val accentColor: Int,
    val crown: CrystalCrownKind,
    val crystalBonus: Int,
    val hue: Float,
    val sat: Float = 1.35f,
    val light: Float = 1.08f,
    val bodyWidth: Float = 1f,
    val bodyHeight: Float = 1f,
    val facetCount: Int = 8
) {
    val traitLabel: String get() = "+$crystalBonus gems per candy crystal"
}

enum class CrystalRarity(val label: String) {
    COMMON("Common"), RARE("Rare"), EPIC("Epic"), LEGENDARY("Legendary")
}

/** Original 3D shape of one candy crystal collectible type. */
enum class CrystalShape {
    SHARD, POINT, SPIKE, PRISM, CLUSTER, HEART,
    GEODE, CHUNK, ORB, STAR, CRESCENT, TEARDROP
}

/**
 * One original candy crystal collectible type found during runs. Rarer types
 * spawn less often ([spawnWeight]) and pay more gems/score. Collected counts
 * persist in the save's crystal collection.
 */
data class CandyCrystalDef(
    val id: String,
    val name: String,
    val flavor: String,
    val rarity: CrystalRarity,
    val shape: CrystalShape,
    val color: Int,
    val accent: Int,
    val gemReward: Int,
    val scoreReward: Int,
    val spawnWeight: Int
)

data class MakerSkinDef(
    val id: String,
    val name: String,
    val hue: Float,
    val satMult: Float,
    val lightMult: Float,
    val original: Boolean = false,
    val rainbow: Boolean = false
)

/** The three ways the skin code turns an image into a skin. */
enum class RecolorMode(val label: String) {
    /** Recolour the fur and keep the eyes, mouth and greys as they are. */
    FUR("Fur + eyes"),
    /** Put the chosen colour over any image, B&W and dark pictures too. */
    TINT("Colorize"),
    /** Map the light and dark of the image onto a strong two-colour ramp. */
    DUOTONE("Duotone")
}

data class PatternDef(
    val id: String,
    val name: String,
    val category: String,
    val desc: String
)

enum class TrailKind {
    NONE, DOT, BUBBLE, STAR, HEART, FIREWORK, DRIZZLE, GROUND_RIBBON, FIRE, LIGHTNING
}

enum class PetAbility { COIN_BONUS, MAGNET, BOUNCE, SHIELD_CHANCE, SCORE_BONUS, SPARK_BONUS }

/**
 * Original procedural 3D body design for a pet companion. [ROUND] is the
 * classic round puff body used by the first 20 pets; every newer pet gets
 * its own kind so the renderer builds a genuinely different model (body
 * shape, ears/horns/wings/tails/accessories), not a recolor of one mesh.
 */
enum class PetBodyKind {
    ROUND, DRAGON, UNICORN, PHOENIX, KITSUNE, AXOLOTL, CAPYBARA, RED_PANDA,
    OWL, JELLYFISH, ROBOT, ALIEN, DINO, SEAHORSE, GOLEM, MUSHROOM, BEE,
    BUTTERFLY, TURTLE, FROG, CAT, DOG, BEAR, CUPCAKE, GUMBALL, JELLYBEAN,
    LOLLIPOP, MARSHMALLOW
}

data class PetDef(
    val id: String,
    val name: String,
    val price: Int,
    /** GLB asset for the classic pets; empty for procedural [body] models. */
    val modelAsset: String,
    val color: Int,
    val accent: Int,
    val ability: PetAbility,
    val abilityLabel: String,
    val followSide: Float = 1f,
    val bobSpeed: Float = 6f,
    val scale: Float = 0.55f,
    val body: PetBodyKind = PetBodyKind.ROUND,
    /** SpriteHollow Puffle Book origin, empty for native pets. */
    val bookId: String = "",
    val bookFamily: String = "",
    val bookTier: String = ""
)

data class TrailDef(
    val id: String,
    val name: String,
    val price: Int,
    val kind: TrailKind,
    val colors: List<Int>,
    val size: Float = 0.6f,
    val life: Float = 0.65f,
    val rate: Float = 0.03f
)

data class WorldItemDef(
    val id: String,
    val name: String,
    val price: Int,
    val tint: Int = 0xFFFFFF
)

enum class CustomModelKind {
    PUFF_BASE,
    IMPORTED_3D,
    IMAGE_3D_RELIEF,
    IMAGE_3D_ORB,
    IMAGE_3D_BLOCK
}

enum class UnlockRuleType {
    UNLOCKED,
    GEMS,
    SCORE,
    COINS
}

data class CustomCharacterDef(
    val id: String,
    val name: String,
    val modelKind: CustomModelKind,
    val meshFile: String? = null,
    val texFile: String? = null,
    val accentColor: Int = 0xB07CF0,
    val unlockType: UnlockRuleType = UnlockRuleType.UNLOCKED,
    val unlockTarget: Int = 0,
    val unlocked: Boolean = true,
    /** True when this created skin is the prize of the day-7 reward and a Plinko slot. */
    val asPrize: Boolean = false,
    /** Id of the shop skin (Galaxy, Lava...) that recolors this model, or "" for its own texture. */
    val skin: String = "",
    /**
     * The eye balls of this model, 7 numbers each: x, y, z, nx, ny, nz and radius, in the units
     * of the model. They are kept with the model, so a skin never takes the eyes away.
     */
    val eyeData: List<Float> = emptyList()
)

enum class CandyWeather { CLEAR, RAIN, SNOW, THUNDER, WIND, SANDSTORM, METEOR }

data class DailyRewardDef(
    val day: Int,
    val title: String,
    val gems: Int,
    val crowns: Int = 0,
    val bonusSkinId: String? = null
)

object PhysicsConfig {
    const val ROAD_W = 21f
    const val HALF_W = ROAD_W / 2f
    const val SEG_LEN = 20f
    const val SEG_COUNT = 12
    const val WORLD_START_Z = 12f

    const val BALL_R = 0.9f
    // Slightly forgiving contact radius: visual edges should touch before a run is ended.
    const val OBSTACLE_HITBOX_SCALE = 0.88f
    const val PLAYER_HITBOX_SCALE = 0.72f
    fun obstacleCollisionRadius(obstacleRadius: Float): Float =
        obstacleRadius.coerceAtLeast(0f) * OBSTACLE_HITBOX_SCALE + BALL_R * PLAYER_HITBOX_SCALE
    const val STEER_LIMIT = HALF_W + 3.4f
    const val DECK_TOP = 1.1f
    const val DECK_EDGE = HALF_W + 0.4f
    const val CURB_WIDTH = 1.1f
    const val DECK_SLOW = 0.84f

    const val BASE_SPEED = 21.5f
    const val MAX_SPEED = 58f
    const val ACCELERATION = 30f
    const val DECELERATION = 9f
    // Responsive ground steering with enough air authority to correct a jump trajectory.
    const val TURN_SPEED = 145f
    const val AIR_TURN_SPEED = 60f
    const val AIR_CONTROL_PERCENT = 0.52f
    const val SPEED_INCREASE_RATE = 0.60f
    const val ANGULAR_SPEED_MULT = 1.0f
    const val VISUAL_SPIN_MULT = 1.75f

    const val GRAVITY = 30f
    const val MAX_FALL_SPEED = -60f
    const val HOP_VY = 14f
    const val PAD_VY = 13f
    const val RAMP_VY = 10f
    const val SLAM_VY = 26f
    const val COYOTE_TIME = 0.15f
    const val JUMP_BUFFER = 0.16f
    const val BOUNCE_MULTIPLIER = 0.3f

    const val CAM_FOLLOW_DISTANCE = 8.0f
    const val CAM_FOLLOW_HEIGHT = 4.0f
    const val CAM_SMOOTHING = 0.15f
    const val CAM_FOV = 68f

    const val TIER_DIST = 300f
    const val PICK_R = 1.5f
    const val DUCK_TIME = 0.75f

    const val SPAWN_SAFE_ZONE = 110f
    const val SPAWN_MARGIN = 8.4f
    /**
     * Minimum side-to-side separation between obstacles on the same segment.
     * Kept wide enough to preserve a readable steering corridor.
     */
    const val SPAWN_GAP = 3.8f
    /** Smallest clear width the runners can steer through. */
    const val SPAWN_LANE = 2.6f
    // Keep each obstacle row tightly grouped so successive rows have a predictable approach window.
    const val SPAWN_Z_RANGE = 3f

    const val RUNNER_LANE_COUNT = 7
    val RUNNER_LANE_CENTERS = floatArrayOf(-8.4f, -5.6f, -2.8f, 0f, 2.8f, 5.6f, 8.4f)

    const val INTRO_LOOK = 0.9f
    const val INTRO_TURN = 0.6f
    const val INTRO_TOTAL = 1.5f

    fun groundY(x: Float): Float {
        val ax = abs(x)
        if (ax <= DECK_EDGE) return 0f
        val t = ((ax - DECK_EDGE) / CURB_WIDTH).coerceIn(0f, 1f)
        return DECK_TOP * t * t * (3f - 2f * t)
    }
}

object GameCatalog {
    val THEMES = listOf(
        BiomeTheme(
            name = "Pastel Cloudway",
            fogColor = 0xFFFADAEF.toInt(),
            waterColor = 0xFF6B3A23.toInt(), // Rich chocolate river!
            grassBase = 0xFFFFB8DA.toInt(), // Lush pink frosted riverbanks
            stripeColor = 0x26FF70B8,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD93D.toInt(), 0xFF66E8FF.toInt(), 0xFFB07CFF.toInt(), 0xFFFF66A6.toInt()),
            sponge = 0xFFC27B48.toInt(), spongeLight = 0xFFD99765.toInt(), spongeDark = 0xFF8C4E29.toInt(),
            skyTint = 0xFFFFFFFF.toInt(), rail = 0xFF3BF4FF.toInt(), hurdle = 0xFFFF5CD1.toInt(),
            grav = 1.0f, jump = 1.0f
        ),
        BiomeTheme(
            name = "Berry Swirl Sunset",
            fogColor = 0xFFFDC2CF.toInt(),
            waterColor = 0xFFFB7185.toInt(),
            grassBase = 0xFFFFC2D4.toInt(),
            stripeColor = 0x26E11D48,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFE11D48.toInt(), 0xFFFBBF24.toInt(), 0xFFFB7185.toInt(), 0xFFF472B6.toInt()),
            sponge = 0xFF7A3A52.toInt(), spongeLight = 0xFF96506A.toInt(), spongeDark = 0xFF5C2A3D.toInt(),
            skyTint = 0xFFFFD7E0.toInt(), rail = 0xFFFB7185.toInt(), hurdle = 0xFFE11D48.toInt(),
            grav = 1.04f, jump = 1.03f
        ),
        BiomeTheme(
            name = "Chocolate Hills",
            fogColor = 0xFFF0D2B4.toInt(),
            waterColor = 0xFFC78A5C.toInt(),
            grassBase = 0xFFF6C88A.toInt(),
            stripeColor = 0x29BE6E28,
            sprinkles = listOf(0xFFFFF6E0.toInt(), 0xFFFF8F5A.toInt(), 0xFFA5D76A.toInt(), 0xFF7C4A2C.toInt()),
            sponge = 0xFF5C3320.toInt(), spongeLight = 0xFF7A4730.toInt(), spongeDark = 0xFF3F2114.toInt(),
            skyTint = 0xFFFFE9CF.toInt(), rail = 0xFFFFD28A.toInt(), hurdle = 0xFFFF8F5A.toInt(),
            grav = 1.03f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Starlight Cosmos",
            fogColor = 0xFF4B2A8A.toInt(),
            waterColor = 0xFF7C5CFF.toInt(),
            grassBase = 0xFFD8B4FE.toInt(),
            stripeColor = 0x2E7C3AED,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFA5F3FC.toInt(), 0xFFFBCFE8.toInt(), 0xFFFDE047.toInt(), 0xFFC7D2FE.toInt()),
            sponge = 0xFF3B1D6E.toInt(), spongeLight = 0xFF553089.toInt(), spongeDark = 0xFF2A1450.toInt(),
            skyTint = 0xFFC9B8FF.toInt(), rail = 0xFF5EEAD4.toInt(), hurdle = 0xFFA855F7.toInt(),
            grav = 0.78f, jump = 0.96f
        ),
        BiomeTheme(
            name = "Sugar Rush Grand Prix",
            fogColor = 0xFFF3B6DD.toInt(),
            waterColor = 0xFF2DD4BF.toInt(),
            grassBase = 0xFFA5F3FC.toInt(),
            stripeColor = 0x24F43F5E,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFF43F5E.toInt(), 0xFFFDE047.toInt(), 0xFFA855F7.toInt(), 0xFFBBF7D0.toInt()),
            sponge = 0xFF7A2F5E.toInt(), spongeLight = 0xFF9C3F78.toInt(), spongeDark = 0xFF5C2146.toInt(),
            skyTint = 0xFFFFD0EA.toInt(), rail = 0xFF2DD4BF.toInt(), hurdle = 0xFFF43F5E.toInt(),
            grav = 1.12f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Lilac Puff",
            fogColor = 0xFFE6D4FF.toInt(),
            waterColor = 0xFFC7A8F5.toInt(),
            grassBase = 0xFFE6D4FF.toInt(),
            stripeColor = 0x298B5CF6,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFC4B5FD.toInt(), 0xFFF9A8D4.toInt(), 0xFFFDE047.toInt(), 0xFFA78BFA.toInt()),
            sponge = 0xFF6D4FA8.toInt(), spongeLight = 0xFF8F6AC9.toInt(), spongeDark = 0xFF4C3278.toInt(),
            skyTint = 0xFFE9D9FF.toInt(), rail = 0xFFC4B5FD.toInt(), hurdle = 0xFF8B5CF6.toInt(),
            grav = 0.95f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Pastel Rainbow",
            fogColor = 0xFFE9D5FF.toInt(),
            waterColor = 0xFF9BE8FF.toInt(),
            grassBase = 0xFFCDEFFF.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFB6D9.toInt(), 0xFFFFE9C6.toInt(), 0xFFD6F7E8.toInt(), 0xFFD4ECFF.toInt(), 0xFFEAD4FF.toInt()),
            sponge = 0xFF7A5AA8.toInt(), spongeLight = 0xFF9C7BC9.toInt(), spongeDark = 0xFF5A3F80.toInt(),
            skyTint = 0xFFF7D9FF.toInt(), rail = 0xFFFFD1E6.toInt(), hurdle = 0xFFA78BFA.toInt(),
            grav = 0.98f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Sprite Hollows",
            fogColor = 0xFF2B1754.toInt(),
            waterColor = 0xFF5B3FA0.toInt(),
            grassBase = 0xFF8B6BD6.toInt(),
            stripeColor = 0x1FFFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF5EEAD4.toInt(), 0xFFF9A8D4.toInt(), 0xFFFDE047.toInt(), 0xFFC4B5FD.toInt()),
            sponge = 0xFF2A144A.toInt(), spongeLight = 0xFF45266F.toInt(), spongeDark = 0xFF1A0D33.toInt(),
            skyTint = 0xFF9B7AD8.toInt(), rail = 0xFF5EEAD4.toInt(), hurdle = 0xFFEC4899.toInt(),
            grav = 0.85f, jump = 0.98f
        ),
        BiomeTheme(
            name = "UV Prism",
            fogColor = 0xFF2A1755.toInt(),
            waterColor = 0xFF7C5CFF.toInt(),
            grassBase = 0xFFB9A6FF.toInt(),
            stripeColor = 0x245EEAD4,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF5EEAD4.toInt(), 0xFFFDE047.toInt(), 0xFFF9A8D4.toInt(), 0xFFA78BFA.toInt()),
            sponge = 0xFF3A2166.toInt(), spongeLight = 0xFF56358C.toInt(), spongeDark = 0xFF251344.toInt(),
            skyTint = 0xFFB8A6FF.toInt(), rail = 0xFFFDE047.toInt(), hurdle = 0xFF5EEAD4.toInt(),
            grav = 0.88f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Rainbow Candy Parade",
            fogColor = 0xFFF6E3FF.toInt(),
            waterColor = 0xFF8FE3FF.toInt(),
            grassBase = 0xFFFFE3F6.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF4D6D.toInt(), 0xFFFFA53D.toInt(), 0xFFFFE94D.toInt(), 0xFF5CE07A.toInt(), 0xFF4DC3FF.toInt(), 0xFFB07CFF.toInt()),
            sponge = 0xFF7A5AA8.toInt(), spongeLight = 0xFF9C7BC9.toInt(), spongeDark = 0xFF5A3F80.toInt(),
            skyTint = 0xFFFFF4FF.toInt(), rail = 0xFFFF6FB5.toInt(), hurdle = 0xFFFF4D9E.toInt(),
            grav = 0.96f, jump = 1.10f
        ),
        BiomeTheme(
            name = "Neon Starlight Night",
            fogColor = 0xFF1A0B3D.toInt(),
            waterColor = 0xFF2BD9FF.toInt(),
            grassBase = 0xFF3A1F66.toInt(),
            stripeColor = 0x3346F0FF,
            sprinkles = listOf(0xFF46F0FF.toInt(), 0xFFFF57D8.toInt(), 0xFFFFE94D.toInt(), 0xFF9CFF57.toInt(), 0xFFB07CFF.toInt()),
            sponge = 0xFF2C1560.toInt(), spongeLight = 0xFF4A2A8A.toInt(), spongeDark = 0xFF140830.toInt(),
            skyTint = 0xFF3B2A78.toInt(), rail = 0xFF46F0FF.toInt(), hurdle = 0xFFFF57D8.toInt(),
            grav = 0.92f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Pastel Dreamland",
            fogColor = 0xFFF3DDFF.toInt(),
            waterColor = 0xFFB9E8FF.toInt(),
            grassBase = 0xFFFFE6F4.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFC1E3.toInt(), 0xFFC7F0FF.toInt(), 0xFFFFF1B8.toInt(), 0xFFD9C8FF.toInt(), 0xFFC8FFDF.toInt()),
            sponge = 0xFFE8B7D9.toInt(), spongeLight = 0xFFF7D3EA.toInt(), spongeDark = 0xFFB888B8.toInt(),
            skyTint = 0xFFE4D6FF.toInt(), rail = 0xFFBFF3FF.toInt(), hurdle = 0xFFFFA8D8.toInt(),
            grav = 0.9f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Twilight Dreamland",
            fogColor = 0xFFD9C6FF.toInt(),
            waterColor = 0xFF9FD6FF.toInt(),
            grassBase = 0xFFF2D6F0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFB3DC.toInt(), 0xFFAEE6FF.toInt(), 0xFFFFEFA8.toInt(), 0xFFC9B6FF.toInt(), 0xFFB8FFD9.toInt()),
            sponge = 0xFFB78CCB.toInt(), spongeLight = 0xFFD7AEE0.toInt(), spongeDark = 0xFF8A6AA6.toInt(),
            skyTint = 0xFFB9A3F0.toInt(), rail = 0xFFA8ECFF.toInt(), hurdle = 0xFFF59BD0.toInt(),
            grav = 0.9f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Sunrise Dreamland",
            fogColor = 0xFFFFE0D6.toInt(),
            waterColor = 0xFFFFC9E0.toInt(),
            grassBase = 0xFFFFE9DA.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFB38A.toInt(), 0xFFFFE08A.toInt(), 0xFFFFA8C8.toInt(), 0xFFC8F0FF.toInt(), 0xFFD8C8FF.toInt()),
            sponge = 0xFFEBB59A.toInt(), spongeLight = 0xFFFAD2BD.toInt(), spongeDark = 0xFFBF8A74.toInt(),
            skyTint = 0xFFFFD6BE.toInt(), rail = 0xFFFFE28A.toInt(), hurdle = 0xFFFF9EB8.toInt(),
            grav = 0.9f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Alien Candy Galaxy",
            fogColor = 0xFF2A1450.toInt(),
            waterColor = 0xFF62FFB0.toInt(),
            grassBase = 0xFF5B2D8A.toInt(),
            stripeColor = 0x3362FFB0,
            sprinkles = listOf(0xFF62FFB0.toInt(), 0xFFFF6BD6.toInt(), 0xFFFFE94D.toInt(), 0xFF6BD8FF.toInt(), 0xFFB07CFF.toInt()),
            sponge = 0xFF3D1E66.toInt(), spongeLight = 0xFF5E3592.toInt(), spongeDark = 0xFF1F0C38.toInt(),
            skyTint = 0xFF5A2FA0.toInt(), rail = 0xFF62FFB0.toInt(), hurdle = 0xFFFF6BD6.toInt(),
            grav = 0.9f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Chocolate Cafe Night",
            fogColor = 0xFF1E1036.toInt(),
            waterColor = 0xFF4A2412.toInt(),
            grassBase = 0xFF7A3B6B.toInt(),
            stripeColor = 0x33FFD27A,
            sprinkles = listOf(0xFFFFD27A.toInt(), 0xFFFF6FB7.toInt(), 0xFF7CF0FF.toInt(), 0xFFFF9F4A.toInt(), 0xFFB9FF6B.toInt()),
            sponge = 0xFF6B3A1E.toInt(), spongeLight = 0xFF8C5230.toInt(), spongeDark = 0xFF3D1E0F.toInt(),
            skyTint = 0xFF3A2175.toInt(), rail = 0xFFFF6FB7.toInt(), hurdle = 0xFFFFD27A.toInt(),
            grav = 0.92f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Cake Kingdom",
            fogColor = 0xFFFFE7F2.toInt(),
            waterColor = 0xFFFFB3D9.toInt(),
            grassBase = 0xFFFFF0F7.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF7AA8.toInt(), 0xFF9BE7FF.toInt(), 0xFFFFE27A.toInt(), 0xFFC9A6FF.toInt()),
            sponge = 0xFFE7C08E.toInt(), spongeLight = 0xFFF7DDB8.toInt(), spongeDark = 0xFFB98A52.toInt(),
            skyTint = 0xFFFFD1E8.toInt(), rail = 0xFFFFFFFF.toInt(), hurdle = 0xFFFF7AA8.toInt(),
            grav = 0.9f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Sweet Treats Boardwalk",
            fogColor = 0xFFFFEAD6.toInt(),
            waterColor = 0xFFFFC77A.toInt(),
            grassBase = 0xFFFFF3E0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFB347.toInt(), 0xFFFF6FA8.toInt(), 0xFF8FE3FF.toInt(), 0xFFB8FF8A.toInt()),
            sponge = 0xFFD8A060.toInt(), spongeLight = 0xFFEEC28A.toInt(), spongeDark = 0xFF8C5A30.toInt(),
            skyTint = 0xFFFFD9B0.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFFF8F6B.toInt(),
            grav = 0.9f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Cotton Candy Clouds",
            fogColor = 0xFFFBE3F5.toInt(),
            waterColor = 0xFFB9E6FF.toInt(),
            grassBase = 0xFFFFE4F4.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFB6E1.toInt(), 0xFFBDEBFF.toInt(), 0xFFFFF0A8.toInt(), 0xFFD8C4FF.toInt()),
            sponge = 0xFFF2B8DC.toInt(), spongeLight = 0xFFFFD9EE.toInt(), spongeDark = 0xFFC48AB8.toInt(),
            skyTint = 0xFFE8CCFF.toInt(), rail = 0xFFFFB6E1.toInt(), hurdle = 0xFF9BDFFF.toInt(),
            grav = 0.88f, jump = 1.08f
        ),
        // Night sky, neon rainbow arcs, candy cane rails and a glowing ice road.
        BiomeTheme(
            name = "Midnight Candy Cane",
            fogColor = 0xFF231146.toInt(),
            waterColor = 0xFF4FD8FF.toInt(),
            grassBase = 0xFFE7C0F8.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF4D6D.toInt(), 0xFF5CE1E6.toInt(), 0xFFFFE45C.toInt(), 0xFF8CFFB0.toInt()),
            sponge = 0xFF4A2A6E.toInt(), spongeLight = 0xFF6B4290.toInt(), spongeDark = 0xFF2E1948.toInt(),
            skyTint = 0xFF8B6BD8.toInt(), rail = 0xFFFF5C8A.toInt(), hurdle = 0xFF5CE1E6.toInt(),
            grav = 0.86f, jump = 1.06f
        ),
        // Six night levels from the new pictures: chicks and eggs, gummy bears, rain, gummy
        // garden, cupcake chick house and the midnight fast food rush. They all share the
        // night sky, candy cane rails and neon rainbow of the Midnight look.
        BiomeTheme(
            name = "Chick Nest Hollow",
            fogColor = 0xFF231146.toInt(),
            waterColor = 0xFF4FD8FF.toInt(),
            grassBase = 0xFFE7C0F8.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFE45C.toInt(), 0xFFFF6FA8.toInt(), 0xFF5CE1E6.toInt(), 0xFF8CFFB0.toInt()),
            sponge = 0xFF4A2A6E.toInt(), spongeLight = 0xFF6B4290.toInt(), spongeDark = 0xFF2E1948.toInt(),
            skyTint = 0xFF8B6BD8.toInt(), rail = 0xFFFF5C8A.toInt(), hurdle = 0xFF5CE1E6.toInt(),
            grav = 0.86f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Gummy Bear Egg Hunt",
            fogColor = 0xFF261048.toInt(),
            waterColor = 0xFF6FCBFF.toInt(),
            grassBase = 0xFFE9C6FF.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF4D6D.toInt(), 0xFF8CFFB0.toInt(), 0xFF5CE1E6.toInt(), 0xFFFFE45C.toInt()),
            sponge = 0xFF4C2C74.toInt(), spongeLight = 0xFF6E4696.toInt(), spongeDark = 0xFF2F1A4C.toInt(),
            skyTint = 0xFF8F6FDF.toInt(), rail = 0xFFFF6FB5.toInt(), hurdle = 0xFFFFD84D.toInt(),
            grav = 0.88f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Rainy Rainbow Nests",
            fogColor = 0xFF1F1A4A.toInt(),
            waterColor = 0xFF6FA8FF.toInt(),
            grassBase = 0xFFDCCBF5.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF9BD8FF.toInt(), 0xFFFFD6F0.toInt(), 0xFFFFE45C.toInt(), 0xFFB388FF.toInt()),
            sponge = 0xFF42306E.toInt(), spongeLight = 0xFF634A92.toInt(), spongeDark = 0xFF2A1E48.toInt(),
            skyTint = 0xFF7D74C9.toInt(), rail = 0xFF7CD4FF.toInt(), hurdle = 0xFFB388FF.toInt(),
            grav = 0.84f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Gummy Garden Grove",
            fogColor = 0xFF1D1A3C.toInt(),
            waterColor = 0xFF56E0B0.toInt(),
            grassBase = 0xFFD8F0D0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF8CFF8A.toInt(), 0xFFFF8A3D.toInt(), 0xFFC9A6FF.toInt(), 0xFFFFE45C.toInt()),
            sponge = 0xFF3E2E62.toInt(), spongeLight = 0xFF5E4886.toInt(), spongeDark = 0xFF281C44.toInt(),
            skyTint = 0xFF7C79C4.toInt(), rail = 0xFFFF7A8A.toInt(), hurdle = 0xFF8CFF8A.toInt(),
            grav = 0.88f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Cupcake Chick Cottage",
            fogColor = 0xFF2A1148.toInt(),
            waterColor = 0xFF63D8FF.toInt(),
            grassBase = 0xFFF2C8E8.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF9ACB.toInt(), 0xFF9BE8FF.toInt(), 0xFFFFE45C.toInt(), 0xFFC9A6FF.toInt()),
            sponge = 0xFF522A70.toInt(), spongeLight = 0xFF744094.toInt(), spongeDark = 0xFF32184C.toInt(),
            skyTint = 0xFF9C6FD8.toInt(), rail = 0xFFFF8FC0.toInt(), hurdle = 0xFF9BE8FF.toInt(),
            grav = 0.90f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Midnight Fast Food Rush",
            fogColor = 0xFF2B1440.toInt(),
            waterColor = 0xFFFFB45C.toInt(),
            grassBase = 0xFFF5D6A8.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD24D.toInt(), 0xFFFF8A3D.toInt(), 0xFFE23D4D.toInt(), 0xFF8CFF8A.toInt()),
            sponge = 0xFF5A2E4E.toInt(), spongeLight = 0xFF7C4468.toInt(), spongeDark = 0xFF3A1C32.toInt(),
            skyTint = 0xFFA06FCB.toInt(), rail = 0xFFFFD24D.toInt(), hurdle = 0xFFFF8A3D.toInt(),
            grav = 0.90f, jump = 1.06f
        ),
        // The five newest night levels each have their own look, taken from their banner art:
        // the candy runway, the burger boulevard, the golden coop farm, the gummy bear parade
        // and the crystal nest circuit.
        BiomeTheme(
            name = "Candy Runway",
            fogColor = 0xFF1D1248.toInt(),
            waterColor = 0xFF56D8FF.toInt(),
            grassBase = 0xFFE9C6FF.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF6FD8.toInt(), 0xFFFFE45C.toInt(), 0xFF5CE1E6.toInt(), 0xFFB07CFF.toInt(), 0xFF8CFFB0.toInt()),
            sponge = 0xFF3E2468.toInt(), spongeLight = 0xFF5E3A94.toInt(), spongeDark = 0xFF261548.toInt(),
            skyTint = 0xFF7C68D2.toInt(), rail = 0xFF5CE1E6.toInt(), hurdle = 0xFFFF5C8A.toInt(),
            grav = 0.88f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Burger Boulevard",
            fogColor = 0xFF25104A.toInt(),
            waterColor = 0xFF63D4FF.toInt(),
            grassBase = 0xFFF2C6F0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD24D.toInt(), 0xFFFF6B6B.toInt(), 0xFFFF9A3C.toInt(), 0xFF8CFF8A.toInt(), 0xFFFF7AC2.toInt()),
            sponge = 0xFF4E265C.toInt(), spongeLight = 0xFF703A80.toInt(), spongeDark = 0xFF30143C.toInt(),
            skyTint = 0xFF9A66D8.toInt(), rail = 0xFFFFD24D.toInt(), hurdle = 0xFFFF8A3D.toInt(),
            grav = 0.90f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Golden Coop Run",
            fogColor = 0xFF2A124C.toInt(),
            waterColor = 0xFF6BD8FF.toInt(),
            grassBase = 0xFFF7D2E4.toInt(),
            stripeColor = 0x33FFE08A,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFE08A.toInt(), 0xFFFF9ACB.toInt(), 0xFF5CE1E6.toInt(), 0xFFC9A6FF.toInt()),
            sponge = 0xFF5A2E62.toInt(), spongeLight = 0xFF7E4488.toInt(), spongeDark = 0xFF391C40.toInt(),
            skyTint = 0xFFA274DC.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFFF9AC0.toInt(),
            grav = 0.88f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Gummy Bear Parade",
            fogColor = 0xFF221046.toInt(),
            waterColor = 0xFF7CDCFF.toInt(),
            grassBase = 0xFFF4C8EE.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF5C6B.toInt(), 0xFFFFD84D.toInt(), 0xFF6BE07A.toInt(), 0xFF5CE1E6.toInt(), 0xFFB05BFF.toInt(), 0xFFFF7AC2.toInt()),
            sponge = 0xFF4A2A70.toInt(), spongeLight = 0xFF6E4498.toInt(), spongeDark = 0xFF2C1848.toInt(),
            skyTint = 0xFF8A62D8.toInt(), rail = 0xFF5CE1E6.toInt(), hurdle = 0xFFFF5C8A.toInt(),
            grav = 0.90f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Crystal Nest Circuit",
            fogColor = 0xFF211246.toInt(),
            waterColor = 0xFF5CE0FF.toInt(),
            grassBase = 0xFFF2D4F0.toInt(),
            stripeColor = 0x3364F0FF,
            sprinkles = listOf(0xFF5CE1E6.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFE45C.toInt(), 0xFFFF6FD8.toInt(), 0xFF8CFFB0.toInt(), 0xFFB07CFF.toInt()),
            sponge = 0xFF442C70.toInt(), spongeLight = 0xFF644494.toInt(), spongeDark = 0xFF281850.toInt(),
            skyTint = 0xFF8C6FD8.toInt(), rail = 0xFFFF7A8A.toInt(), hurdle = 0xFF5CE1E6.toInt(),
            grav = 0.87f, jump = 1.07f
        ),
        // Two daytime candy cities, taken from the Candy City Dash scenes: the pastel boulevard
        // with lollipop trees and wafer buildings, and the golden-hour metropolis of skyscrapers.
        BiomeTheme(
            name = "Sugar Boulevard",
            fogColor = 0xFFFFD6EA.toInt(),
            waterColor = 0xFFFFE0EF.toInt(),
            grassBase = 0xFFFFE5F1.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF4D94.toInt(), 0xFFFFD166.toInt(), 0xFF06D6A0.toInt(), 0xFF4CC9F0.toInt()),
            sponge = 0xFF9C5A32.toInt(), spongeLight = 0xFFBD7A50.toInt(), spongeDark = 0xFF7A3E20.toInt(),
            skyTint = 0xFFFFD6EA.toInt(), rail = 0xFFFF70A6.toInt(), hurdle = 0xFFFF4D94.toInt(),
            grav = 0.94f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Sugar Metropolis",
            fogColor = 0xFFF7B2D9.toInt(),
            waterColor = 0xFFF4C2D7.toInt(),
            grassBase = 0xFFFFE5F1.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF2A6D.toInt(), 0xFFFFD166.toInt(), 0xFF06D6A0.toInt(), 0xFF4CC9F0.toInt(), 0xFFFFF0F3.toInt()),
            sponge = 0xFF9C5632.toInt(), spongeLight = 0xFFBD7A50.toInt(), spongeDark = 0xFF6B3418.toInt(),
            skyTint = 0xFFF7B2D9.toInt(), rail = 0xFFFF5D9E.toInt(), hurdle = 0xFFFFD166.toInt(),
            grav = 0.92f, jump = 1.05f
        ),
        // Candy Critter Kingdom, taken from the Candy City Dash critter city: a sunny blue-sky
        // city with mint meadows, tiled sidewalks, critter towers, monorail and critter obstacles.
        BiomeTheme(
            name = "Candy Critter Kingdom",
            fogColor = 0xFFF7C6E0.toInt(),
            waterColor = 0xFFBDE0FE.toInt(),
            grassBase = 0xFFB9F5CE.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF2A6D.toInt(), 0xFFFFD166.toInt(), 0xFF06D6A0.toInt(), 0xFF4CC9F0.toInt(), 0xFFFF70A6.toInt()),
            sponge = 0xFF9C5632.toInt(), spongeLight = 0xFFBD7A50.toInt(), spongeDark = 0xFF6B3418.toInt(),
            skyTint = 0xFFBDE0FE.toInt(), rail = 0xFFFF70A6.toInt(), hurdle = 0xFFFFD166.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Ice Cream Cloudland, taken from the ice cream cone sky picture: a waffle track in the
        // clouds with giant ice cream cones, balloons, rainbows and candy gates.
        BiomeTheme(
            name = "Ice Cream Cloudland",
            fogColor = 0xFFFFE3F0.toInt(),
            waterColor = 0xFFFBEAF4.toInt(),
            grassBase = 0xFFFFE5F1.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF8FB8.toInt(), 0xFFFFD166.toInt(), 0xFF9BE8FF.toInt(), 0xFFC7A6FF.toInt()),
            sponge = 0xFFD9A066.toInt(), spongeLight = 0xFFE8B87A.toInt(), spongeDark = 0xFFB07A44.toInt(),
            skyTint = 0xFFFFDCE8.toInt(), rail = 0xFFFF9EC4.toInt(), hurdle = 0xFFFF70A6.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Boba Lantern Lane, taken from the night boba market picture: a warm lantern street with
        // wooden stalls, giant boba cups, crates, tapioca pearls and lantern gates.
        BiomeTheme(
            name = "Boba Lantern Lane",
            fogColor = 0xFF2A1B4A.toInt(),
            waterColor = 0xFF4A3328.toInt(),
            grassBase = 0xFF3A2A55.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFF8A3D.toInt(), 0xFFFF5C5C.toInt(), 0xFF9BE8FF.toInt(), 0xFFFFB3D9.toInt()),
            sponge = 0xFF4A3328.toInt(), spongeLight = 0xFF6B4A38.toInt(), spongeDark = 0xFF33221A.toInt(),
            skyTint = 0xFF2A1B4A.toInt(), rail = 0xFF6B4A38.toInt(), hurdle = 0xFFFF8A3D.toInt(),
            grav = 0.94f, jump = 1.06f
        ),
        // Marshmallow Meltdown, taken from the pink lava picture: a graham cracker track over pink
        // lava with marshmallow geysers, candy cane gates and a chocolate volcano.
        BiomeTheme(
            name = "Marshmallow Meltdown",
            fogColor = 0xFFFFB8C8.toInt(),
            waterColor = 0xFFFF6FA8.toInt(),
            grassBase = 0xFF5A3A2A.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF8FB8.toInt(), 0xFFFFD166.toInt(), 0xFF8FE8FF.toInt(), 0xFFC7A6FF.toInt()),
            sponge = 0xFF8A5A32.toInt(), spongeLight = 0xFFB07A44.toInt(), spongeDark = 0xFF5A3A22.toInt(),
            skyTint = 0xFFFFC8B8.toInt(), rail = 0xFF5A3A2A.toInt(), hurdle = 0xFFFF6FA8.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Crystal Cavern, taken from the crystal cave picture: a glowing gem tile track in a dark
        // purple cave with crystal clusters, geodes and hanging crystal stalactites.
        BiomeTheme(
            name = "Crystal Cavern",
            fogColor = 0xFF2A1B4A.toInt(),
            waterColor = 0xFF2A1B4A.toInt(),
            grassBase = 0xFF3A2A5A.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFF8FE8FF.toInt(), 0xFFFF8FD8.toInt(), 0xFFC7A6FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF6FA8FF.toInt()),
            sponge = 0xFF3A2A5A.toInt(), spongeLight = 0xFF5A4A8A.toInt(), spongeDark = 0xFF241A3A.toInt(),
            skyTint = 0xFF2A1B4A.toInt(), rail = 0xFF4A3A7A.toInt(), hurdle = 0xFF8FE8FF.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Gingerbread Aurora, taken from the snowy village picture: a night gingerbread village
        // under green aurora ribbons, with a white snow track between candy cane rope rails.
        BiomeTheme(
            name = "Gingerbread Aurora",
            fogColor = 0xFF17305C.toInt(),
            waterColor = 0xFF9FC4E8.toInt(),
            grassBase = 0xFFEAF3FF.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFE62B47.toInt(), 0xFFFFD166.toInt(), 0xFF8CFFB0.toInt(), 0xFFFF8FB8.toInt()),
            sponge = 0xFF5A3A28.toInt(), spongeLight = 0xFF7A5238.toInt(), spongeDark = 0xFF3E2618.toInt(),
            skyTint = 0xFF23457A.toInt(), rail = 0xFFE62B47.toInt(), hurdle = 0xFFFF5A5A.toInt(),
            grav = 0.94f, jump = 1.06f
        ),
        // Neon Candy Arcade, taken from the synthwave arcade picture: a dark purple night world
        // with a glossy neon grid floor, glowing cabinets, wireframe mountains and neon lollipops.
        BiomeTheme(
            name = "Neon Candy Arcade",
            fogColor = 0xFF140A32.toInt(),
            waterColor = 0xFF1A0B3A.toInt(),
            grassBase = 0xFF1A1038.toInt(),
            stripeColor = 0x334DF3FF,
            sprinkles = listOf(0xFF4DF3FF.toInt(), 0xFFFF4DDA.toInt(), 0xFFFFE45C.toInt(), 0xFF9D6BFF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF1E0A3E.toInt(), spongeLight = 0xFF3A1A6E.toInt(), spongeDark = 0xFF100520.toInt(),
            skyTint = 0xFF2A1258.toInt(), rail = 0xFF32F5FF.toInt(), hurdle = 0xFFFF4DDA.toInt(),
            grav = 0.92f, jump = 1.06f
        ),
        // Gummy Jungle, taken from the candy jungle picture: green jelly lanes around a red jelly
        // center lane, gummy bears, jellybean trees, chocolate waterfalls and jello hills.
        BiomeTheme(
            name = "Gummy Jungle",
            fogColor = 0xFFB8E8D8.toInt(),
            waterColor = 0xFF8A5A2A.toInt(),
            grassBase = 0xFF58C85A.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFF4D6D.toInt(), 0xFFFFD166.toInt(), 0xFF4CC9F0.toInt(), 0xFF06D6A0.toInt(), 0xFFFF8A3D.toInt(), 0xFFB07CFF.toInt()),
            sponge = 0xFF2E7D3A.toInt(), spongeLight = 0xFF4BA357.toInt(), spongeDark = 0xFF1E5A28.toInt(),
            skyTint = 0xFF9BE0F0.toInt(), rail = 0xFFFF4D6D.toInt(), hurdle = 0xFF3A2A1E.toInt(),
            grav = 0.94f, jump = 1.06f
        ),
        // Churro Canyon, taken from the churro desert picture: golden churro stick track, churro
        // cacti and stars, cinnamon cookie obstacles and a chocolate river under a warm sky.
        BiomeTheme(
            name = "Churro Canyon",
            fogColor = 0xFFF8D9A8.toInt(),
            waterColor = 0xFF6B3E22.toInt(),
            grassBase = 0xFFE8B56A.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFD99A4E.toInt(), 0xFFF2C88A.toInt(), 0xFFFFF3D6.toInt(), 0xFF6B3E22.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFFC98A3E.toInt(), spongeLight = 0xFFE2A858.toInt(), spongeDark = 0xFF9A6428.toInt(),
            skyTint = 0xFFFFE2B8.toInt(), rail = 0xFFE62B47.toInt(), hurdle = 0xFF6B3E22.toInt(),
            grav = 0.94f, jump = 1.06f
        ),
        // Pancake Hills, taken from the autumn pancake picture: pancake and syrup lanes, pancake
        // stacks with butter, autumn trees, waffle fences and a warm orange autumn sky.
        BiomeTheme(
            name = "Pancake Hills",
            fogColor = 0xFFFFE0A8.toInt(),
            waterColor = 0xFFB5651D.toInt(),
            grassBase = 0xFFE8A83E.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFE8B84D.toInt(), 0xFFB5651D.toInt(), 0xFFFFF0B8.toInt(), 0xFFE06A2B.toInt(), 0xFF4D5CC8.toInt()),
            sponge = 0xFFC98A3E.toInt(), spongeLight = 0xFFE2A858.toInt(), spongeDark = 0xFF94581E.toInt(),
            skyTint = 0xFFFFDCA0.toInt(), rail = 0xFFFF6A3D.toInt(), hurdle = 0xFF8A5526.toInt(),
            grav = 0.94f, jump = 1.06f
        ),
        // Cotton Candy Carnival, taken from the pastel carnival picture: pink blue plank track,
        // cotton candy clouds, ferris wheel, roller coaster, carnival tents and candy swirl posts.
        BiomeTheme(
            name = "Cotton Candy Carnival",
            fogColor = 0xFFFFD9EC.toInt(),
            waterColor = 0xFFFFE8F4.toInt(),
            grassBase = 0xFFFFD6EC.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFF7AB8.toInt(), 0xFF6FD2FF.toInt(), 0xFFFFD166.toInt(), 0xFFFFFFFF.toInt(), 0xFFC7A6FF.toInt()),
            sponge = 0xFFF2A6C8.toInt(), spongeLight = 0xFFFFC4DC.toInt(), spongeDark = 0xFFD27AA0.toInt(),
            skyTint = 0xFFBDE0FE.toInt(), rail = 0xFFFF5C9E.toInt(), hurdle = 0xFFFF8FB8.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Candy Cove Boardwalk, taken from the seaside picture: pastel plank boardwalk over a
        // turquoise sea with coral islands, rock arches, palms, jellyfish and a lighthouse.
        BiomeTheme(
            name = "Candy Cove Boardwalk",
            fogColor = 0xFFC4EFFF.toInt(),
            waterColor = 0xFF35C8E0.toInt(),
            grassBase = 0xFFF2D8A8.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFF7FD8E8.toInt(), 0xFFF6A6C2.toInt(), 0xFFF7E6B0.toInt(), 0xFFFFF8F0.toInt(), 0xFFFF8FB0.toInt()),
            sponge = 0xFFF2C89A.toInt(), spongeLight = 0xFFFFE2BC.toInt(), spongeDark = 0xFFD9A878.toInt(),
            skyTint = 0xFF9BE4FA.toInt(), rail = 0xFFFF8FB8.toInt(), hurdle = 0xFF8A5A32.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Donut Factory, taken from the donut factory picture: a warm indoor chocolate factory
        // with chocolate lanes, sprinkle borders, mixing bowls, ovens, conveyor belts and gears.
        BiomeTheme(
            name = "Donut Factory",
            fogColor = 0xFFF2D2B8.toInt(),
            waterColor = 0xFF6B3E22.toInt(),
            grassBase = 0xFFC8A688.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFF48FB0.toInt(), 0xFF7A4A2E.toInt(), 0xFFFFF0C8.toInt(), 0xFF8FD9F2.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFFB8977A.toInt(), spongeLight = 0xFFD9B89A.toInt(), spongeDark = 0xFF8A6A50.toInt(),
            skyTint = 0xFFF6D8C0.toInt(), rail = 0xFFF48FB0.toInt(), hurdle = 0xFFF48FB0.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Patisserie City, taken from the pastel pastry street picture: cream and wafer lanes
        // between pastel townhouses, macaron towers, cream spires and teal street lamps.
        BiomeTheme(
            name = "Patisserie City",
            fogColor = 0xFFFFE0F0.toInt(),
            waterColor = 0xFFFFE8F4.toInt(),
            grassBase = 0xFFF6E0D0.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFFA6CE.toInt(), 0xFF9FD8F2.toInt(), 0xFFC7A6FF.toInt(), 0xFFFFE08A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFE8B8D8.toInt(), spongeLight = 0xFFFFD6EC.toInt(), spongeDark = 0xFFC890B8.toInt(),
            skyTint = 0xFFB8E2FA.toInt(), rail = 0xFFFF8FB8.toInt(), hurdle = 0xFFFF8FB8.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Frost Crystal Grotto, taken from the frozen crystal cave picture: a night ice grotto
        // under green and purple aurora, with a snowflake ice tile track, crystal fences, snow
        // pines, glowing lanterns, frozen waterfalls and blue-purple crystal clusters.
        BiomeTheme(
            name = "Frost Crystal Grotto",
            fogColor = 0xFF1A3560.toInt(),
            waterColor = 0xFF3A8FD8.toInt(),
            grassBase = 0xFFDCEBFF.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF7AD8FF.toInt(), 0xFFB07CFF.toInt(), 0xFF8FE8FF.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFF4A7FC8.toInt(), spongeLight = 0xFF7FB8F0.toInt(), spongeDark = 0xFF2A4A8A.toInt(),
            skyTint = 0xFF12285A.toInt(), rail = 0xFFBFE0FF.toInt(), hurdle = 0xFF7AD8FF.toInt(),
            grav = 0.94f, jump = 1.06f
        ),
        // Cloud Kingdom, taken from the pastel sky kingdom picture: a bright blue sky with floating
        // grass islands, waterfalls, rainbows, balloons and a pastel cloud tile track with gold posts.
        BiomeTheme(
            name = "Cloud Kingdom",
            fogColor = 0xFFC8E8FF.toInt(),
            waterColor = 0xFF8FD8FF.toInt(),
            grassBase = 0xFFBFE8FF.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFF9EC4.toInt(), 0xFF9FDCFF.toInt(), 0xFFFFE08A.toInt(), 0xFFFFFFFF.toInt(), 0xFFC7A6FF.toInt()),
            sponge = 0xFF8FB8E8.toInt(), spongeLight = 0xFFB8D8F8.toInt(), spongeDark = 0xFF6A96C8.toInt(),
            skyTint = 0xFF7CC8FF.toInt(), rail = 0xFFE8C070.toInt(), hurdle = 0xFFFF8FC4.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Glowing Mushroom Grove, taken from the glowing mushroom forest picture: a twilight forest
        // with giant purple-blue mushrooms, lanterns, log bridges, waterfalls and a mossy stone track.
        BiomeTheme(
            name = "Glowing Mushroom Grove",
            fogColor = 0xFF1A4858.toInt(),
            waterColor = 0xFF35A8C8.toInt(),
            grassBase = 0xFF2E6A4A.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFB07CFF.toInt(), 0xFF5AD8FF.toInt(), 0xFFFF7AD0.toInt(), 0xFFFFD166.toInt(), 0xFF8CFF9E.toInt()),
            sponge = 0xFF3E6A50.toInt(), spongeLight = 0xFF5E8E70.toInt(), spongeDark = 0xFF2A4A38.toInt(),
            skyTint = 0xFF123848.toInt(), rail = 0xFFA07850.toInt(), hurdle = 0xFF8A5A32.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Rainbow Crystal Falls, taken from the rainbow crystal island picture: crystal islands with
        // rainbow waterfalls, blue-pink-purple crystal spires and a gem mosaic tile track.
        BiomeTheme(
            name = "Rainbow Crystal Falls",
            fogColor = 0xFFD8ECFF.toInt(),
            waterColor = 0xFF6FD8FF.toInt(),
            grassBase = 0xFFB8F0D0.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFF7AD8.toInt(), 0xFF7AD8FF.toInt(), 0xFFFFE066.toInt(), 0xFFB07CFF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF9F7AD8.toInt(), spongeLight = 0xFFC8A6F0.toInt(), spongeDark = 0xFF7A5AB8.toInt(),
            skyTint = 0xFFA6DCFF.toInt(), rail = 0xFFFF9ED8.toInt(), hurdle = 0xFFC78BFF.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Starlight Dreamland, taken from the pastel night cloud kingdom picture: a starry purple sky
        // with a huge crescent moon, cloud castles, star lamps, moon gates and lavender cloud tiles.
        BiomeTheme(
            name = "Starlight Dreamland",
            fogColor = 0xFF2A2468.toInt(),
            waterColor = 0xFF7A6ED8.toInt(),
            grassBase = 0xFFC8B8F0.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFFE08A.toInt(), 0xFFFFA6D8.toInt(), 0xFFA6C8FF.toInt(), 0xFFFFFFFF.toInt(), 0xFFC7A6FF.toInt()),
            sponge = 0xFF8A7AC8.toInt(), spongeLight = 0xFFB0A0E8.toInt(), spongeDark = 0xFF6A5AA8.toInt(),
            skyTint = 0xFF1A1454.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFC8A6FF.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        // Celestial Guardian Temple, taken from the golden temple picture: floating temple ruins in a
        // sunset sky, winged stone cat guardians with glowing blue spirals, hanging lanterns and gold
        // rune tiles.
        BiomeTheme(
            name = "Celestial Guardian Temple",
            fogColor = 0xFFFFE0B8.toInt(),
            waterColor = 0xFFFFC48A.toInt(),
            grassBase = 0xFFD8B88A.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFFE08A.toInt(), 0xFF58D8FF.toInt(), 0xFFFFB86A.toInt(), 0xFFFFFFFF.toInt(), 0xFFB07CFF.toInt()),
            sponge = 0xFFC8A878.toInt(), spongeLight = 0xFFE8D0A0.toInt(), spongeDark = 0xFF9A7A50.toInt(),
            skyTint = 0xFFFFD2A0.toInt(), rail = 0xFFE8C078.toInt(), hurdle = 0xFF58D8FF.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Chocolate Factory",
            fogColor = 0xFF4A2A1A.toInt(),
            waterColor = 0xFF8A5A3A.toInt(),
            grassBase = 0xFFFFD08A.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFD08A.toInt(), 0xFFC98A4B.toInt(), 0xFFE8B888.toInt()),
            sponge = 0xFF9C6B3E.toInt(), spongeLight = 0xFFC08A5A.toInt(), spongeDark = 0xFF5A3418.toInt(),
            skyTint = 0xFFE8B888.toInt(), rail = 0xFFC98A4B.toInt(), hurdle = 0xFFB45A2A.toInt(),
            grav = 0.92f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Gingerbread Galaxy",
            fogColor = 0xFFB89AE8.toInt(),
            waterColor = 0xFFFFB3E0.toInt(),
            grassBase = 0xFFC98A4B.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF8FC8.toInt(), 0xFFB89AE8.toInt()),
            sponge = 0xFFC98A4B.toInt(), spongeLight = 0xFFE0B070.toInt(), spongeDark = 0xFF8A5A2A.toInt(),
            skyTint = 0xFF6B5AA8.toInt(), rail = 0xFFFFFFFF.toInt(), hurdle = 0xFFFF8FC8.toInt(),
            grav = 0.9f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Golden Dragon Palace",
            fogColor = 0xFFFFE8A0.toInt(),
            waterColor = 0xFFFFC94A.toInt(),
            grassBase = 0xFFFFD86B.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFD86B.toInt(), 0xFFD62A2A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFE0A030.toInt(), spongeLight = 0xFFFFD980.toInt(), spongeDark = 0xFFA8701A.toInt(),
            skyTint = 0xFFFFE7B0.toInt(), rail = 0xFFD62A2A.toInt(), hurdle = 0xFFC81E1E.toInt(),
            grav = 0.9f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Gummy Rainbow Road",
            fogColor = 0xFFFFE6FA.toInt(),
            waterColor = 0xFFFF7AD0.toInt(),
            grassBase = 0xFFFFF0FA.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF7AD0.toInt(), 0xFF7AE07A.toInt(), 0xFF7AB8FF.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFFFFD166.toInt(), spongeLight = 0xFFFFEE9A.toInt(), spongeDark = 0xFFE0A030.toInt(),
            skyTint = 0xFFD6F0FF.toInt(), rail = 0xFFFF5C8A.toInt(), hurdle = 0xFF7AE07A.toInt(),
            grav = 0.9f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Crystal Kingdom",
            fogColor = 0xFFE6F4FF.toInt(),
            waterColor = 0xFF9BE0FF.toInt(),
            grassBase = 0xFFDDEEFF.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFC9A6FF.toInt(), 0xFF9BE0FF.toInt()),
            sponge = 0xFFD6E8FF.toInt(), spongeLight = 0xFFF2FBFF.toInt(), spongeDark = 0xFF9AB8E0.toInt(),
            skyTint = 0xFFCFE8FF.toInt(), rail = 0xFFC9A6FF.toInt(), hurdle = 0xFFFF9BD8.toInt(),
            grav = 0.9f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Neon Star Road",
            fogColor = 0xFF2A1F5C.toInt(),
            waterColor = 0xFF5AD8FF.toInt(),
            grassBase = 0xFF3A2F7A.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFF66F0FF.toInt(), 0xFFFF7AE6.toInt(), 0xFFFFD84D.toInt()),
            sponge = 0xFF2E2470.toInt(), spongeLight = 0xFF5A4AAA.toInt(), spongeDark = 0xFF1A1440.toInt(),
            skyTint = 0xFF4A3AAA.toInt(), rail = 0xFF66F0FF.toInt(), hurdle = 0xFFFF7AE6.toInt(),
            grav = 0.85f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Ice Cream Sundae",
            fogColor = 0xFFFFE8F4.toInt(),
            waterColor = 0xFFFFC2A0.toInt(),
            grassBase = 0xFFFFF4E6.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF6F9A.toInt(), 0xFFB8FFE0.toInt()),
            sponge = 0xFFE8C090.toInt(), spongeLight = 0xFFFFE0B0.toInt(), spongeDark = 0xFFB8854E.toInt(),
            skyTint = 0xFFD8EEFF.toInt(), rail = 0xFFFF6F9A.toInt(), hurdle = 0xFFB8FFE0.toInt(),
            grav = 0.9f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Carnival Pier",
            fogColor = 0xFFFFE2C2.toInt(),
            waterColor = 0xFF3FB8D8.toInt(),
            grassBase = 0xFFD9A066.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFD84D.toInt(), 0xFFFF5C5C.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC98A4E.toInt(), spongeLight = 0xFFE3B07A.toInt(), spongeDark = 0xFF8A5530.toInt(),
            skyTint = 0xFFFFD6A8.toInt(), rail = 0xFFFF5C5C.toInt(), hurdle = 0xFFFFD84D.toInt(),
            grav = 0.92f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Lava Caverns",
            fogColor = 0xFF3A0E06.toInt(),
            waterColor = 0xFFFF6A10.toInt(),
            grassBase = 0xFF2A1410.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFAA33.toInt(), 0xFFFF4A1A.toInt()),
            sponge = 0xFF3A2220.toInt(), spongeLight = 0xFF6A3A2A.toInt(), spongeDark = 0xFF1A0A08.toInt(),
            skyTint = 0xFF8A2A10.toInt(), rail = 0xFFFF8A2A.toInt(), hurdle = 0xFFFF4A1A.toInt(),
            grav = 0.95f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Coral Reef Palace",
            fogColor = 0xFFB8F0FF.toInt(),
            waterColor = 0xFF2FC8E8.toInt(),
            grassBase = 0xFF7FE0F0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFB3E6.toInt(), 0xFFFF8A80.toInt(), 0xFF8AF0FF.toInt()),
            sponge = 0xFFA8E8F4.toInt(), spongeLight = 0xFFD6F8FF.toInt(), spongeDark = 0xFF4AA8C8.toInt(),
            skyTint = 0xFF8ADCF5.toInt(), rail = 0xFFFFB3E6.toInt(), hurdle = 0xFFFF8A80.toInt(),
            grav = 0.85f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Jungle Temple",
            fogColor = 0xFFD8F5C8.toInt(),
            waterColor = 0xFF3ACFB0.toInt(),
            grassBase = 0xFF6FB84A.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFF8BC34A.toInt(), 0xFFF2B33A.toInt()),
            sponge = 0xFF9AA876.toInt(), spongeLight = 0xFFC8D2A0.toInt(), spongeDark = 0xFF5E6E40.toInt(),
            skyTint = 0xFFB8F0C8.toInt(), rail = 0xFF8BC34A.toInt(), hurdle = 0xFFF2B33A.toInt(),
            grav = 0.9f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Starlit Sky Islands",
            fogColor = 0xFF2A2060.toInt(),
            waterColor = 0xFF8F9CFF.toInt(),
            grassBase = 0xFF6A5AC8.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFD84D.toInt(), 0xFFFF9BE0.toInt(), 0xFFBDB5FF.toInt()),
            sponge = 0xFF8A80D8.toInt(), spongeLight = 0xFFBDB5FF.toInt(), spongeDark = 0xFF4A3F9A.toInt(),
            skyTint = 0xFF3A2F8A.toInt(), rail = 0xFFFFD84D.toInt(), hurdle = 0xFFFF9BE0.toInt(),
            grav = 0.8f, jump = 1.12f
        ),
        BiomeTheme(
            name = "Amethyst Caverns",
            fogColor = 0xFF2E1A5C.toInt(),
            waterColor = 0xFF6AE8FF.toInt(),
            grassBase = 0xFF8A6AE0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFF7AF0FF.toInt(), 0xFFFF7AD8.toInt(), 0xFFD0B5FF.toInt()),
            sponge = 0xFF9A7AD8.toInt(), spongeLight = 0xFFD0B5FF.toInt(), spongeDark = 0xFF5A3AA0.toInt(),
            skyTint = 0xFF4A2A8A.toInt(), rail = 0xFF7AF0FF.toInt(), hurdle = 0xFFFF7AD8.toInt(),
            grav = 0.85f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Frozen Aurora Bridge",
            fogColor = 0xFFBFE9FF.toInt(),
            waterColor = 0xFF4AD8FF.toInt(),
            grassBase = 0xFFCDEFFF.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF9FE8FF.toInt(), 0xFFC9B6FF.toInt()),
            sponge = 0xFFA8E6FF.toInt(), spongeLight = 0xFFE6F8FF.toInt(), spongeDark = 0xFF3A7AC8.toInt(),
            skyTint = 0xFF2A4A9A.toInt(), rail = 0xFF9FE8FF.toInt(), hurdle = 0xFF3AA8FF.toInt(),
            grav = 0.9f, jump = 1.0f
        ),
        BiomeTheme(
            name = "Jungle Waterfall Temple",
            fogColor = 0xFFB8F0C0.toInt(),
            waterColor = 0xFF3AD8E8.toInt(),
            grassBase = 0xFF3E9A3A.toInt(),
            stripeColor = 0x22FFFFFF,
            sprinkles = listOf(0xFFFF5AA0.toInt(), 0xFFFFD84A.toInt(), 0xFFFF7A3A.toInt()),
            sponge = 0xFF8A7A4A.toInt(), spongeLight = 0xFFB8A46A.toInt(), spongeDark = 0xFF4A3A22.toInt(),
            skyTint = 0xFF2A7A4A.toInt(), rail = 0xFF8A5A2A.toInt(), hurdle = 0xFF7A4A22.toInt(),
            grav = 1.0f, jump = 1.0f
        ),
        BiomeTheme(
            name = "Sunken Pearl Palace",
            fogColor = 0xFF3AB8E8.toInt(),
            waterColor = 0xFF2A9AD8.toInt(),
            grassBase = 0xFFB8E8FF.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF7AD8.toInt(), 0xFFFFB87A.toInt(), 0xFFB08AFF.toInt()),
            sponge = 0xFF7AD8E8.toInt(), spongeLight = 0xFFD0F8FF.toInt(), spongeDark = 0xFF2A6A9A.toInt(),
            skyTint = 0xFF1A5A8A.toInt(), rail = 0xFFFFB0E0.toInt(), hurdle = 0xFFFF7AC0.toInt(),
            grav = 0.8f, jump = 1.15f
        ),
        BiomeTheme(
            name = "Sakura Shrine Bridge",
            fogColor = 0xFFFFD0E8.toInt(),
            waterColor = 0xFF7AE0F0.toInt(),
            grassBase = 0xFFFFB0D8.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF8AC8.toInt(), 0xFFFFE0F0.toInt(), 0xFFE05A6A.toInt()),
            sponge = 0xFFFFA8D0.toInt(), spongeLight = 0xFFFFE0F0.toInt(), spongeDark = 0xFFC0507A.toInt(),
            skyTint = 0xFFB85A8A.toInt(), rail = 0xFFD8323A.toInt(), hurdle = 0xFFD8323A.toInt(),
            grav = 0.95f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Dragonfire Lava Bridge",
            fogColor = 0xFF5A1A0A.toInt(),
            waterColor = 0xFFFF6A10.toInt(),
            grassBase = 0xFF3A1A12.toInt(),
            stripeColor = 0x33FF8A2A,
            sprinkles = listOf(0xFFFF7A1A.toInt(), 0xFFFFC040.toInt(), 0xFFFF3A2A.toInt()),
            sponge = 0xFF4A2A22.toInt(), spongeLight = 0xFF7A4A3A.toInt(), spongeDark = 0xFF1A0A08.toInt(),
            skyTint = 0xFF6A1A08.toInt(), rail = 0xFFFF6A10.toInt(), hurdle = 0xFFE0281A.toInt(),
            grav = 1.0f, jump = 1.0f
        ),
        BiomeTheme(
            name = "Golden Sky Temple",
            fogColor = 0xFFFFE8C8.toInt(),
            waterColor = 0xFF8AE8FF.toInt(),
            grassBase = 0xFFE8D090.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFD84A.toInt(), 0xFF7AE8FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFE8D8A0.toInt(), spongeLight = 0xFFFFF4D0.toInt(), spongeDark = 0xFFB8903A.toInt(),
            skyTint = 0xFFC8A8F0.toInt(), rail = 0xFFFFD84A.toInt(), hurdle = 0xFF3AB8E8.toInt(),
            grav = 0.9f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Moonlit Star Stairway",
            fogColor = 0xFFD8C8FF.toInt(),
            waterColor = 0xFF9AB8FF.toInt(),
            grassBase = 0xFFC8B0F0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFF0A0.toInt(), 0xFFB8E8FF.toInt(), 0xFFE8B8FF.toInt()),
            sponge = 0xFFB8A0E8.toInt(), spongeLight = 0xFFE8DCFF.toInt(), spongeDark = 0xFF6A50A8.toInt(),
            skyTint = 0xFF3A2A7A.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFB08AFF.toInt(),
            grav = 0.85f, jump = 1.15f
        ),
        BiomeTheme(
            name = "Rainbow Crystal Falls",
            fogColor = 0xFFE0F4FF.toInt(),
            waterColor = 0xFF8AE0FF.toInt(),
            grassBase = 0xFFFFD0F0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF6AC8.toInt(), 0xFF6AF0FF.toInt(), 0xFFFFE06A.toInt(), 0xFF9AFF8A.toInt()),
            sponge = 0xFFD8A8FF.toInt(), spongeLight = 0xFFFFE8FF.toInt(), spongeDark = 0xFF7A4AD0.toInt(),
            skyTint = 0xFF7AC8FF.toInt(), rail = 0xFF8AF0FF.toInt(), hurdle = 0xFFFF6AC8.toInt(),
            grav = 0.85f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Glowing Mushroom Grove",
            fogColor = 0xFF6A3AA8.toInt(),
            waterColor = 0xFF3AE0FF.toInt(),
            grassBase = 0xFF4A3A7A.toInt(),
            stripeColor = 0x33B090FF,
            sprinkles = listOf(0xFFFF6AE0.toInt(), 0xFF6AFFE8.toInt(), 0xFFB08AFF.toInt()),
            sponge = 0xFF6A5A8A.toInt(), spongeLight = 0xFFA890D0.toInt(), spongeDark = 0xFF2A1A4A.toInt(),
            skyTint = 0xFF2A1A5A.toInt(), rail = 0xFF8AFFD0.toInt(), hurdle = 0xFFFF6AE0.toInt(),
            grav = 0.9f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Rainbow Arch Clouds",
            fogColor = 0xFFCCEEFF.toInt(),
            waterColor = 0xFF7AD8FF.toInt(),
            grassBase = 0xFFFFFFFF.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFFB0D8.toInt(), 0xFFB0E8FF.toInt(), 0xFFFFE890.toInt(), 0xFFC8B0FF.toInt()),
            sponge = 0xFFFFFFFF.toInt(), spongeLight = 0xFFFFFFFF.toInt(), spongeDark = 0xFFC8D8F0.toInt(),
            skyTint = 0xFF8ACBFF.toInt(), rail = 0xFFFFD84A.toInt(), hurdle = 0xFFFF8AC8.toInt(),
            grav = 0.9f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Pink Crystal Castle",
            fogColor = 0xFFF0D8FF.toInt(),
            waterColor = 0xFF80E8FF.toInt(),
            grassBase = 0xFFFFC8F0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF8AD8.toInt(), 0xFF8AF0FF.toInt(), 0xFFC8A8FF.toInt()),
            sponge = 0xFFE0B8FF.toInt(), spongeLight = 0xFFFFF0FF.toInt(), spongeDark = 0xFF9060C8.toInt(),
            skyTint = 0xFF9AD8FF.toInt(), rail = 0xFFFFD8F0.toInt(), hurdle = 0xFFB070FF.toInt(),
            grav = 0.85f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Candy Rainbow Road",
            fogColor = 0xFFFFD0F0.toInt(),
            waterColor = 0xFF6B3A23.toInt(),
            grassBase = 0xFFFFB0E0.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF4A9A.toInt(), 0xFFFFE04A.toInt(), 0xFF4AE0FF.toInt(), 0xFF8AFF4A.toInt()),
            sponge = 0xFFA8602A.toInt(), spongeLight = 0xFFE8A060.toInt(), spongeDark = 0xFF5A2A10.toInt(),
            skyTint = 0xFFFF9AD8.toInt(), rail = 0xFFFF4A9A.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.9f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Golden Dragon Gate",
            fogColor = 0xFFFFE8A0.toInt(),
            waterColor = 0xFFE8A030.toInt(),
            grassBase = 0xFFF0C040.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFD82A2A.toInt(), 0xFFFFD84A.toInt(), 0xFFFFF0B0.toInt()),
            sponge = 0xFFC89030.toInt(), spongeLight = 0xFFFFD870.toInt(), spongeDark = 0xFF8A5010.toInt(),
            skyTint = 0xFFFFB060.toInt(), rail = 0xFFD82A2A.toInt(), hurdle = 0xFFD82A2A.toInt(),
            grav = 0.95f, jump = 1.0f
        ),
        BiomeTheme(
            name = "Violet Crystal Cavern",
            fogColor = 0xFF3A2A7A.toInt(),
            waterColor = 0xFF60E0FF.toInt(),
            grassBase = 0xFF8A70D8.toInt(),
            stripeColor = 0x33FFFFFF,
            sprinkles = listOf(0xFFFF70E8.toInt(), 0xFF70E8FF.toInt(), 0xFFC0A0FF.toInt()),
            sponge = 0xFF9A80D8.toInt(), spongeLight = 0xFFD0B8FF.toInt(), spongeDark = 0xFF4A3A8A.toInt(),
            skyTint = 0xFF2A1A5A.toInt(), rail = 0xFF70E8FF.toInt(), hurdle = 0xFFE060FF.toInt(),
            grav = 0.85f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Ringed Galaxy Planets",
            fogColor = 0xFF2A1A5A.toInt(),
            waterColor = 0xFF70C8FF.toInt(),
            grassBase = 0xFF6A50C0.toInt(),
            stripeColor = 0x33FFD870,
            sprinkles = listOf(0xFFFFD870.toInt(), 0xFF70E8FF.toInt(), 0xFFE080FF.toInt()),
            sponge = 0xFF5A48A0.toInt(), spongeLight = 0xFFA8C8FF.toInt(), spongeDark = 0xFF1A1040.toInt(),
            skyTint = 0xFF120A30.toInt(), rail = 0xFFFFD870.toInt(), hurdle = 0xFF70E8FF.toInt(),
            grav = 0.8f, jump = 1.2f
        ),
        // Four Halloween biomes are built as playable 3D routes, not menu banners.
        BiomeTheme(
            name = "Moonlit Graveyard",
            fogColor = 0xFF17142F.toInt(), waterColor = 0xFF593B72.toInt(), grassBase = 0xFF283B35.toInt(),
            stripeColor = 0x334D3A70, sprinkles = listOf(0xFFB9F58A.toInt(), 0xFFB47CFF.toInt(), 0xFFFFA64D.toInt()),
            sponge = 0xFF493B55.toInt(), spongeLight = 0xFF75617E.toInt(), spongeDark = 0xFF211D31.toInt(),
            skyTint = 0xFF6C6AA8.toInt(), rail = 0xFFB47CFF.toInt(), hurdle = 0xFFFF704D.toInt(),
            grav = 0.92f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Gummy Ghoul Village",
            fogColor = 0xFF26143C.toInt(), waterColor = 0xFF52C878.toInt(), grassBase = 0xFF416A45.toInt(),
            stripeColor = 0x3355FF83, sprinkles = listOf(0xFF8CFF8A.toInt(), 0xFFFF9A4D.toInt(), 0xFFB47CFF.toInt()),
            sponge = 0xFF55405D.toInt(), spongeLight = 0xFF80617C.toInt(), spongeDark = 0xFF2D2138.toInt(),
            skyTint = 0xFF7760A8.toInt(), rail = 0xFF8CFF8A.toInt(), hurdle = 0xFFFF8A4D.toInt(),
            grav = 0.90f, jump = 1.10f
        ),
        BiomeTheme(
            name = "Phantom Carnival",
            fogColor = 0xFF19152D.toInt(), waterColor = 0xFF8A4C83.toInt(), grassBase = 0xFF3B344C.toInt(),
            stripeColor = 0x33FF9ACB, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFF7AC2.toInt(), 0xFF8FE3FF.toInt()),
            sponge = 0xFF5A4055.toInt(), spongeLight = 0xFF8A6474.toInt(), spongeDark = 0xFF2B2035.toInt(),
            skyTint = 0xFF71628F.toInt(), rail = 0xFFFF6FA8.toInt(), hurdle = 0xFFFFD166.toInt(),
            grav = 0.94f, jump = 1.12f
        ),
        BiomeTheme(
            name = "Crystal Crypt Mine",
            fogColor = 0xFF17152F.toInt(), waterColor = 0xFF4CCFE8.toInt(), grassBase = 0xFF39304F.toInt(),
            stripeColor = 0x3356E8FF, sprinkles = listOf(0xFF7AF0FF.toInt(), 0xFFB47CFF.toInt(), 0xFFFF6FD8.toInt()),
            sponge = 0xFF493B66.toInt(), spongeLight = 0xFF7866A0.toInt(), spongeDark = 0xFF241D3B.toInt(),
            skyTint = 0xFF403B78.toInt(), rail = 0xFF70E8FF.toInt(), hurdle = 0xFFB47CFF.toInt(),
            grav = 0.88f, jump = 1.12f
        ),
        BiomeTheme(
            name = "Marigold Festival",
            fogColor = 0xFF2A1430.toInt(), waterColor = 0xFFFF8C1A.toInt(), grassBase = 0xFF4A2440.toInt(),
            stripeColor = 0x33FFB03A, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFF8C1A.toInt(), 0xFFFF4D8D.toInt(), 0xFFFFF3C4.toInt()),
            sponge = 0xFF6B2D4A.toInt(), spongeLight = 0xFF8A4460.toInt(), spongeDark = 0xFF3D1830.toInt(),
            skyTint = 0xFF7A3A6B.toInt(), rail = 0xFFFFB03A.toInt(), hurdle = 0xFFFF4D8D.toInt(),
            grav = 0.98f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Lantern Festival",
            fogColor = 0xFF1B1440.toInt(), waterColor = 0xFFFFB03A.toInt(), grassBase = 0xFF33265E.toInt(),
            stripeColor = 0x33FFD166, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFF6B6B.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFF3C4.toInt()),
            sponge = 0xFF4A3566.toInt(), spongeLight = 0xFF6B4F8A.toInt(), spongeDark = 0xFF2A1D40.toInt(),
            skyTint = 0xFF5A4A8A.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFFF6B6B.toInt(),
            grav = 0.95f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Ice Castle",
            fogColor = 0xFFDFF4FF.toInt(), waterColor = 0xFF7AD0FF.toInt(), grassBase = 0xFFEAF9FF.toInt(),
            stripeColor = 0x33FFFFFF, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFBFEFFF.toInt(), 0xFF7AD0FF.toInt(), 0xFFFFD6F5.toInt()),
            sponge = 0xFF9AD0E8.toInt(), spongeLight = 0xFFC4EFFF.toInt(), spongeDark = 0xFF5FA8CC.toInt(),
            skyTint = 0xFFEAF9FF.toInt(), rail = 0xFF7AD0FF.toInt(), hurdle = 0xFFFF9AD5.toInt(),
            grav = 0.92f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Toy Workshop",
            fogColor = 0xFF3A2418.toInt(), waterColor = 0xFFC47A3A.toInt(), grassBase = 0xFF5C3A22.toInt(),
            stripeColor = 0x33FFD166, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFF6B6B.toInt(), 0xFF6EF5A8.toInt(), 0xFF7AD0FF.toInt()),
            sponge = 0xFF7A4A2A.toInt(), spongeLight = 0xFF9C6638.toInt(), spongeDark = 0xFF4A2C18.toInt(),
            skyTint = 0xFF8A5A3A.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFFF6B6B.toInt(),
            grav = 1.0f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Holiday Train Station",
            fogColor = 0xFF14263F.toInt(), waterColor = 0xFF2E7AB8.toInt(), grassBase = 0xFF2A4A66.toInt(),
            stripeColor = 0x33BFEFFF, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF6B6B.toInt(), 0xFFFFD166.toInt(), 0xFF6EF5A8.toInt()),
            sponge = 0xFF3A5A7A.toInt(), spongeLight = 0xFF547A9C.toInt(), spongeDark = 0xFF22384F.toInt(),
            skyTint = 0xFF4A6B8A.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFFF6B6B.toInt(),
            grav = 0.97f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Storybook Sky Library",
            fogColor = 0xFF2E2A5E.toInt(), waterColor = 0xFF8A7AFF.toInt(), grassBase = 0xFF4A448A.toInt(),
            stripeColor = 0x33FFD6F5, sprinkles = listOf(0xFFFFF3C4.toInt(), 0xFFFFD6F5.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFF5E549E.toInt(), spongeLight = 0xFF7E74BC.toInt(), spongeDark = 0xFF38326B.toInt(),
            skyTint = 0xFF6B62A8.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFFF9AD5.toInt(),
            grav = 0.86f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Bamboo Forest",
            fogColor = 0xFFDFF5D8.toInt(), waterColor = 0xFF4FBF7A.toInt(), grassBase = 0xFFBDE8B0.toInt(),
            stripeColor = 0x332E8A4A, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD166.toInt(), 0xFF8FE8A8.toInt(), 0xFFFFB3D9.toInt()),
            sponge = 0xFF5FA86B.toInt(), spongeLight = 0xFF82C48C.toInt(), spongeDark = 0xFF3D7A4A.toInt(),
            skyTint = 0xFFE8FBE0.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFF2E8A4A.toInt(),
            grav = 0.99f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Desert Oasis",
            fogColor = 0xFFFFE8C4.toInt(), waterColor = 0xFF2EC4C4.toInt(), grassBase = 0xFFF5D9A0.toInt(),
            stripeColor = 0x33E8A03A, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF8C5A.toInt(), 0xFF2EC4C4.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFFD9A85C.toInt(), spongeLight = 0xFFEDC284.toInt(), spongeDark = 0xFFB07E3D.toInt(),
            skyTint = 0xFFFFF0D6.toInt(), rail = 0xFF2EC4C4.toInt(), hurdle = 0xFFE86A3A.toInt(),
            grav = 1.02f, jump = 1.03f
        ),
        BiomeTheme(
            name = "Autumn Maple Forest",
            fogColor = 0xFFFFE0C2.toInt(), waterColor = 0xFFE86A3A.toInt(), grassBase = 0xFFF5C48A.toInt(),
            stripeColor = 0x33C44A2A, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFE86A3A.toInt(), 0xFFC44A2A.toInt(), 0xFFFFF3C4.toInt()),
            sponge = 0xFFA85A3A.toInt(), spongeLight = 0xFFC47E54.toInt(), spongeDark = 0xFF7A3D24.toInt(),
            skyTint = 0xFFFFD9B0.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFC44A2A.toInt(),
            grav = 0.99f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Pirate Cove",
            fogColor = 0xFFCFF2F5.toInt(), waterColor = 0xFF1A9AB8.toInt(), grassBase = 0xFFE8D9A8.toInt(),
            stripeColor = 0x331A7A9C, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD166.toInt(), 0xFFFF6B6B.toInt(), 0xFF2EC4C4.toInt()),
            sponge = 0xFF8A6B4A.toInt(), spongeLight = 0xFFA8895F.toInt(), spongeDark = 0xFF5F4830.toInt(),
            skyTint = 0xFFDFF8FA.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFF8A4A2A.toInt(),
            grav = 0.98f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Snowy Hills",
            fogColor = 0xFFEAF6FF.toInt(), waterColor = 0xFFA8D8F5.toInt(), grassBase = 0xFFFFFFFF.toInt(),
            stripeColor = 0x33D6EEFF, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFBFEFFF.toInt(), 0xFFFFD6F5.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFFC4E2F5.toInt(), spongeLight = 0xFFE2F2FC.toInt(), spongeDark = 0xFF8AB8D9.toInt(),
            skyTint = 0xFFF2FAFF.toInt(), rail = 0xFF7AD0FF.toInt(), hurdle = 0xFFFF9AD5.toInt(),
            grav = 0.94f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Neon City Night",
            fogColor = 0xFF14102E.toInt(), waterColor = 0xFFFF4DD8.toInt(), grassBase = 0xFF2A2452.toInt(),
            stripeColor = 0x333BF4FF, sprinkles = listOf(0xFF3BF4FF.toInt(), 0xFFFF4DD8.toInt(), 0xFFFFD166.toInt(), 0xFF6EF5A8.toInt()),
            sponge = 0xFF3D3470.toInt(), spongeLight = 0xFF574C96.toInt(), spongeDark = 0xFF26204A.toInt(),
            skyTint = 0xFF3A3270.toInt(), rail = 0xFF3BF4FF.toInt(), hurdle = 0xFFFF4DD8.toInt(),
            grav = 1.0f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Pizza Party",
            fogColor = 0xFFFFE3C2.toInt(), waterColor = 0xFFE84A3A.toInt(), grassBase = 0xFFF5C48A.toInt(),
            stripeColor = 0x33C44A2A, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFE84A3A.toInt(), 0xFF6EF5A8.toInt(), 0xFFFFF3C4.toInt()),
            sponge = 0xFFC47A3A.toInt(), spongeLight = 0xFFDE9C54.toInt(), spongeDark = 0xFF8A5224.toInt(),
            skyTint = 0xFFFFF0D6.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFE84A3A.toInt(),
            grav = 1.0f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Sushi Roll",
            fogColor = 0xFFDFF5F0.toInt(), waterColor = 0xFF2EC4A8.toInt(), grassBase = 0xFFBDE8DC.toInt(),
            stripeColor = 0x331A8A7A, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF8FA8.toInt(), 0xFF2EC4A8.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFF3A6B5E.toInt(), spongeLight = 0xFF548A7A.toInt(), spongeDark = 0xFF26473E.toInt(),
            skyTint = 0xFFEAFBF5.toInt(), rail = 0xFFFF8FA8.toInt(), hurdle = 0xFF1A8A7A.toInt(),
            grav = 0.98f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Taco Fiesta",
            fogColor = 0xFFFFE8C2.toInt(), waterColor = 0xFFE86A1A.toInt(), grassBase = 0xFFF5D9A0.toInt(),
            stripeColor = 0x33B85C1A, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFE86A1A.toInt(), 0xFF6EF5A8.toInt(), 0xFFFF4D8D.toInt()),
            sponge = 0xFFB87A3A.toInt(), spongeLight = 0xFFD49C54.toInt(), spongeDark = 0xFF7A5224.toInt(),
            skyTint = 0xFFFFF3D6.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFE84A3A.toInt(),
            grav = 1.01f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Popcorn Movie Night",
            fogColor = 0xFF241A3F.toInt(), waterColor = 0xFFFFD166.toInt(), grassBase = 0xFF3D3066.toInt(),
            stripeColor = 0x33FFD166, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFF6B6B.toInt(), 0xFFFFFFFF.toInt(), 0xFF7AF0FF.toInt()),
            sponge = 0xFF5C4A8A.toInt(), spongeLight = 0xFF7E68A8.toInt(), spongeDark = 0xFF3D3066.toInt(),
            skyTint = 0xFF4A3D7A.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFFF6B6B.toInt(),
            grav = 0.96f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Bubble Gum Pop",
            fogColor = 0xFFFFD6F0.toInt(), waterColor = 0xFFFF6FC4.toInt(), grassBase = 0xFFFFB8E2.toInt(),
            stripeColor = 0x33FF4DA8, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF9AD5.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFD166.toInt()),
            sponge = 0xFFE88AB8.toInt(), spongeLight = 0xFFF5A8CC.toInt(), spongeDark = 0xFFC45F92.toInt(),
            skyTint = 0xFFFFE8F7.toInt(), rail = 0xFFFF4DA8.toInt(), hurdle = 0xFF7A4DFF.toInt(),
            grav = 0.9f, jump = 1.12f
        ),
        BiomeTheme(
            name = "Sour Candy Splash",
            fogColor = 0xFFE8FFD6.toInt(), waterColor = 0xFF8FE83A.toInt(), grassBase = 0xFFCFF5A8.toInt(),
            stripeColor = 0x335CB81A, sprinkles = listOf(0xFFD8FF6B.toInt(), 0xFFFFD166.toInt(), 0xFFFF6FC4.toInt(), 0xFF7AF0FF.toInt()),
            sponge = 0xFF7AB84A.toInt(), spongeLight = 0xFF9CD46B.toInt(), spongeDark = 0xFF527A30.toInt(),
            skyTint = 0xFFF2FFE0.toInt(), rail = 0xFFD8FF6B.toInt(), hurdle = 0xFFFF4DA8.toInt(),
            grav = 0.97f, jump = 1.09f
        ),
        BiomeTheme(
            name = "Rock Candy Crystal",
            fogColor = 0xFFE2D6FF.toInt(), waterColor = 0xFF9A6BFF.toInt(), grassBase = 0xFFC4B0F5.toInt(),
            stripeColor = 0x337A4DFF, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFB89AFF.toInt(), 0xFF7AF0FF.toInt(), 0xFFFF9AD5.toInt()),
            sponge = 0xFF7A5AB8.toInt(), spongeLight = 0xFF9C7ED4.toInt(), spongeDark = 0xFF523D7A.toInt(),
            skyTint = 0xFFEFE8FF.toInt(), rail = 0xFF7AF0FF.toInt(), hurdle = 0xFF9A6BFF.toInt(),
            grav = 0.92f, jump = 1.1f
        ),
        BiomeTheme(
            name = "Jellybean Falls",
            fogColor = 0xFFFFE8F2.toInt(), waterColor = 0xFFFF8FA8.toInt(), grassBase = 0xFFFFD1E0.toInt(),
            stripeColor = 0x33E85C8A, sprinkles = listOf(0xFFFF6B6B.toInt(), 0xFFFFD166.toInt(), 0xFF6EF5A8.toInt(), 0xFF7AF0FF.toInt()),
            sponge = 0xFFC47A92.toInt(), spongeLight = 0xFFDE9CB0.toInt(), spongeDark = 0xFF8A5266.toInt(),
            skyTint = 0xFFFFF0F5.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFE85C8A.toInt(),
            grav = 0.95f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Lollipop Lane",
            fogColor = 0xFFFFF0E2.toInt(), waterColor = 0xFFFF7A9C.toInt(), grassBase = 0xFFFFD9C2.toInt(),
            stripeColor = 0x33E85C7A, sprinkles = listOf(0xFFFF6B9C.toInt(), 0xFFFFD166.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD98A6B.toInt(), spongeLight = 0xFFEDAB8A.toInt(), spongeDark = 0xFFA85F42.toInt(),
            skyTint = 0xFFFFF7EC.toInt(), rail = 0xFFFF6B9C.toInt(), hurdle = 0xFF7A4DFF.toInt(),
            grav = 0.97f, jump = 1.07f
        ),
        BiomeTheme(
            name = "Caramel River",
            fogColor = 0xFFF5E0C2.toInt(), waterColor = 0xFFC47A2A.toInt(), grassBase = 0xFFE8CCA0.toInt(),
            stripeColor = 0x339C5C1A, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFFF3C4.toInt(), 0xFFE89C4A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF9C6630.toInt(), spongeLight = 0xFFBC8648.toInt(), spongeDark = 0xFF6B4420.toInt(),
            skyTint = 0xFFFAECD6.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFB85C1A.toInt(),
            grav = 0.99f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Pretzel Twist",
            fogColor = 0xFFF2E2CC.toInt(), waterColor = 0xFFA86B3A.toInt(), grassBase = 0xFFE2CCA8.toInt(),
            stripeColor = 0x337A4A24, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFFF3C4.toInt(), 0xFFC47A3A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A5A30.toInt(), spongeLight = 0xFFA87A48.toInt(), spongeDark = 0xFF5F3D20.toInt(),
            skyTint = 0xFFF9EEDC.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFF7A4A24.toInt(),
            grav = 1.0f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Honeycomb Hive",
            fogColor = 0xFFFFF3C2.toInt(), waterColor = 0xFFF5B81A.toInt(), grassBase = 0xFFFFE89C.toInt(),
            stripeColor = 0x33D99C0A, sprinkles = listOf(0xFFFFD166.toInt(), 0xFFFFFFFF.toInt(), 0xFFE8A03A.toInt(), 0xFF8FE8A8.toInt()),
            sponge = 0xFFC49C3A.toInt(), spongeLight = 0xFFDEBC5C.toInt(), spongeDark = 0xFF8A6B24.toInt(),
            skyTint = 0xFFFFFAE0.toInt(), rail = 0xFFF5B81A.toInt(), hurdle = 0xFFB87A1A.toInt(),
            grav = 0.96f, jump = 1.08f
        ),
        // Crystal-gummy family (themes 109-112): in-level faceted crystal
        // worlds. The renderer builds their track, rails, geode arches,
        // formations and shard hazards inside the playable level.
        BiomeTheme(
            name = "Amethyst Geode Grotto",
            fogColor = 0xFF2A1A4A.toInt(), waterColor = 0xFF4A2A7A.toInt(), grassBase = 0xFF3A2560.toInt(),
            stripeColor = 0x339B5DE5, sprinkles = listOf(0xFFE0AAFF.toInt(), 0xFF9B5DE5.toInt(), 0xFFFFD166.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF4A3572.toInt(), spongeLight = 0xFF6A4A9A.toInt(), spongeDark = 0xFF2E1F4A.toInt(),
            skyTint = 0xFF241640.toInt(), rail = 0xFFB07CFF.toInt(), hurdle = 0xFF9B5DE5.toInt(),
            grav = 0.98f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Prism Sugar Falls",
            fogColor = 0xFFD8F0FF.toInt(), waterColor = 0xFF7AF0FF.toInt(), grassBase = 0xFFB8E8D8.toInt(),
            stripeColor = 0x33FF8FE3, sprinkles = listOf(0xFFFF8FE3.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFE066.toInt(), 0xFF8FE8A8.toInt()),
            sponge = 0xFFD8C8F0.toInt(), spongeLight = 0xFFF4E8FF.toInt(), spongeDark = 0xFF9A7AC8.toInt(),
            skyTint = 0xFFBFE8FF.toInt(), rail = 0xFFFF8FE3.toInt(), hurdle = 0xFF7AF0FF.toInt(),
            grav = 0.96f, jump = 1.08f
        ),
        BiomeTheme(
            name = "Mint Emerald Hollow",
            fogColor = 0xFF123A2A.toInt(), waterColor = 0xFF1F7A5A.toInt(), grassBase = 0xFF1E4A36.toInt(),
            stripeColor = 0x332FBF71, sprinkles = listOf(0xFFB8FFC9.toInt(), 0xFF2FBF71.toInt(), 0xFFA7FFD4.toInt(), 0xFFFFF3A8.toInt()),
            sponge = 0xFF2A5A44.toInt(), spongeLight = 0xFF3E7A5C.toInt(), spongeDark = 0xFF173A2A.toInt(),
            skyTint = 0xFF0F2E22.toInt(), rail = 0xFF5CE0A8.toInt(), hurdle = 0xFF2FBF71.toInt(),
            grav = 0.98f, jump = 1.05f
        ),
        BiomeTheme(
            name = "Obsidian Cola Depths",
            fogColor = 0xFF1A1226.toInt(), waterColor = 0xFF3A2440.toInt(), grassBase = 0xFF2A1E38.toInt(),
            stripeColor = 0x33FFB36B, sprinkles = listOf(0xFFB07CFF.toInt(), 0xFFFFB36B.toInt(), 0xFFE0AAFF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF382A4A.toInt(), spongeLight = 0xFF4E3A66.toInt(), spongeDark = 0xFF20162E.toInt(),
            skyTint = 0xFF140E20.toInt(), rail = 0xFFFFB36B.toInt(), hurdle = 0xFFB07CFF.toInt(),
            grav = 1.0f, jump = 1.03f
        ),
        // Candy-alien family (themes 113-116): Candy Rush's own style --
        // frosting pastels, sprinkles and gummy shapes, just on alien
        // planets with UFOs, ringed sugar planets and glowing crystals
        // built inside the playable level. Floaty low gravity.
        BiomeTheme(
            name = "Gummy UFO Landing",
            fogColor = 0xFFD8FFE8.toInt(), waterColor = 0xFF7AE08A.toInt(), grassBase = 0xFFB8F0C8.toInt(),
            stripeColor = 0x33FF5C8A, sprinkles = listOf(0xFFFF5C8A.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFE94D.toInt(), 0xFFB07CFF.toInt()),
            sponge = 0xFF8AD8A8.toInt(), spongeLight = 0xFFB8F0C8.toInt(), spongeDark = 0xFF5CA87A.toInt(),
            skyTint = 0xFFC8F8E0.toInt(), rail = 0xFF5CE0A8.toInt(), hurdle = 0xFFFF5C8A.toInt(),
            grav = 0.82f, jump = 1.16f
        ),
        BiomeTheme(
            name = "Sugar Saturn Rings",
            fogColor = 0xFFFFE8F4.toInt(), waterColor = 0xFFFFB3D9.toInt(), grassBase = 0xFFFFD6E8.toInt(),
            stripeColor = 0x33B07CFF, sprinkles = listOf(0xFFFF8FE3.toInt(), 0xFFFFD166.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFE8B8D8.toInt(), spongeLight = 0xFFFFD6E8.toInt(), spongeDark = 0xFFC88AB0.toInt(),
            skyTint = 0xFFFFE0F0.toInt(), rail = 0xFFFF8FE3.toInt(), hurdle = 0xFFB07CFF.toInt(),
            grav = 0.80f, jump = 1.18f
        ),
        BiomeTheme(
            name = "Nebula Lollipop Planet",
            fogColor = 0xFF2A1A5A.toInt(), waterColor = 0xFF4A2A8A.toInt(), grassBase = 0xFF3A2568.toInt(),
            stripeColor = 0x33FF8FE3, sprinkles = listOf(0xFFFF8FE3.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFE94D.toInt(), 0xFF5CE07A.toInt()),
            sponge = 0xFF4A3578.toInt(), spongeLight = 0xFF6A4A9A.toInt(), spongeDark = 0xFF2E1F52.toInt(),
            skyTint = 0xFF241448.toInt(), rail = 0xFF7AF0FF.toInt(), hurdle = 0xFFFF8FE3.toInt(),
            grav = 0.84f, jump = 1.14f
        ),
        BiomeTheme(
            name = "Crystal Comet Colony",
            fogColor = 0xFFD8F8FF.toInt(), waterColor = 0xFF5EE8FF.toInt(), grassBase = 0xFFC8F0F8.toInt(),
            stripeColor = 0x339B5DE5, sprinkles = listOf(0xFF5EE8FF.toInt(), 0xFFE0AAFF.toInt(), 0xFFFF8FE3.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA8D8E8.toInt(), spongeLight = 0xFFD8F8FF.toInt(), spongeDark = 0xFF78A8C0.toInt(),
            skyTint = 0xFFBFEFFF.toInt(), rail = 0xFF5EE8FF.toInt(), hurdle = 0xFF9B5DE5.toInt(),
            grav = 0.86f, jump = 1.12f
        ),
        BiomeTheme(
            name = "Spooky Wonderland",
            fogColor = 0xFF3A215E.toInt(), waterColor = 0xFF7DFF4A.toInt(), grassBase = 0xFF3D2B4F.toInt(),
            stripeColor = 0x262E1F3D, sprinkles = listOf(0xFFFF8C1A.toInt(), 0xFF7DFF4A.toInt(), 0xFF2F5D3A.toInt(), 0xFF5A446E.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF241A2E.toInt(), spongeLight = 0xFF5A446E.toInt(), spongeDark = 0xFF1A1226.toInt(),
            skyTint = 0xFF1B1035.toInt(), rail = 0xFF7DFF4A.toInt(), hurdle = 0xFFFF8C1A.toInt(),
            grav = 0.95f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Lighthouse Beach",
            fogColor = 0xFFE6F7FF.toInt(), waterColor = 0xFF7CE8FF.toInt(), grassBase = 0xFFFFE8B3.toInt(),
            stripeColor = 0x26FFD98A, sprinkles = listOf(0xFFFF9EB5.toInt(), 0xFF7CE8FF.toInt(), 0xFF2EAA62.toInt(), 0xFFE0A878.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD9A05B.toInt(), spongeLight = 0xFFE0A878.toInt(), spongeDark = 0xFFA66A3E.toInt(),
            skyTint = 0xFF8FD4FF.toInt(), rail = 0xFF7CE8FF.toInt(), hurdle = 0xFFFF9EB5.toInt(),
            grav = 0.97f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Cookie Galaxy",
            fogColor = 0xFF3A2A77.toInt(), waterColor = 0xFFB8A7FF.toInt(), grassBase = 0xFFA67C52.toInt(),
            stripeColor = 0x268A623E, sprinkles = listOf(0xFFFFF6D8.toInt(), 0xFFB8A7FF.toInt(), 0xFFFF9EB5.toInt(), 0xFFC89A6A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6E4A2E.toInt(), spongeLight = 0xFFC89A6A.toInt(), spongeDark = 0xFF4A3220.toInt(),
            skyTint = 0xFF1B0D4A.toInt(), rail = 0xFFB8A7FF.toInt(), hurdle = 0xFFFFF6D8.toInt(),
            grav = 0.99f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Gumdrop Galaxy",
            fogColor = 0xFF3A2A77.toInt(), waterColor = 0xFF8FF0FF.toInt(), grassBase = 0xFF7A4AC8.toInt(),
            stripeColor = 0x265E35A8, sprinkles = listOf(0xFFFFF6D8.toInt(), 0xFF8FF0FF.toInt(), 0xFFFF8FD0.toInt(), 0xFF9D7BFF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A5A3A.toInt(), spongeLight = 0xFF9D7BFF.toInt(), spongeDark = 0xFF3A2A77.toInt(),
            skyTint = 0xFF1B0D4A.toInt(), rail = 0xFF8FF0FF.toInt(), hurdle = 0xFFFFF6D8.toInt(),
            grav = 1.01f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Cupcake Castle",
            fogColor = 0xFFFFEEF7.toInt(), waterColor = 0xFFFF6FAE.toInt(), grassBase = 0xFFFFB3D9.toInt(),
            stripeColor = 0x26FF8FC0, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFF6FAE.toInt(), 0xFF7BE495.toInt(), 0xFFF7C8DC.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC89A6A.toInt(), spongeLight = 0xFFF7C8DC.toInt(), spongeDark = 0xFFA86A8A.toInt(),
            skyTint = 0xFFBFE3FF.toInt(), rail = 0xFFFF6FAE.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 1.03f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Donut Dimension",
            fogColor = 0xFFFFF3E0.toInt(), waterColor = 0xFF7CE8FF.toInt(), grassBase = 0xFFF7D8A8.toInt(),
            stripeColor = 0x26EEC88A, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF7CE8FF.toInt(), 0xFFFF9EB5.toInt(), 0xFFE8B88A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC89A6A.toInt(), spongeLight = 0xFFE8B88A.toInt(), spongeDark = 0xFFA67C52.toInt(),
            skyTint = 0xFFC8ECFF.toInt(), rail = 0xFF7CE8FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.95f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Crystal Dragon Valley",
            fogColor = 0xFFE8F9FF.toInt(), waterColor = 0xFF6EE7FF.toInt(), grassBase = 0xFF8FD8C8.toInt(),
            stripeColor = 0x266EC8B0, sprinkles = listOf(0xFFFFB3D9.toInt(), 0xFF6EE7FF.toInt(), 0xFF2EAA8A.toInt(), 0xFFB8E8FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6A8AA8.toInt(), spongeLight = 0xFFB8E8FF.toInt(), spongeDark = 0xFF4A6A8A.toInt(),
            skyTint = 0xFFA8E6FF.toInt(), rail = 0xFF6EE7FF.toInt(), hurdle = 0xFFFFB3D9.toInt(),
            grav = 0.97f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Cosmic Candy Speedway",
            fogColor = 0xFF241447.toInt(), waterColor = 0xFF8FF0FF.toInt(), grassBase = 0xFF3A2A77.toInt(),
            stripeColor = 0x262C1F63, sprinkles = listOf(0xFFFFF6D8.toInt(), 0xFF8FF0FF.toInt(), 0xFFFF6FD8.toInt(), 0xFF6A5ACD.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A5A3A.toInt(), spongeLight = 0xFF6A5ACD.toInt(), spongeDark = 0xFF1B0D4A.toInt(),
            skyTint = 0xFF0A0A2E.toInt(), rail = 0xFF8FF0FF.toInt(), hurdle = 0xFFFFF6D8.toInt(),
            grav = 0.99f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Ice Cream Glacier",
            fogColor = 0xFFEAF9FF.toInt(), waterColor = 0xFFB3F0FF.toInt(), grassBase = 0xFFFFFFFF.toInt(),
            stripeColor = 0x26FFE0F0, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFB3F0FF.toInt(), 0xFFFFB3D9.toInt(), 0xFFCFEFFF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD9A05B.toInt(), spongeLight = 0xFFCFEFFF.toInt(), spongeDark = 0xFF7FB2D9.toInt(),
            skyTint = 0xFFBFEFFF.toInt(), rail = 0xFFB3F0FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 1.01f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Steampunk Sugar Factory",
            fogColor = 0xFFF2E8D0.toInt(), waterColor = 0xFFFFD34A.toInt(), grassBase = 0xFFA67C52.toInt(),
            stripeColor = 0x268A623E, sprinkles = listOf(0xFFE8A86E.toInt(), 0xFFFFD34A.toInt(), 0xFF8A8A6A.toInt(), 0xFFC8A86A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6E4A2E.toInt(), spongeLight = 0xFFC8A86A.toInt(), spongeDark = 0xFF5E4A2E.toInt(),
            skyTint = 0xFFD9C8A8.toInt(), rail = 0xFFFFD34A.toInt(), hurdle = 0xFFE8A86E.toInt(),
            grav = 1.03f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Cloud Carnival",
            fogColor = 0xFFEAF7FF.toInt(), waterColor = 0xFF7CE8FF.toInt(), grassBase = 0xFFFFFFFF.toInt(),
            stripeColor = 0x26FFE0F0, sprinkles = listOf(0xFFFFD34A.toInt(), 0xFF7CE8FF.toInt(), 0xFFFFB3D9.toInt(), 0xFFE8D8FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD9B8E8.toInt(), spongeLight = 0xFFE8D8FF.toInt(), spongeDark = 0xFFA88AC0.toInt(),
            skyTint = 0xFFA8E6FF.toInt(), rail = 0xFF7CE8FF.toInt(), hurdle = 0xFFFFD34A.toInt(),
            grav = 0.95f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Rainbow Glass City",
            fogColor = 0xFFE8F9FF.toInt(), waterColor = 0xFFB8A7FF.toInt(), grassBase = 0xFFC8E8F7.toInt(),
            stripeColor = 0x26A8D8EC, sprinkles = listOf(0xFFFF9EB5.toInt(), 0xFFB8A7FF.toInt(), 0xFF7BE495.toInt(), 0xFFD8F0FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8AA8C0.toInt(), spongeLight = 0xFFD8F0FF.toInt(), spongeDark = 0xFF6A8AA8.toInt(),
            skyTint = 0xFFBFEFFF.toInt(), rail = 0xFFB8A7FF.toInt(), hurdle = 0xFFFF9EB5.toInt(),
            grav = 0.97f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Robot Candy Factory",
            fogColor = 0xFFE0ECF7.toInt(), waterColor = 0xFF7CE8FF.toInt(), grassBase = 0xFF8AA8C0.toInt(),
            stripeColor = 0x266E8AA8, sprinkles = listOf(0xFFFF9E5E.toInt(), 0xFF7CE8FF.toInt(), 0xFF2EC4B6.toInt(), 0xFFB8C8D8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF4A5E6E.toInt(), spongeLight = 0xFFB8C8D8.toInt(), spongeDark = 0xFF3A4A5E.toInt(),
            skyTint = 0xFFA8C8E8.toInt(), rail = 0xFF7CE8FF.toInt(), hurdle = 0xFFFF9E5E.toInt(),
            grav = 0.99f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Music Candy World",
            fogColor = 0xFF3A2A5E.toInt(), waterColor = 0xFF8FF0FF.toInt(), grassBase = 0xFF4A3577.toInt(),
            stripeColor = 0x263A2A63, sprinkles = listOf(0xFFFF9EB5.toInt(), 0xFF8FF0FF.toInt(), 0xFFFFD34A.toInt(), 0xFF6A5ACD.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF1A1226.toInt(), spongeLight = 0xFF6A5ACD.toInt(), spongeDark = 0xFF241447.toInt(),
            skyTint = 0xFF241447.toInt(), rail = 0xFF8FF0FF.toInt(), hurdle = 0xFFFF9EB5.toInt(),
            grav = 1.01f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Prehistoric Candy Jungle",
            fogColor = 0xFFEEF7E0.toInt(), waterColor = 0xFFFFD34A.toInt(), grassBase = 0xFF5EA83A.toInt(),
            stripeColor = 0x264A8A2E, sprinkles = listOf(0xFFFFB347.toInt(), 0xFFFFD34A.toInt(), 0xFF2E7D3A.toInt(), 0xFFB8C8A0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A6A3E.toInt(), spongeLight = 0xFFB8C8A0.toInt(), spongeDark = 0xFF5E6E4A.toInt(),
            skyTint = 0xFFC8ECB0.toInt(), rail = 0xFFFFD34A.toInt(), hurdle = 0xFFFFB347.toInt(),
            grav = 1.03f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Sweet Space Station",
            fogColor = 0xFF1A2A4A.toInt(), waterColor = 0xFF8FF0FF.toInt(), grassBase = 0xFF2E3A5E.toInt(),
            stripeColor = 0x26242E4A, sprinkles = listOf(0xFFFF9EB5.toInt(), 0xFF8FF0FF.toInt(), 0xFF38E8D8.toInt(), 0xFF5E7A9E.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF3A4A6E.toInt(), spongeLight = 0xFF5E7A9E.toInt(), spongeDark = 0xFF141E33.toInt(),
            skyTint = 0xFF0A1226.toInt(), rail = 0xFF8FF0FF.toInt(), hurdle = 0xFFFF9EB5.toInt(),
            grav = 0.95f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Mirror Dimension",
            fogColor = 0xFFF0EAFF.toInt(), waterColor = 0xFFE8DCFF.toInt(), grassBase = 0xFFB8A7E8.toInt(),
            stripeColor = 0x269D8AD8, sprinkles = listOf(0xFFFF9EB5.toInt(), 0xFFE8DCFF.toInt(), 0xFF7CE8FF.toInt(), 0xFFE8D8FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6A5A9E.toInt(), spongeLight = 0xFFE8D8FF.toInt(), spongeDark = 0xFF4A3A7A.toInt(),
            skyTint = 0xFFD8C8FF.toInt(), rail = 0xFFE8DCFF.toInt(), hurdle = 0xFFFF9EB5.toInt(),
            grav = 0.97f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Rainbow Waterpark",
            fogColor = 0xFFE6F7FF.toInt(), waterColor = 0xFF7CE8FF.toInt(), grassBase = 0xFF7CE8E8.toInt(),
            stripeColor = 0x265ED0DC, sprinkles = listOf(0xFFFFD34A.toInt(), 0xFF7CE8FF.toInt(), 0xFF2EC4B6.toInt(), 0xFFBFEFFF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF38A8C8.toInt(), spongeLight = 0xFFBFEFFF.toInt(), spongeDark = 0xFF2A7A9E.toInt(),
            skyTint = 0xFF8FD4FF.toInt(), rail = 0xFF7CE8FF.toInt(), hurdle = 0xFFFFD34A.toInt(),
            grav = 0.99f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Sugar Shores",
            fogColor = 0xFFFFE0F0.toInt(), waterColor = 0xFF8FD8FF.toInt(), grassBase = 0xFFFFC8E6.toInt(),
            stripeColor = 0x26F5ABD8, sprinkles = listOf(0xFFFFF0F8.toInt(), 0xFF8FD8FF.toInt(), 0xFFFF78AD.toInt(), 0xFFFF9ECF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFE8A47F.toInt(), spongeLight = 0xFFFF9ECF.toInt(), spongeDark = 0xFFD96EAA.toInt(),
            skyTint = 0xFFFFD6EA.toInt(), rail = 0xFF8FD8FF.toInt(), hurdle = 0xFFFFF0F8.toInt(),
            grav = 1.01f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Prismatic Nebula",
            fogColor = 0xFFE0A8F0.toInt(), waterColor = 0xFF8FF0FF.toInt(), grassBase = 0xFFC58AFF.toInt(),
            stripeColor = 0x26A86EF0, sprinkles = listOf(0xFFFFF0FF.toInt(), 0xFF8FF0FF.toInt(), 0xFFFF8FD0.toInt(), 0xFFB48AFF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF5F3A8A.toInt(), spongeLight = 0xFFB48AFF.toInt(), spongeDark = 0xFF7A4FC0.toInt(),
            skyTint = 0xFFD06AE8.toInt(), rail = 0xFF8FF0FF.toInt(), hurdle = 0xFFFFF0FF.toInt(),
            grav = 1.03f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Opal Moon Bay",
            fogColor = 0xFFFFE4F4.toInt(), waterColor = 0xFFC6F6FF.toInt(), grassBase = 0xFFFFD6EC.toInt(),
            stripeColor = 0x26F5BDE0, sprinkles = listOf(0xFFFFF0FA.toInt(), 0xFFC6F6FF.toInt(), 0xFFFFA8D8.toInt(), 0xFFF0C6F0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB98AC8.toInt(), spongeLight = 0xFFF0C6F0.toInt(), spongeDark = 0xFFB98AC8.toInt(),
            skyTint = 0xFFFFD0EA.toInt(), rail = 0xFFC6F6FF.toInt(), hurdle = 0xFFFFF0FA.toInt(),
            grav = 0.95f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Silk Veil Nebula",
            fogColor = 0xFFD0C0F8.toInt(), waterColor = 0xFF8AE8FF.toInt(), grassBase = 0xFFA888E8.toInt(),
            stripeColor = 0x268A6AD8, sprinkles = listOf(0xFFF0E8FF.toInt(), 0xFF8AE8FF.toInt(), 0xFF8AC0FF.toInt(), 0xFFB8A8FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF4A2A80.toInt(), spongeLight = 0xFFB8A8FF.toInt(), spongeDark = 0xFF6A4AB0.toInt(),
            skyTint = 0xFFA888F0.toInt(), rail = 0xFF8AE8FF.toInt(), hurdle = 0xFFF0E8FF.toInt(),
            grav = 0.97f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Starwish Night",
            fogColor = 0xFFA8B0F0.toInt(), waterColor = 0xFFA8F0FF.toInt(), grassBase = 0xFF7A90E8.toInt(),
            stripeColor = 0x266A7AD8, sprinkles = listOf(0xFFF0F0FF.toInt(), 0xFFA8F0FF.toInt(), 0xFFFFB8E8.toInt(), 0xFFA8B0FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF2A2A70.toInt(), spongeLight = 0xFFA8B0FF.toInt(), spongeDark = 0xFF4A4A9A.toInt(),
            skyTint = 0xFF5A70E0.toInt(), rail = 0xFFA8F0FF.toInt(), hurdle = 0xFFF0F0FF.toInt(),
            grav = 0.99f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Rainbow Veil",
            fogColor = 0xFFA898E0.toInt(), waterColor = 0xFF9AF0FF.toInt(), grassBase = 0xFF6A5AB8.toInt(),
            stripeColor = 0x265A4AA8, sprinkles = listOf(0xFFE8E0FF.toInt(), 0xFF9AF0FF.toInt(), 0xFF8AE8C0.toInt(), 0xFF9A8AD8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF2A1A58.toInt(), spongeLight = 0xFF9A8AD8.toInt(), spongeDark = 0xFF4A3A88.toInt(),
            skyTint = 0xFF4A3A9A.toInt(), rail = 0xFF9AF0FF.toInt(), hurdle = 0xFFE8E0FF.toInt(),
            grav = 1.01f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Starlight Crochet Cosmos",
            fogColor = 0xFF6A5ACD.toInt(), waterColor = 0xFFFFEAA7.toInt(), grassBase = 0xFFDCD6FF.toInt(),
            stripeColor = 0x26C8B8F8, sprinkles = listOf(0xFFFFF6D8.toInt(), 0xFFFFEAA7.toInt(), 0xFFCFC6FF.toInt(), 0xFFA898E0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF5A4A9A.toInt(), spongeLight = 0xFFA898E0.toInt(), spongeDark = 0xFF6A5ACD.toInt(),
            skyTint = 0xFF3B2D71.toInt(), rail = 0xFFFFEAA7.toInt(), hurdle = 0xFFFFF6D8.toInt(),
            grav = 1.03f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Bubblegum Bayou",
            fogColor = 0xFFFFD8F0.toInt(), waterColor = 0xFF9FF0FF.toInt(), grassBase = 0xFFFFD6EF.toInt(),
            stripeColor = 0x26FFC0E4, sprinkles = listOf(0xFFFFF0FB.toInt(), 0xFF9FF0FF.toInt(), 0xFF8FF0D0.toInt(), 0xFFE0A8D8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC89AC0.toInt(), spongeLight = 0xFFE0A8D8.toInt(), spongeDark = 0xFFB878B8.toInt(),
            skyTint = 0xFFFFC8E8.toInt(), rail = 0xFF9FF0FF.toInt(), hurdle = 0xFFFFF0FB.toInt(),
            grav = 0.95f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Neon Nectar Meadow",
            fogColor = 0xFF5A4A9A.toInt(), waterColor = 0xFF7CFFE8.toInt(), grassBase = 0xFFC6FF8A.toInt(),
            stripeColor = 0x26A8F06A, sprinkles = listOf(0xFFFFF6A8.toInt(), 0xFF7CFFE8.toInt(), 0xFFFF6FD8.toInt(), 0xFF7AE0C0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6AA85A.toInt(), spongeLight = 0xFF7AE0C0.toInt(), spongeDark = 0xFF3AA890.toInt(),
            skyTint = 0xFF3A2A6E.toInt(), rail = 0xFF7CFFE8.toInt(), hurdle = 0xFFFFF6A8.toInt(),
            grav = 0.97f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Lagoon Lace",
            fogColor = 0xFFDFF8FF.toInt(), waterColor = 0xFF9FF6FF.toInt(), grassBase = 0xFFD8FFF6.toInt(),
            stripeColor = 0x26C0F6E8, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF9FF6FF.toInt(), 0xFF8FF0D8.toInt(), 0xFFA8F0E8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8AC8C0.toInt(), spongeLight = 0xFFA8F0E8.toInt(), spongeDark = 0xFF6AB8B0.toInt(),
            skyTint = 0xFFBFF2FF.toInt(), rail = 0xFF9FF6FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.99f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Peach Parfait Peaks",
            fogColor = 0xFFFFE8D8.toInt(), waterColor = 0xFFFFD166.toInt(), grassBase = 0xFFFFE4D0.toInt(),
            stripeColor = 0x26FFD0B8, sprinkles = listOf(0xFFFFF4E8.toInt(), 0xFFFFD166.toInt(), 0xFFFFB0A0.toInt(), 0xFFFFC6A8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD89878.toInt(), spongeLight = 0xFFFFC6A8.toInt(), spongeDark = 0xFFD09070.toInt(),
            skyTint = 0xFFFFD0B0.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFFFF4E8.toInt(),
            grav = 1.01f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Mint Meridian",
            fogColor = 0xFFE0FFF8.toInt(), waterColor = 0xFFC8FFF0.toInt(), grassBase = 0xFFD8FFE8.toInt(),
            stripeColor = 0x26C0F6D8, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFC8FFF0.toInt(), 0xFF8FF0C0.toInt(), 0xFFC8F6E0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF88B8A8.toInt(), spongeLight = 0xFFC8F6E0.toInt(), spongeDark = 0xFF88C8B0.toInt(),
            skyTint = 0xFFC0F6FF.toInt(), rail = 0xFFC8FFF0.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 1.03f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Violet Vortex",
            fogColor = 0xFFDCC0FF.toInt(), waterColor = 0xFFC8B0FF.toInt(), grassBase = 0xFFE0D0FF.toInt(),
            stripeColor = 0x26D0B8FF, sprinkles = listOf(0xFFFFE8FF.toInt(), 0xFFC8B0FF.toInt(), 0xFFFF9EE8.toInt(), 0xFFC0A0FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6A4A9A.toInt(), spongeLight = 0xFFC0A0FF.toInt(), spongeDark = 0xFF8A68C8.toInt(),
            skyTint = 0xFFB88AFF.toInt(), rail = 0xFFC8B0FF.toInt(), hurdle = 0xFFFFE8FF.toInt(),
            grav = 0.95f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Lemon Lane",
            fogColor = 0xFFFFF8D8.toInt(), waterColor = 0xFFFFF0A0.toInt(), grassBase = 0xFFFFF6C0.toInt(),
            stripeColor = 0x26FFEAA0, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFF0A0.toInt(), 0xFFC6F070.toInt(), 0xFFFFF2A8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD8C070.toInt(), spongeLight = 0xFFFFF2A8.toInt(), spongeDark = 0xFFD0B858.toInt(),
            skyTint = 0xFFFFF0B8.toInt(), rail = 0xFFFFF0A0.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.97f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Frost Fern",
            fogColor = 0xFFE4F6FF.toInt(), waterColor = 0xFFBFF6FF.toInt(), grassBase = 0xFFD8F0FF.toInt(),
            stripeColor = 0x26C0E8F8, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFBFF6FF.toInt(), 0xFF8FF0D0.toInt(), 0xFFC0E8FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8AB0C8.toInt(), spongeLight = 0xFFC0E8FF.toInt(), spongeDark = 0xFF88B8D8.toInt(),
            skyTint = 0xFFC6E8FF.toInt(), rail = 0xFFBFF6FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.99f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Glitter Swirl",
            fogColor = 0xFFFFD0F0.toInt(), waterColor = 0xFFFFD166.toInt(), grassBase = 0xFFFFB0E0.toInt(),
            stripeColor = 0x26FF98D8, sprinkles = listOf(0xFFFFF0B8.toInt(), 0xFFFFD166.toInt(), 0xFF8FF0C0.toInt(), 0xFFFFD0F0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB05AC0.toInt(), spongeLight = 0xFFFFD0F0.toInt(), spongeDark = 0xFFC05AA8.toInt(),
            skyTint = 0xFFFF9AD8.toInt(), rail = 0xFFFFD166.toInt(), hurdle = 0xFFFFF0B8.toInt(),
            grav = 1.01f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Iridescent Ribbons",
            fogColor = 0xFFE8E0FF.toInt(), waterColor = 0xFF8FF0FF.toInt(), grassBase = 0xFFC6F0FF.toInt(),
            stripeColor = 0x26D8E8FF, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF8FF0FF.toInt(), 0xFFFFD0F0.toInt(), 0xFFE0D0FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA88AD8.toInt(), spongeLight = 0xFFE0D0FF.toInt(), spongeDark = 0xFFB0A0E0.toInt(),
            skyTint = 0xFFB8E0FF.toInt(), rail = 0xFF8FF0FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 1.03f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Candy Moon Drift",
            fogColor = 0xFFFFD0F8.toInt(), waterColor = 0xFFBFF6FF.toInt(), grassBase = 0xFFFFB8E0.toInt(),
            stripeColor = 0x26FFA0D8, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFBFF6FF.toInt(), 0xFF8FF0FF.toInt(), 0xFFFFD0F0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC078B0.toInt(), spongeLight = 0xFFFFD0F0.toInt(), spongeDark = 0xFFD088C0.toInt(),
            skyTint = 0xFFFF8FD8.toInt(), rail = 0xFFBFF6FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.95f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Candyfloss Nebula",
            fogColor = 0xFFDED0FF.toInt(), waterColor = 0xFFFFE0A0.toInt(), grassBase = 0xFFD8C8FF.toInt(),
            stripeColor = 0x26C8B8FF, sprinkles = listOf(0xFFFFF0D8.toInt(), 0xFFFFE0A0.toInt(), 0xFFFFD0C0.toInt(), 0xFFE0D8FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A6AB0.toInt(), spongeLight = 0xFFE0D8FF.toInt(), spongeDark = 0xFFA898D0.toInt(),
            skyTint = 0xFFB8A8FF.toInt(), rail = 0xFFFFE0A0.toInt(), hurdle = 0xFFFFF0D8.toInt(),
            grav = 0.97f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Gummy Star Sky",
            fogColor = 0xFFE8D8FF.toInt(), waterColor = 0xFFFFE08A.toInt(), grassBase = 0xFFD8C8FF.toInt(),
            stripeColor = 0x26C8B8FF, sprinkles = listOf(0xFFFFF6C0.toInt(), 0xFFFFE08A.toInt(), 0xFFA8E8FF.toInt(), 0xFFFFE0F8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A7AC0.toInt(), spongeLight = 0xFFFFE0F8.toInt(), spongeDark = 0xFFC8A8D8.toInt(),
            skyTint = 0xFFC8B0FF.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFFFF6C0.toInt(),
            grav = 0.99f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Pastel Fruit Parade",
            fogColor = 0xFFF4E8FF.toInt(), waterColor = 0xFFFFE08A.toInt(), grassBase = 0xFFE0D8FF.toInt(),
            stripeColor = 0x26D0C8FF, sprinkles = listOf(0xFFFFF0F0.toInt(), 0xFFFFE08A.toInt(), 0xFFA8F0A8.toInt(), 0xFFFFD0E0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA898C0.toInt(), spongeLight = 0xFFFFD0E0.toInt(), spongeDark = 0xFFD0A0B8.toInt(),
            skyTint = 0xFFE8D8FF.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFFFF0F0.toInt(),
            grav = 1.01f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Cream Rainbow",
            fogColor = 0xFFFFF0F8.toInt(), waterColor = 0xFFFFE8A0.toInt(), grassBase = 0xFFFFE0F0.toInt(),
            stripeColor = 0x26FFD0E8, sprinkles = listOf(0xFFFFFAF0.toInt(), 0xFFFFE8A0.toInt(), 0xFFA8E8D8.toInt(), 0xFFE8F0C0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD8A8B8.toInt(), spongeLight = 0xFFE8F0C0.toInt(), spongeDark = 0xFFB8C898.toInt(),
            skyTint = 0xFFFFC8E8.toInt(), rail = 0xFFFFE8A0.toInt(), hurdle = 0xFFFFFAF0.toInt(),
            grav = 1.03f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Cuddle Cloud Garden",
            fogColor = 0xFFFFE4F4.toInt(), waterColor = 0xFFFFE08A.toInt(), grassBase = 0xFFFFD0E8.toInt(),
            stripeColor = 0x26FFC0DC, sprinkles = listOf(0xFFFFF4D8.toInt(), 0xFFFFE08A.toInt(), 0xFFA8E8FF.toInt(), 0xFFE8F4FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC090C0.toInt(), spongeLight = 0xFFE8F4FF.toInt(), spongeDark = 0xFFB0C8E0.toInt(),
            skyTint = 0xFFE8C8FF.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFFFF4D8.toInt(),
            grav = 0.95f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Palmie Plains",
            fogColor = 0xFFD6F0CF.toInt(), waterColor = 0xFF74D9EC.toInt(), grassBase = 0xFF8DDD59.toInt(),
            stripeColor = 0x2671CA48, sprinkles = listOf(0xFFFFE49A.toInt(), 0xFF74D9EC.toInt(), 0xFF42B85A.toInt(), 0xFFE7BD83.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD5A66B.toInt(), spongeLight = 0xFFE7BD83.toInt(), spongeDark = 0xFFAA794B.toInt(),
            skyTint = 0xFFC3ECC0.toInt(), rail = 0xFF74D9EC.toInt(), hurdle = 0xFFFFE49A.toInt(),
            grav = 0.97f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Radioactive Wasteland",
            fogColor = 0xFFB3FF85.toInt(), waterColor = 0xFFC6FF4A.toInt(), grassBase = 0xFFB6E84A.toInt(),
            stripeColor = 0x269FD83A, sprinkles = listOf(0xFFE0FF7A.toInt(), 0xFFC6FF4A.toInt(), 0xFFC6FF4A.toInt(), 0xFF8FAE4A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6A7A3A.toInt(), spongeLight = 0xFF8FAE4A.toInt(), spongeDark = 0xFF5F7A2A.toInt(),
            skyTint = 0xFF8DFF4F.toInt(), rail = 0xFFC6FF4A.toInt(), hurdle = 0xFFE0FF7A.toInt(),
            grav = 0.99f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Spirit Forest",
            fogColor = 0xFFD3EFD8.toInt(), waterColor = 0xFFC6FFF6.toInt(), grassBase = 0xFFB0F0C0.toInt(),
            stripeColor = 0x2698E0AC, sprinkles = listOf(0xFFE0FFF0.toInt(), 0xFFC6FFF6.toInt(), 0xFFC6FFD6.toInt(), 0xFF9FC6B0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF7AA88A.toInt(), spongeLight = 0xFF9FC6B0.toInt(), spongeDark = 0xFF7AA08C.toInt(),
            skyTint = 0xFFBFE9C8.toInt(), rail = 0xFFC6FFF6.toInt(), hurdle = 0xFFE0FFF0.toInt(),
            grav = 1.01f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Time Rift",
            fogColor = 0xFFE4D6FF.toInt(), waterColor = 0xFFE0D6FF.toInt(), grassBase = 0xFFE0D8F0.toInt(),
            stripeColor = 0x26CFC6E6, sprinkles = listOf(0xFFFFD6FF.toInt(), 0xFFE0D6FF.toInt(), 0xFFE8E0FF.toInt(), 0xFF9A8AC6.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF7A6A9A.toInt(), spongeLight = 0xFF9A8AC6.toInt(), spongeDark = 0xFF6A5A96.toInt(),
            skyTint = 0xFFD6C2FF.toInt(), rail = 0xFFE0D6FF.toInt(), hurdle = 0xFFFFD6FF.toInt(),
            grav = 1.03f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Creator Realm",
            fogColor = 0xFFFDF0FF.toInt(), waterColor = 0xFFFFFFFF.toInt(), grassBase = 0xFFFFFFFF.toInt(),
            stripeColor = 0x26FFF2FF, sprinkles = listOf(0xFFFFE0FF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFF0E0FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD8C0E8.toInt(), spongeLight = 0xFFF0E0FF.toInt(), spongeDark = 0xFFC6A8D8.toInt(),
            skyTint = 0xFFFFF8FF.toInt(), rail = 0xFFFFFFFF.toInt(), hurdle = 0xFFFFE0FF.toInt(),
            grav = 0.95f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Donut Gardens",
            fogColor = 0xFFFFD8D0.toInt(), waterColor = 0xFFFFE078.toInt(), grassBase = 0xFFFFC7A6.toInt(),
            stripeColor = 0x26F5AA91, sprinkles = listOf(0xFFFFF0D6.toInt(), 0xFFFFE078.toInt(), 0xFFF278A2.toInt(), 0xFFE8A77D.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFBD7858.toInt(), spongeLight = 0xFFE8A77D.toInt(), spongeDark = 0xFFA75C4D.toInt(),
            skyTint = 0xFFFFE0C9.toInt(), rail = 0xFFFFE078.toInt(), hurdle = 0xFFFFF0D6.toInt(),
            grav = 0.97f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Gumdrop Lagoon",
            fogColor = 0xFFE6FFF6.toInt(), waterColor = 0xFF8FF0FF.toInt(), grassBase = 0xFF94DFC0.toInt(),
            stripeColor = 0x2673CFAE, sprinkles = listOf(0xFFFFE2F2.toInt(), 0xFF8FF0FF.toInt(), 0xFF79D99C.toInt(), 0xFFC18BD4.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8F6C91.toInt(), spongeLight = 0xFFC18BD4.toInt(), spongeDark = 0xFF805B9B.toInt(),
            skyTint = 0xFFD3FFF0.toInt(), rail = 0xFF8FF0FF.toInt(), hurdle = 0xFFFFE2F2.toInt(),
            grav = 0.99f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Spaghetti Skies",
            fogColor = 0xFFF6CFA2.toInt(), waterColor = 0xFFFF9D59.toInt(), grassBase = 0xFFF5CF73.toInt(),
            stripeColor = 0x26E8B955, sprinkles = listOf(0xFFFFF0BD.toInt(), 0xFFFF9D59.toInt(), 0xFF69AD64.toInt(), 0xFFD99D57.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFAD573B.toInt(), spongeLight = 0xFFD99D57.toInt(), spongeDark = 0xFF874431.toInt(),
            skyTint = 0xFFFFDAA6.toInt(), rail = 0xFFFF9D59.toInt(), hurdle = 0xFFFFF0BD.toInt(),
            grav = 1.01f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Bramble Berry",
            fogColor = 0xFFFFD0DD.toInt(), waterColor = 0xFFFF6F9C.toInt(), grassBase = 0xFFFFB3C7.toInt(),
            stripeColor = 0x26FF9DB6, sprinkles = listOf(0xFFFFF0F4.toInt(), 0xFFFF6F9C.toInt(), 0xFF5FD08A.toInt(), 0xFFD94F74.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A3F52.toInt(), spongeLight = 0xFFD94F74.toInt(), spongeDark = 0xFF9C2B48.toInt(),
            skyTint = 0xFFFFE0EA.toInt(), rail = 0xFFFF6F9C.toInt(), hurdle = 0xFFFFF0F4.toInt(),
            grav = 1.03f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Tropical Fruit Isle",
            fogColor = 0xFFD8FFF0.toInt(), waterColor = 0xFFFFE27A.toInt(), grassBase = 0xFF8FE2A8.toInt(),
            stripeColor = 0x266FD090, sprinkles = listOf(0xFFFFE6A8.toInt(), 0xFFFFE27A.toInt(), 0xFF3FC07A.toInt(), 0xFFE08A4A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA9713F.toInt(), spongeLight = 0xFFE08A4A.toInt(), spongeDark = 0xFFA1502A.toInt(),
            skyTint = 0xFFC8FFE4.toInt(), rail = 0xFFFFE27A.toInt(), hurdle = 0xFFFFE6A8.toInt(),
            grav = 0.95f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Sunscar Savanna",
            fogColor = 0xFFF5E0B5.toInt(), waterColor = 0xFFFFCF5A.toInt(), grassBase = 0xFFE8D07A.toInt(),
            stripeColor = 0x26D9BD63, sprinkles = listOf(0xFFFFE6A0.toInt(), 0xFFFFCF5A.toInt(), 0xFF8FB04A.toInt(), 0xFFD9B878.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB08A4A.toInt(), spongeLight = 0xFFD9B878.toInt(), spongeDark = 0xFFA1793F.toInt(),
            skyTint = 0xFFFFE6B0.toInt(), rail = 0xFFFFCF5A.toInt(), hurdle = 0xFFFFE6A0.toInt(),
            grav = 0.97f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Glass Marches",
            fogColor = 0xFFEFFFFB.toInt(), waterColor = 0xFFC6FFF6.toInt(), grassBase = 0xFFF2F6F0.toInt(),
            stripeColor = 0x26E3EBE6, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFC6FFF6.toInt(), 0xFFC6E0D8.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB8B8A8.toInt(), spongeLight = 0xFFFFFFFF.toInt(), spongeDark = 0xFFB0B8B0.toInt(),
            skyTint = 0xFFE6FFFF.toInt(), rail = 0xFFC6FFF6.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.99f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Steamspire Basin",
            fogColor = 0xFFEEF4EA.toInt(), waterColor = 0xFFFFE08A.toInt(), grassBase = 0xFFC6D8C0.toInt(),
            stripeColor = 0x26B0C6AB, sprinkles = listOf(0xFFFFF6C6.toInt(), 0xFFFFE08A.toInt(), 0xFFA8C8A0.toInt(), 0xFFE0D0A0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A8F7A.toInt(), spongeLight = 0xFFE0D0A0.toInt(), spongeDark = 0xFF9A8F6A.toInt(),
            skyTint = 0xFFE8F0E8.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFFFF6C6.toInt(),
            grav = 1.01f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Mistveil Canopy",
            fogColor = 0xFFD4EAD9.toInt(), waterColor = 0xFFA8F0D0.toInt(), grassBase = 0xFF5FBF8A.toInt(),
            stripeColor = 0x264FA878, sprinkles = listOf(0xFFD8FFE8.toInt(), 0xFFA8F0D0.toInt(), 0xFF3FA86A.toInt(), 0xFF8FB89A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF5F7A5A.toInt(), spongeLight = 0xFF8FB89A.toInt(), spongeDark = 0xFF557A66.toInt(),
            skyTint = 0xFFBFE0CF.toInt(), rail = 0xFFA8F0D0.toInt(), hurdle = 0xFFD8FFE8.toInt(),
            grav = 1.03f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Rain Terrace",
            fogColor = 0xFFDCEFE2.toInt(), waterColor = 0xFFB8F0E8.toInt(), grassBase = 0xFF9FE0A0.toInt(),
            stripeColor = 0x2686CF8A, sprinkles = listOf(0xFFE8FFE0.toInt(), 0xFFB8F0E8.toInt(), 0xFF6FD06A.toInt(), 0xFFA8C890.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A7A4A.toInt(), spongeLight = 0xFFA8C890.toInt(), spongeDark = 0xFF6F8A5A.toInt(),
            skyTint = 0xFFCFE8D8.toInt(), rail = 0xFFB8F0E8.toInt(), hurdle = 0xFFE8FFE0.toInt(),
            grav = 0.95f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Glowtide Bay",
            fogColor = 0xFF5FD0D8.toInt(), waterColor = 0xFF7FFFE8.toInt(), grassBase = 0xFF4FC8B8.toInt(),
            stripeColor = 0x263FB0A8, sprinkles = listOf(0xFFD8FFF8.toInt(), 0xFF7FFFE8.toInt(), 0xFF7FFFE0.toInt(), 0xFF5FE0D0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF1F5F6A.toInt(), spongeLight = 0xFF5FE0D0.toInt(), spongeDark = 0xFF2F8A8A.toInt(),
            skyTint = 0xFF2FA8B8.toInt(), rail = 0xFF7FFFE8.toInt(), hurdle = 0xFFD8FFF8.toInt(),
            grav = 0.97f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Lavender Hush",
            fogColor = 0xFFF0E6FF.toInt(), waterColor = 0xFFD8B8FF.toInt(), grassBase = 0xFFCBB8F0.toInt(),
            stripeColor = 0x26B8A3E0, sprinkles = listOf(0xFFF0E0FF.toInt(), 0xFFD8B8FF.toInt(), 0xFFA88FE0.toInt(), 0xFFD8C6FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A7A9A.toInt(), spongeLight = 0xFFD8C6FF.toInt(), spongeDark = 0xFF9A86C0.toInt(),
            skyTint = 0xFFE8D8FF.toInt(), rail = 0xFFD8B8FF.toInt(), hurdle = 0xFFF0E0FF.toInt(),
            grav = 0.99f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Rootwater Mangrove",
            fogColor = 0xFFD8E0C8.toInt(), waterColor = 0xFFA8E0C0.toInt(), grassBase = 0xFF8FB08A.toInt(),
            stripeColor = 0x267A9A78, sprinkles = listOf(0xFFD8E8A8.toInt(), 0xFFA8E0C0.toInt(), 0xFF6FA85A.toInt(), 0xFF9A9A7A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF5F5A44.toInt(), spongeLight = 0xFF9A9A7A.toInt(), spongeDark = 0xFF5F5F48.toInt(),
            skyTint = 0xFFC6D8B8.toInt(), rail = 0xFFA8E0C0.toInt(), hurdle = 0xFFD8E8A8.toInt(),
            grav = 1.01f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Thunder Crags",
            fogColor = 0xFF8FA3C0.toInt(), waterColor = 0xFFA8C6FF.toInt(), grassBase = 0xFF5F6A8A.toInt(),
            stripeColor = 0x264F5A78, sprinkles = listOf(0xFFD8E8FF.toInt(), 0xFFA8C6FF.toInt(), 0xFF8FA8C6.toInt(), 0xFF7A86A8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF3A3F52.toInt(), spongeLight = 0xFF7A86A8.toInt(), spongeDark = 0xFF4A5266.toInt(),
            skyTint = 0xFF6A7FA8.toInt(), rail = 0xFFA8C6FF.toInt(), hurdle = 0xFFD8E8FF.toInt(),
            grav = 1.03f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Glacier Fang",
            fogColor = 0xFFE0F6FF.toInt(), waterColor = 0xFF8FE8FF.toInt(), grassBase = 0xFFC6E8F5.toInt(),
            stripeColor = 0x26AAD8EC, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF8FE8FF.toInt(), 0xFFD8F6FF.toInt(), 0xFFBFE6F5.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF7A9AB0.toInt(), spongeLight = 0xFFBFE6F5.toInt(), spongeDark = 0xFF82A8BF.toInt(),
            skyTint = 0xFFCFEEFF.toInt(), rail = 0xFF8FE8FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.95f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Painted Mesa",
            fogColor = 0xFFF0C9A8.toInt(), waterColor = 0xFFFF9E5A.toInt(), grassBase = 0xFFD98A5A.toInt(),
            stripeColor = 0x26C97A4A, sprinkles = listOf(0xFFFFE0A8.toInt(), 0xFFFF9E5A.toInt(), 0xFFB8A05A.toInt(), 0xFFE0A26A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A4A30.toInt(), spongeLight = 0xFFE0A26A.toInt(), spongeDark = 0xFFA8663A.toInt(),
            skyTint = 0xFFFFCFA8.toInt(), rail = 0xFFFF9E5A.toInt(), hurdle = 0xFFFFE0A8.toInt(),
            grav = 0.97f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Starlit Steppe",
            fogColor = 0xFF4A4A80.toInt(), waterColor = 0xFFFFE27A.toInt(), grassBase = 0xFF4A4A8A.toInt(),
            stripeColor = 0x263F3F7A, sprinkles = listOf(0xFFFFF6C6.toInt(), 0xFFFFE27A.toInt(), 0xFF8F8FD8.toInt(), 0xFF6A6AA8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF2F2F52.toInt(), spongeLight = 0xFF6A6AA8.toInt(), spongeDark = 0xFF454578.toInt(),
            skyTint = 0xFF2F2F6A.toInt(), rail = 0xFFFFE27A.toInt(), hurdle = 0xFFFFF6C6.toInt(),
            grav = 0.99f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Waffle Wolds",
            fogColor = 0xFFFFEDCD.toInt(), waterColor = 0xFFFFD98A.toInt(), grassBase = 0xFFF0C079.toInt(),
            stripeColor = 0x26E3AB60, sprinkles = listOf(0xFFFFF3D8.toInt(), 0xFFFFD98A.toInt(), 0xFFE8A95A.toInt(), 0xFFF5CD8E.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA8703C.toInt(), spongeLight = 0xFFF5CD8E.toInt(), spongeDark = 0xFFB07F45.toInt(),
            skyTint = 0xFFFFE2B3.toInt(), rail = 0xFFFFD98A.toInt(), hurdle = 0xFFFFF3D8.toInt(),
            grav = 1.01f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Cupcake Cove",
            fogColor = 0xFFFFF0F8.toInt(), waterColor = 0xFF9EE8FF.toInt(), grassBase = 0xFFFFC6DF.toInt(),
            stripeColor = 0x26F7AED1, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFF9EE8FF.toInt(), 0xFFFF9ED0.toInt(), 0xFFFFD0E6.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD48EA8.toInt(), spongeLight = 0xFFFFD0E6.toInt(), spongeDark = 0xFFDF94B6.toInt(),
            skyTint = 0xFFFFE3F2.toInt(), rail = 0xFF9EE8FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 1.03f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Cookie Canyon",
            fogColor = 0xFFF2DCC0.toInt(), waterColor = 0xFFFFCF7A.toInt(), grassBase = 0xFFD9A86A.toInt(),
            stripeColor = 0x26C89453, sprinkles = listOf(0xFFFFE7BB.toInt(), 0xFFFFCF7A.toInt(), 0xFFA86B3A.toInt(), 0xFFC9985F.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6B4327.toInt(), spongeLight = 0xFFC9985F.toInt(), spongeDark = 0xFF8A5C33.toInt(),
            skyTint = 0xFFE8C79A.toInt(), rail = 0xFFFFCF7A.toInt(), hurdle = 0xFFFFE7BB.toInt(),
            grav = 0.95f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Macaron Meadows",
            fogColor = 0xFFFFF7FA.toInt(), waterColor = 0xFFFFE1F0.toInt(), grassBase = 0xFFFFD9C8.toInt(),
            stripeColor = 0x26F5C4B3, sprinkles = listOf(0xFFFFF8FB.toInt(), 0xFFFFE1F0.toInt(), 0xFFA8E0D0.toInt(), 0xFFFFC6D8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC79A8C.toInt(), spongeLight = 0xFFFFC6D8.toInt(), spongeDark = 0xFFD88FA8.toInt(),
            skyTint = 0xFFFFEEF3.toInt(), rail = 0xFFFFE1F0.toInt(), hurdle = 0xFFFFF8FB.toInt(),
            grav = 0.97f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Croissant Crags",
            fogColor = 0xFFFFF2DD.toInt(), waterColor = 0xFFFFD99B.toInt(), grassBase = 0xFFF2C07A.toInt(),
            stripeColor = 0x26E5AC63, sprinkles = listOf(0xFFFFF4DC.toInt(), 0xFFFFD99B.toInt(), 0xFFE0A154.toInt(), 0xFFF7D29B.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA87440.toInt(), spongeLight = 0xFFF7D29B.toInt(), spongeDark = 0xFFB4834C.toInt(),
            skyTint = 0xFFFFE7BF.toInt(), rail = 0xFFFFD99B.toInt(), hurdle = 0xFFFFF4DC.toInt(),
            grav = 0.99f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Pie Plateau",
            fogColor = 0xFFFFE8C8.toInt(), waterColor = 0xFFFFBE6A.toInt(), grassBase = 0xFFE8B06A.toInt(),
            stripeColor = 0x26D99A52, sprinkles = listOf(0xFFFFEDC2.toInt(), 0xFFFFBE6A.toInt(), 0xFFC9773A.toInt(), 0xFFE6B881.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8A5A30.toInt(), spongeLight = 0xFFE6B881.toInt(), spongeDark = 0xFFA87A45.toInt(),
            skyTint = 0xFFF5D5A2.toInt(), rail = 0xFFFFBE6A.toInt(), hurdle = 0xFFFFEDC2.toInt(),
            grav = 1.01f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Muffin Hollow",
            fogColor = 0xFFE0D8F7.toInt(), waterColor = 0xFFD8C8FF.toInt(), grassBase = 0xFFB8B0E0.toInt(),
            stripeColor = 0x26A49BD6, sprinkles = listOf(0xFFF0E8FF.toInt(), 0xFFD8C8FF.toInt(), 0xFFC6A8F0.toInt(), 0xFF9E93D0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF5F5480.toInt(), spongeLight = 0xFF9E93D0.toInt(), spongeDark = 0xFF6A5F96.toInt(),
            skyTint = 0xFFCDC4EF.toInt(), rail = 0xFFD8C8FF.toInt(), hurdle = 0xFFF0E8FF.toInt(),
            grav = 1.03f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Brownie Basin",
            fogColor = 0xFFC9A084.toInt(), waterColor = 0xFFFFB877.toInt(), grassBase = 0xFF8A5A40.toInt(),
            stripeColor = 0x266F4530, sprinkles = listOf(0xFFFFD6A8.toInt(), 0xFFFFB877.toInt(), 0xFFB87A4C.toInt(), 0xFF7A4C34.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF3D2418.toInt(), spongeLight = 0xFF7A4C34.toInt(), spongeDark = 0xFF42281C.toInt(),
            skyTint = 0xFFA87A5C.toInt(), rail = 0xFFFFB877.toInt(), hurdle = 0xFFFFD6A8.toInt(),
            grav = 0.95f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Fudge Falls",
            fogColor = 0xFFE0B184.toInt(), waterColor = 0xFFFFB559.toInt(), grassBase = 0xFFA8672F.toInt(),
            stripeColor = 0x268C5226, sprinkles = listOf(0xFFFFE0A8.toInt(), 0xFFFFB559.toInt(), 0xFFE0A052.toInt(), 0xFFB07539.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF4A2714.toInt(), spongeLight = 0xFFB07539.toInt(), spongeDark = 0xFF5E381C.toInt(),
            skyTint = 0xFFC78C52.toInt(), rail = 0xFFFFB559.toInt(), hurdle = 0xFFFFE0A8.toInt(),
            grav = 0.97f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Nougat Narrows",
            fogColor = 0xFFFAEFDD.toInt(), waterColor = 0xFFFFE6B8.toInt(), grassBase = 0xFFE8CFAE.toInt(),
            stripeColor = 0x26D9BD98, sprinkles = listOf(0xFFFFF6E6.toInt(), 0xFFFFE6B8.toInt(), 0xFFD9C08F.toInt(), 0xFFF0DCC0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA08A6A.toInt(), spongeLight = 0xFFF0DCC0.toInt(), spongeDark = 0xFFB09B7C.toInt(),
            skyTint = 0xFFF2E2C8.toInt(), rail = 0xFFFFE6B8.toInt(), hurdle = 0xFFFFF6E6.toInt(),
            grav = 0.99f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Taffy Tides",
            fogColor = 0xFFFFE8F4.toInt(), waterColor = 0xFFB8F0FF.toInt(), grassBase = 0xFFFFB3D1.toInt(),
            stripeColor = 0x26FF9EC4, sprinkles = listOf(0xFFFFF0F8.toInt(), 0xFFB8F0FF.toInt(), 0xFFA8E8FF.toInt(), 0xFFFFC6E0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC97F9C.toInt(), spongeLight = 0xFFFFC6E0.toInt(), spongeDark = 0xFFD98FB0.toInt(),
            skyTint = 0xFFFFD9EC.toInt(), rail = 0xFFB8F0FF.toInt(), hurdle = 0xFFFFF0F8.toInt(),
            grav = 1.01f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Smore Slopes",
            fogColor = 0xFFE8C8A4.toInt(), waterColor = 0xFFFFC46A.toInt(), grassBase = 0xFFC99A63.toInt(),
            stripeColor = 0x26B08350, sprinkles = listOf(0xFFFFE0B0.toInt(), 0xFFFFC46A.toInt(), 0xFF8A4F2C.toInt(), 0xFFA8763F.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF5E3B22.toInt(), spongeLight = 0xFFA8763F.toInt(), spongeDark = 0xFF66431F.toInt(),
            skyTint = 0xFFD9AC78.toInt(), rail = 0xFFFFC46A.toInt(), hurdle = 0xFFFFE0B0.toInt(),
            grav = 1.03f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Gelato Grotto",
            fogColor = 0xFFF2FAFD.toInt(), waterColor = 0xFFC8F0FF.toInt(), grassBase = 0xFFF5E0C8.toInt(),
            stripeColor = 0x26E8CFB0, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFC8F0FF.toInt(), 0xFFFFE0B8.toInt(), 0xFFFFF0DC.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB8A08A.toInt(), spongeLight = 0xFFFFF0DC.toInt(), spongeDark = 0xFFC8B09A.toInt(),
            skyTint = 0xFFE8F2F8.toInt(), rail = 0xFFC8F0FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.95f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Sorbet Springs",
            fogColor = 0xFFF0F9FF.toInt(), waterColor = 0xFFB8E8FF.toInt(), grassBase = 0xFFE0F0FF.toInt(),
            stripeColor = 0x26CFE6FF, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFB8E8FF.toInt(), 0xFFFFD0E8.toInt(), 0xFFE8F6FF.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA8BCD6.toInt(), spongeLight = 0xFFE8F6FF.toInt(), spongeDark = 0xFFB0C8E0.toInt(),
            skyTint = 0xFFE6F4FF.toInt(), rail = 0xFFB8E8FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.97f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Milkshake Mills",
            fogColor = 0xFFFFFAFC.toInt(), waterColor = 0xFFFFD9EA.toInt(), grassBase = 0xFFFFEEF2.toInt(),
            stripeColor = 0x26FFDCE6, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD9EA.toInt(), 0xFFFFC6DD.toInt(), 0xFFFFF6F8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFD9B8C4.toInt(), spongeLight = 0xFFFFF6F8.toInt(), spongeDark = 0xFFE0C4D0.toInt(),
            skyTint = 0xFFFFF4F8.toInt(), rail = 0xFFFFD9EA.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.99f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Fizz Springs",
            fogColor = 0xFFDCF6FB.toInt(), waterColor = 0xFFD8FFF8.toInt(), grassBase = 0xFF8FD9E8.toInt(),
            stripeColor = 0x2673C6DA, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFD8FFF8.toInt(), 0xFFC6F6FF.toInt(), 0xFFA8E8F0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF5F8A9A.toInt(), spongeLight = 0xFFA8E8F0.toInt(), spongeDark = 0xFF6FA8B8.toInt(),
            skyTint = 0xFFBFEAF5.toInt(), rail = 0xFFD8FFF8.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 1.01f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Cereal Swirl",
            fogColor = 0xFFFFF8EC.toInt(), waterColor = 0xFFFFD98F.toInt(), grassBase = 0xFFF5D9A8.toInt(),
            stripeColor = 0x26E8C68A, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD98F.toInt(), 0xFFFFC880.toInt(), 0xFFFFE8C6.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB8935F.toInt(), spongeLight = 0xFFFFE8C6.toInt(), spongeDark = 0xFFC9A06A.toInt(),
            skyTint = 0xFFFFF0D8.toInt(), rail = 0xFFFFD98F.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 1.03f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Toast Tundra",
            fogColor = 0xFFFFF0D8.toInt(), waterColor = 0xFFFFE08A.toInt(), grassBase = 0xFFE8C99A.toInt(),
            stripeColor = 0x26D9B884, sprinkles = listOf(0xFFFFF6C9.toInt(), 0xFFFFE08A.toInt(), 0xFFF7D98A.toInt(), 0xFFF0D6A8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA8804F.toInt(), spongeLight = 0xFFF0D6A8.toInt(), spongeDark = 0xFFB8935F.toInt(),
            skyTint = 0xFFF7E0B8.toInt(), rail = 0xFFFFE08A.toInt(), hurdle = 0xFFFFF6C9.toInt(),
            grav = 0.95f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Jam Jar Gully",
            fogColor = 0xFFFFD0DC.toInt(), waterColor = 0xFFFFB3C9.toInt(), grassBase = 0xFFE05F7A.toInt(),
            stripeColor = 0x26C94A63, sprinkles = listOf(0xFFFFE0E8.toInt(), 0xFFFFB3C9.toInt(), 0xFFFF9AB0.toInt(), 0xFFE87A92.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF7A2C3C.toInt(), spongeLight = 0xFFE87A92.toInt(), spongeDark = 0xFFA83A50.toInt(),
            skyTint = 0xFFF5A8BC.toInt(), rail = 0xFFFFB3C9.toInt(), hurdle = 0xFFFFE0E8.toInt(),
            grav = 0.97f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Peanut Butter Flats",
            fogColor = 0xFFF2DCB8.toInt(), waterColor = 0xFFFFCF8A.toInt(), grassBase = 0xFFC9965A.toInt(),
            stripeColor = 0x26B0804A, sprinkles = listOf(0xFFFFE6BC.toInt(), 0xFFFFCF8A.toInt(), 0xFFE8B877.toInt(), 0xFFD9A86A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF6B4728.toInt(), spongeLight = 0xFFD9A86A.toInt(), spongeDark = 0xFF8A5C33.toInt(),
            skyTint = 0xFFE8C49A.toInt(), rail = 0xFFFFCF8A.toInt(), hurdle = 0xFFFFE6BC.toInt(),
            grav = 0.99f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Jelly Jiggle Fields",
            fogColor = 0xFFFFD9EA.toInt(), waterColor = 0xFFFFE06A.toInt(), grassBase = 0xFFFF8FC4.toInt(),
            stripeColor = 0x26FF79B5, sprinkles = listOf(0xFFFFF0F8.toInt(), 0xFFFFE06A.toInt(), 0xFFA8F0C6.toInt(), 0xFFFFA8D0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFCF5F96.toInt(), spongeLight = 0xFFFFA8D0.toInt(), spongeDark = 0xFFD973A8.toInt(),
            skyTint = 0xFFFFC0DD.toInt(), rail = 0xFFFFE06A.toInt(), hurdle = 0xFFFFF0F8.toInt(),
            grav = 1.01f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Pudding Ponds",
            fogColor = 0xFFFFF8D8.toInt(), waterColor = 0xFFFFE887.toInt(), grassBase = 0xFFF7D97A.toInt(),
            stripeColor = 0x26E8C65F, sprinkles = listOf(0xFFFFF6C9.toInt(), 0xFFFFE887.toInt(), 0xFFFFD36E.toInt(), 0xFFFFE89A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB8952F.toInt(), spongeLight = 0xFFFFE89A.toInt(), spongeDark = 0xFFC9A83A.toInt(),
            skyTint = 0xFFFFF0B5.toInt(), rail = 0xFFFFE887.toInt(), hurdle = 0xFFFFF6C9.toInt(),
            grav = 1.03f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Cheesecake Cliffs",
            fogColor = 0xFFFFF9EA.toInt(), waterColor = 0xFFFFD98F.toInt(), grassBase = 0xFFF5E6C6.toInt(),
            stripeColor = 0x26E8D6AE, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD98F.toInt(), 0xFFE8C98A.toInt(), 0xFFFFF2D8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC0A87C.toInt(), spongeLight = 0xFFFFF2D8.toInt(), spongeDark = 0xFFCBB489.toInt(),
            skyTint = 0xFFFDF0D6.toInt(), rail = 0xFFFFD98F.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.95f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Tiramisu Terrace",
            fogColor = 0xFFE0C9B5.toInt(), waterColor = 0xFFE8C9A0.toInt(), grassBase = 0xFFA8836A.toInt(),
            stripeColor = 0x268F6D56, sprinkles = listOf(0xFFFFF0D8.toInt(), 0xFFE8C9A0.toInt(), 0xFFF0DCC0.toInt(), 0xFFB8967C.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF4A3328.toInt(), spongeLight = 0xFFB8967C.toInt(), spongeDark = 0xFF6B4D3C.toInt(),
            skyTint = 0xFFC9A88F.toInt(), rail = 0xFFE8C9A0.toInt(), hurdle = 0xFFFFF0D8.toInt(),
            grav = 0.97f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Cannoli Caves",
            fogColor = 0xFFFFF2DE.toInt(), waterColor = 0xFFFFE6B0.toInt(), grassBase = 0xFFE8D0A8.toInt(),
            stripeColor = 0x26D9BD8F, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFE6B0.toInt(), 0xFFF7E6C9.toInt(), 0xFFF0DCB8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA88A5F.toInt(), spongeLight = 0xFFF0DCB8.toInt(), spongeDark = 0xFFB89A6A.toInt(),
            skyTint = 0xFFF5E6C9.toInt(), rail = 0xFFFFE6B0.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.99f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Baklava Bluffs",
            fogColor = 0xFFFFF2C9.toInt(), waterColor = 0xFFFFE887.toInt(), grassBase = 0xFFE8C46A.toInt(),
            stripeColor = 0x26D9B04F, sprinkles = listOf(0xFFFFF2C9.toInt(), 0xFFFFE887.toInt(), 0xFFA8D06A.toInt(), 0xFFF7D98A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA8802F.toInt(), spongeLight = 0xFFF7D98A.toInt(), spongeDark = 0xFFC09A3A.toInt(),
            skyTint = 0xFFF7E0A8.toInt(), rail = 0xFFFFE887.toInt(), hurdle = 0xFFFFF2C9.toInt(),
            grav = 1.01f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Marzipan Mesa",
            fogColor = 0xFFFDF7EA.toInt(), waterColor = 0xFFFFE6B8.toInt(), grassBase = 0xFFF0DDC0.toInt(),
            stripeColor = 0x26E0CBAA, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFE6B8.toInt(), 0xFFF7E8C9.toInt(), 0xFFFBEED6.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB8A082.toInt(), spongeLight = 0xFFFBEED6.toInt(), spongeDark = 0xFFC6B094.toInt(),
            skyTint = 0xFFF8EED8.toInt(), rail = 0xFFFFE6B8.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 1.03f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Licorice Labyrinth",
            fogColor = 0xFF5F5368.toInt(), waterColor = 0xFFFF8FB0.toInt(), grassBase = 0xFF3F3546.toInt(),
            stripeColor = 0x26332A3A, sprinkles = listOf(0xFFFF6F9C.toInt(), 0xFFFF8FB0.toInt(), 0xFF6B5B78.toInt(), 0xFF4F4557.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF221A26.toInt(), spongeLight = 0xFF4F4557.toInt(), spongeDark = 0xFF2B2231.toInt(),
            skyTint = 0xFF4A3F54.toInt(), rail = 0xFFFF8FB0.toInt(), hurdle = 0xFFFF6F9C.toInt(),
            grav = 0.95f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Jawbreaker Jaws",
            fogColor = 0xFFF5E6FB.toInt(), waterColor = 0xFFFFE06A.toInt(), grassBase = 0xFFF5B8D9.toInt(),
            stripeColor = 0x26E8A0C9, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFE06A.toInt(), 0xFFA8E8F5.toInt(), 0xFFFFE0F0.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA87F96.toInt(), spongeLight = 0xFFFFE0F0.toInt(), spongeDark = 0xFFC9A0B8.toInt(),
            skyTint = 0xFFE8D0F5.toInt(), rail = 0xFFFFE06A.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.97f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Banana Split Bay",
            fogColor = 0xFFFFF8D9.toInt(), waterColor = 0xFFFFE6A0.toInt(), grassBase = 0xFFFFE07A.toInt(),
            stripeColor = 0x26F7D05F, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFE6A0.toInt(), 0xFFFFF2C0.toInt(), 0xFFFFE88F.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFB8952F.toInt(), spongeLight = 0xFFFFE88F.toInt(), spongeDark = 0xFFC9A83F.toInt(),
            skyTint = 0xFFFFF2B8.toInt(), rail = 0xFFFFE6A0.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.99f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Cherry Chasm",
            fogColor = 0xFFFFC9D6.toInt(), waterColor = 0xFFFF9AB0.toInt(), grassBase = 0xFFE85F7A.toInt(),
            stripeColor = 0x26D94A68, sprinkles = listOf(0xFFFFE6EC.toInt(), 0xFFFF9AB0.toInt(), 0xFF5FC06A.toInt(), 0xFFF57A94.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF7A2C3C.toInt(), spongeLight = 0xFFF57A94.toInt(), spongeDark = 0xFFB03A52.toInt(),
            skyTint = 0xFFF5A0B5.toInt(), rail = 0xFFFF9AB0.toInt(), hurdle = 0xFFFFE6EC.toInt(),
            grav = 1.01f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Grape Gorge",
            fogColor = 0xFFE0CBF5.toInt(), waterColor = 0xFFD8B0FF.toInt(), grassBase = 0xFFA86AD9.toInt(),
            stripeColor = 0x269557C6, sprinkles = listOf(0xFFF0E0FF.toInt(), 0xFFD8B0FF.toInt(), 0xFF8FD06A.toInt(), 0xFFB885E8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF5F3A80.toInt(), spongeLight = 0xFFB885E8.toInt(), spongeDark = 0xFF7A4AA8.toInt(),
            skyTint = 0xFFC9A8E8.toInt(), rail = 0xFFD8B0FF.toInt(), hurdle = 0xFFF0E0FF.toInt(),
            grav = 1.03f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Watermelon Wash",
            fogColor = 0xFFE0F7E2.toInt(), waterColor = 0xFFFF9AB0.toInt(), grassBase = 0xFF6FC97A.toInt(),
            stripeColor = 0x2657B864, sprinkles = listOf(0xFFFFF0F4.toInt(), 0xFFFF9AB0.toInt(), 0xFFFF7A8F.toInt(), 0xFF8FD98F.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8F4A3A.toInt(), spongeLight = 0xFF8FD98F.toInt(), spongeDark = 0xFF4F8F57.toInt(),
            skyTint = 0xFFC6F0C9.toInt(), rail = 0xFFFF9AB0.toInt(), hurdle = 0xFFFFF0F4.toInt(),
            grav = 0.95f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Pineapple Pass",
            fogColor = 0xFFFFF4C9.toInt(), waterColor = 0xFFFFE075.toInt(), grassBase = 0xFFE8D05A.toInt(),
            stripeColor = 0x26D9BB45, sprinkles = listOf(0xFFFFF2B8.toInt(), 0xFFFFE075.toInt(), 0xFF5FA85F.toInt(), 0xFFF7E08F.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA8802F.toInt(), spongeLight = 0xFFF7E08F.toInt(), spongeDark = 0xFFC9A83A.toInt(),
            skyTint = 0xFFF7E8A8.toInt(), rail = 0xFFFFE075.toInt(), hurdle = 0xFFFFF2B8.toInt(),
            grav = 0.97f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Coconut Cay",
            fogColor = 0xFFF5FBFD.toInt(), waterColor = 0xFFD8F0FF.toInt(), grassBase = 0xFFE0D0B0.toInt(),
            stripeColor = 0x26D0BD98, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFD8F0FF.toInt(), 0xFF8FD0A8.toInt(), 0xFFF0E8D8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF8F7A5F.toInt(), spongeLight = 0xFFF0E8D8.toInt(), spongeDark = 0xFFB0A08A.toInt(),
            skyTint = 0xFFE8F4F8.toInt(), rail = 0xFFD8F0FF.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.99f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Kiwi Cliffs",
            fogColor = 0xFFE2F2C9.toInt(), waterColor = 0xFFD9E86A.toInt(), grassBase = 0xFF8FD05F.toInt(),
            stripeColor = 0x2678BD4A, sprinkles = listOf(0xFFFFF0C0.toInt(), 0xFFD9E86A.toInt(), 0xFFC6E89A.toInt(), 0xFFA8D97A.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF7A5F33.toInt(), spongeLight = 0xFFA8D97A.toInt(), spongeDark = 0xFF6B8F45.toInt(),
            skyTint = 0xFFC9E8A8.toInt(), rail = 0xFFD9E86A.toInt(), hurdle = 0xFFFFF0C0.toInt(),
            grav = 1.01f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Peach Peak",
            fogColor = 0xFFFFEEDD.toInt(), waterColor = 0xFFFFE0C6.toInt(), grassBase = 0xFFFFC6A8.toInt(),
            stripeColor = 0x26F7AC8F, sprinkles = listOf(0xFFFFF0E8.toInt(), 0xFFFFE0C6.toInt(), 0xFFFFB39A.toInt(), 0xFFFFD6BC.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC98F75.toInt(), spongeLight = 0xFFFFD6BC.toInt(), spongeDark = 0xFFD9A085.toInt(),
            skyTint = 0xFFFFDCC9.toInt(), rail = 0xFFFFE0C6.toInt(), hurdle = 0xFFFFF0E8.toInt(),
            grav = 1.03f, jump = 1.06f
        ),
        BiomeTheme(
            name = "Ramen Rapids",
            fogColor = 0xFFFFF0D0.toInt(), waterColor = 0xFFFFD98F.toInt(), grassBase = 0xFFF0C98A.toInt(),
            stripeColor = 0x26E0B56F, sprinkles = listOf(0xFFFFFFFF.toInt(), 0xFFFFD98F.toInt(), 0xFFFFF0C0.toInt(), 0xFFF7DCA8.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFA87A45.toInt(), spongeLight = 0xFFF7DCA8.toInt(), spongeDark = 0xFFC09A5F.toInt(),
            skyTint = 0xFFF5D9A8.toInt(), rail = 0xFFFFD98F.toInt(), hurdle = 0xFFFFFFFF.toInt(),
            grav = 0.95f, jump = 1.00f
        ),
        BiomeTheme(
            name = "Prism Hollow",
            fogColor = 0xFF514078.toInt(), waterColor = 0xFF7FF5FF.toInt(), grassBase = 0xFF39245F.toInt(),
            stripeColor = 0x2651317E, sprinkles = listOf(0xFFF4DCFF.toInt(), 0xFF7FF5FF.toInt(), 0xFF62E8D0.toInt(), 0xFF8B6BCE.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF211638.toInt(), spongeLight = 0xFF8B6BCE.toInt(), spongeDark = 0xFF49316F.toInt(),
            skyTint = 0xFF17112F.toInt(), rail = 0xFF7FF5FF.toInt(), hurdle = 0xFFF4DCFF.toInt(),
            grav = 0.97f, jump = 1.02f
        ),
        BiomeTheme(
            name = "Bubblegum Soda Volcano",
            fogColor = 0xFFFFC8D8.toInt(), waterColor = 0xFFFFD84A.toInt(), grassBase = 0xFFFF9ECB.toInt(),
            stripeColor = 0x26E6C38B, sprinkles = listOf(0xFFFFF0D8.toInt(), 0xFFFFD84A.toInt(), 0xFFFFB4D8.toInt(), 0xFF6B3B24.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFF7A4527.toInt(), spongeLight = 0xFF6B3B24.toInt(), spongeDark = 0xFF3D2114.toInt(),
            skyTint = 0xFFFF8F9F.toInt(), rail = 0xFFFFD84A.toInt(), hurdle = 0xFFFFF0D8.toInt(),
            grav = 0.99f, jump = 1.04f
        ),
        BiomeTheme(
            name = "Waffle Cone Skyway",
            fogColor = 0xFFFFE4EC.toInt(), waterColor = 0xFF8FE6FF.toInt(), grassBase = 0xFFFFD0E0.toInt(),
            stripeColor = 0x26E7B26F, sprinkles = listOf(0xFFFFF2DC.toInt(), 0xFF8FE6FF.toInt(), 0xFFFF9ECB.toInt(), 0xFFD99A5E.toInt(), 0xFFFFFFFF.toInt()),
            sponge = 0xFFC98A50.toInt(), spongeLight = 0xFFD99A5E.toInt(), spongeDark = 0xFF9C6435.toInt(),
            skyTint = 0xFF8FC8FF.toInt(), rail = 0xFF8FE6FF.toInt(), hurdle = 0xFFFFF2DC.toInt(),
            grav = 1.01f, jump = 1.06f
        )
    )

    /** Theme index of the Ice Cream Cloudland level. */
    const val ICE_CREAM_THEME_INDEX = 34
    /** Level index (0-based) of the Ice Cream Cloudland level. */
    const val ICE_CREAM_FIRST_INDEX = 255
    /** Theme index of the Boba Lantern Lane level. */
    const val BOBA_THEME_INDEX = 35
    /** Level index (0-based) of the Boba Lantern Lane level. */
    const val BOBA_FIRST_INDEX = 256
    /** Theme index of the Marshmallow Meltdown level. */
    const val MARSHMALLOW_THEME_INDEX = 36
    /** Level index (0-based) of the Marshmallow Meltdown level. */
    const val MARSHMALLOW_FIRST_INDEX = 257
    /** Theme index of the Crystal Cavern level. */
    const val CRYSTAL_CAVE_THEME_INDEX = 37
    /** Theme index of the Lava Caverns biome used by mixed-theme runs. */
    const val LAVA_CAVERNS_THEME_INDEX = 61
    /** Level index (0-based) of the Crystal Cavern level. */
    const val CRYSTAL_CAVE_FIRST_INDEX = 258
    /** Theme index of the Gingerbread Aurora level. */
    const val GINGERBREAD_THEME_INDEX = 38
    /** Level index (0-based) of the Gingerbread Aurora level. */
    const val GINGERBREAD_FIRST_INDEX = 259
    /** Theme index of the Neon Candy Arcade level. */
    const val NEON_ARCADE_THEME_INDEX = 39
    /** Level index (0-based) of the Neon Candy Arcade level. */
    const val NEON_ARCADE_FIRST_INDEX = 260
    /** Theme index of the Gummy Jungle level. */
    const val GUMMY_JUNGLE_THEME_INDEX = 40
    /** Level index (0-based) of the Gummy Jungle level. */
    const val GUMMY_JUNGLE_FIRST_INDEX = 261
    /** Theme index of the Churro Canyon level. */
    const val CHURRO_CANYON_THEME_INDEX = 41
    /** Level index (0-based) of the Churro Canyon level. */
    const val CHURRO_CANYON_FIRST_INDEX = 262
    /** Theme index of the Pancake Hills level. */
    const val PANCAKE_HILLS_THEME_INDEX = 42
    /** Level index (0-based) of the Pancake Hills level. */
    const val PANCAKE_HILLS_FIRST_INDEX = 263
    /** Theme index of the Cotton Candy Carnival level. */
    const val COTTON_CARNIVAL_THEME_INDEX = 43
    /** Level index (0-based) of the Cotton Candy Carnival level. */
    const val COTTON_CARNIVAL_FIRST_INDEX = 264
    /** Theme index of the Candy Cove Boardwalk level. */
    const val COVE_BOARDWALK_THEME_INDEX = 44
    /** Level index (0-based) of the Candy Cove Boardwalk level. */
    const val COVE_BOARDWALK_FIRST_INDEX = 265
    /** Theme index of the Donut Factory level. */
    const val DONUT_FACTORY_THEME_INDEX = 45
    /** Level index (0-based) of the Donut Factory level. */
    const val DONUT_FACTORY_FIRST_INDEX = 266
    /** Theme index of the Patisserie City level. */
    const val PATISSERIE_CITY_THEME_INDEX = 46
    /** Level index (0-based) of the Patisserie City level. */
    const val PATISSERIE_CITY_FIRST_INDEX = 267
    /** Theme index of the Frost Crystal Grotto level. */
    const val FROST_GROTTO_THEME_INDEX = 47
    /** Level index (0-based) of the Frost Crystal Grotto level. */
    const val FROST_GROTTO_FIRST_INDEX = 268
    /** Theme index of the Cloud Kingdom level. */
    const val CLOUD_KINGDOM_THEME_INDEX = 48
    /** Level index (0-based) of the Cloud Kingdom level. */
    const val CLOUD_KINGDOM_FIRST_INDEX = 269
    /** Theme index of the Glowing Mushroom Grove level. */
    const val MUSHROOM_GROVE_THEME_INDEX = 49
    /** Level index (0-based) of the Glowing Mushroom Grove level. */
    const val MUSHROOM_GROVE_FIRST_INDEX = 270
    /** Theme index of the Rainbow Crystal Falls level. */
    const val RAINBOW_FALLS_THEME_INDEX = 50
    /** Level index (0-based) of the Rainbow Crystal Falls level. */
    const val RAINBOW_FALLS_FIRST_INDEX = 271
    /** Theme index of the Starlight Dreamland level. */
    const val STARLIGHT_DREAMLAND_THEME_INDEX = 51
    /** Level index (0-based) of the Starlight Dreamland level. */
    const val STARLIGHT_DREAMLAND_FIRST_INDEX = 272
    /** Theme index of the Celestial Guardian Temple level. */
    const val CELESTIAL_TEMPLE_THEME_INDEX = 52
    /** Level index (0-based) of the Celestial Guardian Temple level. */
    const val CELESTIAL_TEMPLE_FIRST_INDEX = 273
    /** Biome sets from the level design images, added after the last picture level (274). */
    const val NEW_SETS_FIRST_INDEX = 274
    const val NEW_SETS_COUNT = 13
    const val NEW_SETS_THEME_FIRST = 53
    const val NEW_SETS2_FIRST_INDEX = 404
    const val NEW_SETS2_COUNT = 10
    const val NEW_SETS2_THEME_FIRST = 66
    const val NEW_SETS3_FIRST_INDEX = 504
    const val NEW_SETS3_COUNT = 5
    const val NEW_SETS3_THEME_FIRST = 76

    /** True for the picture levels: Ice Cream, Boba, Marshmallow, Crystal Cave, Gingerbread Aurora, Neon Candy Arcade, Gummy Jungle, Churro Canyon, Pancake Hills, Cotton Candy Carnival, Candy Cove Boardwalk, Donut Factory, Patisserie City, Frost Crystal Grotto, Cloud Kingdom, Glowing Mushroom Grove, Rainbow Crystal Falls, Starlight Dreamland and Celestial Guardian Temple. */
    fun isPictureTheme(index: Int): Boolean = index in ICE_CREAM_THEME_INDEX..CELESTIAL_TEMPLE_THEME_INDEX || index in NEW_SETS_THEME_FIRST..80 || index in GRAVEYARD_THEME_INDEX..CRYSTAL_CRYPT_THEME_INDEX || index in DESIGN_THEME_FIRST until (DESIGN_THEME_FIRST + DESIGN_THEME_COUNT) || index in FOOD_THEME_FIRST until (FOOD_THEME_FIRST + FOOD_THEME_COUNT) || index in CRYSTAL_THEME_FIRST until (CRYSTAL_THEME_FIRST + CRYSTAL_THEME_COUNT) || index in SPACE_CANDY_THEME_FIRST until (SPACE_CANDY_THEME_FIRST + SPACE_CANDY_THEME_COUNT) || index in PUFFLE_THEME_FIRST until (PUFFLE_THEME_FIRST + PUFFLE_THEME_COUNT)

    /** True for the fixed-night picture levels. */
    fun isFixedNightTheme(index: Int): Boolean =
        isNightTheme(index) || index == BOBA_THEME_INDEX || index == CRYSTAL_CAVE_THEME_INDEX ||
            index == GINGERBREAD_THEME_INDEX || index == NEON_ARCADE_THEME_INDEX ||
            index == FROST_GROTTO_THEME_INDEX || index == STARLIGHT_DREAMLAND_THEME_INDEX ||
            // Artwork-led night worlds: neon, starlit islands, aurora, moonlit stairways,
            // glowing mushroom groves, lantern gates, crystal caverns and ringed planets.
            index == 58 || index == 64 || index == 65 || index == 66 || index == 72 ||
            index == 74 || index == 78 || index == 79 || index == 80 ||
            index in GRAVEYARD_THEME_INDEX..CRYSTAL_CRYPT_THEME_INDEX ||
            index == MARIGOLD_FESTIVAL_THEME_INDEX || index == LANTERN_FESTIVAL_THEME_INDEX ||
            index == HOLIDAY_TRAIN_THEME_INDEX || index == STORYBOOK_SKY_THEME_INDEX ||
            index == NEON_CITY_THEME_INDEX || index == FOOD_THEME_FIRST + 3 ||
            index in CRYSTAL_THEME_FIRST until (CRYSTAL_THEME_FIRST + CRYSTAL_THEME_COUNT)

    /** Theme index of the Candy Critter Kingdom city level. */
    const val CRITTER_KINGDOM_THEME_INDEX = 33
    /** Level index (0-based) of the Candy Critter Kingdom city level. */
    const val CRITTER_KINGDOM_FIRST_INDEX = 254

    /** Theme index of the Sugar Metropolis city level. */
    const val SUGAR_METROPOLIS_THEME_INDEX = 32
    /** Level index (0-based) of the Sugar Metropolis city level. */
    const val SUGAR_METROPOLIS_FIRST_INDEX = 253
    /** Theme index of the Sugar Boulevard city level. */
    const val SUGAR_BOULEVARD_THEME_INDEX = 31
    /** Level index (0-based) of the Sugar Boulevard city level. */
    const val SUGAR_BOULEVARD_FIRST_INDEX = 252

    /** Theme index of the Crystal Nest Circuit level. */
    const val CRYSTAL_NEST_THEME_INDEX = 30
    /** Level index (0-based) of the Crystal Nest Circuit level. */
    const val CRYSTAL_NEST_FIRST_INDEX = 251
    /** Theme index of the Gummy Bear Parade level. */
    const val GUMMY_PARADE_THEME_INDEX = 29
    /** Level index (0-based) of the Gummy Bear Parade level. */
    const val GUMMY_PARADE_FIRST_INDEX = 250
    /** Theme index of the Golden Coop Run level. */
    const val GOLDEN_COOP_THEME_INDEX = 28
    /** Level index (0-based) of the Golden Coop Run level. */
    const val GOLDEN_COOP_FIRST_INDEX = 249
    /** Theme index of the Burger Boulevard Dash level. */
    const val BURGER_THEME_INDEX = 27
    /** Level index (0-based) of the Burger Boulevard Dash level. */
    const val BURGER_FIRST_INDEX = 248
    /** Theme index of the Candy Runway Dash level. */
    const val RUNWAY_THEME_INDEX = 26
    /** Level index (0-based) of the Candy Runway Dash level. */
    const val RUNWAY_FIRST_INDEX = 247

    /** Theme index of the Midnight Fast Food Rush level. */
    const val SNACK_THEME_INDEX = 25
    /** Level index (0-based) of the Midnight Fast Food Rush level. */
    const val SNACK_FIRST_INDEX = 246
    /** Theme index of the Cupcake Chick Cottage level. */
    const val CUPCAKE_HOUSE_THEME_INDEX = 24
    /** Level index (0-based) of the Cupcake Chick Cottage level. */
    const val CUPCAKE_HOUSE_FIRST_INDEX = 245
    /** Theme index of the Gummy Garden Grove level. */
    const val GARDEN_THEME_INDEX = 23
    /** Level index (0-based) of the Gummy Garden Grove level. */
    const val GARDEN_FIRST_INDEX = 244
    /** Theme index of the Rainy Rainbow Nests level. */
    const val RAINY_THEME_INDEX = 22
    /** Level index (0-based) of the Rainy Rainbow Nests level. */
    const val RAINY_FIRST_INDEX = 243
    /** Theme index of the Gummy Bear Egg Hunt level. */
    const val GUMMY_EGG_THEME_INDEX = 21
    /** Level index (0-based) of the Gummy Bear Egg Hunt level. */
    const val GUMMY_EGG_FIRST_INDEX = 242
    /** Theme index of the Chick Nest Hollow level. */
    const val CHICK_THEME_INDEX = 20
    /** Level index (0-based) of the Chick Nest Hollow level. */
    const val CHICK_FIRST_INDEX = 241

    /** True for the night themes: Midnight Candy Cane and all picture night levels. */
    fun isNightTheme(index: Int): Boolean = index in MIDNIGHT_THEME_INDEX..CRYSTAL_NEST_THEME_INDEX

    /** True for the three daytime candy city themes: Sugar Boulevard, Sugar Metropolis and Candy Critter Kingdom. */
    fun isCityTheme(index: Int): Boolean =
        index == SUGAR_BOULEVARD_THEME_INDEX || index == SUGAR_METROPOLIS_THEME_INDEX ||
            index == CRITTER_KINGDOM_THEME_INDEX

    /** True for the Candy Critter Kingdom theme, the critter city from Candy City Dash. */
    fun isCritterCity(index: Int): Boolean = index == CRITTER_KINGDOM_THEME_INDEX

    /** Theme index of the Midnight Candy Cane biome. */
    const val MIDNIGHT_THEME_INDEX = 19
    /** First level index (0-based) of the midnight candy cane levels. */
    const val MIDNIGHT_FIRST_INDEX = 231

    /** Theme index of the Cotton Candy Clouds biome (the last entry in THEMES). */
    const val COTTON_THEME_INDEX = 18
    /** First level index (0-based) of the cotton candy levels. */
    const val COTTON_FIRST_INDEX = 221

    /** Theme index of the Sweet Treats Boardwalk biome (the last entry in THEMES). */
    const val SWEETS_THEME_INDEX = 17
    /** First level index (0-based) of the sweet treats levels. */
    const val SWEETS_FIRST_INDEX = 211

    /** Theme index of the Cake Kingdom biome (the last entry in THEMES). */
    const val CAKE_THEME_INDEX = 16
    /** First level index (0-based) of the cake levels. */
    const val CAKE_FIRST_INDEX = 201

    /** Theme index of the Chocolate Cafe Night biome (the last entry in THEMES). */
    const val CAFE_THEME_INDEX = 15
    /** First level index (0-based) that uses the cafe night look. */
    const val CAFE_FIRST_INDEX = 191

    /** Theme index of the Alien Candy Galaxy biome (the last entry in THEMES). */
    const val ALIEN_THEME_INDEX = 14
    /** Level index (0-based) of the alien candy level. */
    const val ALIEN_FIRST_INDEX = 190

    /** Theme index of the Sunrise Dreamland biome (the last entry in THEMES). */
    const val SUNRISE_THEME_INDEX = 13
    /** First level index (0-based) that uses the sunrise dreamland look. */
    const val SUNRISE_FIRST_INDEX = 180

    /** Theme index of the Twilight Dreamland biome (the last entry in THEMES). */
    const val TWILIGHT_THEME_INDEX = 12
    /** First level index (0-based) that uses the twilight dreamland look. */
    const val TWILIGHT_FIRST_INDEX = 170

    /** Theme index of the Pastel Dreamland biome (the last entry in THEMES). */
    const val DREAM_THEME_INDEX = 11
    /** First level index (0-based) that uses the pastel dreamland look. */
    const val DREAM_FIRST_INDEX = 160

    /** Theme index of the Neon Starlight Night biome (the last entry in THEMES). */
    const val NEON_THEME_INDEX = 10
    /** First level index (0-based) that uses the neon night look. */
    const val NEON_FIRST_INDEX = 150

    /** Every Nth level (1-based) is a Rainbow Candy level. */
    const val RAINBOW_EVERY = 6
    /** Biome index used by Rainbow Candy levels. */
    const val RAINBOW_THEME_INDEX = 9

    /** Eight Halloween and Wonderland route levels appended after the original 584 stages. */
    const val HALLOWEEN_FIRST_INDEX = 584
    const val HALLOWEEN_LEVEL_COUNT = 8
    const val GRAVEYARD_THEME_INDEX = 81
    const val GHOUL_VILLAGE_THEME_INDEX = 82
    const val PHANTOM_CARNIVAL_THEME_INDEX = 83
    const val CRYSTAL_CRYPT_THEME_INDEX = 84
    private val HALLOWEEN_THEME_INDICES = intArrayOf(
        GRAVEYARD_THEME_INDEX, GHOUL_VILLAGE_THEME_INDEX,
        PHANTOM_CARNIVAL_THEME_INDEX, CRYSTAL_CRYPT_THEME_INDEX,
        PHANTOM_CARNIVAL_THEME_INDEX, GRAVEYARD_THEME_INDEX,
        GHOUL_VILLAGE_THEME_INDEX, CRYSTAL_CRYPT_THEME_INDEX
    )

    fun isHalloweenLevel(levelIndex: Int): Boolean =
        levelIndex in HALLOWEEN_FIRST_INDEX until (HALLOWEEN_FIRST_INDEX + HALLOWEEN_LEVEL_COUNT)

    fun halloweenStyle(levelIndex: Int): Int =
        if (isHalloweenLevel(levelIndex)) levelIndex - HALLOWEEN_FIRST_INDEX else -1

    /** Four Christmas stages appended after the Halloween/Wonderland route set. */
    const val CHRISTMAS_FIRST_INDEX = HALLOWEEN_FIRST_INDEX + HALLOWEEN_LEVEL_COUNT
    const val CHRISTMAS_LEVEL_COUNT = 4
    private val CHRISTMAS_THEME_INDICES = intArrayOf(
        GINGERBREAD_THEME_INDEX, 89, // Holiday Train Station
        88, // Toy Workshop
        87 // Ice Castle
    )

    fun isChristmasLevel(levelIndex: Int): Boolean =
        levelIndex in CHRISTMAS_FIRST_INDEX until (CHRISTMAS_FIRST_INDEX + CHRISTMAS_LEVEL_COUNT)

    fun christmasStyle(levelIndex: Int): Int =
        if (isChristmasLevel(levelIndex)) levelIndex - CHRISTMAS_FIRST_INDEX else -1

    
    /** Twenty themed stages plus two cultural festival routes appended after the Christmas set. */
    const val FESTIVAL_FIRST_INDEX = CHRISTMAS_FIRST_INDEX + CHRISTMAS_LEVEL_COUNT
    const val FESTIVAL_LEVEL_COUNT = 22
    // Keep each added stage's biome palette aligned with its actual level artwork/name.
    // The last two are the Lantern Festival and Marigold Fiesta custom routes.
    private val FESTIVAL_THEME_INDICES = intArrayOf(
        80, 61, 45, 24, 1, 57, 32, 81, 36, 75,
        9, 29, 39, 68, 80, 69, 55, 79, 60, 52,
        86, 85 // Lantern Festival, Marigold Festival design worlds
    )

    fun isFestivalLevel(levelIndex: Int): Boolean =
        levelIndex in FESTIVAL_FIRST_INDEX until (FESTIVAL_FIRST_INDEX + FESTIVAL_LEVEL_COUNT)

    fun festivalStyle(levelIndex: Int): Int =
        if (isFestivalLevel(levelIndex)) levelIndex - FESTIVAL_FIRST_INDEX else -1

    /** Five new exploration stages with distinct winding-route identities. */
    const val EXPLORATION_FIRST_INDEX = FESTIVAL_FIRST_INDEX + FESTIVAL_LEVEL_COUNT
    const val EXPLORATION_LEVEL_COUNT = 5
    private val EXPLORATION_THEME_INDICES = intArrayOf(62, 63, 64, 65, 66)

    fun isExplorationLevel(levelIndex: Int): Boolean =
        levelIndex in EXPLORATION_FIRST_INDEX until (EXPLORATION_FIRST_INDEX + EXPLORATION_LEVEL_COUNT)

    /** Weather stages are separate playable worlds with their own movement challenge. */
    const val WEATHER_LEVEL_FIRST_INDEX = EXPLORATION_FIRST_INDEX + EXPLORATION_LEVEL_COUNT
    const val WEATHER_LEVEL_COUNT = 6

    /** Fresh post-weather routes; appended so all previously saved level IDs stay stable. */
    const val EXPANSION_FIRST_INDEX = WEATHER_LEVEL_FIRST_INDEX + WEATHER_LEVEL_COUNT
    const val EXPANSION_LEVEL_COUNT = 18
    private val EXPANSION_THEME_INDICES = intArrayOf(
        12, 14, 17, 19, 22, 24, 27, 29, 32,
        34, 36, 39, 43, 45, 50, 52, 57, 61
    )
    /** Solo's design-picture worlds, appended as their own playable biome themes (85-96). */
    const val DESIGN_THEME_FIRST = 85
    const val DESIGN_THEME_COUNT = 12
    const val MARIGOLD_FESTIVAL_THEME_INDEX = 85
    const val LANTERN_FESTIVAL_THEME_INDEX = 86
    const val ICE_CASTLE_THEME_INDEX = 87
    const val TOY_WORKSHOP_THEME_INDEX = 88
    const val HOLIDAY_TRAIN_THEME_INDEX = 89
    const val STORYBOOK_SKY_THEME_INDEX = 90
    const val BAMBOO_FOREST_THEME_INDEX = 91
    const val DESERT_OASIS_THEME_INDEX = 92
    const val AUTUMN_MAPLE_THEME_INDEX = 93
    const val PIRATE_COVE_THEME_INDEX = 94
    const val SNOWY_HILLS_THEME_INDEX = 95
    const val NEON_CITY_THEME_INDEX = 96

    /** Twenty-four design-picture stages appended after the Prism Route expansion. */
    const val DESIGN_FIRST_INDEX = EXPANSION_FIRST_INDEX + EXPANSION_LEVEL_COUNT
    const val DESIGN_LEVEL_COUNT = 24
    private val DESIGN_THEME_INDICES = intArrayOf(
        85, 85, 86, 86, 87, 87, 88, 88, 89, 89, 90, 90,
        91, 91, 92, 92, 93, 93, 94, 94, 95, 95, 96, 96
    )

    fun isDesignLevel(levelIndex: Int): Boolean =
        levelIndex in DESIGN_FIRST_INDEX until (DESIGN_FIRST_INDEX + DESIGN_LEVEL_COUNT)

    fun designStyle(levelIndex: Int): Int =
        if (isDesignLevel(levelIndex)) (levelIndex - DESIGN_FIRST_INDEX) / 2 else -1

    /** Food-and-candy worlds (themes 97-108), appended after the design-picture stages. */
    const val FOOD_THEME_FIRST = 97
    const val FOOD_THEME_COUNT = 12
    const val FOOD_FIRST_INDEX = DESIGN_FIRST_INDEX + DESIGN_LEVEL_COUNT
    const val FOOD_LEVEL_COUNT = 24
    private val FOOD_THEME_INDICES = intArrayOf(
        97, 97, 98, 98, 99, 99, 100, 100, 101, 101, 102, 102,
        103, 103, 104, 104, 105, 105, 106, 106, 107, 107, 108, 108
    )

    fun isFoodLevel(levelIndex: Int): Boolean =
        levelIndex in FOOD_FIRST_INDEX until (FOOD_FIRST_INDEX + FOOD_LEVEL_COUNT)

    fun foodStyle(levelIndex: Int): Int =
        if (isFoodLevel(levelIndex)) (levelIndex - FOOD_FIRST_INDEX) / 2 else -1

    /**
     * Crystal-gummy family appended after the food stages: 4 crystal themes
     * (109-112) and 12 stages (indices 695-706, ids lv696-lv707), 3 stages
     * per theme. Existing stage ids, order and progression are untouched.
     * In-level design: faceted crystal track with gem inlays, shard rails,
     * geode arches, glowing side formations, crystal shard/gate hazards and
     * richer candy-crystal collectible spawns.
     */
    const val CRYSTAL_THEME_FIRST = 109
    const val CRYSTAL_THEME_COUNT = 4
    const val AMETHYST_GEODE_THEME_INDEX = 109
    const val PRISM_FALLS_THEME_INDEX = 110
    const val EMERALD_HOLLOW_THEME_INDEX = 111
    const val OBSIDIAN_DEPTHS_THEME_INDEX = 112
    const val CRYSTAL_FIRST_INDEX = FOOD_FIRST_INDEX + FOOD_LEVEL_COUNT
    const val CRYSTAL_LEVEL_COUNT = 12
    private val CRYSTAL_THEME_INDICES = intArrayOf(
        AMETHYST_GEODE_THEME_INDEX, AMETHYST_GEODE_THEME_INDEX, AMETHYST_GEODE_THEME_INDEX,
        PRISM_FALLS_THEME_INDEX, PRISM_FALLS_THEME_INDEX, PRISM_FALLS_THEME_INDEX,
        EMERALD_HOLLOW_THEME_INDEX, EMERALD_HOLLOW_THEME_INDEX, EMERALD_HOLLOW_THEME_INDEX,
        OBSIDIAN_DEPTHS_THEME_INDEX, OBSIDIAN_DEPTHS_THEME_INDEX, OBSIDIAN_DEPTHS_THEME_INDEX
    )

    fun isCrystalTheme(index: Int): Boolean =
        index in CRYSTAL_THEME_FIRST until (CRYSTAL_THEME_FIRST + CRYSTAL_THEME_COUNT)

    fun isCrystalLevel(levelIndex: Int): Boolean =
        levelIndex in CRYSTAL_FIRST_INDEX until (CRYSTAL_FIRST_INDEX + CRYSTAL_LEVEL_COUNT)

    /** Crystal world family 0-3 for a crystal stage, or -1 elsewhere. */
    fun crystalStyle(levelIndex: Int): Int =
        if (isCrystalLevel(levelIndex)) (levelIndex - CRYSTAL_FIRST_INDEX) / 3 else -1

    /**
     * Candy-alien family appended after the crystal stages: 4 themes
     * (113-116) and 12 stages (indices 707-718, ids lv708-lv719), 3 stages
     * per theme. Existing ids/order/saves untouched. In-level design:
     * candy UFOs hovering over the track, ringed sugar planets, glowing
     * space-candy crystals and alien puffle statues in Candy Rush style.
     */
    const val SPACE_CANDY_THEME_FIRST = 113
    const val SPACE_CANDY_THEME_COUNT = 4
    const val GUMMY_UFO_THEME_INDEX = 113
    const val SUGAR_SATURN_THEME_INDEX = 114
    const val NEBULA_LOLLIPOP_THEME_INDEX = 115
    const val CRYSTAL_COMET_THEME_INDEX = 116
    const val SPACE_CANDY_FIRST_INDEX = CRYSTAL_FIRST_INDEX + CRYSTAL_LEVEL_COUNT
    const val SPACE_CANDY_LEVEL_COUNT = 12
    private val SPACE_CANDY_THEME_INDICES = intArrayOf(
        GUMMY_UFO_THEME_INDEX, GUMMY_UFO_THEME_INDEX, GUMMY_UFO_THEME_INDEX,
        SUGAR_SATURN_THEME_INDEX, SUGAR_SATURN_THEME_INDEX, SUGAR_SATURN_THEME_INDEX,
        NEBULA_LOLLIPOP_THEME_INDEX, NEBULA_LOLLIPOP_THEME_INDEX, NEBULA_LOLLIPOP_THEME_INDEX,
        CRYSTAL_COMET_THEME_INDEX, CRYSTAL_COMET_THEME_INDEX, CRYSTAL_COMET_THEME_INDEX
    )

    fun isSpaceCandyTheme(index: Int): Boolean =
        index in SPACE_CANDY_THEME_FIRST until (SPACE_CANDY_THEME_FIRST + SPACE_CANDY_THEME_COUNT)

    fun isSpaceCandyLevel(levelIndex: Int): Boolean =
        levelIndex in SPACE_CANDY_FIRST_INDEX until (SPACE_CANDY_FIRST_INDEX + SPACE_CANDY_LEVEL_COUNT)

    fun spaceCandyStyle(levelIndex: Int): Int =
        if (isSpaceCandyLevel(levelIndex)) (levelIndex - SPACE_CANDY_FIRST_INDEX) / 3 else -1

    /**
     * Puffle Rush native family appended after the candy-alien stages: 104
     * Puffle-original designs (themes 117-220) and 832 stages (indices
     * 719-1550, ids lv720-lv1551), 8 stages per design. These are the
     * designs Puffle Rush created natively (level types and Sprite Hollow
     * realms) that Candy Rush never had; each keeps its own Puffle palette
     * and identity, re-implemented as Candy Rush biome themes so the design
     * dresses the inside of its levels. Existing stage ids, order and
     * progression are untouched.
     */
    const val PUFFLE_THEME_FIRST = 117
    const val PUFFLE_THEME_COUNT = 104
    const val PUFFLE_FIRST_INDEX = SPACE_CANDY_FIRST_INDEX + SPACE_CANDY_LEVEL_COUNT
    const val PUFFLE_LEVEL_COUNT = 832
    private val PUFFLE_THEME_INDICES = IntArray(PUFFLE_LEVEL_COUNT) { PUFFLE_THEME_FIRST + it / 8 }

    fun isPuffleTheme(index: Int): Boolean =
        index in PUFFLE_THEME_FIRST until (PUFFLE_THEME_FIRST + PUFFLE_THEME_COUNT)

    fun isPuffleLevel(levelIndex: Int): Boolean =
        levelIndex in PUFFLE_FIRST_INDEX until (PUFFLE_FIRST_INDEX + PUFFLE_LEVEL_COUNT)

    /** Puffle design family 0-103 for a Puffle stage, or -1 elsewhere. */
    fun puffleStyle(levelIndex: Int): Int =
        if (isPuffleLevel(levelIndex)) (levelIndex - PUFFLE_FIRST_INDEX) / 8 else -1

    private val WEATHER_LEVEL_TYPES = arrayOf(
        CandyWeather.RAIN, CandyWeather.SNOW, CandyWeather.THUNDER,
        CandyWeather.WIND, CandyWeather.SANDSTORM, CandyWeather.METEOR
    )

    fun weatherForLevel(levelIndex: Int): CandyWeather {
        val offset = levelIndex - WEATHER_LEVEL_FIRST_INDEX
        return if (offset in WEATHER_LEVEL_TYPES.indices) WEATHER_LEVEL_TYPES[offset] else CandyWeather.CLEAR
    }

    /** Stable daily surprise stage: the same day always offers the same weather challenge. */
    fun dailyWeatherLevelIndex(daySeed: Int): Int =
        WEATHER_LEVEL_FIRST_INDEX + Math.floorMod(daySeed, WEATHER_LEVEL_COUNT)


    /** First zero-based level index in the 30-stage bonus set. */
    const val BONUS_LEVEL_FIRST_INDEX = 554
    const val BONUS_LEVEL_COUNT = 30
    private val BONUS_LEVEL_THEME_INDICES = intArrayOf(3, 2, 6, 19, 52, 34, 50, 37, 38, 39, 40, 41, 88, 90, 44, 96, 46, 47, 48, 92, 6, 38, 34, 45, 90, 3, 50, 52, 34, 38)

    fun expansionStyle(levelIndex: Int): Int =
        if (levelIndex in EXPANSION_FIRST_INDEX until (EXPANSION_FIRST_INDEX + EXPANSION_LEVEL_COUNT))
            levelIndex - EXPANSION_FIRST_INDEX else -1

    fun isBonusLevel(levelIndex: Int): Boolean =
        levelIndex in BONUS_LEVEL_FIRST_INDEX until (BONUS_LEVEL_FIRST_INDEX + BONUS_LEVEL_COUNT)

    fun bonusLevelStyle(levelIndex: Int): Int =
        if (isBonusLevel(levelIndex)) (levelIndex - BONUS_LEVEL_FIRST_INDEX) % 6 else -1

    private val LEVEL_NAMES = listOf(
        "Pastel Cloudway","Berry Swirl","Chocolate Hills","Starlight Cosmos","Candy Corn Canyon",
        "Gumdrop Grove","Cupcake Castle","Lollipop Lagoon","Sugar Sprinkle","Marshmallow Mist",
        "Gummy Bear Gap","Peppermint Peak","Taffy Tunnel","Licorice Lagoon","Caramel Cliff",
        "Fudge Falls","Buttercream Bend","Vanilla Vale","Cookie Crumble","Donut Drop",
        "Ice Cream Island","Sundae Shore","Pudding Plaza","Jelly Junction","Molten Marsh",
        "Frosting Field","Syrup Spiral","Cakewalk","Eclair Hill","Macaron Meadow",
        "Truffle Terrace","Biscuit Bluff","Waffle Way","Pancake Pass","Cinnamon Cove",
        "Honeycomb Hollow","Cocoa Canyon","Caramel Cove","Chocolate Chip","Cookie Crumb",
        "Fudge Factory","Sundae Station","Pudding Park","Jellybean Junction","Marshmallow Mountain",
        "Peppermint Pass","Taffy Tower","Licorice Lodge","Caramel Castle","Fudge Forest",
        "Buttercream Bay","Vanilla Vale","Sugar Moon","Gumdrop Gap","Taffy Tunnel","Candy Cloud",
        "Sweet Spot","Candy Creek","Candy Cane","Candy Cave","Candy Castle","Candy Circus",
        "Candy Canyon","Candy Coast","Candy Cove","Candy Cross","Candy Chase","Candy Circuit",
        "Cloudberry Bridge Run","Berry Blush Switchback","Raspberry Ribbon Road","Strawberry Swirl Sprint","Chocolate Fondant Falls",
        "Cocoa Crumble Crossing","Fudge River Rush","Truffle Tunnel Dash","Starlight Sprinkle Speedway","Moonbeam Macaron Run",
        "Comet Candy Causeway","Galaxy Gumdrop Gauntlet","Candy Corn Carousel","Pumpkin Sugar Switchbacks","Harvest Honey Hop",
        "Golden Toffee Trail","Gumdrop Grove Dash","Jellybean Jungle Run","Sour Swirl Slalom","Gummy Bear Bridgeway",
        "Cupcake Castle Climb","Buttercream Balcony Run","Frosting Fountain Flight","Cherry Icing Circuit","Lollipop Lagoon Leap",
        "Peppermint Pier Run","Taffy Tideway Dash","Sugar Shell Shoreline","Marshmallow Cloud Crossing","Vanilla Vapor Valley",
        "Cotton Candy Skyway","Rainbow Fluff Finale",
        "Lilac Puff Parade","Plush Cloud Climb","Purple Fur Falls","Violet Velvet Way","Lavender Lullaby",
        "Soft Puff Summit","Fuzzy Fur Forest","Cuddle Cloud Cove","Lilac Lollipop Loop","Plush Peppermint Pass",
        "Purple Sprinkle Slide","Velvet Violet Valley","Fluffy Frost Field","Lilac Licorice Lane","Puff Pastel Plaza",
        "Cuddly Candy Canyon","Woolly Whipped Way","Lilac Lemon Loop","Purple Pudding Path","Fluffernut Freeway",
        "Gumball Garden","Toffee Terrace","Marzipan Marsh","Nougat Nook","Jawbreaker Junction",
        "Bonbon Bridge","Praline Peaks","Sherbet Sands","Fondant Forest","Meringue Mesa",
        "Licorice Loop","Sprinkle Storm","Candy Floss Falls","Malted Milk Mesa","Chewy Caramel Coast",
        "Gummy Glacier","Pretzel Passage","Cherry Cordial Cliffs","Lemon Drop Lane","Toffee Tide",
        "Sour Apple Shoals","Butterscotch Bay","Gingerbread Gully","Hard Candy Heights","Rock Candy Ridge",
        "Sugar Cone Summit","Bubblegum Bluff","Caramel Comet","Honey Drizzle Dunes","Sweetheart Sky",
        "Neon Nebula Run","Starlight Sprint","Glow Gummy Grotto","Comet Candy Circuit","Aurora Arcade",
        "Nightlight Licorice","Galaxy Gumball Gate","Neon Nougat Nebula","Starlit Sherbet Sprint","Cosmic Candy Crown",
        "Dreamland Castle Run","Cloud Candy Causeway","Pastel Planet Path","Rainbow Moon Rail","Sunbeam Sugar Sprint",
        "Star Sprinkle Skyway","Heart Cloud Hop","Floating Lollipop Lane","Fluffy Rainbow Ridge","Dreamcastle Crown",
        "Twilight Castle Trail","Starry Cloud Crossing","Moonbeam Candy Way","Night Rainbow Ridge","Dusk Lollipop Lane",
        "Comet Cloud Circuit","Velvet Dusk Dunes","Planet Parade Path","Sleepy Star Sprint","Twilight Crown Run",
        "Sunrise Castle Road","Peach Cloud Causeway","Golden Rainbow Rise","Dawn Candy Crossing","Sunbeam Lollipop Lane",
        "Morning Star Sprint","Apricot Cloud Hop","Sunny Planet Path","Rosy Rainbow Ridge","Sunrise Crown Run",
        "Alien Candy Galaxy",
        "Chocolate Cafe Crossing","Mushroom Gummy Grove","Iced Latte Lane","Root Beer Rapids","Donut Drift Dash",
        "Foam Float Way","Caramel Mushroom Mesa","Chocolate Fountain Falls","Sprinkle Shake Sprint","Cafe Crown Run",
        "Cake Kingdom Road","Sponge Hill Sprint","Frosting Falls Run","Layer Cake Lane","Candle Glow Circuit",
        "Cherry Cake Crossing","Velvet Crumb Dash","Sugar Rose Ridge","Tiered Treat Trail","Cake Crown Run",
        "Boardwalk Churro Run","Sprinkle Donut Dash","Eclair Lane","Wafer Roll Rush","Caramel Drop Crossing",
        "Whipped Cream Hop","Boardwalk Candy Sprint","Churro Crown Circuit","Sugar Stroll Way","Sweet Treats Crown",
        "Cotton Cloud Run","Pink Fluff Path","Spun Sugar Sprint","Candy Floss Hop","Fluffy Rainbow Lane",
        "Cloud Puff Crossing","Blue Swirl Sprint","Sugar Cloud Circuit","Floss Crown Dash","Cotton Candy Crown",
        "Midnight Cane Run","Neon Rainbow Ridge","Gummy Bear Grotto","Crystal Candy Cove","Ice Cream Cone Pass",
        "Starlit Cane Sprint","Frosted Fluff Night","Glow Gummy Grove","Thundercloud Parade","Midnight Candy Crown",
        "Hatching Chick Hollow","Gummy Bear Egg Hunt","Rainy Rainbow Nests","Gummy Garden Grove","Cupcake Chick Cottage",
        "Midnight Fast Food Rush","Candy Runway Dash",
        "Burger Boulevard Dash","Golden Coop Run","Gummy Bear Parade","Crystal Nest Circuit",
        "Sugar Boulevard","Sugar Metropolis","Candy Critter Kingdom",
        "Ice Cream Cloudland","Boba Lantern Lane","Marshmallow Meltdown","Crystal Cavern",
        "Gingerbread Aurora","Neon Candy Arcade",
        "Gummy Jungle","Churro Canyon","Pancake Hills","Cotton Candy Carnival",
        "Candy Cove Boardwalk","Donut Factory","Patisserie City",
        "Frost Crystal Grotto","Cloud Kingdom","Glowing Mushroom Grove",
        "Rainbow Crystal Falls","Starlight Dreamland","Celestial Guardian Temple",
        "Melting Gears", "Cocoa Conveyor", "Copper Chocolate Pour", "Molten Mold Run", "Steam Pipe Shuffle",
        "Fudge Furnace Dash", "Cacao Crank Road", "Smokestack Sprint", "Choco Boiler Hop", "Factory Fudge Finale",
        "Gingerbread Orbit", "Cookie Planet Ring", "Icing Comet Trail", "Starry Spice Path", "Ginger Moon Hop",
        "Spice Nebula Run", "Constellation Cookie", "Sugar Star Circuit", "Gingerbread Castle Dash", "Galaxy Cookie Crown",
        "Dragon Gate Gold", "Golden Lantern Lane", "Jade Waterfall Run", "Coin Hoard Hop", "Phoenix Pagoda Dash",
        "Floating Temple Path", "Lucky Dragon Sprint", "Ruby Treasure Trail", "Emperor Gold Circuit", "Dragon Palace Crown",
        "Gummy Bear Bridge", "Jelly Rainbow Ramp", "Licorice Lollipop Lane", "Gumdrop Wave Hop", "Candy Cane Canyon",
        "Sour Swirl Sprint", "Pastel Gummy Path", "Lollipop Loop Run", "Gummy Gauntlet", "Gummy Kingdom Crown",
        "Crystal Castle Gate", "Prism Bridge Run", "Frost Spire Hop", "Diamond Pillar Dash", "Crowned Cat Circuit",
        "Ice Palace Glide", "Shimmer Waterfall Path", "Gem Tower Sprint", "Glacier Garden Lane", "Crystal Crown Finale",
        "Neon Star Launch", "Glow Stripe Sprint", "Starry Rail Hop", "Electric Comet Lane", "Night Star Circuit",
        "Pulse Ribbon Dash", "Galaxy Glow Path", "Stellar Stripe Run", "Neon Constellation Chase", "Neon Star Crown",
        "Scoop Shore Sprint", "Waffle Cone Road", "Cherry Top Hop", "Fudge Drizzle Dash", "Sprinkle Scoop Lane",
        "Hot Fudge Bridge", "Whipped Cloud Path", "Sundae Summit Run", "Marshmallow Mountain Hop", "Sundae Super Crown",
        "Popcorn Pier Sprint", "Ferris Wheel Hop", "Coaster Loop Dash", "Caramel Pier Path", "Carnival Stripe Lane",
        "Sunset Boardwalk Run", "Candy Stand Circuit", "Seaside Pop Hop", "Carousel Candy Dash", "Pier Carnival Crown",
        "Molten Waterfall Run", "Ember Bridge Hop", "Dragon Cave Dash", "Obsidian Path Sprint", "Crystal Fire Lane",
        "Magma Arch Circuit", "Flame Torch Trail", "Volcano Vault Run", "Lava Maze Leap", "Inferno Crown",
        "Pearl Shell Sprint", "Starfish Reef Hop", "Seaweed Swirl Dash", "Bubble Current Lane", "Jellyfish Glide",
        "Sunken Shipwreck Run", "Coral Arch Circuit", "Mermaid Pearl Path", "Anemone Ring Hop", "Abyss Pearl Crown",
        "Vine Swing Run", "Temple Stone Hop", "Waterfall Jungle Dash", "Mossy Ruins Sprint", "Lily Pad Lane",
        "Idol Gate Circuit", "Fern Path Leap", "Tiki Trail Dash", "Jaguar Ruins Run", "Jungle Temple Crown",
        "Floating Isle Hop", "Ringed Planet Run", "Sky Crystal Dash", "Orbit Ring Lane", "Cloud Island Sprint",
        "Star Lantern Path", "Comet Bridge Circuit", "Galaxy Isle Leap", "Meteor Dodge Run", "Starlit Sky Crown",
        "Amethyst Gate", "Crystal Cave Hop", "Glowing Gem Dash", "Violet Waterfall Run", "Cavern Bridge Lane",
        "Prism Pillar Sprint", "Lantern Crystal Circuit", "Purple Gem Path", "Deep Cavern Leap", "Amethyst Crown",
        "Aurora Ice Bridge", "Frost Lantern Lane", "Snowflake Sprint", "Icicle Cavern Run", "Glacier Gate Leap",
        "Northern Lights Dash", "Snowdrift Circuit", "Crystal Frost Ridge", "Blizzard Bridge Run", "Frozen Summit Crown",
        "Jungle Gate Run", "Waterfall Path", "Temple Vine Leap", "Emerald Idol Dash", "Mossy Stone Sprint",
        "Rope Bridge Hop", "Torch Temple Circuit", "Lagoon Lantern Lane", "Serpent Stair Run", "Jungle Temple Crown",
        "Pearl Reef Run", "Starfish Shoal", "Sunken Arch Dash", "Jellyfish Lane", "Clamshell Leap",
        "Coral Gate Sprint", "Bubble Bridge Hop", "Mermaid Stair Circuit", "Abyss Palace Dash", "Pearl Palace Crown",
        "Torii Gate Dash", "Cherry Blossom Lane", "Lantern Shrine Run", "Koi Pond Hop", "Petal Bridge Sprint",
        "Fox Guardian Leap", "Pagoda Path", "Pink Blossom Circuit", "Shrine Stairway", "Sakura Crown",
        "Dragon Gate Run", "Lava Falls Leap", "Ember Bridge Dash", "Volcano Stair Sprint", "Molten Stone Hop",
        "Fire Chain Lane", "Obsidian Circuit", "Dragon Maw Dash", "Blazing Crystal Run", "Dragonfire Crown",
        "Golden Cloud Gate", "Sky Gryphon Lane", "Temple Stair Sprint", "Sun Mosaic Dash", "Azure Lantern Run",
        "Floating Isle Leap", "Halo Arch Circuit", "Starlight Temple Hop", "Celestial Path", "Golden Sky Crown",
        "Crescent Stair Run", "Star Lantern Lane", "Moonbeam Bridge", "Cloud Stair Dash", "Glowing Star Leap",
        "Twilight Arch Sprint", "Moon Gate Hop", "Silver Star Circuit", "Night Sky Stairway", "Moonlit Crown",
        "Prism Falls Dash", "Rainbow Waterfall Lane", "Crystal Bridge Run", "Gem Mountain Leap", "Spectrum Path Sprint",
        "Quartz Arch Hop", "Diamond Isle Circuit", "Rainbow Cascade Dash", "Crystal Crown Run", "Prism Peak Crown",
        "Mushroom Hollow Run", "Glow Cap Lane", "Fairy Ring Leap", "Spore Trail Dash", "Lantern Log Sprint",
        "Moss Bridge Hop", "Firefly Forest Circuit", "Violet Toadstool Dash", "Luminous Grove Run", "Mushroom Crown",
        "Rainbow Arch Lane", "Cloud Puff Bridge", "Sky Windmill Run", "Candy Cloud Dash", "Pastel Arch Leap",
        "Floating Garden Sprint", "Gold Rail Circuit", "Sky Crystal Hop", "Rainbow Bridge Dash", "Cloud Crown",
        "Crystal Castle Gate", "Pearl Bridge Dash", "Rainbow Crystal Run", "Pink Spire Sprint", "Gem Path Leap",
        "Castle Arch Hop", "Crystal Lantern Lane", "Heart Gem Circuit", "Sky Castle Dash", "Crystal Palace Crown",
        "Rainbow Road Run", "Gummy Bear Lane", "Chocolate River Leap", "Lollipop Sprint", "Sprinkle Bridge Hop",
        "Peppermint Pass", "Caramel Cascade Dash", "Gummy Hill Circuit", "Candy Cane Crossing", "Rainbow Candy Crown",
        "Golden Dragon Gate", "Treasure Chest Run", "Dragon Pearl Leap", "Gilded Stair Sprint", "Lucky Lantern Lane",
        "Ruby Road Dash", "Jade Bridge Hop", "Dragon Temple Circuit", "Gold Coin Cascade", "Dragon Emperor Crown",
        "Violet Cave Run", "Crystal Bridge Leap", "Lantern Cavern Dash", "Glowing Gem Sprint", "Amethyst Arch Hop",
        "Cavern Falls Lane", "Prism Path Circuit", "Purple Crystal Dash", "Underground Bridge Run", "Violet Cavern Crown",
        "Ringed Planet Run", "Nebula Road Dash", "Comet Ring Leap", "Star Gear Sprint", "Orbit Bridge Hop",
        "Asteroid Lane", "Galaxy Spiral Circuit", "Moon Crystal Dash", "Starlight Wheel Run", "Cosmic Ring Crown",
        // 30 new bonus stages: varied candy, fantasy, nature, arcade and cosmic themes.
        "Gumdrop Galaxy",
        "Chocolate River Rush",
        "Cupcake Castle Remix",
        "Donut Dimension",
        "Crystal Dragon Valley",
        "Rainbow Sky Islands",
        "Mushroom Magic Woods",
        "Golden Dragon Kingdom",
        "Bubble Reef Run",
        "Jungle Waterfall Dash",
        "Volcano Candy Escape",
        "Cosmic Candy Speedway",
        "Toy Box Mayhem",
        "Library of Lost Sweets",
        "Haunted Candy Mansion",
        "Neon Arcade City",
        "Ice Cream Glacier",
        "Steampunk Sugar Factory",
        "Sakura Candy Gardens",
        "Desert Treasure Run",
        "Cloud Carnival",
        "Underwater Atlantis",
        "Rainbow Glass City",
        "Robot Candy Factory",
        "Fairy Tale Storybook",
        "Music Candy World",
        "Prehistoric Candy Jungle",
        "Sweet Space Station",
        "Mirror Dimension",
        "Rainbow Waterpark",
        "Moonlit Graveyard Run",
        "Gummy Ghoul Village",
        "Phantom Carnival Dash",
        "Crystal Crypt Mine",
        "Wonderland Tea Party Run",
        "Queen of Hearts Rose Garden",
        "Clockwork Candy Maze",
        "Jabberwocky Dragon Chase",
        "Candy Cane Village",
        "North Pole Express",
        "Santa's Toy Workshop",
        "Frost Castle Run",
        "Rainbow Gummy Galaxy",
        "Chocolate Volcano",
        "Donut Dreamland",
        "Cupcake Castle",
        "Strawberry Paradise",
        "Crystal Candy Kingdom",
        "Midnight Candy City",
        "Haunted Pumpkin Valley",
        "Frozen Marshmallow Mountain",
        "Rainbow Sky Highway",
        "Lollipop Wonderland",
        "Gummy Bear Kingdom",
        "Radioactive Candy Wasteland",
        "Pirate Candy Islands",
        "Cosmic Sugar Nebula",
        "Sakura Candy Garden",
        "Royal Sugar Palace",
        "Frozen Crystal Labyrinth",
        "Candy Carnival Extreme",
        "Celestial Candy Paradise",
        "Lantern Festival Boulevard",
        "Marigold Sugar Fiesta",
        "Coral Reef Secret Tides",
        "Jungle Temple Switchbacks",
        "Starlit Skyway Loops",
        "Amethyst Crystal Labyrinth",
        "Frozen Aurora Bridge Run",
        "Monsoon Mint Raceway",
        "Frostbite Blizzard Run",
        "Thundercloud Turbo Track",
        "Rainbow Windway Rally",
        "Sugar Sandstorm Sprint",
        "Meteor Shower Speedway",
        "Prism Pop Boulevard",
        "Soda Pop Speedway",
        "Velvet Truffle Gardens",
        "Bubblegum Boardwalk",
        "Dragonfruit Sky Temple",
        "Golden Waffle Citadel",
        "Moon Jelly Lagoon",
        "Rainbow Sherbet Summit",
        "Cocoa Clockwork City",
        "Blueberry Moon Orchard",
        "Starlight Sugar Ruins",
        "Peach Blossom Cloud Run",
        "Peppermint Aurora Express",
        "Lemon Drop Lighthouse",
        "Ruby Candy Caverns",
        "Pistachio Palace Gardens",
        "Cotton Candy Comet Trail",
        "Grand Sugar Prism Finale",
        "Marigold Festival Street", "Marigold Petal Parade", "Lantern Festival Street", "Lantern Sky Celebration", "Ice Castle Christmas", "Ice Castle Crystal Halls", "Santa Toy Workshop Dash", "Toy Workshop Wonderland", "Holiday Train Station", "Christmas Train Ride", "Storybook Sky Library", "Floating Book Islands", "Bamboo Forest Path", "Bamboo Lantern Grove", "Desert Oasis Run", "Golden Dune Treasure", "Autumn Maple Forest", "Maple Leaf Bridge", "Pirate Cove Treasure", "Pirate Ship Boardwalk", "Snowy Hills Sleigh Run", "Snowy Hill Village", "Neon City Night Drive", "Neon Rooftop Rush",
        "Pizza Party Slice Run", "Cheesy Pizza Speedway", "Sushi Roll River", "Wasabi Wave Dash", "Taco Fiesta Street", "Crunchy Taco Canyon", "Popcorn Movie Night", "Buttery Popcorn Premiere", "Bubble Gum Pop Park", "Bubblegum Balloon Ride", "Sour Candy Splash", "Sour Gummy Waterfall", "Rock Candy Crystal Cave", "Crystal Sugar Spires", "Jellybean Falls", "Jellybean Rainbow Rapids", "Lollipop Lane Parade", "Swirl Lollipop Speedway", "Caramel River Cruise", "Golden Caramel Falls", "Pretzel Twist Trail", "Salted Pretzel Loop", "Honeycomb Hive Hop", "Golden Honeycomb Garden",
        // Crystal-gummy family: 12 stages in 4 crystal worlds (in-level design).
        "Amethyst Geode Gate", "Grape Crystal Grotto", "Geode Heart Hollow",
        "Prism Sugar Falls", "Rainbow Shard Rapids", "Opal Light Cascade",
        "Mint Emerald Hollow", "Lime Crystal Canopy", "Emerald Geode Grove",
        "Obsidian Cola Depths", "Cola Crystal Cavern", "Onyx Prism Throne",
        // Candy-alien family: 12 stages in 4 alien candy worlds (in-level design).
        "Gummy UFO Landing", "Alien Puffle Picnic", "Saucer Sprinkle Strip",
        "Sugar Saturn Rings", "Ringed Lollipop Orbit", "Cotton Candy Moonbase",
        "Nebula Lollipop Planet", "Starlight Gummy Galaxy", "Alien Candy Observatory",
        "Crystal Comet Colony", "Glowing Space Candy Caves", "Rainbow UFO Finale",
        // Puffle Rush native worlds: 832 stages in 104 Puffle-original designs (in-level design).
        "Spooky Wonderland", "Spooky Wonderland Run", "Spooky Wonderland Dash", "Spooky Wonderland Trail",
        "Spooky Wonderland Crossing", "Spooky Wonderland Climb", "Spooky Wonderland Loop", "Spooky Wonderland Finale",
        "Lighthouse Beach", "Lighthouse Beach Run", "Lighthouse Beach Dash", "Lighthouse Beach Trail",
        "Lighthouse Beach Crossing", "Lighthouse Beach Climb", "Lighthouse Beach Loop", "Lighthouse Beach Finale",
        "Cookie Galaxy", "Cookie Galaxy Run", "Cookie Galaxy Dash", "Cookie Galaxy Trail",
        "Cookie Galaxy Crossing", "Cookie Galaxy Climb", "Cookie Galaxy Loop", "Cookie Galaxy Finale",
        "Gumdrop Galaxy Arrival", "Gumdrop Galaxy Run", "Gumdrop Galaxy Dash", "Gumdrop Galaxy Trail",
        "Gumdrop Galaxy Crossing", "Gumdrop Galaxy Climb", "Gumdrop Galaxy Loop", "Gumdrop Galaxy Finale",
        "Cupcake Castle Arrival", "Cupcake Castle Run", "Cupcake Castle Dash", "Cupcake Castle Trail",
        "Cupcake Castle Crossing", "Cupcake Castle Climb Arrival", "Cupcake Castle Loop", "Cupcake Castle Finale",
        "Donut Dimension Arrival", "Donut Dimension Run", "Donut Dimension Dash", "Donut Dimension Trail",
        "Donut Dimension Crossing", "Donut Dimension Climb", "Donut Dimension Loop", "Donut Dimension Finale",
        "Crystal Dragon Valley Arrival", "Crystal Dragon Valley Run", "Crystal Dragon Valley Dash", "Crystal Dragon Valley Trail",
        "Crystal Dragon Valley Crossing", "Crystal Dragon Valley Climb", "Crystal Dragon Valley Loop", "Crystal Dragon Valley Finale",
        "Cosmic Candy Speedway Arrival", "Cosmic Candy Speedway Run", "Cosmic Candy Speedway Dash", "Cosmic Candy Speedway Trail",
        "Cosmic Candy Speedway Crossing", "Cosmic Candy Speedway Climb", "Cosmic Candy Speedway Loop", "Cosmic Candy Speedway Finale",
        "Ice Cream Glacier Arrival", "Ice Cream Glacier Run", "Ice Cream Glacier Dash", "Ice Cream Glacier Trail",
        "Ice Cream Glacier Crossing", "Ice Cream Glacier Climb", "Ice Cream Glacier Loop", "Ice Cream Glacier Finale",
        "Steampunk Sugar Factory Arrival", "Steampunk Sugar Factory Run", "Steampunk Sugar Factory Dash", "Steampunk Sugar Factory Trail",
        "Steampunk Sugar Factory Crossing", "Steampunk Sugar Factory Climb", "Steampunk Sugar Factory Loop", "Steampunk Sugar Factory Finale",
        "Cloud Carnival Arrival", "Cloud Carnival Run", "Cloud Carnival Dash", "Cloud Carnival Trail",
        "Cloud Carnival Crossing", "Cloud Carnival Climb", "Cloud Carnival Loop", "Cloud Carnival Finale",
        "Rainbow Glass City Arrival", "Rainbow Glass City Run", "Rainbow Glass City Dash", "Rainbow Glass City Trail",
        "Rainbow Glass City Crossing", "Rainbow Glass City Climb", "Rainbow Glass City Loop", "Rainbow Glass City Finale",
        "Robot Candy Factory Arrival", "Robot Candy Factory Run", "Robot Candy Factory Dash", "Robot Candy Factory Trail",
        "Robot Candy Factory Crossing", "Robot Candy Factory Climb", "Robot Candy Factory Loop", "Robot Candy Factory Finale",
        "Music Candy World Arrival", "Music Candy World Run", "Music Candy World Dash", "Music Candy World Trail",
        "Music Candy World Crossing", "Music Candy World Climb", "Music Candy World Loop", "Music Candy World Finale",
        "Prehistoric Candy Jungle Arrival", "Prehistoric Candy Jungle Run", "Prehistoric Candy Jungle Dash", "Prehistoric Candy Jungle Trail",
        "Prehistoric Candy Jungle Crossing", "Prehistoric Candy Jungle Climb", "Prehistoric Candy Jungle Loop", "Prehistoric Candy Jungle Finale",
        "Sweet Space Station Arrival", "Sweet Space Station Run", "Sweet Space Station Dash", "Sweet Space Station Trail",
        "Sweet Space Station Crossing", "Sweet Space Station Climb", "Sweet Space Station Loop", "Sweet Space Station Finale",
        "Mirror Dimension Arrival", "Mirror Dimension Run", "Mirror Dimension Dash", "Mirror Dimension Trail",
        "Mirror Dimension Crossing", "Mirror Dimension Climb", "Mirror Dimension Loop", "Mirror Dimension Finale",
        "Rainbow Waterpark Arrival", "Rainbow Waterpark Run", "Rainbow Waterpark Dash", "Rainbow Waterpark Trail",
        "Rainbow Waterpark Crossing", "Rainbow Waterpark Climb", "Rainbow Waterpark Loop", "Rainbow Waterpark Finale",
        "Sugar Shores", "Sugar Shores Run", "Sugar Shores Dash", "Sugar Shores Trail",
        "Sugar Shores Crossing", "Sugar Shores Climb", "Sugar Shores Loop", "Sugar Shores Finale",
        "Prismatic Nebula", "Prismatic Nebula Run", "Prismatic Nebula Dash", "Prismatic Nebula Trail",
        "Prismatic Nebula Crossing", "Prismatic Nebula Climb", "Prismatic Nebula Loop", "Prismatic Nebula Finale",
        "Opal Moon Bay", "Opal Moon Bay Run", "Opal Moon Bay Dash", "Opal Moon Bay Trail",
        "Opal Moon Bay Crossing", "Opal Moon Bay Climb", "Opal Moon Bay Loop", "Opal Moon Bay Finale",
        "Silk Veil Nebula", "Silk Veil Nebula Run", "Silk Veil Nebula Dash", "Silk Veil Nebula Trail",
        "Silk Veil Nebula Crossing", "Silk Veil Nebula Climb", "Silk Veil Nebula Loop", "Silk Veil Nebula Finale",
        "Starwish Night", "Starwish Night Run", "Starwish Night Dash", "Starwish Night Trail",
        "Starwish Night Crossing", "Starwish Night Climb", "Starwish Night Loop", "Starwish Night Finale",
        "Rainbow Veil", "Rainbow Veil Run", "Rainbow Veil Dash", "Rainbow Veil Trail",
        "Rainbow Veil Crossing", "Rainbow Veil Climb", "Rainbow Veil Loop", "Rainbow Veil Finale",
        "Starlight Crochet Cosmos", "Starlight Crochet Cosmos Run", "Starlight Crochet Cosmos Dash", "Starlight Crochet Cosmos Trail",
        "Starlight Crochet Cosmos Crossing", "Starlight Crochet Cosmos Climb", "Starlight Crochet Cosmos Loop", "Starlight Crochet Cosmos Finale",
        "Bubblegum Bayou", "Bubblegum Bayou Run", "Bubblegum Bayou Dash", "Bubblegum Bayou Trail",
        "Bubblegum Bayou Crossing", "Bubblegum Bayou Climb", "Bubblegum Bayou Loop", "Bubblegum Bayou Finale",
        "Neon Nectar Meadow", "Neon Nectar Meadow Run", "Neon Nectar Meadow Dash", "Neon Nectar Meadow Trail",
        "Neon Nectar Meadow Crossing", "Neon Nectar Meadow Climb", "Neon Nectar Meadow Loop", "Neon Nectar Meadow Finale",
        "Lagoon Lace", "Lagoon Lace Run", "Lagoon Lace Dash", "Lagoon Lace Trail",
        "Lagoon Lace Crossing", "Lagoon Lace Climb", "Lagoon Lace Loop", "Lagoon Lace Finale",
        "Peach Parfait Peaks", "Peach Parfait Peaks Run", "Peach Parfait Peaks Dash", "Peach Parfait Peaks Trail",
        "Peach Parfait Peaks Crossing", "Peach Parfait Peaks Climb", "Peach Parfait Peaks Loop", "Peach Parfait Peaks Finale",
        "Mint Meridian", "Mint Meridian Run", "Mint Meridian Dash", "Mint Meridian Trail",
        "Mint Meridian Crossing", "Mint Meridian Climb", "Mint Meridian Loop", "Mint Meridian Finale",
        "Violet Vortex", "Violet Vortex Run", "Violet Vortex Dash", "Violet Vortex Trail",
        "Violet Vortex Crossing", "Violet Vortex Climb", "Violet Vortex Loop", "Violet Vortex Finale",
        "Lemon Lane", "Lemon Lane Run", "Lemon Lane Dash", "Lemon Lane Trail",
        "Lemon Lane Crossing", "Lemon Lane Climb", "Lemon Lane Loop", "Lemon Lane Finale",
        "Frost Fern", "Frost Fern Run", "Frost Fern Dash", "Frost Fern Trail",
        "Frost Fern Crossing", "Frost Fern Climb", "Frost Fern Loop", "Frost Fern Finale",
        "Glitter Swirl", "Glitter Swirl Run", "Glitter Swirl Dash", "Glitter Swirl Trail",
        "Glitter Swirl Crossing", "Glitter Swirl Climb", "Glitter Swirl Loop", "Glitter Swirl Finale",
        "Iridescent Ribbons", "Iridescent Ribbons Run", "Iridescent Ribbons Dash", "Iridescent Ribbons Trail",
        "Iridescent Ribbons Crossing", "Iridescent Ribbons Climb", "Iridescent Ribbons Loop", "Iridescent Ribbons Finale",
        "Candy Moon Drift", "Candy Moon Drift Run", "Candy Moon Drift Dash", "Candy Moon Drift Trail",
        "Candy Moon Drift Crossing", "Candy Moon Drift Climb", "Candy Moon Drift Loop", "Candy Moon Drift Finale",
        "Candyfloss Nebula", "Candyfloss Nebula Run", "Candyfloss Nebula Dash", "Candyfloss Nebula Trail",
        "Candyfloss Nebula Crossing", "Candyfloss Nebula Climb", "Candyfloss Nebula Loop", "Candyfloss Nebula Finale",
        "Gummy Star Sky", "Gummy Star Sky Run", "Gummy Star Sky Dash", "Gummy Star Sky Trail",
        "Gummy Star Sky Crossing", "Gummy Star Sky Climb", "Gummy Star Sky Loop", "Gummy Star Sky Finale",
        "Pastel Fruit Parade", "Pastel Fruit Parade Run", "Pastel Fruit Parade Dash", "Pastel Fruit Parade Trail",
        "Pastel Fruit Parade Crossing", "Pastel Fruit Parade Climb", "Pastel Fruit Parade Loop", "Pastel Fruit Parade Finale",
        "Cream Rainbow", "Cream Rainbow Run", "Cream Rainbow Dash", "Cream Rainbow Trail",
        "Cream Rainbow Crossing", "Cream Rainbow Climb", "Cream Rainbow Loop", "Cream Rainbow Finale",
        "Cuddle Cloud Garden", "Cuddle Cloud Garden Run", "Cuddle Cloud Garden Dash", "Cuddle Cloud Garden Trail",
        "Cuddle Cloud Garden Crossing", "Cuddle Cloud Garden Climb", "Cuddle Cloud Garden Loop", "Cuddle Cloud Garden Finale",
        "Palmie Plains", "Palmie Plains Run", "Palmie Plains Dash", "Palmie Plains Trail",
        "Palmie Plains Crossing", "Palmie Plains Climb", "Palmie Plains Loop", "Palmie Plains Finale",
        "Radioactive Wasteland", "Radioactive Wasteland Run", "Radioactive Wasteland Dash", "Radioactive Wasteland Trail",
        "Radioactive Wasteland Crossing", "Radioactive Wasteland Climb", "Radioactive Wasteland Loop", "Radioactive Wasteland Finale",
        "Spirit Forest", "Spirit Forest Run", "Spirit Forest Dash", "Spirit Forest Trail",
        "Spirit Forest Crossing", "Spirit Forest Climb", "Spirit Forest Loop", "Spirit Forest Finale",
        "Time Rift", "Time Rift Run", "Time Rift Dash", "Time Rift Trail",
        "Time Rift Crossing", "Time Rift Climb", "Time Rift Loop", "Time Rift Finale",
        "Creator Realm", "Creator Realm Run", "Creator Realm Dash", "Creator Realm Trail",
        "Creator Realm Crossing", "Creator Realm Climb", "Creator Realm Loop", "Creator Realm Finale",
        "Donut Gardens", "Donut Gardens Run", "Donut Gardens Dash", "Donut Gardens Trail",
        "Donut Gardens Crossing", "Donut Gardens Climb", "Donut Gardens Loop", "Donut Gardens Finale",
        "Gumdrop Lagoon", "Gumdrop Lagoon Run", "Gumdrop Lagoon Dash", "Gumdrop Lagoon Trail",
        "Gumdrop Lagoon Crossing", "Gumdrop Lagoon Climb", "Gumdrop Lagoon Loop", "Gumdrop Lagoon Finale",
        "Spaghetti Skies", "Spaghetti Skies Run", "Spaghetti Skies Dash", "Spaghetti Skies Trail",
        "Spaghetti Skies Crossing", "Spaghetti Skies Climb", "Spaghetti Skies Loop", "Spaghetti Skies Finale",
        "Bramble Berry", "Bramble Berry Run", "Bramble Berry Dash", "Bramble Berry Trail",
        "Bramble Berry Crossing", "Bramble Berry Climb", "Bramble Berry Loop", "Bramble Berry Finale",
        "Tropical Fruit Isle", "Tropical Fruit Isle Run", "Tropical Fruit Isle Dash", "Tropical Fruit Isle Trail",
        "Tropical Fruit Isle Crossing", "Tropical Fruit Isle Climb", "Tropical Fruit Isle Loop", "Tropical Fruit Isle Finale",
        "Sunscar Savanna", "Sunscar Savanna Run", "Sunscar Savanna Dash", "Sunscar Savanna Trail",
        "Sunscar Savanna Crossing", "Sunscar Savanna Climb", "Sunscar Savanna Loop", "Sunscar Savanna Finale",
        "Glass Marches", "Glass Marches Run", "Glass Marches Dash", "Glass Marches Trail",
        "Glass Marches Crossing", "Glass Marches Climb", "Glass Marches Loop", "Glass Marches Finale",
        "Steamspire Basin", "Steamspire Basin Run", "Steamspire Basin Dash", "Steamspire Basin Trail",
        "Steamspire Basin Crossing", "Steamspire Basin Climb", "Steamspire Basin Loop", "Steamspire Basin Finale",
        "Mistveil Canopy", "Mistveil Canopy Run", "Mistveil Canopy Dash", "Mistveil Canopy Trail",
        "Mistveil Canopy Crossing", "Mistveil Canopy Climb", "Mistveil Canopy Loop", "Mistveil Canopy Finale",
        "Rain Terrace", "Rain Terrace Run", "Rain Terrace Dash", "Rain Terrace Trail",
        "Rain Terrace Crossing", "Rain Terrace Climb", "Rain Terrace Loop", "Rain Terrace Finale",
        "Glowtide Bay", "Glowtide Bay Run", "Glowtide Bay Dash", "Glowtide Bay Trail",
        "Glowtide Bay Crossing", "Glowtide Bay Climb", "Glowtide Bay Loop", "Glowtide Bay Finale",
        "Lavender Hush", "Lavender Hush Run", "Lavender Hush Dash", "Lavender Hush Trail",
        "Lavender Hush Crossing", "Lavender Hush Climb", "Lavender Hush Loop", "Lavender Hush Finale",
        "Rootwater Mangrove", "Rootwater Mangrove Run", "Rootwater Mangrove Dash", "Rootwater Mangrove Trail",
        "Rootwater Mangrove Crossing", "Rootwater Mangrove Climb", "Rootwater Mangrove Loop", "Rootwater Mangrove Finale",
        "Thunder Crags", "Thunder Crags Run", "Thunder Crags Dash", "Thunder Crags Trail",
        "Thunder Crags Crossing", "Thunder Crags Climb", "Thunder Crags Loop", "Thunder Crags Finale",
        "Glacier Fang", "Glacier Fang Run", "Glacier Fang Dash", "Glacier Fang Trail",
        "Glacier Fang Crossing", "Glacier Fang Climb", "Glacier Fang Loop", "Glacier Fang Finale",
        "Painted Mesa", "Painted Mesa Run", "Painted Mesa Dash", "Painted Mesa Trail",
        "Painted Mesa Crossing", "Painted Mesa Climb", "Painted Mesa Loop", "Painted Mesa Finale",
        "Starlit Steppe", "Starlit Steppe Run", "Starlit Steppe Dash", "Starlit Steppe Trail",
        "Starlit Steppe Crossing", "Starlit Steppe Climb", "Starlit Steppe Loop", "Starlit Steppe Finale",
        "Waffle Wolds", "Waffle Wolds Run", "Waffle Wolds Dash", "Waffle Wolds Trail",
        "Waffle Wolds Crossing", "Waffle Wolds Climb", "Waffle Wolds Loop", "Waffle Wolds Finale",
        "Cupcake Cove", "Cupcake Cove Run", "Cupcake Cove Dash", "Cupcake Cove Trail",
        "Cupcake Cove Crossing", "Cupcake Cove Climb", "Cupcake Cove Loop", "Cupcake Cove Finale",
        "Cookie Canyon", "Cookie Canyon Run", "Cookie Canyon Dash", "Cookie Canyon Trail",
        "Cookie Canyon Crossing", "Cookie Canyon Climb", "Cookie Canyon Loop", "Cookie Canyon Finale",
        "Macaron Meadows", "Macaron Meadows Run", "Macaron Meadows Dash", "Macaron Meadows Trail",
        "Macaron Meadows Crossing", "Macaron Meadows Climb", "Macaron Meadows Loop", "Macaron Meadows Finale",
        "Croissant Crags", "Croissant Crags Run", "Croissant Crags Dash", "Croissant Crags Trail",
        "Croissant Crags Crossing", "Croissant Crags Climb", "Croissant Crags Loop", "Croissant Crags Finale",
        "Pie Plateau", "Pie Plateau Run", "Pie Plateau Dash", "Pie Plateau Trail",
        "Pie Plateau Crossing", "Pie Plateau Climb", "Pie Plateau Loop", "Pie Plateau Finale",
        "Muffin Hollow", "Muffin Hollow Run", "Muffin Hollow Dash", "Muffin Hollow Trail",
        "Muffin Hollow Crossing", "Muffin Hollow Climb", "Muffin Hollow Loop", "Muffin Hollow Finale",
        "Brownie Basin", "Brownie Basin Run", "Brownie Basin Dash", "Brownie Basin Trail",
        "Brownie Basin Crossing", "Brownie Basin Climb", "Brownie Basin Loop", "Brownie Basin Finale",
        "Fudge Falls Arrival", "Fudge Falls Run", "Fudge Falls Dash", "Fudge Falls Trail",
        "Fudge Falls Crossing", "Fudge Falls Climb", "Fudge Falls Loop", "Fudge Falls Finale",
        "Nougat Narrows", "Nougat Narrows Run", "Nougat Narrows Dash", "Nougat Narrows Trail",
        "Nougat Narrows Crossing", "Nougat Narrows Climb", "Nougat Narrows Loop", "Nougat Narrows Finale",
        "Taffy Tides", "Taffy Tides Run", "Taffy Tides Dash", "Taffy Tides Trail",
        "Taffy Tides Crossing", "Taffy Tides Climb", "Taffy Tides Loop", "Taffy Tides Finale",
        "Smore Slopes", "Smore Slopes Run", "Smore Slopes Dash", "Smore Slopes Trail",
        "Smore Slopes Crossing", "Smore Slopes Climb", "Smore Slopes Loop", "Smore Slopes Finale",
        "Gelato Grotto", "Gelato Grotto Run", "Gelato Grotto Dash", "Gelato Grotto Trail",
        "Gelato Grotto Crossing", "Gelato Grotto Climb", "Gelato Grotto Loop", "Gelato Grotto Finale",
        "Sorbet Springs", "Sorbet Springs Run", "Sorbet Springs Dash", "Sorbet Springs Trail",
        "Sorbet Springs Crossing", "Sorbet Springs Climb", "Sorbet Springs Loop", "Sorbet Springs Finale",
        "Milkshake Mills", "Milkshake Mills Run", "Milkshake Mills Dash", "Milkshake Mills Trail",
        "Milkshake Mills Crossing", "Milkshake Mills Climb", "Milkshake Mills Loop", "Milkshake Mills Finale",
        "Fizz Springs", "Fizz Springs Run", "Fizz Springs Dash", "Fizz Springs Trail",
        "Fizz Springs Crossing", "Fizz Springs Climb", "Fizz Springs Loop", "Fizz Springs Finale",
        "Cereal Swirl", "Cereal Swirl Run", "Cereal Swirl Dash", "Cereal Swirl Trail",
        "Cereal Swirl Crossing", "Cereal Swirl Climb", "Cereal Swirl Loop", "Cereal Swirl Finale",
        "Toast Tundra", "Toast Tundra Run", "Toast Tundra Dash", "Toast Tundra Trail",
        "Toast Tundra Crossing", "Toast Tundra Climb", "Toast Tundra Loop", "Toast Tundra Finale",
        "Jam Jar Gully", "Jam Jar Gully Run", "Jam Jar Gully Dash", "Jam Jar Gully Trail",
        "Jam Jar Gully Crossing", "Jam Jar Gully Climb", "Jam Jar Gully Loop", "Jam Jar Gully Finale",
        "Peanut Butter Flats", "Peanut Butter Flats Run", "Peanut Butter Flats Dash", "Peanut Butter Flats Trail",
        "Peanut Butter Flats Crossing", "Peanut Butter Flats Climb", "Peanut Butter Flats Loop", "Peanut Butter Flats Finale",
        "Jelly Jiggle Fields", "Jelly Jiggle Fields Run", "Jelly Jiggle Fields Dash", "Jelly Jiggle Fields Trail",
        "Jelly Jiggle Fields Crossing", "Jelly Jiggle Fields Climb", "Jelly Jiggle Fields Loop", "Jelly Jiggle Fields Finale",
        "Pudding Ponds", "Pudding Ponds Run", "Pudding Ponds Dash", "Pudding Ponds Trail",
        "Pudding Ponds Crossing", "Pudding Ponds Climb", "Pudding Ponds Loop", "Pudding Ponds Finale",
        "Cheesecake Cliffs", "Cheesecake Cliffs Run", "Cheesecake Cliffs Dash", "Cheesecake Cliffs Trail",
        "Cheesecake Cliffs Crossing", "Cheesecake Cliffs Climb", "Cheesecake Cliffs Loop", "Cheesecake Cliffs Finale",
        "Tiramisu Terrace", "Tiramisu Terrace Run", "Tiramisu Terrace Dash", "Tiramisu Terrace Trail",
        "Tiramisu Terrace Crossing", "Tiramisu Terrace Climb", "Tiramisu Terrace Loop", "Tiramisu Terrace Finale",
        "Cannoli Caves", "Cannoli Caves Run", "Cannoli Caves Dash", "Cannoli Caves Trail",
        "Cannoli Caves Crossing", "Cannoli Caves Climb", "Cannoli Caves Loop", "Cannoli Caves Finale",
        "Baklava Bluffs", "Baklava Bluffs Run", "Baklava Bluffs Dash", "Baklava Bluffs Trail",
        "Baklava Bluffs Crossing", "Baklava Bluffs Climb", "Baklava Bluffs Loop", "Baklava Bluffs Finale",
        "Marzipan Mesa", "Marzipan Mesa Run", "Marzipan Mesa Dash", "Marzipan Mesa Trail",
        "Marzipan Mesa Crossing", "Marzipan Mesa Climb", "Marzipan Mesa Loop", "Marzipan Mesa Finale",
        "Licorice Labyrinth", "Licorice Labyrinth Run", "Licorice Labyrinth Dash", "Licorice Labyrinth Trail",
        "Licorice Labyrinth Crossing", "Licorice Labyrinth Climb", "Licorice Labyrinth Loop", "Licorice Labyrinth Finale",
        "Jawbreaker Jaws", "Jawbreaker Jaws Run", "Jawbreaker Jaws Dash", "Jawbreaker Jaws Trail",
        "Jawbreaker Jaws Crossing", "Jawbreaker Jaws Climb", "Jawbreaker Jaws Loop", "Jawbreaker Jaws Finale",
        "Banana Split Bay", "Banana Split Bay Run", "Banana Split Bay Dash", "Banana Split Bay Trail",
        "Banana Split Bay Crossing", "Banana Split Bay Climb", "Banana Split Bay Loop", "Banana Split Bay Finale",
        "Cherry Chasm", "Cherry Chasm Run", "Cherry Chasm Dash", "Cherry Chasm Trail",
        "Cherry Chasm Crossing", "Cherry Chasm Climb", "Cherry Chasm Loop", "Cherry Chasm Finale",
        "Grape Gorge", "Grape Gorge Run", "Grape Gorge Dash", "Grape Gorge Trail",
        "Grape Gorge Crossing", "Grape Gorge Climb", "Grape Gorge Loop", "Grape Gorge Finale",
        "Watermelon Wash", "Watermelon Wash Run", "Watermelon Wash Dash", "Watermelon Wash Trail",
        "Watermelon Wash Crossing", "Watermelon Wash Climb", "Watermelon Wash Loop", "Watermelon Wash Finale",
        "Pineapple Pass", "Pineapple Pass Run", "Pineapple Pass Dash", "Pineapple Pass Trail",
        "Pineapple Pass Crossing", "Pineapple Pass Climb", "Pineapple Pass Loop", "Pineapple Pass Finale",
        "Coconut Cay", "Coconut Cay Run", "Coconut Cay Dash", "Coconut Cay Trail",
        "Coconut Cay Crossing", "Coconut Cay Climb", "Coconut Cay Loop", "Coconut Cay Finale",
        "Kiwi Cliffs", "Kiwi Cliffs Run", "Kiwi Cliffs Dash", "Kiwi Cliffs Trail",
        "Kiwi Cliffs Crossing", "Kiwi Cliffs Climb", "Kiwi Cliffs Loop", "Kiwi Cliffs Finale",
        "Peach Peak", "Peach Peak Run", "Peach Peak Dash", "Peach Peak Trail",
        "Peach Peak Crossing", "Peach Peak Climb", "Peach Peak Loop", "Peach Peak Finale",
        "Ramen Rapids", "Ramen Rapids Run", "Ramen Rapids Dash", "Ramen Rapids Trail",
        "Ramen Rapids Crossing", "Ramen Rapids Climb", "Ramen Rapids Loop", "Ramen Rapids Finale",
        "Prism Hollow", "Prism Hollow Run", "Prism Hollow Dash", "Prism Hollow Trail",
        "Prism Hollow Crossing", "Prism Hollow Climb", "Prism Hollow Loop", "Prism Hollow Finale",
        "Bubblegum Soda Volcano", "Bubblegum Soda Volcano Run", "Bubblegum Soda Volcano Dash", "Bubblegum Soda Volcano Trail",
        "Bubblegum Soda Volcano Crossing", "Bubblegum Soda Volcano Climb", "Bubblegum Soda Volcano Loop", "Bubblegum Soda Volcano Finale",
        "Waffle Cone Skyway", "Waffle Cone Skyway Run", "Waffle Cone Skyway Dash", "Waffle Cone Skyway Trail",
        "Waffle Cone Skyway Crossing", "Waffle Cone Skyway Climb", "Waffle Cone Skyway Loop", "Waffle Cone Skyway Finale"
    )

    private val LEVEL_TINTS = listOf(
        0xFFFFD4E9.toInt(), 0xFFFFC2D4.toInt(), 0xFFF6C88A.toInt(), 0xFFD8B4FE.toInt(),
        0xFFFFD166.toInt(), 0xFF9BE8FF.toInt(), 0xFFFFB3D9.toInt(), 0xFFB6F0A0.toInt()
    )

    private val LEVEL_THEMES = listOf(0, 1, 2, 3, 4, 6, 7, 8)
    /** The former generic "Candy Kingdom" block is now eight four-level themed routes. */
    const val KINGDOM_FIRST_INDEX = 68
    const val KINGDOM_LEVEL_COUNT = 32

    /** Returns the four-level gameplay family for the rebuilt Kingdom route set, or -1 elsewhere. */
    fun kingdomStyle(levelIndex: Int): Int =
        if (levelIndex in KINGDOM_FIRST_INDEX until (KINGDOM_FIRST_INDEX + KINGDOM_LEVEL_COUNT))
            (levelIndex - KINGDOM_FIRST_INDEX) / 4 else -1

    val LEVELS: List<GameLevel> = LEVEL_NAMES.mapIndexed { i, name ->
        // The eleven night picture levels (241-251) and the three city levels keep their own look,
        // so they are not rainbow levels.
        val rainbow = (i + 1) % RAINBOW_EVERY == 0 && i < CHICK_FIRST_INDEX
        GameLevel(
            id = "lv${i + 1}",
            index = i,
            name = if (rainbow) "Rainbow $name" else name,
            themeIndex = when {
                i >= PUFFLE_FIRST_INDEX -> PUFFLE_THEME_INDICES[i - PUFFLE_FIRST_INDEX]
                i >= SPACE_CANDY_FIRST_INDEX -> SPACE_CANDY_THEME_INDICES[i - SPACE_CANDY_FIRST_INDEX]
                i >= CRYSTAL_FIRST_INDEX -> CRYSTAL_THEME_INDICES[i - CRYSTAL_FIRST_INDEX]
                i in KINGDOM_FIRST_INDEX until (KINGDOM_FIRST_INDEX + KINGDOM_LEVEL_COUNT) ->
                    LEVEL_THEMES[((i - KINGDOM_FIRST_INDEX) / 4) % LEVEL_THEMES.size]
                i >= FOOD_FIRST_INDEX -> FOOD_THEME_INDICES[i - FOOD_FIRST_INDEX]
                i >= DESIGN_FIRST_INDEX -> DESIGN_THEME_INDICES[i - DESIGN_FIRST_INDEX]
                i >= EXPANSION_FIRST_INDEX -> EXPANSION_THEME_INDICES[i - EXPANSION_FIRST_INDEX]
                i >= WEATHER_LEVEL_FIRST_INDEX && i < EXPANSION_FIRST_INDEX -> intArrayOf(63, 66, 75, 64, 62, 80)[i - WEATHER_LEVEL_FIRST_INDEX]
                i >= EXPLORATION_FIRST_INDEX -> EXPLORATION_THEME_INDICES[i - EXPLORATION_FIRST_INDEX]
                i >= FESTIVAL_FIRST_INDEX -> FESTIVAL_THEME_INDICES[i - FESTIVAL_FIRST_INDEX]
                i >= CHRISTMAS_FIRST_INDEX -> CHRISTMAS_THEME_INDICES[i - CHRISTMAS_FIRST_INDEX]
                i >= HALLOWEEN_FIRST_INDEX -> HALLOWEEN_THEME_INDICES[i - HALLOWEEN_FIRST_INDEX]
                i >= BONUS_LEVEL_FIRST_INDEX -> BONUS_LEVEL_THEME_INDICES[(i - BONUS_LEVEL_FIRST_INDEX) % BONUS_LEVEL_THEME_INDICES.size]
                i >= NEW_SETS3_FIRST_INDEX -> NEW_SETS3_THEME_FIRST +
                    ((i - NEW_SETS3_FIRST_INDEX) / 10).coerceAtMost(NEW_SETS3_COUNT - 1)
                i >= NEW_SETS2_FIRST_INDEX -> NEW_SETS2_THEME_FIRST +
                    ((i - NEW_SETS2_FIRST_INDEX) / 10).coerceAtMost(NEW_SETS2_COUNT - 1)
                i >= NEW_SETS_FIRST_INDEX -> NEW_SETS_THEME_FIRST +
                    ((i - NEW_SETS_FIRST_INDEX) / 10).coerceAtMost(NEW_SETS_COUNT - 1)
                i >= CELESTIAL_TEMPLE_FIRST_INDEX -> CELESTIAL_TEMPLE_THEME_INDEX
                i >= STARLIGHT_DREAMLAND_FIRST_INDEX -> STARLIGHT_DREAMLAND_THEME_INDEX
                i >= RAINBOW_FALLS_FIRST_INDEX -> RAINBOW_FALLS_THEME_INDEX
                i >= MUSHROOM_GROVE_FIRST_INDEX -> MUSHROOM_GROVE_THEME_INDEX
                i >= CLOUD_KINGDOM_FIRST_INDEX -> CLOUD_KINGDOM_THEME_INDEX
                i >= FROST_GROTTO_FIRST_INDEX -> FROST_GROTTO_THEME_INDEX
                i >= PATISSERIE_CITY_FIRST_INDEX -> PATISSERIE_CITY_THEME_INDEX
                i >= DONUT_FACTORY_FIRST_INDEX -> DONUT_FACTORY_THEME_INDEX
                i >= COVE_BOARDWALK_FIRST_INDEX -> COVE_BOARDWALK_THEME_INDEX
                i >= COTTON_CARNIVAL_FIRST_INDEX -> COTTON_CARNIVAL_THEME_INDEX
                i >= PANCAKE_HILLS_FIRST_INDEX -> PANCAKE_HILLS_THEME_INDEX
                i >= CHURRO_CANYON_FIRST_INDEX -> CHURRO_CANYON_THEME_INDEX
                i >= GUMMY_JUNGLE_FIRST_INDEX -> GUMMY_JUNGLE_THEME_INDEX
                i >= NEON_ARCADE_FIRST_INDEX -> NEON_ARCADE_THEME_INDEX
                i >= GINGERBREAD_FIRST_INDEX -> GINGERBREAD_THEME_INDEX
                i >= CRYSTAL_CAVE_FIRST_INDEX -> CRYSTAL_CAVE_THEME_INDEX
                i >= MARSHMALLOW_FIRST_INDEX -> MARSHMALLOW_THEME_INDEX
                i >= BOBA_FIRST_INDEX -> BOBA_THEME_INDEX
                i >= ICE_CREAM_FIRST_INDEX -> ICE_CREAM_THEME_INDEX
                i >= CRITTER_KINGDOM_FIRST_INDEX -> CRITTER_KINGDOM_THEME_INDEX
                i >= SUGAR_METROPOLIS_FIRST_INDEX -> SUGAR_METROPOLIS_THEME_INDEX
                i >= SUGAR_BOULEVARD_FIRST_INDEX -> SUGAR_BOULEVARD_THEME_INDEX
                i >= CRYSTAL_NEST_FIRST_INDEX -> CRYSTAL_NEST_THEME_INDEX
                i >= GUMMY_PARADE_FIRST_INDEX -> GUMMY_PARADE_THEME_INDEX
                i >= GOLDEN_COOP_FIRST_INDEX -> GOLDEN_COOP_THEME_INDEX
                i >= BURGER_FIRST_INDEX -> BURGER_THEME_INDEX
                i >= RUNWAY_FIRST_INDEX -> RUNWAY_THEME_INDEX
                i >= SNACK_FIRST_INDEX -> SNACK_THEME_INDEX
                i >= CUPCAKE_HOUSE_FIRST_INDEX -> CUPCAKE_HOUSE_THEME_INDEX
                i >= GARDEN_FIRST_INDEX -> GARDEN_THEME_INDEX
                i >= RAINY_FIRST_INDEX -> RAINY_THEME_INDEX
                i >= GUMMY_EGG_FIRST_INDEX -> GUMMY_EGG_THEME_INDEX
                i >= CHICK_FIRST_INDEX -> CHICK_THEME_INDEX
                rainbow -> RAINBOW_THEME_INDEX
                i >= MIDNIGHT_FIRST_INDEX -> MIDNIGHT_THEME_INDEX
                i >= COTTON_FIRST_INDEX -> COTTON_THEME_INDEX
                i >= SWEETS_FIRST_INDEX -> SWEETS_THEME_INDEX
                i >= CAKE_FIRST_INDEX -> CAKE_THEME_INDEX
                i >= CAFE_FIRST_INDEX -> CAFE_THEME_INDEX
                i >= ALIEN_FIRST_INDEX -> ALIEN_THEME_INDEX
                i >= SUNRISE_FIRST_INDEX -> SUNRISE_THEME_INDEX
                i >= TWILIGHT_FIRST_INDEX -> TWILIGHT_THEME_INDEX
                i >= DREAM_FIRST_INDEX -> DREAM_THEME_INDEX
                i >= NEON_FIRST_INDEX -> NEON_THEME_INDEX
                i % 3 == 0 -> LEVEL_THEMES[(i / 3) % LEVEL_THEMES.size]
                else -> 5
            },
            goal = if (i == 0) 0 else 100 + i * 1200,
            tintColor = if (rainbow) 0xFFFFFFFF.toInt() else LEVEL_TINTS[i % LEVEL_TINTS.size],
            isRainbow = rainbow
        )
    } + ArmyverseCosmosCatalog.levels(THEMES.size, LEVEL_NAMES.size)

    /** Stable daily challenge: the selected bonus stage changes at midnight UTC. */
    fun dailyChallengeDay(utcEpochDay: Long = System.currentTimeMillis() / 86_400_000L): Long = utcEpochDay
    fun dailyChallengeLevel(utcEpochDay: Long = dailyChallengeDay()): GameLevel {
        val bonusOffset = Math.floorMod(utcEpochDay, BONUS_LEVEL_COUNT.toLong()).toInt()
        return LEVELS[BONUS_LEVEL_FIRST_INDEX + bonusOffset]
    }
    fun dailyChallengeSeed(utcEpochDay: Long = dailyChallengeDay()): Int =
        (utcEpochDay xor (utcEpochDay ushr 32)).toInt()

    /** A separate weather-run portal rotates through six weather worlds at midnight UTC. */
    fun dailyWeatherChallengeLevel(utcEpochDay: Long = dailyChallengeDay()): GameLevel {
        val seed = (utcEpochDay xor (utcEpochDay ushr 32)).toInt()
        return LEVELS[dailyWeatherLevelIndex(seed)]
    }

    val LEVEL_TREES = listOf(
        TreeKind.MACARON, TreeKind.CANE, TreeKind.GUM, TreeKind.CUPCAKE, TreeKind.LOLLIPOP
    )

    /**
     * 10 original crystal-gummy characters (translucent faceted gummy bodies
     * with glowing cores). Each has its own crown geometry, proportions,
     * facet count and colors in the renderer; none is a recolor of another.
     */
    val CRYSTAL_CHARACTERS = listOf(
        CrystalCharacterDef("crystal_amethyst", "Amethyst Gummi", 550, "Grape", 0x9B5DE5, 0xE0AAFF, 0xFFD166, CrystalCrownKind.MOHAWK, 2, hue = 0.76f, bodyWidth = 0.96f, bodyHeight = 1.06f, facetCount = 9),
        CrystalCharacterDef("crystal_ruby", "Ruby Razzle", 600, "Berry", 0xE63950, 0xFF8FA3, 0xFFE066, CrystalCrownKind.GEM_CROWN, 2, hue = 0.98f, bodyWidth = 1.04f, bodyHeight = 0.96f, facetCount = 8),
        CrystalCharacterDef("crystal_sapphire", "Sapphire Minty", 600, "Mint", 0x2E7DE0, 0x8FE3FF, 0xA7FFD4, CrystalCrownKind.FIN_CREST, 2, hue = 0.58f, bodyWidth = 0.92f, bodyHeight = 1.08f, facetCount = 7),
        CrystalCharacterDef("crystal_emerald", "Emerald Limey", 550, "Lime", 0x2FBF71, 0xB8FFC9, 0xFFF3A8, CrystalCrownKind.HORNS, 2, hue = 0.38f, bodyWidth = 1.02f, bodyHeight = 1.0f, facetCount = 8),
        CrystalCharacterDef("crystal_citrine", "Citrine Sunny", 500, "Lemon", 0xF2B705, 0xFFE98A, 0xFF8C42, CrystalCrownKind.STAR_ANTENNA, 1, hue = 0.13f, bodyWidth = 0.98f, bodyHeight = 1.02f, facetCount = 6),
        CrystalCharacterDef("crystal_rose", "Quartz Poppy", 650, "Strawberry", 0xF78FB3, 0xFFD6E8, 0xFF4D8D, CrystalCrownKind.BLOOM, 2, hue = 0.93f, bodyWidth = 1.06f, bodyHeight = 0.94f, facetCount = 10),
        CrystalCharacterDef("crystal_aqua", "Aqua Fizz", 500, "Soda", 0x2ED3C6, 0xB8FFF4, 0x5EE8FF, CrystalCrownKind.BUBBLES, 1, hue = 0.48f, bodyWidth = 1.0f, bodyHeight = 1.0f, facetCount = 7),
        CrystalCharacterDef("crystal_obsidian", "Onyx Cola", 750, "Cola", 0x3A2E4A, 0xB07CFF, 0xFFB36B, CrystalCrownKind.BACK_SPIKES, 3, hue = 0.75f, sat = 0.55f, light = 0.55f, bodyWidth = 1.08f, bodyHeight = 0.98f, facetCount = 9),
        CrystalCharacterDef("crystal_opal", "Opal Swirl", 800, "Rainbow", 0xF4E8FF, 0xFFC2E8, 0x7AF0FF, CrystalCrownKind.HALO, 3, hue = 0.85f, sat = 0.65f, light = 1.18f, bodyWidth = 0.94f, bodyHeight = 1.04f, facetCount = 12),
        CrystalCharacterDef("crystal_diamond", "Sugar Diamond", 900, "Sugar", 0xDFF4FF, 0xFFFFFF, 0x8FE3FF, CrystalCrownKind.DIAMOND_CROWN, 3, hue = 0.54f, sat = 0.45f, light = 1.22f, bodyWidth = 0.96f, bodyHeight = 1.1f, facetCount = 12)
    )

    fun crystalCharacterById(id: String): CrystalCharacterDef? =
        CRYSTAL_CHARACTERS.firstOrNull { it.id == id }

    fun isCrystalCharacter(id: String): Boolean = crystalCharacterById(id) != null

    /**
     * 12 original candy crystal collectible types, rarity-weighted for
     * in-run spawns. Each has its own 3D shape, colors and glow in the
     * renderer, and its own persistent count in the crystal collection.
     */
    val CANDY_CRYSTALS = listOf(
        CandyCrystalDef("crystal_grape_shard", "Grape Amethyst Shard", "Grape", CrystalRarity.COMMON, CrystalShape.SHARD, 0x9B5DE5, 0xE0AAFF, gemReward = 8, scoreReward = 40, spawnWeight = 100),
        CandyCrystalDef("crystal_lemon_point", "Lemon Citrine Point", "Lemon", CrystalRarity.COMMON, CrystalShape.POINT, 0xF2B705, 0xFFE98A, gemReward = 8, scoreReward = 40, spawnWeight = 100),
        CandyCrystalDef("crystal_lime_spike", "Lime Emerald Spike", "Lime", CrystalRarity.COMMON, CrystalShape.SPIKE, 0x2FBF71, 0xB8FFC9, gemReward = 9, scoreReward = 45, spawnWeight = 90),
        CandyCrystalDef("crystal_mint_prism", "Mint Sapphire Prism", "Mint", CrystalRarity.COMMON, CrystalShape.PRISM, 0x2E7DE0, 0x8FE3FF, gemReward = 9, scoreReward = 45, spawnWeight = 90),
        CandyCrystalDef("crystal_berry_cluster", "Berry Ruby Cluster", "Berry", CrystalRarity.RARE, CrystalShape.CLUSTER, 0xE63950, 0xFF8FA3, gemReward = 16, scoreReward = 80, spawnWeight = 45),
        CandyCrystalDef("crystal_strawberry_heart", "Strawberry Quartz Heart", "Strawberry", CrystalRarity.RARE, CrystalShape.HEART, 0xF78FB3, 0xFFD6E8, gemReward = 16, scoreReward = 80, spawnWeight = 45),
        CandyCrystalDef("crystal_soda_geode", "Soda Aqua Geode", "Soda", CrystalRarity.RARE, CrystalShape.GEODE, 0x2ED3C6, 0xB8FFF4, gemReward = 18, scoreReward = 90, spawnWeight = 40),
        CandyCrystalDef("crystal_cola_chunk", "Cola Obsidian Chunk", "Cola", CrystalRarity.RARE, CrystalShape.CHUNK, 0x4A3558, 0xFFB36B, gemReward = 20, scoreReward = 100, spawnWeight = 35),
        CandyCrystalDef("crystal_rainbow_orb", "Rainbow Opal Orb", "Rainbow", CrystalRarity.EPIC, CrystalShape.ORB, 0xF4E8FF, 0xFF8FE3, gemReward = 32, scoreReward = 160, spawnWeight = 16),
        CandyCrystalDef("crystal_sugar_star", "Sugar Diamond Star", "Sugar", CrystalRarity.EPIC, CrystalShape.STAR, 0xDFF4FF, 0x8FE3FF, gemReward = 36, scoreReward = 180, spawnWeight = 14),
        CandyCrystalDef("crystal_vanilla_crescent", "Vanilla Moonstone Crescent", "Vanilla", CrystalRarity.EPIC, CrystalShape.CRESCENT, 0xFFF3D6, 0xFFD166, gemReward = 34, scoreReward = 170, spawnWeight = 12),
        CandyCrystalDef("crystal_prism_teardrop", "Prism Sugarheart Drop", "Rainbow Sugar", CrystalRarity.LEGENDARY, CrystalShape.TEARDROP, 0xFF8FE3, 0x7AF0FF, gemReward = 75, scoreReward = 300, spawnWeight = 5)
    )

    fun candyCrystalById(id: String): CandyCrystalDef? =
        CANDY_CRYSTALS.firstOrNull { it.id == id }

    val CANDY_CRYSTAL_TOTAL_WEIGHT: Int = CANDY_CRYSTALS.sumOf { it.spawnWeight }

    /**
     * Deterministic rarity-weighted pick: [roll] is taken modulo the total
     * spawn weight, so every roll in `0 until CANDY_CRYSTAL_TOTAL_WEIGHT`
     * maps to exactly one crystal type in proportion to its weight.
     */
    fun pickCandyCrystal(roll: Int): CandyCrystalDef {
        var r = Math.floorMod(roll, CANDY_CRYSTAL_TOTAL_WEIGHT)
        for (crystal in CANDY_CRYSTALS) {
            if (r < crystal.spawnWeight) return crystal
            r -= crystal.spawnWeight
        }
        return CANDY_CRYSTALS.last()
    }

    val BASE_SKINS = listOf(
        SkinDef("puff", "Puff", 0, 0xB07CF0, 0x7A5AA8),
        SkinDef("plush", "Plush Puff", 0, 0x9A6CE0, 0x6A4A98),
        SkinDef("galaxy", "Galaxy", 300, 0x3B2A6B),
        SkinDef("lava", "Lava", 320, 0x3A1A12, 0xFF4A00),
        SkinDef("gold", "Gold", 400, 0xD8A93A),
        SkinDef("mist", "Mist", 260, 0xCDEEF2),
        SkinDef("cotton", "Cotton", 180, 0xFFC2E0),
        SkinDef("ocean", "Ocean", 220, 0x1F8FA8),
        SkinDef("slime", "Slime", 240, 0x8CF03A),
        SkinDef("steam", "Steam", 200, 0x8A5A3A),
        SkinDef("sunset", "Sunset", 280, 0xFF7A4A),
        SkinDef("mush", "Mushroom", 220, 0xD83A3A),
        SkinDef("neon", "Neon", 340, 0x1A1A2E, 0x00E5FF),
        SkinDef("crystal", "Crystal", 360, 0x8A5AD8),
        SkinDef("ghost", "Ghost Glow", 420, 0xB8F2E6, 0x6C9BBD),
        SkinDef("slime_ghoul", "Slime Ghoul", 460, 0x63D66B, 0x2F8D52),
        SkinDef("phantom", "Phantom Carnival", 480, 0x9A68D8, 0xFF6FA8),
        SkinDef("crystal_wraith", "Crystal Wraith", 520, 0x5AD8E8, 0x8C6FE8)
    ) + CRYSTAL_CHARACTERS.map { SkinDef(it.id, it.name, it.price, it.bodyColor, it.coreColor) } +
        RushFeatures.VARIANT_SKINS

    val SKIN_HUES = mapOf(
        "puff" to 0.76f, "plush" to 0.75f, "galaxy" to 0.69f, "lava" to 0.02f, "gold" to 0.13f,
        "mist" to 0.50f, "cotton" to 0.91f, "ocean" to 0.52f, "slime" to 0.34f, "steam" to 0.08f,
        "sunset" to 0.07f, "mush" to 0.00f, "neon" to 0.50f, "crystal" to 0.52f,
        "ghost" to 0.46f, "slime_ghoul" to 0.34f, "phantom" to 0.82f, "crystal_wraith" to 0.52f
    ) + CRYSTAL_CHARACTERS.associate { it.id to it.hue } + RushFeatures.VARIANT_HUES
    val SKIN_SAT = mapOf(
        "puff" to 1.00f, "plush" to 1.10f, "galaxy" to 1.40f, "lava" to 1.45f, "gold" to 1.45f,
        "mist" to 1.15f, "cotton" to 1.35f, "ocean" to 1.25f, "slime" to 1.25f, "steam" to 0.85f,
        "sunset" to 1.40f, "mush" to 1.45f, "neon" to 0.45f, "crystal" to 1.35f,
        "ghost" to 0.52f, "slime_ghoul" to 1.35f, "phantom" to 1.20f, "crystal_wraith" to 1.40f
    ) + CRYSTAL_CHARACTERS.associate { it.id to it.sat } + RushFeatures.VARIANT_SAT
    val SKIN_LIGHT = mapOf(
        "puff" to 1.00f, "plush" to 0.98f, "galaxy" to 0.72f, "lava" to 0.92f, "gold" to 1.05f,
        "mist" to 1.06f, "cotton" to 1.02f, "ocean" to 1.04f, "slime" to 0.96f, "steam" to 1.00f,
        "sunset" to 1.00f, "mush" to 1.02f, "neon" to 0.34f, "crystal" to 1.12f,
        "ghost" to 1.18f, "slime_ghoul" to 0.92f, "phantom" to 0.82f, "crystal_wraith" to 1.15f
    ) + CRYSTAL_CHARACTERS.associate { it.id to it.light } + RushFeatures.VARIANT_LIGHT

    const val MAKER_SKIN_PRICE = 500
    val MAKER_SKINS = listOf(
        MakerSkinDef("original", "Original Purple", 0.76f, 1.00f, 1.00f, original = true),
        MakerSkinDef("fire", "Fire Red", 0.02f, 1.45f, 0.92f),
        MakerSkinDef("sunset", "Coral Sunset", 0.07f, 1.40f, 1.00f),
        MakerSkinDef("electric", "Electric Gold", 0.13f, 1.45f, 1.05f),
        MakerSkinDef("nature", "Clover Green", 0.34f, 1.25f, 0.96f),
        MakerSkinDef("mint", "Mint Pastel", 0.46f, 1.15f, 1.06f),
        MakerSkinDef("ice", "Frost Blue", 0.56f, 1.25f, 1.04f),
        MakerSkinDef("crystal", "Crystal Cyan", 0.52f, 1.35f, 1.12f),
        MakerSkinDef("berry", "Berry Pink", 0.91f, 1.35f, 1.02f),
        MakerSkinDef("cosmic", "Cosmic Indigo", 0.69f, 1.40f, 0.72f),
        MakerSkinDef("shadow", "Shadow Dark", 0.75f, 0.45f, 0.34f),
        MakerSkinDef("rainbow", "Rainbow Prism", 0.00f, 1.45f, 1.02f, rainbow = true)
    )

    val LAB_PATTERN_CATEGORIES = listOf(
        "All",
        "Calibration",
        "Fur & Craft",
        "Animal",
        "Candy & Food",
        "Sci-Fi & Fantasy",
        "Swirls & Retro"
    )

    val LAB_PATTERNS = listOf(
        // 1-4: Calibration & UV Test Maps
        PatternDef("uv_checker", "UV Alignment Checker", "Calibration", "Quadrant color-coded UV checker with grid coordinates & center crosshairs."),
        PatternDef("uv_arrows", "UV Arrows & Circles", "Calibration", "Directional arrows & circles for spotting UV stretching on spheres & curls."),
        PatternDef("uv_wire", "Subdivision Wire Grid", "Calibration", "Clean cyan-on-navy quad & triangle topology test wireframe."),
        PatternDef("uv_gradient", "UV Rainbow Coordinate", "Calibration", "Smooth U (Red-Cyan) & V (Green-Magenta) color ramp for UV gradient checks."),
        // 5-10: Fur, Plush & Craft
        PatternDef("lilac_fur", "Sprite Lilac Plush", "Fur & Craft", "Soft pastel lilac plush fur matching your reference render."),
        PatternDef("rainbow_fur", "Rainbow Prism Fur", "Fur & Craft", "5-stop rainbow gradient fur with soft white directional fibers."),
        PatternDef("crochet", "Crochet Pastel Knit", "Fur & Craft", "Hand-knitted V-stitch yarn rows in pastel rainbow stripes with yarn bump."),
        PatternDef("tartan", "Pastel Tartan Plaid", "Fur & Craft", "Woven crisscross pastel flannel plaid with raised weave stripes."),
        PatternDef("quilted", "Quilted Plush Diamond", "Fur & Craft", "Puffy stitched diamond quilt cushions with recessed seam lines."),
        PatternDef("denim", "Denim Twill & Stitch", "Fur & Craft", "Diagonal blue denim weave with golden contrast double-stitch seams."),
        // 11-15: Animal Prints
        PatternDef("cow", "Cow / Dairy Spots", "Animal", "Creamy white fur with organic dark charcoal dairy spots."),
        PatternDef("tiger", "Tiger Wildcat Stripes", "Animal", "Vibrant amber-orange coat with bold wavy black tiger stripes."),
        PatternDef("leopard", "Leopard Rosettes", "Animal", "Golden caramel plush with dark espresso leopard rosette rings."),
        PatternDef("zebra", "Zebra Monochrome", "Animal", "High-contrast white & charcoal flowing zebra stripes."),
        PatternDef("dalmatian", "Dalmatian Polka Pups", "Animal", "Playful snowy white coat covered in varied dark spots."),
        // 16-21: Candy, Food & Fruit
        PatternDef("candy_cane", "Candy Cane Stripes", "Candy & Food", "Diagonal peppermint pink, white, sky-blue, and lemon candy stripes."),
        PatternDef("polka", "Polka Confetti Party", "Candy & Food", "Creamy frosting base dotted with colorful candy buttons."),
        PatternDef("strawberry", "Strawberry Seed Skin", "Candy & Food", "Juicy ruby-berry skin with dimpled golden strawberry seeds."),
        PatternDef("watermelon", "Watermelon Rind", "Candy & Food", "Fresh lime-green melon rind with wavy dark emerald stripes."),
        PatternDef("donut_sprinkles", "Glazed Donut Sprinkles", "Candy & Food", "Sweet strawberry icing topped with 3D rainbow jimmies sprinkles."),
        PatternDef("honeycomb", "Golden Honeycomb", "Candy & Food", "Hexagonal amber honey cells with deep 3D cell walls."),
        // 22-27: Elements, Sci-Fi & Fantasy
        PatternDef("scales", "Mermaid / Dragon Scales", "Sci-Fi & Fantasy", "Overlapping iridescent teal-lavender scales with raised 3D rim relief."),
        PatternDef("circuit", "Neon Cyber Circuit", "Sci-Fi & Fantasy", "Dark tech chassis with glowing cyan/violet circuit traces & nodes."),
        PatternDef("magma", "Volcanic Magma Cracks", "Sci-Fi & Fantasy", "Charred obsidian rock split by glowing molten lava fissures."),
        PatternDef("frost", "Frost & Snowflakes", "Sci-Fi & Fantasy", "Icy glacier blue with etched crystal snowflake stars."),
        PatternDef("galaxy", "Galaxy Nebula", "Sci-Fi & Fantasy", "Deep cosmos night sky with purple/pink/cyan nebula clouds & stars."),
        PatternDef("holo", "Holographic Crystal", "Sci-Fi & Fantasy", "Faceted low-poly rainbow crystal shards with bright bevel ridges."),
        // 28-32: Swirls & Retro
        PatternDef("tie_dye", "Psychedelic Tie-Dye", "Swirls & Retro", "Groovy spinning multi-color spiral tie-dye bursts."),
        PatternDef("marbled", "Marbled Pastel Pour", "Swirls & Retro", "Flowing iridescent marbled pastel waves matching the Pastel Sky track."),
        PatternDef("pixel_8bit", "8-Bit Pixel Mosaic", "Swirls & Retro", "Blocky 16x16 retro pixel tiles in bright arcade pastel hues."),
        PatternDef("camo", "Pastel Camo Blobs", "Swirls & Retro", "Soft mint, lavender, baby blue, and pink camouflage blobs."),
        PatternDef("kawaii", "Kawaii Stars & Hearts", "Swirls & Retro", "Lilac backdrop patterned with cute stars, hearts, moons & berries.")
    )

    val TRAILS = listOf(
        TrailDef("none", "No trail", 0, TrailKind.NONE, emptyList()),
        TrailDef("sprinkle", "Sprinkles", 150, TrailKind.DOT, listOf(0xFFD93D, 0xFF5C8A, 0x5FD7FF, 0xB07CFF), 0.55f, 0.60f, 0.022f),
        TrailDef("gum", "Bubblegum", 260, TrailKind.BUBBLE, listOf(0xFF7AC2, 0xFFB3E0), 0.90f, 0.85f, 0.040f),
        TrailDef("star", "Star Dust", 320, TrailKind.STAR, listOf(0xFFF3A8, 0x9BE8FF), 0.85f, 0.70f, 0.030f),
        TrailDef("heart", "Hearts", 280, TrailKind.HEART, listOf(0xFF5C8A, 0xFF8FB3, 0xFFC1D6), 0.80f, 0.75f, 0.028f),
        TrailDef("firework", "Fireworks", 360, TrailKind.FIREWORK, listOf(0xFFD93D, 0xFF5C8A, 0x5FD7FF, 0xB07CFF, 0x5CE07A), 1.00f, 0.60f, 0.020f),
        TrailDef("drizzle", "Chocolate Drizzle", 240, TrailKind.DRIZZLE, listOf(0x5A3318, 0x3A1F0F, 0x7A4A26), 0.90f, 0.90f, 0.025f),
        TrailDef("rainbow", "Rainbow", 420, TrailKind.DOT, listOf(0xFF4D6D, 0xFFA53D, 0xFFE94D, 0x5CE07A, 0x4DC3FF, 0xB07CFF), 0.50f, 0.80f, 0.016f),
        TrailDef("ghost_mist", "Ghost Mist", 380, TrailKind.BUBBLE, listOf(0xB8F2E6, 0xD8F8FF, 0x9CCBEA), 0.75f, 0.95f, 0.032f),
        TrailDef("slime_drip", "Slime Drip", 400, TrailKind.DRIZZLE, listOf(0x63D66B, 0xA7FF70, 0x2F8D52), 0.9f, 0.85f, 0.03f),
        TrailDef("phantom_sparks", "Phantom Sparks", 460, TrailKind.FIREWORK, listOf(0x9A68D8, 0xFF6FA8, 0xFFD166, 0xD8C4FF), 0.9f, 0.7f, 0.022f),
        TrailDef("crystal_shards", "Crystal Shards", 500, TrailKind.STAR, listOf(0x5AD8E8, 0x8C6FE8, 0xE8F8FF), 0.9f, 0.8f, 0.024f)
    ) + RushFeatures.RUSH_TRAILS

    /** Native pet companions: 47 distinct 3D models that follow the runner, each with one ability. */
    private val BASE_PETS = listOf(
        PetDef("pet_puffle", "Puffle Pal", 0, "models/puffle.glb", 0x4FB3E8, 0xFFD166, PetAbility.COIN_BONUS, "+1 coin value"),
        PetDef("pet_bunny", "Mallow Bunny", 300, "models/bunny.glb", 0xFFE0C0, 0xFF9AD5, PetAbility.BOUNCE, "Higher bounce", followSide = -1f, bobSpeed = 8f),
        PetDef("pet_penguin", "Penguin Pal", 350, "models/penguin.glb", 0x6C4A96, 0xFFB03A, PetAbility.SHIELD_CHANCE, "Bubble shield chance", bobSpeed = 5f),
        PetDef("pet_crystal", "Crystal Creature", 500, "models/crystal_creature.glb", 0x7FD8FF, 0xB89AFF, PetAbility.SPARK_BONUS, "+2 spark value", followSide = -1f, bobSpeed = 4f),
        PetDef("pet_galaxy_ram", "Galaxy Ram", 600, "models/galaxy_ram.glb", 0x7A4BFF, 0xFFD166, PetAbility.SCORE_BONUS, "+10% score", bobSpeed = 5.5f, scale = 0.62f),
        PetDef("pet_donut", "Donut Buddy", 250, "models/donut_sphere.glb", 0xFF7AB8, 0xFFF3C4, PetAbility.MAGNET, "Candy magnet pull", followSide = -1f, bobSpeed = 7f),
        PetDef("pet_fluffy", "Fluffy Friend", 400, "models/fluffy_creature.glb", 0xFFD36B, 0xFF9AD5, PetAbility.COIN_BONUS, "+1 coin value", bobSpeed = 6.5f),
        PetDef("pet_pink_fluffy", "Pink Fluffy", 450, "models/pink_fluffy.glb", 0xFF8FC8, 0xFFFFFF, PetAbility.MAGNET, "Candy magnet pull", followSide = -1f, bobSpeed = 7.5f)
   ,
        PetDef("pet_christmas", "Christmas Puffle", 500, "models/puffle.glb", 0x2EA85C, 0xE83A3A, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = 1f, bobSpeed = 5.5f, bookId = "pb_type_christmaspuff", bookFamily = "Holiday Puffies", bookTier = "Rare"),
        PetDef("pet_halloween", "Halloween Puffle", 500, "models/puffle2.glb", 0xFF8C1A, 0x3D3066, PetAbility.SCORE_BONUS, "+10% score", followSide = -1f, bobSpeed = 5.75f),
        PetDef("pet_easter", "Spring Bunny Puffle", 450, "models/bunny.glb", 0xFFD6F0, 0x8FE8A8, PetAbility.BOUNCE, "Higher bounce", followSide = 1f, bobSpeed = 6.0f),
        PetDef("pet_valentine", "Valentine Puffle", 450, "models/pink_fluffy.glb", 0xFF4D8D, 0xFFFFFF, PetAbility.COIN_BONUS, "+1 coin value", followSide = -1f, bobSpeed = 6.25f, bookId = "pb_type_valentinepuff", bookFamily = "Holiday Puffies", bookTier = "Rare"),
        PetDef("pet_stpatricks", "Lucky Clover Puffle", 450, "models/fluffy_creature.glb", 0x2EC46B, 0xFFD166, PetAbility.SPARK_BONUS, "+2 spark value", followSide = 1f, bobSpeed = 6.5f),
        PetDef("pet_fireworks", "Fireworks Puffle", 550, "models/blue_puffle.glb", 0x3A6BE8, 0xFF4D6B, PetAbility.SCORE_BONUS, "+10% score", followSide = -1f, bobSpeed = 6.75f),
        PetDef("pet_birthday", "Birthday Puffle", 400, "models/donut_sphere.glb", 0xFF9AD5, 0xFFD166, PetAbility.COIN_BONUS, "+1 coin value", followSide = 1f, bobSpeed = 7.0f),
        PetDef("pet_galaxy", "Galaxy Puffle", 650, "models/galaxy_ram.glb", 0x4A2A8A, 0x7AF0FF, PetAbility.MAGNET, "Candy magnet pull", followSide = -1f, bobSpeed = 7.25f),
        PetDef("pet_rainbow", "Rainbow Puffle", 650, "models/fluffy_creature2.glb", 0xFF6FC4, 0xFFD166, PetAbility.COIN_BONUS, "+1 coin value", followSide = 1f, bobSpeed = 7.5f, bookId = "pb_type_rainbowpuff", bookFamily = "Special Puffies", bookTier = "Epic"),
        PetDef("pet_golden", "Golden Puffle", 800, "models/fluffy_creature3.glb", 0xF5B81A, 0xFFF3C4, PetAbility.SPARK_BONUS, "+2 spark value", followSide = -1f, bobSpeed = 7.75f),
        PetDef("pet_ice", "Ice Crystal Puffle", 550, "models/crystal_creature2.glb", 0xBFEFFF, 0xFFFFFF, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = 1f, bobSpeed = 8.0f),
        PetDef("pet_lava", "Lava Puffle", 550, "models/crystal_creature.glb", 0xE84A1A, 0xFFD166, PetAbility.BOUNCE, "Higher bounce", followSide = -1f, bobSpeed = 8.25f),
        // 27 original procedural 3D pets, each with its own body design.
        PetDef("pet_dragon", "Ember Dragon", 900, "", 0x2FBF8F, 0xFF8C42, PetAbility.SCORE_BONUS, "+10% score", followSide = 1f, bobSpeed = 5.25f, scale = 0.62f, body = PetBodyKind.DRAGON),
        PetDef("pet_unicorn", "Prism Unicorn", 850, "", 0xFFD6F0, 0xB07CFF, PetAbility.MAGNET, "Candy magnet pull", followSide = -1f, bobSpeed = 6.4f, scale = 0.58f, body = PetBodyKind.UNICORN),
        PetDef("pet_phoenix", "Solar Phoenix", 950, "", 0xFF7A2F, 0xFFD166, PetAbility.SPARK_BONUS, "+2 spark value", followSide = 1f, bobSpeed = 5.6f, scale = 0.6f, body = PetBodyKind.PHOENIX),
        PetDef("pet_kitsune", "Moon Kitsune", 880, "", 0xFF9A5C, 0xFFF3E0, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = -1f, bobSpeed = 6.1f, scale = 0.58f, body = PetBodyKind.KITSUNE),
        PetDef("pet_axolotl", "Bubble Axolotl", 420, "", 0xFFB3D9, 0xFF6FA8, PetAbility.BOUNCE, "Higher bounce", followSide = 1f, bobSpeed = 7.4f, scale = 0.54f, body = PetBodyKind.AXOLOTL),
        PetDef("pet_capybara", "Cocoa Capybara", 380, "", 0xB07A4A, 0x8A5A33, PetAbility.COIN_BONUS, "+1 coin value", followSide = -1f, bobSpeed = 4.6f, scale = 0.64f, body = PetBodyKind.CAPYBARA),
        PetDef("pet_red_panda", "Rusty Red Panda", 520, "", 0xC85A32, 0xFFF0E0, PetAbility.MAGNET, "Candy magnet pull", followSide = 1f, bobSpeed = 6.8f, scale = 0.57f, body = PetBodyKind.RED_PANDA),
        PetDef("pet_owl", "Twilight Owl", 480, "", 0x6B4A8A, 0xFFD166, PetAbility.SPARK_BONUS, "+2 spark value", followSide = -1f, bobSpeed = 5.0f, scale = 0.56f, body = PetBodyKind.OWL),
        PetDef("pet_jellyfish", "Glow Jelly", 460, "", 0x7AF0FF, 0xFF9AD5, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = 1f, bobSpeed = 4.4f, scale = 0.58f, body = PetBodyKind.JELLYFISH),
        PetDef("pet_robot", "Bolt Bot", 700, "", 0x9AB8CC, 0xFFD166, PetAbility.SCORE_BONUS, "+10% score", followSide = -1f, bobSpeed = 5.8f, scale = 0.56f, body = PetBodyKind.ROBOT),
        PetDef("pet_alien", "Nebula Visitor", 750, "", 0x7AE08A, 0xB07CFF, PetAbility.MAGNET, "Candy magnet pull", followSide = 1f, bobSpeed = 5.4f, scale = 0.57f, body = PetBodyKind.ALIEN),
        PetDef("pet_dino", "Mint Dino", 560, "", 0x5CC46B, 0xFFF3C4, PetAbility.BOUNCE, "Higher bounce", followSide = -1f, bobSpeed = 6.2f, scale = 0.62f, body = PetBodyKind.DINO),
        PetDef("pet_seahorse", "Coral Seahorse", 500, "", 0xFF9A7A, 0xFFD166, PetAbility.COIN_BONUS, "+1 coin value", followSide = 1f, bobSpeed = 6.6f, scale = 0.55f, body = PetBodyKind.SEAHORSE),
        PetDef("pet_golem", "Crystal Golem", 820, "", 0x8A9AB8, 0x7FD8FF, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = -1f, bobSpeed = 4.2f, scale = 0.66f, body = PetBodyKind.GOLEM),
        PetDef("pet_mushroom", "Toadstool Sprite", 440, "", 0xFFF0E0, 0xE83A5C, PetAbility.SPARK_BONUS, "+2 spark value", followSide = 1f, bobSpeed = 7.0f, scale = 0.55f, body = PetBodyKind.MUSHROOM),
        PetDef("pet_bee", "Honey Bee", 360, "", 0xFFD93D, 0x3A2E1F, PetAbility.MAGNET, "Candy magnet pull", followSide = -1f, bobSpeed = 9.0f, scale = 0.5f, body = PetBodyKind.BEE),
        PetDef("pet_butterfly", "Petal Butterfly", 430, "", 0xB07CFF, 0xFF9AD5, PetAbility.COIN_BONUS, "+1 coin value", followSide = 1f, bobSpeed = 7.8f, scale = 0.52f, body = PetBodyKind.BUTTERFLY),
        PetDef("pet_turtle", "Lagoon Turtle", 400, "", 0x3FA86B, 0xFFD166, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = -1f, bobSpeed = 4.8f, scale = 0.6f, body = PetBodyKind.TURTLE),
        PetDef("pet_frog", "Pond Frog", 340, "", 0x63D66B, 0xFFF3C4, PetAbility.BOUNCE, "Higher bounce", followSide = 1f, bobSpeed = 8.4f, scale = 0.54f, body = PetBodyKind.FROG),
        PetDef("pet_cat", "Candy Cat", 390, "", 0xFFB36B, 0xFF7AB8, PetAbility.COIN_BONUS, "+1 coin value", followSide = -1f, bobSpeed = 7.2f, scale = 0.55f, body = PetBodyKind.CAT),
        PetDef("pet_dog", "Biscuit Pup", 390, "", 0xD9A05C, 0x8A5A33, PetAbility.MAGNET, "Candy magnet pull", followSide = 1f, bobSpeed = 7.6f, scale = 0.56f, body = PetBodyKind.DOG),
        PetDef("pet_bear", "Honey Bear", 540, "", 0xA06A42, 0xFFD9A8, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = -1f, bobSpeed = 5.2f, scale = 0.63f, body = PetBodyKind.BEAR),
        PetDef("pet_cupcake", "Cupcake Cutie", 450, "", 0xFF9AD5, 0xFFF3C4, PetAbility.SPARK_BONUS, "+2 spark value", followSide = 1f, bobSpeed = 6.9f, scale = 0.56f, body = PetBodyKind.CUPCAKE),
        PetDef("pet_gumball", "Gumball Globe", 470, "", 0x7FD8FF, 0xFF4D6D, PetAbility.SCORE_BONUS, "+10% score", followSide = -1f, bobSpeed = 6.3f, scale = 0.57f, body = PetBodyKind.GUMBALL),
        PetDef("pet_jellybean", "Jellybean Jumper", 330, "", 0xFF5C8A, 0xFFD166, PetAbility.BOUNCE, "Higher bounce", followSide = 1f, bobSpeed = 8.8f, scale = 0.53f, body = PetBodyKind.JELLYBEAN),
        PetDef("pet_lollipop", "Swirl Lollipop", 410, "", 0xFF4D6D, 0xFFFFFF, PetAbility.MAGNET, "Candy magnet pull", followSide = -1f, bobSpeed = 6.7f, scale = 0.56f, body = PetBodyKind.LOLLIPOP),
        PetDef("pet_marshmallow", "Toasty Marshmallow", 320, "", 0xFFF6EA, 0xFFB36B, PetAbility.COIN_BONUS, "+1 coin value", followSide = 1f, bobSpeed = 6.0f, scale = 0.55f, body = PetBodyKind.MARSHMALLOW)
    )

    /**
     * Every pet companion: 47 native + 377 SpriteHollow Puffle Book pets
     * (380 book creatures; Christmas/Valentine/Rainbow already existed
     * above) + 12 alien puffles + 161 Companion Puffles (20 types × 8
     * finishes + Mastered Dripple, see [CompanionPuffles]) = 597 total.
     */
    val PETS: List<PetDef> = BASE_PETS + SpriteHollowPets.PETS + RushFeatures.ALIEN_PUFFLE_PETS + CompanionPuffles.PETS

    /** Millionfold Armyverse Puffles are generated by stable ID, not expanded into a million in-memory PetDef rows. */
    fun cosmosPet(id: Int): PetDef {
        val bloodline = ArmyverseCosmosCatalog.bloodline(id)
        val colors = when (bloodline.element) {
            "star", "prism" -> 0xFFFFD166.toInt() to 0xFFB39DFF.toInt()
            "moon", "void" -> 0xFFB39DFF.toInt() to 0xFF2B2140.toInt()
            "crystal", "frost" -> 0xFF8FE4F0.toInt() to 0xFFE6F7FF.toInt()
            "ember" -> 0xFFFF8A5C.toInt() to 0xFFFFD166.toInt()
            "tide" -> 0xFF5AA9E6.toInt() to 0xFFA8E6FF.toInt()
            "grove" -> 0xFF8FD98F.toInt() to 0xFFFFB3D9.toInt()
            else -> 0xFFFF9EC4.toInt() to 0xFFC6A8FF.toInt()
        }
        val ability = when (Math.floorMod(id, 6)) {
            0 -> PetAbility.COIN_BONUS
            1 -> PetAbility.MAGNET
            2 -> PetAbility.BOUNCE
            3 -> PetAbility.SHIELD_CHANCE
            4 -> PetAbility.SCORE_BONUS
            else -> PetAbility.SPARK_BONUS
        }
        return PetDef(
            id = bloodline.id.let { "cosmos.$it" },
            name = bloodline.name,
            price = 0,
            modelAsset = "models/${bloodline.modelArchetype}.glb",
            color = colors.first,
            accent = colors.second,
            ability = ability,
            abilityLabel = bloodline.element + " bloodline gift",
            scale = 0.58f,
            bookId = "cosmos.${bloodline.id}",
            bookFamily = "Cosmos Family ${bloodline.familyId}",
            bookTier = bloodline.rarity.replaceFirstChar { it.uppercase() }
        )
    }

    fun petById(id: String): PetDef {
        if (id.startsWith("cosmos.")) return cosmosPet(id.substringAfter('.').toIntOrNull() ?: 1)
        return PETS.firstOrNull { it.id == id } ?: PETS.first()
    }

    val WORLD_SKY = listOf(
        WorldItemDef("pastel", "Pastel Sky", 0, 0xFFFFFF),
        WorldItemDef("sunset", "Sunset Sky", 200, 0xFFB27A),
        WorldItemDef("cosmos", "Cosmos Sky", 320, 0x8A7AD8)
    )

    val WORLD_COIN = listOf(
        WorldItemDef("star", "Star Coin", 0),
        WorldItemDef("heart", "Heart Coin", 160),
        WorldItemDef("gem", "Gem Coin", 240)
    )

    val WORLD_GEM = listOf(
        WorldItemDef("spark", "Sparkle", 0),
        WorldItemDef("diamond", "Diamond", 180),
        WorldItemDef("star", "Star Gem", 260)
    )

    val PLINKO_SKINS = listOf("galaxy", "lava", "gold", "neon")
    val PLINKO_SKIN_NAMES = mapOf(
        "galaxy" to "Galaxy",
        "lava" to "Lava",
        "gold" to "Gold",
        "neon" to "Neon"
    )
    const val PLINKO_GEMS = 50

    val DAILY_REWARDS = listOf(
        DailyRewardDef(day = 1, title = "Sugar Spark", gems = 50, crowns = 2),
        DailyRewardDef(day = 2, title = "Wafer Gift", gems = 100, crowns = 4),
        DailyRewardDef(day = 3, title = "Frosting Stash", gems = 160, crowns = 6),
        DailyRewardDef(day = 4, title = "Gummy Bonus", gems = 240, crowns = 8),
        DailyRewardDef(day = 5, title = "Lollipop Loot", gems = 350, crowns = 12),
        DailyRewardDef(day = 6, title = "Candy Crown", gems = 500, crowns = 18),
        DailyRewardDef(day = 7, title = "Grand Sugar Jackpot", gems = 1000, crowns = 30, bonusSkinId = "gold")
    )

    /**
     * The skins that every custom 3D model can wear. The Puff only skins (its own fur, the plush
     * photo and the uploaded UV skin) are not here, because those need the Puff texture.
     */
    val CHARACTER_SKINS = BASE_SKINS.filter {
        it.id !in setOf("puff", "plush", "custom") && !isCrystalCharacter(it.id)
    }

    /** One owned skin of one custom model, for example "char_donut3::galaxy". */
    fun characterSkinKey(characterId: String, skinId: String): String = "$characterId::$skinId"

    /**
     * Every skin that a custom 3D model can wear: the same list the hero wears, so a model made
     * in the lab has every feature of the hero. The plush photo skin works on any model texture.
     */
    fun skinsForModel(hasCustomSkin: Boolean): List<SkinDef> = allSkins(hasCustomSkin)

    fun allSkins(hasCustomSkin: Boolean): List<SkinDef> =
        if (hasCustomSkin) {
            BASE_SKINS + SkinDef("custom", "My UV Skin", 0, 0xB07CF0, isCustom = true)
        } else {
            BASE_SKINS
        }

}
