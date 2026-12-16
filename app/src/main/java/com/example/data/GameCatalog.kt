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
    val skin: String = ""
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
        )
    )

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

    /** The 13 newest biomes, 10 levels each, starting at level index 231. */
    const val NEW_SETS_FIRST_INDEX = 231
    const val NEW_SETS_COUNT = 13
    /** Theme index of the first new biome (Chocolate Factory); the others follow in order. */
    const val NEW_SETS_THEME_FIRST = 19
    /** The 10 biomes added with the second batch: 100 levels from index 361; themes 32-41. */
    const val NEW_SETS2_FIRST_INDEX = 361
    const val NEW_SETS2_COUNT = 10
    const val NEW_SETS2_THEME_FIRST = 32
    /** 5 more biomes, 50 levels from index 461; themes 42-46. */
    const val NEW_SETS3_FIRST_INDEX = 461
    const val NEW_SETS3_COUNT = 5
    const val NEW_SETS3_THEME_FIRST = 42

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
        "Melting Gears",
        "Cocoa Conveyor",
        "Copper Chocolate Pour",
        "Molten Mold Run",
        "Steam Pipe Shuffle",
        "Fudge Furnace Dash",
        "Cacao Crank Road",
        "Smokestack Sprint",
        "Choco Boiler Hop",
        "Factory Fudge Finale",
        "Gingerbread Orbit",
        "Cookie Planet Ring",
        "Icing Comet Trail",
        "Starry Spice Path",
        "Ginger Moon Hop",
        "Spice Nebula Run",
        "Constellation Cookie",
        "Sugar Star Circuit",
        "Gingerbread Castle Dash",
        "Galaxy Cookie Crown",
        "Dragon Gate Gold",
        "Golden Lantern Lane",
        "Jade Waterfall Run",
        "Coin Hoard Hop",
        "Phoenix Pagoda Dash",
        "Floating Temple Path",
        "Lucky Dragon Sprint",
        "Ruby Treasure Trail",
        "Emperor Gold Circuit",
        "Dragon Palace Crown",
        "Gummy Bear Bridge",
        "Jelly Rainbow Ramp",
        "Licorice Lollipop Lane",
        "Gumdrop Wave Hop",
        "Candy Cane Canyon",
        "Sour Swirl Sprint",
        "Pastel Gummy Path",
        "Lollipop Loop Run",
        "Gummy Gauntlet",
        "Gummy Kingdom Crown",
        "Crystal Castle Gate",
        "Prism Bridge Run",
        "Frost Spire Hop",
        "Diamond Pillar Dash",
        "Crowned Cat Circuit",
        "Ice Palace Glide",
        "Shimmer Waterfall Path",
        "Gem Tower Sprint",
        "Glacier Garden Lane",
        "Crystal Crown Finale",
        "Neon Star Launch",
        "Glow Stripe Sprint",
        "Starry Rail Hop",
        "Electric Comet Lane",
        "Night Star Circuit",
        "Pulse Ribbon Dash",
        "Galaxy Glow Path",
        "Stellar Stripe Run",
        "Neon Constellation Chase",
        "Neon Star Crown",
        "Scoop Shore Sprint",
        "Waffle Cone Road",
        "Cherry Top Hop",
        "Fudge Drizzle Dash",
        "Sprinkle Scoop Lane",
        "Hot Fudge Bridge",
        "Whipped Cloud Path",
        "Sundae Summit Run",
        "Marshmallow Mountain Hop",
        "Sundae Super Crown",
        "Popcorn Pier Sprint",
        "Ferris Wheel Hop",
        "Coaster Loop Dash",
        "Caramel Pier Path",
        "Carnival Stripe Lane",
        "Sunset Boardwalk Run",
        "Candy Stand Circuit",
        "Seaside Pop Hop",
        "Carousel Candy Dash",
        "Pier Carnival Crown",
        "Molten Waterfall Run",
        "Ember Bridge Hop",
        "Dragon Cave Dash",
        "Obsidian Path Sprint",
        "Crystal Fire Lane",
        "Magma Arch Circuit",
        "Flame Torch Trail",
        "Volcano Vault Run",
        "Lava Maze Leap",
        "Inferno Crown",
        "Pearl Shell Sprint",
        "Starfish Reef Hop",
        "Seaweed Swirl Dash",
        "Bubble Current Lane",
        "Jellyfish Glide",
        "Sunken Shipwreck Run",
        "Coral Arch Circuit",
        "Mermaid Pearl Path",
        "Anemone Ring Hop",
        "Abyss Pearl Crown",
        "Vine Swing Run",
        "Temple Stone Hop",
        "Waterfall Jungle Dash",
        "Mossy Ruins Sprint",
        "Lily Pad Lane",
        "Idol Gate Circuit",
        "Fern Path Leap",
        "Tiki Trail Dash",
        "Jaguar Ruins Run",
        "Jungle Temple Crown",
        "Floating Isle Hop",
        "Ringed Planet Run",
        "Sky Crystal Dash",
        "Orbit Ring Lane",
        "Cloud Island Sprint",
        "Star Lantern Path",
        "Comet Bridge Circuit",
        "Galaxy Isle Leap",
        "Meteor Dodge Run",
        "Starlit Sky Crown",
        "Amethyst Gate",
        "Crystal Cave Hop",
        "Glowing Gem Dash",
        "Violet Waterfall Run",
        "Cavern Bridge Lane",
        "Prism Pillar Sprint",
        "Lantern Crystal Circuit",
        "Purple Gem Path",
        "Deep Cavern Leap",
        "Amethyst Crown",
        "Aurora Ice Bridge",         "Frost Lantern Lane",         "Snowflake Sprint",         "Icicle Cavern Run",         "Glacier Gate Leap",
        "Northern Lights Dash",         "Snowdrift Circuit",         "Crystal Frost Ridge",         "Blizzard Bridge Run",         "Frozen Summit Crown",
        "Jungle Gate Run",         "Waterfall Path",         "Temple Vine Leap",         "Emerald Idol Dash",         "Mossy Stone Sprint",
        "Rope Bridge Hop",         "Torch Temple Circuit",         "Lagoon Lantern Lane",         "Serpent Stair Run",         "Jungle Temple Crown",
        "Pearl Reef Run",         "Starfish Shoal",         "Sunken Arch Dash",         "Jellyfish Lane",         "Clamshell Leap",
        "Coral Gate Sprint",         "Bubble Bridge Hop",         "Mermaid Stair Circuit",         "Abyss Palace Dash",         "Pearl Palace Crown",
        "Torii Gate Dash",         "Cherry Blossom Lane",         "Lantern Shrine Run",         "Koi Pond Hop",         "Petal Bridge Sprint",
        "Fox Guardian Leap",         "Pagoda Path",         "Pink Blossom Circuit",         "Shrine Stairway",         "Sakura Crown",
        "Dragon Gate Run",         "Lava Falls Leap",         "Ember Bridge Dash",         "Volcano Stair Sprint",         "Molten Stone Hop",
        "Fire Chain Lane",         "Obsidian Circuit",         "Dragon Maw Dash",         "Blazing Crystal Run",         "Dragonfire Crown",
        "Golden Cloud Gate",         "Sky Gryphon Lane",         "Temple Stair Sprint",         "Sun Mosaic Dash",         "Azure Lantern Run",
        "Floating Isle Leap",         "Halo Arch Circuit",         "Starlight Temple Hop",         "Celestial Path",         "Golden Sky Crown",
        "Crescent Stair Run",         "Star Lantern Lane",         "Moonbeam Bridge",         "Cloud Stair Dash",         "Glowing Star Leap",
        "Twilight Arch Sprint",         "Moon Gate Hop",         "Silver Star Circuit",         "Night Sky Stairway",         "Moonlit Crown",
        "Prism Falls Dash",         "Rainbow Waterfall Lane",         "Crystal Bridge Run",         "Gem Mountain Leap",         "Spectrum Path Sprint",
        "Quartz Arch Hop",         "Diamond Isle Circuit",         "Rainbow Cascade Dash",         "Crystal Crown Run",         "Prism Peak Crown",
        "Mushroom Hollow Run",         "Glow Cap Lane",         "Fairy Ring Leap",         "Spore Trail Dash",         "Lantern Log Sprint",
        "Moss Bridge Hop",         "Firefly Forest Circuit",         "Violet Toadstool Dash",         "Luminous Grove Run",         "Mushroom Crown",
        "Rainbow Arch Lane",         "Cloud Puff Bridge",         "Sky Windmill Run",         "Candy Cloud Dash",         "Pastel Arch Leap",
        "Floating Garden Sprint",         "Gold Rail Circuit",         "Sky Crystal Hop",         "Rainbow Bridge Dash",         "Cloud Crown",
        "Crystal Castle Gate",         "Pearl Bridge Dash",         "Rainbow Crystal Run",         "Pink Spire Sprint",         "Gem Path Leap",
        "Castle Arch Hop",         "Crystal Lantern Lane",         "Heart Gem Circuit",         "Sky Castle Dash",         "Crystal Palace Crown",
        "Rainbow Road Run",         "Gummy Bear Lane",         "Chocolate River Leap",         "Lollipop Sprint",         "Sprinkle Bridge Hop",
        "Peppermint Pass",         "Caramel Cascade Dash",         "Gummy Hill Circuit",         "Candy Cane Crossing",         "Rainbow Candy Crown",
        "Golden Dragon Gate",         "Treasure Chest Run",         "Dragon Pearl Leap",         "Gilded Stair Sprint",         "Lucky Lantern Lane",
        "Ruby Road Dash",         "Jade Bridge Hop",         "Dragon Temple Circuit",         "Gold Coin Cascade",         "Dragon Emperor Crown",
        "Violet Cave Run",         "Crystal Bridge Leap",         "Lantern Cavern Dash",         "Glowing Gem Sprint",         "Amethyst Arch Hop",
        "Cavern Falls Lane",         "Prism Path Circuit",         "Purple Crystal Dash",         "Underground Bridge Run",         "Violet Cavern Crown",
        "Ringed Planet Run",         "Nebula Road Dash",         "Comet Ring Leap",         "Star Gear Sprint",         "Orbit Bridge Hop",
        "Asteroid Lane",         "Galaxy Spiral Circuit",         "Moon Crystal Dash",         "Starlight Wheel Run",         "Cosmic Ring Crown"
    )

    private val LEVEL_TINTS = listOf(
        0xFFFFD4E9.toInt(), 0xFFFFC2D4.toInt(), 0xFFF6C88A.toInt(), 0xFFD8B4FE.toInt(),
        0xFFFFD166.toInt(), 0xFF9BE8FF.toInt(), 0xFFFFB3D9.toInt(), 0xFFB6F0A0.toInt()
    )

    private val LEVEL_THEMES = listOf(0, 1, 2, 3, 4, 6, 7, 8)

    val LEVELS: List<GameLevel> = LEVEL_NAMES.mapIndexed { i, name ->
        val rainbow = (i + 1) % RAINBOW_EVERY == 0
        GameLevel(
            id = "lv${i + 1}",
            index = i,
            name = if (rainbow) "Rainbow $name" else name,
            themeIndex = when {
                rainbow -> RAINBOW_THEME_INDEX
                i >= NEW_SETS3_FIRST_INDEX -> NEW_SETS3_THEME_FIRST +
                    ((i - NEW_SETS3_FIRST_INDEX) / 10).coerceAtMost(NEW_SETS3_COUNT - 1)
                i >= NEW_SETS2_FIRST_INDEX -> NEW_SETS2_THEME_FIRST +
                    ((i - NEW_SETS2_FIRST_INDEX) / 10).coerceAtMost(NEW_SETS2_COUNT - 1)
                i >= NEW_SETS_FIRST_INDEX -> NEW_SETS_THEME_FIRST +
                    ((i - NEW_SETS_FIRST_INDEX) / 10).coerceAtMost(NEW_SETS_COUNT - 1)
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
     * Every skin that a custom 3D model can wear: the shop skins and the skin from the maker.
     * The plush photo skin is left out, because it needs the Puff photo.
     */
    fun skinsForModel(hasCustomSkin: Boolean): List<SkinDef> =
        allSkins(hasCustomSkin).filter { it.id != "plush" }

    fun allSkins(hasCustomSkin: Boolean): List<SkinDef> =
        if (hasCustomSkin) {
            BASE_SKINS + SkinDef("custom", "My UV Skin", 0, 0xB07CF0, isCustom = true)
        } else {
            BASE_SKINS
        }

}
