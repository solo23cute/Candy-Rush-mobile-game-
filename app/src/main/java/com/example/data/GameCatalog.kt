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
    NONE, DOT, BUBBLE, STAR, HEART, FIREWORK, DRIZZLE
}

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

data class DailyRewardDef(
    val day: Int,
    val title: String,
    val gems: Int,
    val crowns: Int = 0,
    val bonusSkinId: String? = null
)

object PhysicsConfig {
    const val ROAD_W = 16f
    const val HALF_W = ROAD_W / 2f
    const val SEG_LEN = 20f
    const val SEG_COUNT = 12
    const val WORLD_START_Z = 12f

    const val BALL_R = 0.9f
    const val STEER_LIMIT = HALF_W + 3.4f
    const val DECK_TOP = 1.1f
    const val DECK_EDGE = HALF_W + 0.4f
    const val CURB_WIDTH = 1.1f
    const val DECK_SLOW = 0.84f

    const val BASE_SPEED = 21.5f
    const val MAX_SPEED = 58f
    const val ACCELERATION = 30f
    const val DECELERATION = 9f
    const val TURN_SPEED = 135f
    const val AIR_TURN_SPEED = 45f
    const val AIR_CONTROL_PERCENT = 0.38f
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
    const val JUMP_BUFFER = 0.10f
    const val BOUNCE_MULTIPLIER = 0.3f

    const val CAM_FOLLOW_DISTANCE = 8.0f
    const val CAM_FOLLOW_HEIGHT = 4.0f
    const val CAM_SMOOTHING = 0.15f
    const val CAM_FOV = 68f

    const val TIER_DIST = 300f
    const val PICK_R = 1.5f
    const val DUCK_TIME = 0.65f

    const val SPAWN_SAFE_ZONE = 110f
    const val SPAWN_MARGIN = 5.7f
    /**
     * Smallest distance between two obstacles side by side. A wider gap also removes obstacles,
     * so tools/spawn_sim.py was used to keep the total drop near one third.
     */
    const val SPAWN_GAP = 3.8f
    /** Smallest clear width the runners can steer through. */
    const val SPAWN_LANE = 2.6f
    const val SPAWN_Z_RANGE = 7f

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

    /** True for the picture levels: Ice Cream, Boba, Marshmallow, Crystal Cave, Gingerbread Aurora, Neon Candy Arcade, Gummy Jungle, Churro Canyon, Pancake Hills, Cotton Candy Carnival, Candy Cove Boardwalk, Donut Factory, Patisserie City, Frost Crystal Grotto, Cloud Kingdom, Glowing Mushroom Grove, Rainbow Crystal Falls, Starlight Dreamland and Celestial Guardian Temple. */
    fun isPictureTheme(index: Int): Boolean = index in ICE_CREAM_THEME_INDEX..CELESTIAL_TEMPLE_THEME_INDEX

    /** True for the fixed-night picture levels. */
    fun isFixedNightTheme(index: Int): Boolean =
        isNightTheme(index) || index == BOBA_THEME_INDEX || index == CRYSTAL_CAVE_THEME_INDEX ||
            index == GINGERBREAD_THEME_INDEX || index == NEON_ARCADE_THEME_INDEX ||
            index == FROST_GROTTO_THEME_INDEX || index == STARLIGHT_DREAMLAND_THEME_INDEX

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
        "Candy Kingdom","Candy Kingdom 2","Candy Kingdom 3","Candy Kingdom 4","Candy Kingdom 5",
        "Candy Kingdom 6","Candy Kingdom 7","Candy Kingdom 8","Candy Kingdom 9","Candy Kingdom 10",
        "Candy Kingdom 11","Candy Kingdom 12","Candy Kingdom 13","Candy Kingdom 14","Candy Kingdom 15",
        "Candy Kingdom 16","Candy Kingdom 17","Candy Kingdom 18","Candy Kingdom 19","Candy Kingdom 20",
        "Candy Kingdom 21","Candy Kingdom 22","Candy Kingdom 23","Candy Kingdom 24","Candy Kingdom 25",
        "Candy Kingdom 26","Candy Kingdom 27","Candy Kingdom 28","Candy Kingdom 29","Candy Kingdom 30",
        "Candy Kingdom 31","Candy Kingdom 32",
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
        "Rainbow Crystal Falls","Starlight Dreamland","Celestial Guardian Temple"
    )

    private val LEVEL_TINTS = listOf(
        0xFFFFD4E9.toInt(), 0xFFFFC2D4.toInt(), 0xFFF6C88A.toInt(), 0xFFD8B4FE.toInt(),
        0xFFFFD166.toInt(), 0xFF9BE8FF.toInt(), 0xFFFFB3D9.toInt(), 0xFFB6F0A0.toInt()
    )

    private val LEVEL_THEMES = listOf(0, 1, 2, 3, 4, 6, 7, 8)

    val LEVELS: List<GameLevel> = LEVEL_NAMES.mapIndexed { i, name ->
        // The eleven night picture levels (241-251) and the three city levels keep their own look,
        // so they are not rainbow levels.
        val rainbow = (i + 1) % RAINBOW_EVERY == 0 && i < CHICK_FIRST_INDEX
        GameLevel(
            id = "lv${i + 1}",
            index = i,
            name = if (rainbow) "Rainbow $name" else name,
            themeIndex = when {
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
    }

    val LEVEL_TREES = listOf(
        TreeKind.MACARON, TreeKind.CANE, TreeKind.GUM, TreeKind.CUPCAKE, TreeKind.LOLLIPOP
    )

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
        SkinDef("crystal", "Crystal", 360, 0x8A5AD8)
    )

    val SKIN_HUES = mapOf(
        "puff" to 0.76f, "plush" to 0.75f, "galaxy" to 0.69f, "lava" to 0.02f, "gold" to 0.13f,
        "mist" to 0.50f, "cotton" to 0.91f, "ocean" to 0.52f, "slime" to 0.34f, "steam" to 0.08f,
        "sunset" to 0.07f, "mush" to 0.00f, "neon" to 0.50f, "crystal" to 0.52f
    )
    val SKIN_SAT = mapOf(
        "puff" to 1.00f, "plush" to 1.10f, "galaxy" to 1.40f, "lava" to 1.45f, "gold" to 1.45f,
        "mist" to 1.15f, "cotton" to 1.35f, "ocean" to 1.25f, "slime" to 1.25f, "steam" to 0.85f,
        "sunset" to 1.40f, "mush" to 1.45f, "neon" to 0.45f, "crystal" to 1.35f
    )
    val SKIN_LIGHT = mapOf(
        "puff" to 1.00f, "plush" to 0.98f, "galaxy" to 0.72f, "lava" to 0.92f, "gold" to 1.05f,
        "mist" to 1.06f, "cotton" to 1.02f, "ocean" to 1.04f, "slime" to 0.96f, "steam" to 1.00f,
        "sunset" to 1.00f, "mush" to 1.02f, "neon" to 0.34f, "crystal" to 1.12f
    )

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
        TrailDef("rainbow", "Rainbow", 420, TrailKind.DOT, listOf(0xFF4D6D, 0xFFA53D, 0xFFE94D, 0x5CE07A, 0x4DC3FF, 0xB07CFF), 0.50f, 0.80f, 0.016f)
    )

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
    val CHARACTER_SKINS = BASE_SKINS.filter { it.id !in setOf("puff", "plush", "custom") }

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
