package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.graphics.MeshData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

private val Context.candyDataStore: DataStore<Preferences> by preferencesDataStore(name = "candy_rush_save")

data class CompanionInstance(
    val instanceId: String,
    val companionKey: String,
    val friendship: Int = 0,
    val mastered: Boolean = false
)

data class SaveData(
    val best: Int = 0,
    val crowns: Int = 0,
    val gems: Int = 0,
    val skins: List<String> = listOf("puff", "plush"),
    val trails: List<String> = listOf("none"),
    val skin: String = "puff",
    val trail: String = "none",
    val pets: List<String> = listOf("pet_puffle"),
    val pet: String = "pet_puffle",
    val maker: String = "",
    val hasCustomSkin: Boolean = false,
    /** The pattern that the made skin uses, so a model can be painted with it directly. */
    val madeSkinPattern: String = "",
    /** How many times the made pattern repeats over a model texture. */
    val madeSkinRepeat: Int = 3,
    val world: List<String> = emptyList(),
    val sky: String = "pastel",
    val coin: String = "star",
    val gem: String = "spark",
    val level: String = "lv1",
    val levelBest: Map<String, Int> = emptyMap(),
    val customCharacters: List<CustomCharacterDef> = emptyList(),
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val musicVolume: Float = 0.65f,
    val dailyStreak: Int = 0,
    val lastClaimEpochDay: Long = -1L,
    val bestStreak: Int = 0,
    /** UTC day on which the rotating daily course reward was last earned. */
    val dailyChallengeClaimEpochDay: Long = -1L,
    /**
     * Candy crystal collection: collected count per crystal type id.
     * Additive and back-compatible: older saves have no such field and load
     * as an empty collection; unknown ids / negative counts are dropped.
     */
    val candyCrystals: Map<String, Int> = emptyMap(),
    /**
     * Companion Puffles / Puffle Glitch (additive; older saves load empty):
     * friendship points per companion key for the raised track, the keys
     * of newly bonded young companions, the Mastered stamp keys, and the
     * bonus candy treats dropped by the Mastered Sparkle.
     */
    val companionFriendship: Map<String, Int> = emptyMap(),
    val youngCompanions: List<String> = emptyList(),
    val masteredCompanions: List<String> = emptyList(),
    val candyTreats: Int = 0,
    /** Distinct owned copies with independent friendship and mastery. */
    val companionInstances: List<CompanionInstance> = emptyList(),
    /** Local best scores (top 10, this device only; there is no online backend). */
    val localLeaderboard: List<LeaderboardEntry> = emptyList(),
    /** UTC/local epoch day the daily Lucky Drop was last claimed. */
    val luckyDropEpochDay: Long = -1L,
    /** Speed Rush mode: faster run, rotating biomes, bonus score. */
    val rushMode: Boolean = false,
    // Player stats (additive; old saves load with zeroes / -1 and fill in).
    val firstPlayedEpochDay: Long = -1L,
    val lastPlayedEpochDay: Long = -1L,
    val daysPlayed: Int = 0,
    val openCount: Int = 0,
    val playStreakDays: Int = 0,
    val longestPlayStreakDays: Int = 0,
    val totalPlayTimeSec: Long = 0L
) {
    fun companionFriendshipPoints(companionKey: String): Int = companionFriendship[companionKey] ?: 0

    fun isMastered(companionKey: String): Boolean = companionKey in masteredCompanions

    /** Add one independently tracked copy; IDs must be unique within this save. */
    fun bondCompanion(companionKey: String, instanceId: String): SaveData {
        if (!CompanionPuffles.isCompanionKey(companionKey) || instanceId.isBlank() || companionInstances.any { it.instanceId == instanceId }) return this
        return copy(companionInstances = companionInstances + CompanionInstance(instanceId, companionKey))
    }

    fun raiseCompanionInstance(instanceId: String, points: Int): SaveData {
        if (points <= 0) return this
        return copy(companionInstances = companionInstances.map { instance ->
            if (instance.instanceId == instanceId && !instance.mastered) instance.copy(friendship = (instance.friendship + points).coerceAtMost(PuffleGlitch.MAX_FRIENDSHIP)) else instance
        })
    }

    /** Compatibility helper advances one unmastered copy, never a species-wide shared meter. */
    fun raiseCompanion(companionKey: String, points: Int): SaveData {
        val instance = companionInstances.firstOrNull { it.companionKey == companionKey && !it.mastered } ?: return this
        return raiseCompanionInstance(instance.instanceId, points)
    }

    fun bondYoungCompanion(companionKey: String): SaveData =
        if (!CompanionPuffles.isCompanionKey(companionKey)) this
        else bondCompanion(companionKey, companionKey + "_" + (companionInstances.size + 1))

    /** A duet requires two distinct copies of the same companion key. */
    fun performStaticDuet(youngInstanceId: String, raisedInstanceId: String): SaveData? {
        val young = companionInstances.firstOrNull { it.instanceId == youngInstanceId } ?: return null
        val raised = companionInstances.firstOrNull { it.instanceId == raisedInstanceId } ?: return null
        if (young.instanceId == raised.instanceId || young.companionKey != raised.companionKey) return null
        if (young.mastered || raised.mastered || !PuffleGlitch.isYoung(young.friendship) || !PuffleGlitch.isFullyRaised(raised.friendship)) return null
        val key = young.companionKey
        return copy(
            companionInstances = companionInstances.map { if (it.instanceId == youngInstanceId || it.instanceId == raisedInstanceId) it.copy(mastered = true) else it },
            masteredCompanions = (masteredCompanions + key).distinct(),
            candyTreats = candyTreats + PuffleGlitch.duetBonusTreats()
        )
    }

    fun crystalCount(crystalId: String): Int = candyCrystals[crystalId] ?: 0
    fun totalCrystalsCollected(): Int = candyCrystals.values.sum()
    fun distinctCrystalsCollected(): Int =
        GameCatalog.CANDY_CRYSTALS.count { crystalCount(it.id) > 0 }

    fun currentLevel(): GameLevel = GameCatalog.LEVELS.find { it.id == level } ?: GameCatalog.LEVELS.first()
    /** Levels unlock from the best lifetime score; a high score can open multiple stages. */
    fun isLevelOpen(lv: GameLevel): Boolean = best >= lv.goal

    /** A daily course prize can be claimed once per UTC day, even after restarting the app. */
    fun canClaimDailyChallenge(todayEpochDay: Long): Boolean =
        dailyChallengeClaimEpochDay < todayEpochDay

    fun canClaimDaily(todayEpochDay: Long): Boolean = lastClaimEpochDay < todayEpochDay

    fun nextDailyDayIndex(todayEpochDay: Long): Int {
        if (lastClaimEpochDay < 0L) return 0
        if (lastClaimEpochDay >= todayEpochDay) return ((dailyStreak - 1).coerceAtLeast(0)) % GameCatalog.DAILY_REWARDS.size
        // Consecutive day continues streak; missed day resets back to Day 1
        return if (todayEpochDay - lastClaimEpochDay == 1L) {
            dailyStreak % GameCatalog.DAILY_REWARDS.size
        } else {
            0
        }
    }


    fun activeCharacterName(): String {
        customCharacters.find { it.id == skin }?.let { return it.name }
        return GameCatalog.allSkins(hasCustomSkin).find { it.id == skin }?.name ?: "Puff"
    }
}

/**
 * Result of settling one daily reward claim. A rejected claim returns the original save
 * unchanged, making the once-per-day rule easy to verify independently of UI timing.
 */
data class DailyRewardClaimResult(
    val save: SaveData,
    val claimed: Boolean,
    val reward: DailyRewardDef? = null,
    val prizeCharacterName: String? = null
)

/** Applies the current streak reward exactly once for the supplied local epoch day. */
fun SaveData.claimDailyReward(todayEpochDay: Long): DailyRewardClaimResult {
    if (!canClaimDaily(todayEpochDay)) {
        return DailyRewardClaimResult(save = this, claimed = false)
    }

    val dayIndex = nextDailyDayIndex(todayEpochDay).coerceIn(0, GameCatalog.DAILY_REWARDS.lastIndex)
    val reward = GameCatalog.DAILY_REWARDS[dayIndex]
    val nextStreak = if (lastClaimEpochDay >= 0L && todayEpochDay - lastClaimEpochDay == 1L) {
        dailyStreak + 1
    } else {
        1
    }
    val prize = if (reward.day == 7) {
        customCharacters.firstOrNull { it.asPrize && !it.unlocked }
    } else null
    // The jackpot card advertises both the Gold skin and the optional custom-character prize.
    // Grant both so the displayed reward never promises an item the claim silently omits.
    val nextSkins = reward.bonusSkinId?.let { id -> if (id !in skins) skins + id else skins } ?: skins
    val nextCharacters = if (prize == null) customCharacters else {
        customCharacters.map { character ->
            if (character.id == prize.id) character.copy(unlocked = true) else character
        }
    }
    val updated = copy(
        gems = gems + reward.gems,
        crowns = crowns + reward.crowns,
        skins = nextSkins,
        customCharacters = nextCharacters,
        dailyStreak = nextStreak,
        lastClaimEpochDay = todayEpochDay
    )
    return DailyRewardClaimResult(updated, claimed = true, reward = reward, prizeCharacterName = prize?.name)
}

/** Result of collecting one candy crystal during a run. */
data class CrystalCollectResult(
    val save: SaveData,
    val crystal: CandyCrystalDef,
    /** Gems actually awarded: type reward plus any crystal-character trait bonus. */
    val gemsAwarded: Int,
    val characterBonus: Int,
    val firstOfType: Boolean,
    val newCount: Int
)

/**
 * Collects one candy crystal by id: bumps its persistent collection count
 * and awards its gem reward, plus the equipped crystal-gummy character's
 * trait bonus when one is equipped. Unknown ids return null and change
 * nothing, so a stale pickup can never corrupt the collection or wallet.
 */
fun SaveData.collectCandyCrystal(crystalId: String): CrystalCollectResult? {
    val crystal = GameCatalog.candyCrystalById(crystalId) ?: return null
    val bonus = GameCatalog.crystalCharacterById(skin)?.crystalBonus ?: 0
    val previous = crystalCount(crystalId)
    val nextCount = previous + 1
    val awarded = crystal.gemReward + bonus
    return CrystalCollectResult(
        save = copy(
            gems = gems + awarded,
            candyCrystals = candyCrystals + (crystalId to nextCount)
        ),
        crystal = crystal,
        gemsAwarded = awarded,
        characterBonus = bonus,
        firstOfType = previous == 0,
        newCount = nextCount
    )
}

/** Result of settling one completed run against lifetime progression. */
data class RunProgressResult(
    val save: SaveData,
    val newlyUnlockedLevel: GameLevel?
)

/**
 * Applies a completed run without ever reducing lifetime or per-level records.
 * Unlocks are based on the previous and new lifetime best, not the currently
 * selected level, so replaying an earlier stage cannot close later stages.
 */
fun SaveData.recordRunProgress(
    finalScore: Int,
    comboStreak: Int,
    epochDay: Long = System.currentTimeMillis() / 86_400_000L
): RunProgressResult {
    val safeScore = finalScore.coerceAtLeast(0)
    val newBest = maxOf(best, safeScore)
    val currentIndex = currentLevel().index
    val newlyUnlocked = GameCatalog.LEVELS.lastOrNull { level ->
        level.goal > best && level.goal <= newBest && level.index > currentIndex
    }
    val nextLevelBest = levelBest.toMutableMap()
    if (safeScore > (nextLevelBest[level] ?: 0)) nextLevelBest[level] = safeScore
    val updated = copy(
        best = newBest,
        // Long math so a huge high score can never overflow crowns negative
        // and break progression/level unlocks.
        crowns = (crowns.toLong() + safeScore / 10).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
        levelBest = nextLevelBest,
        bestStreak = maxOf(bestStreak, comboStreak.coerceAtLeast(0)),
        level = newlyUnlocked?.id ?: level,
        localLeaderboard = RushFeatures.insertLeaderboard(
            localLeaderboard,
            LeaderboardEntry(safeScore, level, epochDay, rushMode)
        )
    )
    val equippedCompanionKey = pet.removePrefix("pet_companion_").takeIf { pet.startsWith("pet_companion_") && CompanionPuffles.isCompanionKey(it) }
    val progressed = if (equippedCompanionKey != null) updated.raiseCompanion(equippedCompanionKey, 1 + (comboStreak.coerceAtLeast(0) / 10)) else updated
    return RunProgressResult(progressed, newlyUnlocked)
}

/**
 * Chooses the newest valid save snapshot and records whether the backup must
 * be copied back into the primary slot. Kept pure so recovery policy is tested
 * without requiring an Android DataStore instance.
 */
internal data class SaveRecoveryDecision(
    val data: SaveData,
    val restoreBackup: Boolean
)

internal fun chooseSaveRecovery(primary: SaveData?, backup: SaveData?): SaveRecoveryDecision =
    when {
        primary != null -> SaveRecoveryDecision(primary, restoreBackup = false)
        backup != null -> SaveRecoveryDecision(backup, restoreBackup = true)
        else -> SaveRecoveryDecision(SaveData(), restoreBackup = false)
    }

class SaveRepository(private val context: Context) {
    private val saveKey = stringPreferencesKey("save_json_v2")
    private val backupSaveKey = stringPreferencesKey("save_json_backup_v2")
    private val customSkinFile: File get() = File(context.filesDir, "custom_uv_skin.png")
    private val charsDir: File
        get() = File(context.filesDir, "custom_chars").apply { if (!exists()) mkdirs() }

    suspend fun load(): SaveData = withContext(Dispatchers.IO) {
        val prefs = context.candyDataStore.data.first()
        val raw = prefs[saveKey]
        val backupRaw = prefs[backupSaveKey]
        val primary = raw?.takeIf { it.isNotBlank() }?.let(::parseJson)
        val backup = backupRaw?.takeIf { it.isNotBlank() }?.let(::parseJson)
        val recovery = chooseSaveRecovery(primary, backup)

        // If the latest snapshot is malformed, restore the last known-good snapshot instead
        // of silently treating the player as a brand-new account.
        if (recovery.restoreBackup && backupRaw != null) {
            context.candyDataStore.edit { stored -> stored[saveKey] = backupRaw }
        }
        sanitize(recovery.data)
    }

    /**
     * Claims a daily reward inside one DataStore transaction. The day check and wallet/streak
     * update must share the same edit block so two rapid taps or concurrent callers cannot
     * both grant the same day's prize from stale in-memory snapshots.
     */
    suspend fun claimDailyReward(todayEpochDay: Long): DailyRewardClaimResult = withContext(Dispatchers.IO) {
        var result = DailyRewardClaimResult(SaveData(), claimed = false)
        context.candyDataStore.edit { prefs ->
            val primaryRaw = prefs[saveKey]
            val backupRaw = prefs[backupSaveKey]
            val primary = primaryRaw?.takeIf { it.isNotBlank() }?.let(::parseJson)
            val backup = backupRaw?.takeIf { it.isNotBlank() }?.let(::parseJson)
            val current = sanitize(chooseSaveRecovery(primary, backup).data)
            val claim = current.claimDailyReward(todayEpochDay)
            result = claim
            if (claim.claimed) {
                val next = sanitize(claim.save)
                val previousSnapshot = when {
                    primary != null -> primaryRaw
                    backup != null -> backupRaw
                    else -> toJson(current)
                }
                if (!previousSnapshot.isNullOrBlank()) prefs[backupSaveKey] = previousSnapshot
                prefs[saveKey] = toJson(next)
                result = claim.copy(save = next)
            }
        }
        result
    }

    suspend fun save(data: SaveData) = withContext(Dispatchers.IO) {
        val clean = sanitize(data)
        val json = toJson(clean)
        context.candyDataStore.edit { prefs ->
            val previous = prefs[saveKey]
            val previousIsValid = previous?.takeIf { it.isNotBlank() }?.let(::parseJson) != null
            if (previousIsValid) {
                prefs[backupSaveKey] = previous!!
            } else if (prefs[backupSaveKey].isNullOrBlank()) {
                // Seed a recovery point on the first successful save.
                prefs[backupSaveKey] = json
            }
            prefs[saveKey] = json
        }
    }

    suspend fun saveCustomSkinBitmap(bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            FileOutputStream(customSkinFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun loadCustomSkinBitmap(): Bitmap? = withContext(Dispatchers.IO) {
        if (!customSkinFile.exists()) return@withContext null
        runCatching { BitmapFactory.decodeFile(customSkinFile.absolutePath) }.getOrNull()
    }

    suspend fun saveCharacterTexture(id: String, bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        val fileName = "${id}_tex.png"
        val target = File(charsDir, fileName)
        val ok = runCatching {
            FileOutputStream(target).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        }.getOrDefault(false)
        if (ok) fileName else null
    }

    suspend fun loadCharacterTexture(fileName: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (fileName.isNullOrBlank()) return@withContext null
        val target = File(charsDir, fileName)
        if (!target.exists()) return@withContext null
        runCatching { BitmapFactory.decodeFile(target.absolutePath) }.getOrNull()
    }

    private fun customCharSkinFile(id: String): File = File(charsDir, "${id}_custom.png")

    /** The Lab skin of one model, kept in that model's own UV space. */
    suspend fun saveCharacterCustomSkin(id: String, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            FileOutputStream(customCharSkinFile(id)).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun loadCharacterCustomSkin(id: String): Bitmap? = withContext(Dispatchers.IO) {
        val target = customCharSkinFile(id)
        if (!target.exists()) return@withContext null
        runCatching { BitmapFactory.decodeFile(target.absolutePath) }.getOrNull()
    }

    suspend fun saveCharacterMesh(id: String, mesh: MeshData): String? = withContext(Dispatchers.IO) {
        val fileName = "${id}_mesh.cmesh"
        val target = File(charsDir, fileName)
        val ok = runCatching {
            DataOutputStream(BufferedOutputStream(FileOutputStream(target))).use { dos ->
                dos.writeInt(0x434D5348) // 'CMSH'
                dos.writeInt(mesh.vertices.size)
                dos.writeInt(mesh.indices.size)
                for (f in mesh.vertices) dos.writeFloat(f)
                for (idx in mesh.indices) dos.writeInt(idx)
            }
            true
        }.getOrDefault(false)
        if (ok) fileName else null
    }

    suspend fun loadCharacterMesh(fileName: String?): MeshData? = withContext(Dispatchers.IO) {
        if (fileName.isNullOrBlank()) return@withContext null
        val target = File(charsDir, fileName)
        if (!target.exists()) return@withContext null
        runCatching {
            DataInputStream(BufferedInputStream(FileInputStream(target))).use { dis ->
                val magic = dis.readInt()
                if (magic != 0x434D5348) return@runCatching null
                val vLen = dis.readInt()
                val iLen = dis.readInt()
                if (vLen <= 0 || vLen > 8_000_000 || iLen <= 0 || iLen > 8_000_000) return@runCatching null
                val verts = FloatArray(vLen)
                for (i in 0 until vLen) verts[i] = dis.readFloat()
                val inds = IntArray(iLen)
                for (i in 0 until iLen) inds[i] = dis.readInt()
                MeshData(verts, inds)
            }
        }.getOrNull()
    }

    suspend fun deleteCharacterAssets(character: CustomCharacterDef) = withContext(Dispatchers.IO) {
        character.meshFile?.let { runCatching { File(charsDir, it).delete() } }
        character.texFile?.let { runCatching { File(charsDir, it).delete() } }
        runCatching { customCharSkinFile(character.id).delete() }
    }

    /** True for a skin that belongs to one custom model, such as "char_donut3::galaxy". */
    private fun isCharacterSkin(key: String, characterIds: Set<String>, skins: Set<String>): Boolean {
        val parts = key.split("::")
        return parts.size == 2 && parts[0] in characterIds && parts[1] in skins
    }

    private fun sanitize(input: SaveData): SaveData {
        val hasCustom = input.hasCustomSkin && customSkinFile.exists()
        val knownSkins = GameCatalog.allSkins(hasCustom).map { it.id }.toSet()
        val validChars = input.customCharacters.filter { ch ->
            val meshOk = ch.meshFile == null || File(charsDir, ch.meshFile).exists()
            val texOk = ch.texFile == null || File(charsDir, ch.texFile).exists()
            meshOk && texOk
        }.map { ch ->
            val open = if (!ch.unlocked && ch.unlockType == UnlockRuleType.UNLOCKED) ch.copy(unlocked = true) else ch
            if (open.skin in knownSkins) open else open.copy(skin = "")
        }
        val knownCustomCharIds = validChars.filter { it.unlocked }.map { it.id }.toSet()
        val knownTrails = GameCatalog.TRAILS.map { it.id }.toSet()

        val allCharIds = validChars.map { it.id }.toSet()
        val skins = (input.skins.filter { it in knownSkins || isCharacterSkin(it, allCharIds, knownSkins) } +
            listOf("puff", "plush")).distinct()
        val trails = (input.trails.filter { it in knownTrails } + "none").distinct()
        val skin = if (input.skin in knownSkins || input.skin in knownCustomCharIds) input.skin else "puff"
        val trail = if (input.trail in knownTrails) input.trail else "none"
        val maker = if (GameCatalog.MAKER_SKINS.any { it.id == input.maker } || (input.maker == "custom" && hasCustom)) input.maker else ""

        val world = input.world.filter { tag ->
            val parts = tag.split(":")
            if (parts.size != 2) return@filter false
            when (parts[0]) {
                "sky" -> GameCatalog.WORLD_SKY.any { it.id == parts[1] }
                "coin" -> GameCatalog.WORLD_COIN.any { it.id == parts[1] }
                "gem" -> GameCatalog.WORLD_GEM.any { it.id == parts[1] }
                else -> false
            }
        }

        val sky = if (GameCatalog.WORLD_SKY.any { it.id == input.sky }) input.sky else "pastel"
        val coin = if (GameCatalog.WORLD_COIN.any { it.id == input.coin }) input.coin else "star"
        val gem = if (GameCatalog.WORLD_GEM.any { it.id == input.gem }) input.gem else "spark"

        val validLevel = GameCatalog.LEVELS.firstOrNull { it.id == input.level && input.best >= it.goal }
            ?: GameCatalog.LEVELS.firstOrNull { input.best >= it.goal }
            ?: GameCatalog.LEVELS.first()

        return input.copy(
            skins = skins,
            trails = trails,
            skin = skin,
            trail = trail,
            maker = maker,
            hasCustomSkin = hasCustom,
            madeSkinPattern = input.madeSkinPattern.takeIf { id ->
                hasCustom && GameCatalog.LAB_PATTERNS.any { it.id == id }
            } ?: "",
            madeSkinRepeat = input.madeSkinRepeat.coerceIn(1, 6),
            world = world,
            sky = sky,
            coin = coin,
            gem = gem,
            level = validLevel.id,
            musicVolume = input.musicVolume.coerceIn(0f, 1f),
            customCharacters = validChars,
            candyCrystals = input.candyCrystals.filterKeys { id ->
                GameCatalog.candyCrystalById(id) != null
            }.mapValues { it.value.coerceAtLeast(0) }.filterValues { it > 0 },
            companionFriendship = input.companionFriendship.filterKeys { id ->
                CompanionPuffles.isCompanionKey(id)
            }.mapValues { it.value.coerceIn(0, PuffleGlitch.MAX_FRIENDSHIP) }.filterValues { it > 0 },
            youngCompanions = input.youngCompanions.filter { CompanionPuffles.isCompanionKey(it) }.distinct(),
            masteredCompanions = input.masteredCompanions.filter { CompanionPuffles.isCompanionKey(it) }.distinct(),
            candyTreats = input.candyTreats.coerceAtLeast(0),
            companionInstances = input.companionInstances.filter { CompanionPuffles.isCompanionKey(it.companionKey) && it.instanceId.isNotBlank() }.distinctBy { it.instanceId }.map { it.copy(friendship = it.friendship.coerceIn(0, PuffleGlitch.MAX_FRIENDSHIP)) },
            localLeaderboard = input.localLeaderboard
                .filter { it.score > 0 }
                .sortedByDescending { it.score }
                .take(RushFeatures.LEADERBOARD_LIMIT)
        )
    }

    private fun parseJson(raw: String): SaveData? = runCatching {
        val obj = JSONObject(raw)
        val skins = obj.optJSONArray("skins").toStringList()
        val trails = obj.optJSONArray("trails").toStringList()
        val pets = obj.optJSONArray("pets").toStringList()
        val world = obj.optJSONArray("world").toStringList()
        val levelBestObj = obj.optJSONObject("levelBest")
        val levelBest = mutableMapOf<String, Int>()
        if (levelBestObj != null) {
            val keys = levelBestObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                levelBest[k] = levelBestObj.optInt(k, 0)
            }
        }
        val crystalsObj = obj.optJSONObject("candyCrystals")
        val candyCrystals = mutableMapOf<String, Int>()
        if (crystalsObj != null) {
            val crystalKeys = crystalsObj.keys()
            while (crystalKeys.hasNext()) {
                val id = crystalKeys.next()
                val count = crystalsObj.optInt(id, 0)
                if (GameCatalog.candyCrystalById(id) != null && count > 0) {
                    candyCrystals[id] = count
                }
            }
        }
        val friendshipObj = obj.optJSONObject("companionFriendship")
        val companionFriendship = mutableMapOf<String, Int>()
        if (friendshipObj != null) {
            val fKeys = friendshipObj.keys()
            while (fKeys.hasNext()) {
                val id = fKeys.next()
                val pts = friendshipObj.optInt(id, 0)
                if (CompanionPuffles.isCompanionKey(id) && pts > 0) {
                    companionFriendship[id] = pts.coerceAtMost(PuffleGlitch.MAX_FRIENDSHIP)
                }
            }
        }
        val youngCompanions = obj.optJSONArray("youngCompanions").toStringList()
            .filter { CompanionPuffles.isCompanionKey(it) }.distinct()
        val masteredCompanions = obj.optJSONArray("masteredCompanions").toStringList()
            .filter { CompanionPuffles.isCompanionKey(it) }.distinct()
        val instancesArray = obj.optJSONArray("companionInstances")
        val parsedInstances = mutableListOf<CompanionInstance>()
        if (instancesArray != null) {
            for (i in 0 until instancesArray.length()) {
                val item = instancesArray.optJSONObject(i) ?: continue
                val key = item.optString("companionKey")
                val id = item.optString("instanceId")
                if (CompanionPuffles.isCompanionKey(key) && id.isNotBlank()) parsedInstances.add(CompanionInstance(id, key, item.optInt("friendship", 0).coerceIn(0, PuffleGlitch.MAX_FRIENDSHIP), item.optBoolean("mastered", false)))
            }
        } else {
            // Legacy key-based saves represented at most one individual; never invent a duet pair.
            youngCompanions.forEach { key -> parsedInstances.add(CompanionInstance("legacy-young_" + key, key)) }
            companionFriendship.filterKeys { it !in youngCompanions }.forEach { (key, points) -> parsedInstances.add(CompanionInstance("legacy-raised_" + key, key, points)) }
        }
        val charsArr = obj.optJSONArray("customCharacters")
        val chars = mutableListOf<CustomCharacterDef>()
        if (charsArr != null) {
            for (i in 0 until charsArr.length()) {
                val co = charsArr.optJSONObject(i) ?: continue
                val id = co.optString("id")
                if (id.isBlank()) continue
                val kind = runCatching { CustomModelKind.valueOf(co.optString("modelKind")) }.getOrDefault(CustomModelKind.PUFF_BASE)
                val unlockType = runCatching { UnlockRuleType.valueOf(co.optString("unlockType")) }.getOrDefault(UnlockRuleType.UNLOCKED)
                chars.add(
                    CustomCharacterDef(
                        id = id,
                        name = co.optString("name", "Custom Bro"),
                        modelKind = kind,
                        meshFile = co.optString("meshFile").ifBlank { null },
                        texFile = co.optString("texFile").ifBlank { null },
                        accentColor = co.optInt("accentColor", 0xB07CF0),
                        unlockType = unlockType,
                        unlockTarget = co.optInt("unlockTarget", 0),
                        unlocked = co.optBoolean("unlocked", true),
                        asPrize = co.optBoolean("asPrize", false),
                        skin = co.optString("skin", ""),
                        eyeData = floatList(co.optJSONArray("eyes"))
                    )
                )
            }
        }
        SaveData(
            best = obj.optInt("best", 0),
            crowns = obj.optInt("crowns", 0),
            gems = obj.optInt("gems", 0),
            skins = skins,
            trails = trails,
            skin = obj.optString("skin", "puff"),
            trail = obj.optString("trail", "none"),
            pets = (pets.filter { id -> GameCatalog.PETS.any { it.id == id } } + "pet_puffle").distinct(),
            pet = obj.optString("pet", "pet_puffle").takeIf { id -> GameCatalog.PETS.any { it.id == id } } ?: "pet_puffle",
            maker = obj.optString("maker", ""),
            hasCustomSkin = obj.optBoolean("hasCustomSkin", false),
            madeSkinPattern = obj.optString("madeSkinPattern", ""),
            madeSkinRepeat = obj.optInt("madeSkinRepeat", 3),
            world = world,
            sky = obj.optString("sky", "pastel"),
            coin = obj.optString("coin", "star"),
            gem = obj.optString("gem", "spark"),
            level = obj.optString("level", "lv1"),
            levelBest = levelBest,
            customCharacters = chars,
            soundEnabled = obj.optBoolean("soundEnabled", true),
            musicEnabled = obj.optBoolean("musicEnabled", true),
            musicVolume = obj.optDouble("musicVolume", 0.65).toFloat().coerceIn(0f, 1f),
            dailyStreak = obj.optInt("dailyStreak", 0),
            lastClaimEpochDay = obj.optLong("lastClaimEpochDay", -1L),
            bestStreak = obj.optInt("bestStreak", 0),
            dailyChallengeClaimEpochDay = obj.optLong("dailyChallengeClaimEpochDay", -1L),
            candyCrystals = candyCrystals,
            companionFriendship = companionFriendship,
            youngCompanions = youngCompanions,
            masteredCompanions = masteredCompanions,
            candyTreats = obj.optInt("candyTreats", 0).coerceAtLeast(0),
            companionInstances = parsedInstances,
            localLeaderboard = parseLeaderboard(obj.optJSONArray("localLeaderboard")),
            luckyDropEpochDay = obj.optLong("luckyDropEpochDay", -1L),
            rushMode = obj.optBoolean("rushMode", false),
            firstPlayedEpochDay = obj.optLong("firstPlayedEpochDay", -1L),
            lastPlayedEpochDay = obj.optLong("lastPlayedEpochDay", -1L),
            daysPlayed = obj.optInt("daysPlayed", 0).coerceAtLeast(0),
            openCount = obj.optInt("openCount", 0).coerceAtLeast(0),
            playStreakDays = obj.optInt("playStreakDays", 0).coerceAtLeast(0),
            longestPlayStreakDays = obj.optInt("longestPlayStreakDays", 0).coerceAtLeast(0),
            totalPlayTimeSec = obj.optLong("totalPlayTimeSec", 0L).coerceAtLeast(0L)
        )
    }.getOrNull()

    private fun toJson(data: SaveData): String {
        val obj = JSONObject()
        obj.put("best", data.best)
        obj.put("crowns", data.crowns)
        obj.put("gems", data.gems)
        obj.put("skins", JSONArray(data.skins))
        obj.put("trails", JSONArray(data.trails))
        obj.put("skin", data.skin)
        obj.put("trail", data.trail)
        obj.put("pets", JSONArray(data.pets))
        obj.put("pet", data.pet)
        obj.put("maker", data.maker)
        obj.put("hasCustomSkin", data.hasCustomSkin)
        obj.put("madeSkinPattern", data.madeSkinPattern)
        obj.put("madeSkinRepeat", data.madeSkinRepeat)
        obj.put("world", JSONArray(data.world))
        obj.put("sky", data.sky)
        obj.put("coin", data.coin)
        obj.put("gem", data.gem)
        obj.put("level", data.level)
        obj.put("soundEnabled", data.soundEnabled)
        obj.put("musicEnabled", data.musicEnabled)
        obj.put("musicVolume", data.musicVolume.coerceIn(0f, 1f).toDouble())
        obj.put("dailyStreak", data.dailyStreak)
        obj.put("lastClaimEpochDay", data.lastClaimEpochDay)
        obj.put("bestStreak", data.bestStreak)
        obj.put("dailyChallengeClaimEpochDay", data.dailyChallengeClaimEpochDay)
        val crystalsJson = JSONObject()
        data.candyCrystals.forEach { (id, count) ->
            if (GameCatalog.candyCrystalById(id) != null && count > 0) crystalsJson.put(id, count)
        }
        obj.put("candyCrystals", crystalsJson)
        val friendshipJson = JSONObject()
        data.companionFriendship.forEach { (id, pts) ->
            if (CompanionPuffles.isCompanionKey(id) && pts > 0) {
                friendshipJson.put(id, pts.coerceAtMost(PuffleGlitch.MAX_FRIENDSHIP))
            }
        }
        obj.put("companionFriendship", friendshipJson)
        obj.put("youngCompanions", JSONArray(data.youngCompanions.filter { CompanionPuffles.isCompanionKey(it) }.distinct()))
        obj.put("masteredCompanions", JSONArray(data.masteredCompanions.filter { CompanionPuffles.isCompanionKey(it) }.distinct()))
        obj.put("candyTreats", data.candyTreats.coerceAtLeast(0))
        val instancesJson = JSONArray()
        data.companionInstances.forEach { instance ->
            if (CompanionPuffles.isCompanionKey(instance.companionKey) && instance.instanceId.isNotBlank()) instancesJson.put(JSONObject().apply {
                put("instanceId", instance.instanceId); put("companionKey", instance.companionKey)
                put("friendship", instance.friendship.coerceIn(0, PuffleGlitch.MAX_FRIENDSHIP)); put("mastered", instance.mastered)
            })
        }
        obj.put("companionInstances", instancesJson)
        val boardJson = JSONArray()
        data.localLeaderboard.take(RushFeatures.LEADERBOARD_LIMIT).forEach { entry ->
            boardJson.put(JSONObject().apply {
                put("score", entry.score); put("levelId", entry.levelId)
                put("epochDay", entry.epochDay); put("rushMode", entry.rushMode)
            })
        }
        obj.put("localLeaderboard", boardJson)
        obj.put("luckyDropEpochDay", data.luckyDropEpochDay)
        obj.put("rushMode", data.rushMode)
        obj.put("firstPlayedEpochDay", data.firstPlayedEpochDay)
        obj.put("lastPlayedEpochDay", data.lastPlayedEpochDay)
        obj.put("daysPlayed", data.daysPlayed)
        obj.put("openCount", data.openCount)
        obj.put("playStreakDays", data.playStreakDays)
        obj.put("longestPlayStreakDays", data.longestPlayStreakDays)
        obj.put("totalPlayTimeSec", data.totalPlayTimeSec)
        val lb = JSONObject()
        data.levelBest.forEach { (k, v) -> lb.put(k, v) }
        obj.put("levelBest", lb)
        val charsArr = JSONArray()
        for (c in data.customCharacters) {
            val co = JSONObject()
            co.put("id", c.id)
            co.put("name", c.name)
            co.put("modelKind", c.modelKind.name)
            co.put("meshFile", c.meshFile ?: "")
            co.put("texFile", c.texFile ?: "")
            co.put("accentColor", c.accentColor)
            co.put("unlockType", c.unlockType.name)
            co.put("unlockTarget", c.unlockTarget)
            co.put("unlocked", c.unlocked)
            co.put("asPrize", c.asPrize)
            co.put("skin", c.skin)
            if (c.eyeData.isNotEmpty()) {
                val eyes = JSONArray()
                c.eyeData.forEach { eyes.put(it.toDouble()) }
                co.put("eyes", eyes)
            }
            charsArr.put(co)
        }
        obj.put("customCharacters", charsArr)
        return obj.toString()
    }

    private fun parseLeaderboard(arr: JSONArray?): List<LeaderboardEntry> {
        if (arr == null) return emptyList()
        val out = mutableListOf<LeaderboardEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val score = o.optInt("score", 0)
            if (score <= 0) continue
            out.add(LeaderboardEntry(score, o.optString("levelId", "lv1"), o.optLong("epochDay", -1L), o.optBoolean("rushMode", false)))
        }
        return out.sortedByDescending { it.score }.take(RushFeatures.LEADERBOARD_LIMIT)
    }

    private fun floatList(arr: JSONArray?): List<Float> {
        if (arr == null) return emptyList()
        val out = ArrayList<Float>(arr.length())
        for (i in 0 until arr.length()) {
            out.add(arr.optDouble(i, 0.0).toFloat())
        }
        return out
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val out = ArrayList<String>(length())
        for (i in 0 until length()) {
            out.add(optString(i))
        }
        return out
    }
}
