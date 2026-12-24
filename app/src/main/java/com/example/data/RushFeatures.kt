package com.example.data

import kotlin.math.abs

/**
 * Original "rush" feature set for Candy Rush: character variants, painted
 * ground trails (ribbon / fire / lightning), a local leaderboard, the daily
 * Lucky Drop, biome rotation for Speed Rush mode. No third-party assets or
 * names; every design here is drawn procedurally by the existing renderer.
 */
object RushFeatures {

    // ---- 18 new unlockable character variants (skins) --------------------
    // Existing collection was 28 skins (incl. 10 crystal characters) + 47 pets
    // = 75. These 18 bring the honest total to 46 skins + 47 pets = 93.
    val VARIANT_SKINS = listOf(
        SkinDef("frosty_mint", "Frosty Mint", 320, 0xBFEFFF, 0x5EE8FF),
        SkinDef("volcanic_ember", "Volcanic Ember", 420, 0x3A1A12, 0xFF6A00),
        SkinDef("coral_reef", "Coral Reef", 340, 0xFF8A7A, 0x2ED3C6),
        SkinDef("jungle_jelly", "Jungle Jelly", 330, 0x3FA86B, 0xA7FF70),
        SkinDef("desert_dune", "Desert Dune", 300, 0xE8C98A, 0xFF9A3C),
        SkinDef("aurora_veil", "Aurora Veil", 520, 0x2A4A8A, 0x7AF0C8),
        SkinDef("bubblegum_bolt", "Bubblegum Bolt", 380, 0xFF7AC2, 0xFFE94D),
        SkinDef("matcha_mallow", "Matcha Mallow", 310, 0xA8D88A, 0xFFF6EA),
        SkinDef("blueberry_burst", "Blueberry Burst", 360, 0x4A5AE0, 0x9BE8FF),
        SkinDef("peach_fizz", "Peach Fizz", 320, 0xFFC49A, 0xFF7A9A),
        SkinDef("grape_soda", "Grape Soda", 350, 0x8A4AE0, 0xD8B0FF),
        SkinDef("lemon_drop", "Lemon Drop", 300, 0xFFE94D, 0xFFF3A8),
        SkinDef("cherry_cola", "Cherry Cola", 390, 0x6B1F2A, 0xFF4D6D),
        SkinDef("mint_choco", "Mint Choco", 370, 0x5A3A26, 0x7AF0C8),
        SkinDef("strawberry_milk", "Strawberry Milk", 340, 0xFFD6E8, 0xFF5C8A),
        SkinDef("cosmic_caramel", "Cosmic Caramel", 560, 0x4A2A5A, 0xFFB36B),
        // Rare Lucky Drop prizes (also buyable for a premium price).
        SkinDef("rainbow_prism", "Rainbow Prism", 1200, 0xF4E8FF, 0xFF8FE3),
        SkinDef("golden_ember", "Golden Ember", 1200, 0xF5B81A, 0xFF6A00)
    )
    val VARIANT_HUES = mapOf(
        "frosty_mint" to 0.52f, "volcanic_ember" to 0.03f, "coral_reef" to 0.02f,
        "jungle_jelly" to 0.36f, "desert_dune" to 0.10f, "aurora_veil" to 0.42f,
        "bubblegum_bolt" to 0.92f, "matcha_mallow" to 0.28f, "blueberry_burst" to 0.64f,
        "peach_fizz" to 0.06f, "grape_soda" to 0.76f, "lemon_drop" to 0.14f,
        "cherry_cola" to 0.98f, "mint_choco" to 0.40f, "strawberry_milk" to 0.94f,
        "cosmic_caramel" to 0.08f, "rainbow_prism" to 0.85f, "golden_ember" to 0.10f
    )
    val VARIANT_SAT = VARIANT_SKINS.associate { it.id to 1.30f }
    val VARIANT_LIGHT = VARIANT_SKINS.associate { it.id to 1.02f }

    /** Honest collection size: every playable skin variant + every pet. */
    fun collectionCount(): Int = GameCatalog.BASE_SKINS.size + GameCatalog.PETS.size
    fun ownedCollectionCount(save: SaveData): Int =
        GameCatalog.BASE_SKINS.count { it.id in save.skins } +
            GameCatalog.PETS.count { it.id in save.pets }

    // ---- Ground trails: ribbon, fire and lightning -----------------------
    // All of these are painted ON the track surface behind the runner,
    // following the runner's actual path through lane changes, tapering and
    // fading with age. Fire adds flickering flame particles licking up from
    // the ground paint; lightning adds jagged electric arcs and sparks.
    val RUSH_TRAILS = listOf(
        // Painted ribbon trails
        TrailDef("ribbon_pink", "Pink Ribbon Trail", 300, TrailKind.GROUND_RIBBON, listOf(0xFF5C8A, 0xFF8FB3), 1.15f, 1.15f, 0.014f),
        TrailDef("ribbon_cyan", "Cyan Ribbon Trail", 300, TrailKind.GROUND_RIBBON, listOf(0x3EE8FF, 0x8FE3FF), 1.15f, 1.15f, 0.014f),
        TrailDef("ribbon_gold", "Gold Ribbon Trail", 380, TrailKind.GROUND_RIBBON, listOf(0xFFD93D, 0xFFB02E), 1.15f, 1.15f, 0.014f),
        TrailDef("ribbon_violet", "Violet Ribbon Trail", 340, TrailKind.GROUND_RIBBON, listOf(0xB07CFF, 0x7A3FD6), 1.15f, 1.15f, 0.014f),
        TrailDef("ribbon_mint", "Mint Ribbon Trail", 320, TrailKind.GROUND_RIBBON, listOf(0x5CE0A8, 0xB8FFD8), 1.15f, 1.15f, 0.014f),
        TrailDef("ribbon_rainbow", "Rainbow Ribbon Trail", 650, TrailKind.GROUND_RIBBON, listOf(0xFF4D6D, 0xFFA53D, 0xFFE94D, 0x5CE07A, 0x4DC3FF, 0xB07CFF), 1.25f, 1.25f, 0.012f),
        // Fire trails
        TrailDef("fire_ember", "Ember Fire Trail", 450, TrailKind.FIRE, listOf(0xFF6A00, 0xFF2A00, 0xFFD93D), 1.05f, 0.95f, 0.016f),
        TrailDef("fire_blue", "Blue Fire Trail", 520, TrailKind.FIRE, listOf(0x2E7DE0, 0x5EE8FF, 0xB8F2FF), 1.05f, 0.95f, 0.016f),
        TrailDef("fire_green", "Green Fire Trail", 520, TrailKind.FIRE, listOf(0x2FBF71, 0xA7FF70, 0xE8FFB8), 1.05f, 0.95f, 0.016f),
        TrailDef("fire_purple", "Purple Fire Trail", 540, TrailKind.FIRE, listOf(0x9B5DE5, 0xE0AAFF, 0xFF8FE3), 1.05f, 0.95f, 0.016f),
        TrailDef("fire_pink", "Pink Fire Trail", 520, TrailKind.FIRE, listOf(0xFF4D9E, 0xFF9AD5, 0xFFE0F0), 1.05f, 0.95f, 0.016f),
        TrailDef("fire_gold", "Golden Fire Trail", 600, TrailKind.FIRE, listOf(0xF5B81A, 0xFFE94D, 0xFFF6EA), 1.05f, 0.95f, 0.016f),
        TrailDef("fire_rainbow", "Rainbow Fire Trail", 900, TrailKind.FIRE, listOf(0xFF4D6D, 0xFFA53D, 0xFFE94D, 0x5CE07A, 0x4DC3FF, 0xB07CFF), 1.15f, 1.05f, 0.014f),
        // Lightning trails
        TrailDef("lightning_yellow", "Yellow Lightning Trail", 480, TrailKind.LIGHTNING, listOf(0xFFE94D, 0xFFF6EA), 1.05f, 0.85f, 0.016f),
        TrailDef("lightning_blue", "Blue Lightning Trail", 520, TrailKind.LIGHTNING, listOf(0x4DC3FF, 0xB8F2FF), 1.05f, 0.85f, 0.016f),
        TrailDef("lightning_purple", "Purple Lightning Trail", 540, TrailKind.LIGHTNING, listOf(0xB07CFF, 0xE8D8FF), 1.05f, 0.85f, 0.016f),
        TrailDef("lightning_pink", "Pink Lightning Trail", 520, TrailKind.LIGHTNING, listOf(0xFF5CDE, 0xFFD6F5), 1.05f, 0.85f, 0.016f),
        TrailDef("lightning_green", "Green Lightning Trail", 520, TrailKind.LIGHTNING, listOf(0x5CE07A, 0xD8FFD8), 1.05f, 0.85f, 0.016f),
        TrailDef("lightning_rainbow", "Rainbow Lightning Trail", 900, TrailKind.LIGHTNING, listOf(0xFF4D6D, 0xFFE94D, 0x5CE07A, 0x4DC3FF, 0xB07CFF), 1.15f, 0.95f, 0.014f)
    )

    fun isGroundTrail(kind: TrailKind): Boolean = kind != TrailKind.NONE

    // ---- 12 alien puffles: collectible pets, candy style -----------------
    // They use the SAME classic round puffle body/eyes/fluff as the existing
    // 3D puffle pets (PetBodyKind.ROUND + models/puffle.glb); the renderer
    // adds alien traits on that model: antennae with glowing candy orbs, a
    // mini UFO saucer ring and a soft glow. Tiers: Common/Rare/Epic/Legendary.
    val ALIEN_PUFFLE_PETS = listOf(
        PetDef("pet_alien_puffle_mint", "Mint Alien Puffle (Common)", 450, "models/puffle.glb", 0x7AE08A, 0xB07CFF, PetAbility.MAGNET, "Candy magnet pull", followSide = -1f, bobSpeed = 6.0f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_berry", "Berry Alien Puffle (Common)", 450, "models/puffle.glb", 0xFF8FC8, 0x7AF0FF, PetAbility.COIN_BONUS, "+1 coin value", followSide = 1f, bobSpeed = 6.2f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_soda", "Soda Alien Puffle (Common)", 480, "models/puffle.glb", 0x5EC8FF, 0xFFD166, PetAbility.BOUNCE, "Higher bounce", followSide = -1f, bobSpeed = 6.4f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_grape", "Grape Alien Puffle (Rare)", 650, "models/puffle.glb", 0x9B5DE5, 0x7AF0C8, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = 1f, bobSpeed = 5.8f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_lemon", "Lemon Alien Puffle (Rare)", 650, "models/puffle.glb", 0xFFE94D, 0xFF5C8A, PetAbility.SPARK_BONUS, "+2 spark value", followSide = -1f, bobSpeed = 6.6f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_cola", "Cola Alien Puffle (Rare)", 680, "models/puffle.glb", 0x6B4A8A, 0xFFB36B, PetAbility.SCORE_BONUS, "+10% score", followSide = 1f, bobSpeed = 5.6f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_ufo", "UFO Captain Puffle (Epic)", 900, "models/puffle.glb", 0x2ED3C6, 0xFFD93D, PetAbility.MAGNET, "Candy magnet pull", followSide = -1f, bobSpeed = 5.4f, scale = 0.60f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_nebula", "Nebula Alien Puffle (Epic)", 920, "models/puffle.glb", 0x4A2A8A, 0xFF8FE3, PetAbility.SCORE_BONUS, "+10% score", followSide = 1f, bobSpeed = 5.2f, scale = 0.60f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_crystal", "Crystal Alien Puffle (Epic)", 940, "models/puffle.glb", 0xBFEFFF, 0xB07CFF, PetAbility.SHIELD_CHANCE, "Bubble shield chance", followSide = -1f, bobSpeed = 5.0f, scale = 0.60f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_rainbow", "Rainbow Alien Puffle (Legendary)", 1300, "models/puffle.glb", 0xFF6FC4, 0x5CE07A, PetAbility.COIN_BONUS, "+1 coin value", followSide = 1f, bobSpeed = 6.8f, scale = 0.63f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_golden_ufo", "Golden UFO Puffle (Legendary)", 1400, "models/puffle.glb", 0xF5B81A, 0x7AF0FF, PetAbility.SPARK_BONUS, "+2 spark value", followSide = -1f, bobSpeed = 5.8f, scale = 0.63f, body = PetBodyKind.ROUND),
        PetDef("pet_alien_puffle_galaxy_queen", "Galaxy Queen Puffle (Legendary)", 1500, "models/puffle.glb", 0x3B2A6B, 0xFFD166, PetAbility.MAGNET, "Candy magnet pull", followSide = 1f, bobSpeed = 5.0f, scale = 0.65f, body = PetBodyKind.ROUND)
    )

    /**
     * Width/alpha taper for one ground-trail stamp. [ageRatio] is 1 when the
     * stamp is fresh (under the runner) and 0 when it has fully faded; the
     * trail is widest and brightest at the runner and narrows to a soft tip.
     */
    fun groundTrailTaper(ageRatio: Float): Pair<Float, Float> {
        val k = ageRatio.coerceIn(0f, 1f)
        val width = 0.25f + 0.75f * k
        val alpha = (k * 1.35f).coerceAtMost(1f) * (0.35f + 0.65f * k)
        return width to alpha
    }

    /** Smooth lane-follow: stamps ease toward the runner's path, never snap. */
    fun smoothTrailX(previousX: Float, runnerX: Float, dt: Float): Float {
        val step = (dt * 14f).coerceIn(0f, 1f)
        return previousX + (runnerX - previousX) * step
    }

    // ---- Speed Rush mode + biome rotation --------------------------------
    const val SPEED_RUSH_MULTIPLIER = 1.45f
    const val SPEED_RUSH_SCORE_MULTIPLIER = 1.5f
    const val BIOME_BAND_METERS = 350f

    data class RushBiome(val label: String, val themeName: String)

    /** Frosty to volcanic and everything between, cycled in Speed Rush. */
    val RUSH_BIOMES = listOf(
        RushBiome("Frosty", "Frozen Aurora Bridge"),
        RushBiome("Volcanic", "Lava Caverns"),
        RushBiome("Jungle", "Gummy Jungle"),
        RushBiome("Crystal", "Crystal Cavern"),
        RushBiome("Coral", "Coral Reef Palace"),
        RushBiome("Desert", "Desert Oasis"),
        RushBiome("Neon", "Neon City Night"),
        RushBiome("Sakura", "Sakura Shrine Bridge")
    )

    fun rushBiomeForDistance(distanceMeters: Float): RushBiome {
        val band = (abs(distanceMeters) / BIOME_BAND_METERS).toInt()
        return RUSH_BIOMES[Math.floorMod(band, RUSH_BIOMES.size)]
    }

    fun rushBiomeThemeIndex(distanceMeters: Float): Int {
        val name = rushBiomeForDistance(distanceMeters).themeName
        val idx = GameCatalog.THEMES.indexOfFirst { it.name == name }
        return if (idx >= 0) idx else 0
    }

    // ---- Local leaderboard (no backend exists, so this is honestly local) -
    const val LEADERBOARD_LIMIT = 10

    fun insertLeaderboard(
        current: List<LeaderboardEntry>,
        entry: LeaderboardEntry
    ): List<LeaderboardEntry> =
        (current + entry)
            .filter { it.score > 0 }
            .sortedWith(compareByDescending<LeaderboardEntry> { it.score }.thenBy { it.epochDay })
            .take(LEADERBOARD_LIMIT)

    // ---- Daily Lucky Drop --------------------------------------------------
    enum class LuckyPrizeKind { SKIN, TRAIL, GEMS }
    data class LuckyPrize(val kind: LuckyPrizeKind, val id: String, val label: String, val gems: Int = 0, val rare: Boolean = false)

    /** Deterministic daily roll: same day, same drop, for every install. */
    fun luckyDropRoll(epochDay: Long): Int {
        var h = epochDay * 2654435761L
        h = h xor (h ushr 13)
        h *= 0x5DEECE66DL
        h = h xor (h ushr 17)
        return Math.floorMod(h, 1000L).toInt()
    }

    /**
     * Prize for [epochDay] given what is already owned. Rare variants/trails
     * sit in the top slice of the roll; if the rare prize is already owned it
     * converts to a gem jackpot so the drop is never a dud.
     */
    fun luckyDropPrize(epochDay: Long, save: SaveData): LuckyPrize {
        val roll = luckyDropRoll(epochDay)
        return when {
            roll >= 985 -> rareOrGems("rainbow_prism", "Rainbow Prism", save.skins, 600)
            roll >= 970 -> rareOrGems("golden_ember", "Golden Ember", save.skins, 600, skin = true)
            roll >= 955 -> rareOrGems("fire_rainbow", "Rainbow Fire Trail", save.trails, 500, skin = false)
            roll >= 940 -> rareOrGems("lightning_rainbow", "Rainbow Lightning Trail", save.trails, 500, skin = false)
            roll >= 850 -> {
                val unowned = VARIANT_SKINS.filter { it.id !in save.skins && it.price < 1000 }
                if (unowned.isEmpty()) LuckyPrize(LuckyPrizeKind.GEMS, "", "+300 gems", 300)
                else {
                    val pick = unowned[Math.floorMod(epochDay, unowned.size.toLong()).toInt()]
                    LuckyPrize(LuckyPrizeKind.SKIN, pick.id, pick.name)
                }
            }
            roll >= 700 -> {
                val unowned = RUSH_TRAILS.filter { it.id !in save.trails && it.price < 900 }
                if (unowned.isEmpty()) LuckyPrize(LuckyPrizeKind.GEMS, "", "+250 gems", 250)
                else {
                    val pick = unowned[Math.floorMod(epochDay, unowned.size.toLong()).toInt()]
                    LuckyPrize(LuckyPrizeKind.TRAIL, pick.id, pick.name)
                }
            }
            roll >= 400 -> LuckyPrize(LuckyPrizeKind.GEMS, "", "+150 gems", 150)
            else -> LuckyPrize(LuckyPrizeKind.GEMS, "", "+75 gems", 75)
        }
    }

    private fun rareOrGems(
        id: String,
        label: String,
        owned: List<String>,
        jackpot: Int,
        skin: Boolean = true
    ): LuckyPrize =
        if (id in owned) LuckyPrize(LuckyPrizeKind.GEMS, "", "+$jackpot gems (rare already owned)", jackpot, rare = true)
        else LuckyPrize(if (skin) LuckyPrizeKind.SKIN else LuckyPrizeKind.TRAIL, id, label, rare = true)
}

/** One local best-score entry. Stored only on this device. */
data class LeaderboardEntry(
    val score: Int,
    val levelId: String,
    val epochDay: Long,
    val rushMode: Boolean = false
)

data class LuckyDropResult(val save: SaveData, val claimed: Boolean, val prize: RushFeatures.LuckyPrize? = null)

/** Claims today's Lucky Drop exactly once; a second claim changes nothing. */
fun SaveData.claimLuckyDrop(todayEpochDay: Long): LuckyDropResult {
    if (luckyDropEpochDay >= todayEpochDay) return LuckyDropResult(this, claimed = false)
    val prize = RushFeatures.luckyDropPrize(todayEpochDay, this)
    val updated = copy(
        gems = gems + prize.gems,
        skins = if (prize.kind == RushFeatures.LuckyPrizeKind.SKIN && prize.id !in skins) skins + prize.id else skins,
        trails = if (prize.kind == RushFeatures.LuckyPrizeKind.TRAIL && prize.id !in trails) trails + prize.id else trails,
        luckyDropEpochDay = todayEpochDay
    )
    return LuckyDropResult(updated, claimed = true, prize = prize)
}

fun SaveData.canClaimLuckyDrop(todayEpochDay: Long): Boolean = luckyDropEpochDay < todayEpochDay

/**
 * Records one app open / login. Distinct days played, current + longest
 * play streaks and first/last played are derived from the epoch day, so
 * opening the app many times in one day counts once toward days/streak.
 */
fun SaveData.recordAppOpen(todayEpochDay: Long): SaveData {
    if (todayEpochDay < 0) return this
    val first = if (firstPlayedEpochDay < 0) todayEpochDay else minOf(firstPlayedEpochDay, todayEpochDay)
    if (lastPlayedEpochDay == todayEpochDay) {
        return copy(firstPlayedEpochDay = first, openCount = openCount + 1)
    }
    val streak = when {
        lastPlayedEpochDay < 0L -> 1
        todayEpochDay - lastPlayedEpochDay == 1L -> playStreakDays + 1
        todayEpochDay > lastPlayedEpochDay -> 1
        else -> playStreakDays.coerceAtLeast(1)
    }
    return copy(
        firstPlayedEpochDay = first,
        lastPlayedEpochDay = maxOf(lastPlayedEpochDay, todayEpochDay),
        daysPlayed = daysPlayed + if (todayEpochDay > lastPlayedEpochDay) 1 else 0,
        openCount = openCount + 1,
        playStreakDays = streak,
        longestPlayStreakDays = maxOf(longestPlayStreakDays, streak)
    )
}

/** Adds finished-run seconds to lifetime play time (never negative). */
fun SaveData.recordPlayTime(seconds: Long): SaveData =
    if (seconds <= 0) this else copy(totalPlayTimeSec = totalPlayTimeSec + seconds)

/** "3d 4h", "2h 15m", "12m 30s" style lifetime play time. */
fun formatPlayTime(totalSeconds: Long): String {
    val sec = totalSeconds.coerceAtLeast(0)
    val days = sec / 86400; val hours = (sec % 86400) / 3600
    val mins = (sec % 3600) / 60; val secs = sec % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 -> "${mins}m ${secs}s"
        else -> "${secs}s"
    }
}
