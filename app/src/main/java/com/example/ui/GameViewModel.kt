package com.example.ui

import android.app.Application
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.core.graphics.scale
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.CandyAudio
import com.example.data.CustomCharacterDef
import com.example.data.CustomModelKind
import com.example.data.GameCatalog
import com.example.data.GameMode
import com.example.data.RecolorMode
import com.example.data.SkinDef
import com.example.data.SaveData
import com.example.data.canClaimLuckyDrop
import com.example.data.claimDailyReward
import com.example.data.claimLuckyDrop
import com.example.data.recordAppOpen
import com.example.data.SaveRepository
import com.example.data.CompanionPuffles
import com.example.data.PuffleGlitch
import com.example.data.ShopCategory
import com.example.data.purchaseCompanionCopy
import com.example.data.purchaseShopItem
import com.example.data.UnlockRuleType
import com.example.engine.CandyRushEngine
import com.example.engine.CandyRushGLRenderer
import com.example.engine.EngineEventListener
import com.example.engine.HudSnapshot
import com.example.engine.MakerPreviewGLRenderer
import com.example.graphics.GltfMeshLoader
import com.example.graphics.HeroEye
import com.example.graphics.ImageTo3DGenerator
import com.example.graphics.LoadedGltfHero
import com.example.graphics.PatternLabPainter
import com.example.graphics.TexturePainter
import com.example.graphics.UvLayoutPainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicLong

enum class ShopTab { SKINS, TRAILS, PETS, WORLD, MAKER }
enum class LabSourceMode { PUFF_UV, PATTERN_LAB, MODEL_3D, FROM_IMAGE }

/** The viewer id of the Puff Bro model, next to the ids of the custom models. */
private const val VIEWER_PUFF = "puff"

@Immutable
data class CandyUiState(
    val save: SaveData = SaveData(),
    val hud: HudSnapshot = HudSnapshot(),
    val shopOpen: Boolean = false,
    val shopTab: ShopTab = ShopTab.SKINS,
    val levelsOpen: Boolean = false,
    val walletShakeTick: Int = 0,
    val toastMessage: String? = null,
    val toastTick: Int = 0,
    val makerSelection: String = "original",
    val makerColorHex: Int = 0xFFB07CF0.toInt(),
    val makerUploadedAlbedo: Boolean = false,
    val makerUploadedRough: Boolean = false,
    val makerStatus: String = "Using the game puff texture.",
    val makerThumbs: Map<String, Bitmap> = emptyMap(),
    val skinThumbs: Map<String, Bitmap> = emptyMap(),
    val customCharThumbs: Map<String, Bitmap> = emptyMap(),
    /** The custom model whose own skins are open in the shop, or null. */
    val skinCharId: String? = null,
    val charSkinThumbs: Map<String, Bitmap> = emptyMap(),
    /** The model the 3D viewer shows: "puff", a custom model id, or null for the lab preview. */
    val viewerCharId: String? = null,
    /** True when the 3D viewer panel is open in the shop, from a model card. */
    val viewerOpen: Boolean = false,
    /** The Puff Bro skin the viewer shows, or null for the skin you wear now. */
    val viewerPuffSkin: String? = null,
    val viewerSkinThumbs: Map<String, Bitmap> = emptyMap(),
    val trailThumbs: Map<String, Bitmap> = emptyMap(),
    val worldThumbs: Map<String, Bitmap> = emptyMap(),
    val plushThumb: Bitmap? = null,
    val skyThumb: Bitmap? = null,
    // Character Lab state
    val labSourceMode: LabSourceMode = LabSourceMode.PUFF_UV,
    val labCharacterName: String = "My Candy Bro",
    val labModelLoadedName: String? = null,
    /** How the skin image wraps the imported model: its own UVs, a box, a ball, a tube or the front. */
    val labUvMode: GltfMeshLoader.UvMode = GltfMeshLoader.UvMode.AUTO,
    /** True when the image is turned upside down on the model. */
    val labFlipV: Boolean = false,
    val labImageSourceLoaded: Boolean = false,
    val labImageStyle: CustomModelKind = CustomModelKind.IMAGE_3D_RELIEF,
    val labUnlockType: UnlockRuleType = UnlockRuleType.UNLOCKED,
    val labUnlockTarget: Int = 500,
    /** True when the next created skin also becomes the daily and Plinko prize. */
    val labAsPrize: Boolean = false,
    val labKeepOriginalTexture: Boolean = true,
    val labKeepModelEyes: Boolean = true,
    /** How the skin colour is made from the image: fur, colorize or duotone. */
    val labRecolorMode: RecolorMode = RecolorMode.FUR,
    /** How strong the colour is, from 0.25 (light) to 1.50 (strong). */
    val labTintStrength: Float = 1f,
    /** True when the model wears two colours at once: a top colour and a bottom colour. */
    val labTwoTone: Boolean = false,
    val labTopColor: Int = 0xFFB07CF0.toInt(),
    val labBottomColor: Int = 0xFFFF5C8A.toInt(),
    /** False when the loaded 3D model has no eye features, so the eye option is hidden. */
    val labModelHasEyes: Boolean = true,
    /** The custom character being re-skinned in the lab, or null when the lab creates a new one. */
    val labEditingCharId: String? = null,
    /** The model the Lab skin tools paint: "puff", a model id, or null for none. */
    val labSkinTargetId: String? = null,
    /** The whole UV set of the model the Lab shows, over its own texture. */
    val labUvMap: Bitmap? = null,
    /** True when the UV picture is open in the Lab. */
    val labUvMapOpen: Boolean = false,
    /** The name of the model whose UV map is open. */
    val labUvMapLabel: String? = null,
    // 2D Pattern Lab state
    val patternId: String = "lilac_fur",
    val patternCategory: String = "All",
    val patternTileRepeat: Int = 1,
    val patternBumpEnabled: Boolean = true,
    val patternSpinEnabled: Boolean = true,
    val patternKeepEyes: Boolean = true,
    val patternThumbs: Map<String, Bitmap> = emptyMap(),
    // Candy-static grotto state
    val grottoOpen: Boolean = false,
    // Daily awards state
    val dailyOpen: Boolean = false,
    val dailyClaimable: Boolean = false,
    val dailyNextDayIndex: Int = 0,
    // Quit menu state
    val quitMenuOpen: Boolean = false,
    val levelsFromQuit: Boolean = false
)

class GameViewModel(application: Application) : AndroidViewModel(application), EngineEventListener {

    private val repo = SaveRepository(application)
    // Serialize asynchronous save requests and discard stale snapshots so a slower older write
    // can never overwrite a newer purchase, reward, or progression update.
    private val saveWriteMutex = Mutex()
    private val saveRevision = AtomicLong(0L)
    val audio = CandyAudio(application)
    val engine = CandyRushEngine(audio, this)
    val glRenderer = CandyRushGLRenderer(application, engine)
    val makerPreviewRenderer = MakerPreviewGLRenderer(application)

    private val _uiState = MutableStateFlow(CandyUiState())
    val uiState: StateFlow<CandyUiState> = _uiState.asStateFlow()

    private var baseAlbedoBitmap: Bitmap? = null
    private var plushPhotoBitmap: Bitmap? = null
    private var uploadedAlbedoBitmap: Bitmap? = null
    /** The uploaded texture with the eyes of the textured model drawn on top. */
    private var uploadedAlbedoWithEyes: Bitmap? = null
    /** The model texture that the cached eyes came from. */
    private var stampedFromModel: Bitmap? = null
    private var uploadedRoughBitmap: Bitmap? = null
    private var customSkinBitmap: Bitmap? = null

    private var importedModelHero: LoadedGltfHero? = null
    private var image3DSourceBitmap: Bitmap? = null
    private var image3DHero: LoadedGltfHero? = null

    private var shopOpenedFromPause = false
    private var shopWasPlaying = false
    private var toastJob: kotlinx.coroutines.Job? = null
    /** Counts preview paints, so a slow load never paints over a newer one. */
    private var labPreviewToken = 0

    init {
        viewModelScope.launch {
            // Stats: count this app open/login once per launch, persist it,
            // and keep every existing save field untouched.
            val loadedSave = seedBuiltInCharacters(repo.load())
                .recordAppOpen(currentLocalEpochDay())
            persistSave(loadedSave)
            customSkinBitmap = repo.loadCustomSkinBitmap()
            val baseBmp = withContext(Dispatchers.IO) {
                TexturePainter.loadAssetBitmap(application, "model2/baseColor_1.jpg")
            }
            val plushBmp = withContext(Dispatchers.IO) {
                TexturePainter.loadAssetBitmap(application, "Gemini_Generated_Image_srk9e0srk9e0srk9.jpeg")
            }
            val skyBmp = withContext(Dispatchers.IO) {
                TexturePainter.loadAssetBitmap(application, "assets/sky.jpg")
            }
            baseAlbedoBitmap = baseBmp
            plushPhotoBitmap = plushBmp

            // Pre-generate shop thumbnails & custom character thumbnails in background
            val skinThumbs = withContext(Dispatchers.Default) {
                GameCatalog.BASE_SKINS.associate { skin ->
                    // Every skin keeps the eyes of the model, so the card shows the same look as the game.
                    // Plush Puff shows the plush picture itself, cropped so the toy fills the card.
                    val plushThumb = if (skin.id == "plush" && plushBmp != null) {
                        TexturePainter.plushCardBitmap(plushBmp, 96)
                    } else {
                        null
                    }
                    val thumb = plushThumb ?: TexturePainter.recolorSkinBitmap(baseBmp, skin, 96)
                        ?: TexturePainter.drawnFurBitmap(skin.color, 96)
                    skin.id to thumb
                }
            }
            val customThumbs = withContext(Dispatchers.IO) {
                buildMap {
                    for (ch in loadedSave.customCharacters) {
                        val bmp = repo.loadCharacterTexture(ch.texFile)
                        if (bmp != null) {
                            // A shop skin on the model shows on its card too, not only in the game.
                            val skin = GameCatalog.allSkins(loadedSave.hasCustomSkin).find { it.id == ch.skin }
                            put(ch.id, skinnedTexture(bmp, skin, ch.id, 96) ?: bmp.scale(96, 96))
                        } else {
                            put(ch.id, TexturePainter.drawnFurBitmap(ch.accentColor, 96))
                        }
                    }
                }
            }
            val trailThumbs = withContext(Dispatchers.Default) {
                GameCatalog.TRAILS.mapNotNull { tr ->
                    TexturePainter.trailPreviewBitmap(tr)?.let { tr.id to it }
                }.toMap()
            }
            val worldThumbs = withContext(Dispatchers.Default) {
                buildMap {
                    GameCatalog.WORLD_COIN.forEach { c -> put("coin:${c.id}", TexturePainter.coinBitmap(c.id)) }
                    GameCatalog.WORLD_GEM.forEach { g -> put("gem:${g.id}", TexturePainter.sparkBitmap(g.id)) }
                }
            }

            val today = currentLocalEpochDay()
            val canClaim = loadedSave.canClaimDaily(today)
            val nextIdx = loadedSave.nextDailyDayIndex(today)
            audio.setSoundState(loadedSave.soundEnabled, loadedSave.musicEnabled)
            audio.setMusicVolume(loadedSave.musicVolume)

            val patternThumbs = withContext(Dispatchers.Default) {
                GameCatalog.LAB_PATTERNS.associate { pat ->
                    val maps = PatternLabPainter.generatePattern(pat.id, 128)
                    maps.bump.recycle()
                    pat.id to maps.color
                }
            }

            _uiState.update {
                it.copy(
                    save = loadedSave,
                    makerSelection = loadedSave.maker.ifEmpty { "original" },
                    skinThumbs = skinThumbs,
                    customCharThumbs = customThumbs,
                    trailThumbs = trailThumbs,
                    worldThumbs = worldThumbs,
                    plushThumb = plushBmp,
                    skyThumb = skyBmp,
                    patternThumbs = patternThumbs,
                    dailyClaimable = canClaim,
                    dailyNextDayIndex = nextIdx,
                    dailyOpen = canClaim
                )
            }
            engine.syncSave(loadedSave, resetTheme = true)
            glRenderer.updatePickupStyles(loadedSave.coin, loadedSave.gem)
            applyHeroSkin(loadedSave)
            rebuildMakerThumbs()
        }
    }

    override fun onHudUpdated(snapshot: HudSnapshot) {
        _uiState.update { it.copy(hud = snapshot) }
    }

    override fun onRunEnded(score: Int, runGems: Int, isNewBest: Boolean) {
        val today = GameCatalog.dailyChallengeDay()
        // Use the latest UI snapshot: the engine callback may be delivered again before its
        // queued save synchronization has reached the render thread.
        val current = _uiState.value.save
        val daily = GameCatalog.dailyChallengeLevel(today)
        val earnedDailyPrize = current.currentLevel().id == daily.id &&
            score >= daily.goal &&
            current.canClaimDailyChallenge(today)
        val updated = if (earnedDailyPrize) {
            current.copy(
                gems = current.gems + 100,
                crowns = current.crowns + 5,
                dailyChallengeClaimEpochDay = today
            )
        } else current
        if (earnedDailyPrize) {
            _uiState.update { it.copy(save = updated) }
            engine.syncSave(updated)
            showToast("Daily challenge cleared! +100 gems and +5 crowns!")
            audio.sfxDailyReward()
            onVibrate(65L)
        }
        persistSave(updated)
    }

    override fun onSaveMutated(newSave: SaveData) {
        val previous = _uiState.value.save
        val newlyUnlocked = newSave.customCharacters.filter { fresh ->
            fresh.unlocked && previous.customCharacters.any { old -> old.id == fresh.id && !old.unlocked }
        }
        _uiState.update { it.copy(save = newSave) }
        newlyUnlocked.forEach { character ->
            showToast("${character.name} unlocked!")
            audio.sfxUnlock()
            onVibrate(45L)
        }
        persistSave(newSave)
    }

    override fun onVibrate(ms: Long) {
        val ctx = getApplication<Application>()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = ctx.getSystemService(Vibrator::class.java)
                @Suppress("DEPRECATION")
                v?.vibrate(ms)
            }
        }
    }

    override fun onToast(message: String) {
        showToast(message)
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message, toastTick = it.toastTick + 1) }
        toastJob = viewModelScope.launch {
            delay(2000)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    fun playUiClick() {
        audio.sfxUiClick()
    }

    /** Cycles independent audio states: both -> effects -> music -> muted -> both. */
    fun toggleSound() {
        val cur = _uiState.value.save
        val (effects, music, label) = when {
            cur.soundEnabled && cur.musicEnabled -> Triple(true, false, "Sound effects only")
            cur.soundEnabled -> Triple(false, true, "Music only")
            cur.musicEnabled -> Triple(false, false, "All sound muted")
            else -> Triple(true, true, "Music + sound effects on")
        }
        audio.setSoundState(effects, music)
        updateSaveAndSync(cur.copy(soundEnabled = effects, musicEnabled = music))
        if (effects) audio.sfxUiClick()
        showToast(label)
    }

    fun previewMusicVolume(volume: Float) {
        val safe = volume.coerceIn(0f, 1f)
        audio.setMusicVolume(safe)
        val updated = _uiState.value.save.copy(musicVolume = safe)
        _uiState.update { it.copy(save = updated) }
        engine.syncSave(updated)
    }

    fun commitMusicVolume() {
        persistSave(_uiState.value.save)
    }

    /** Music pauses while the app is in the background. */
    fun setAppVisible(visible: Boolean) {
        audio.setAppVisible(visible)
    }

    fun openDailyAwards() {
        audio.sfxUiClick()
        val cur = _uiState.value.save
        val today = currentLocalEpochDay()
        _uiState.update {
            it.copy(
                dailyOpen = true,
                dailyClaimable = cur.canClaimDaily(today),
                dailyNextDayIndex = cur.nextDailyDayIndex(today)
            )
        }
    }

    fun closeDailyAwards() {
        audio.sfxUiClick()
        _uiState.update { it.copy(dailyOpen = false) }
    }

    fun claimDailyReward() {
        viewModelScope.launch {
            val claim = repo.claimDailyReward(currentLocalEpochDay())
            if (!claim.claimed) {
                showToast("Today's reward already claimed!")
                return@launch
            }
            val reward = requireNotNull(claim.reward)
            audio.sfxDailyReward()
            onVibrate(45L)
            _uiState.update {
                it.copy(
                    save = claim.save,
                    dailyClaimable = false,
                    dailyNextDayIndex = reward.day - 1,
                    dailyOpen = false
                )
            }
            engine.syncSave(claim.save)
            val bonusSuffix = when {
                claim.prizeCharacterName != null -> " + Gold Puff + prize skin ${claim.prizeCharacterName}!"
                reward.bonusSkinId != null -> " + Gold Puff!"
                else -> ""
            }
            showToast("Day ${reward.day} Reward: +${reward.gems} ◆, +${reward.crowns} 👑$bonusSuffix")
        }
    }

    private fun currentLocalEpochDay(): Long {
        val cal = java.util.Calendar.getInstance()
        val offsetMs = cal.timeZone.getOffset(cal.timeInMillis)
        return (cal.timeInMillis + offsetMs) / 86_400_000L
    }

    /** Speed Rush: faster run, rotating biomes, bonus score. Persisted. */
    fun toggleRushMode() {
        val cur = _uiState.value.save
        val next = cur.copy(rushMode = !cur.rushMode)
        audio.sfxUiClick()
        updateSaveAndSync(next)
        showToast(if (next.rushMode) "Speed Rush ON: faster + biome rotation!" else "Speed Rush off")
    }

    /** Daily Lucky Drop minigame: one claim per day, rare variants/trails inside. */
    fun claimLuckyDrop() {
        val today = currentLocalEpochDay()
        val result = _uiState.value.save.claimLuckyDrop(today)
        if (!result.claimed) {
            showToast("Lucky Drop already claimed today - come back tomorrow!")
            return
        }
        audio.sfxDailyReward()
        onVibrate(45L)
        updateSaveAndSync(result.save)
        val prize = result.prize
        showToast(
            if (prize?.rare == true) "LUCKY DROP RARE: ${prize.label}!"
            else "Lucky Drop: ${prize?.label ?: "prize"}!"
        )
    }

    fun startGame() {
        shopOpenedFromPause = false
        shopWasPlaying = false
        _uiState.update { it.copy(dailyOpen = false) }
        closeShop()
        closeLevels()
        audio.sfxUiClick()
        engine.startGame()
    }

    fun startPlinkoRun() {
        shopOpenedFromPause = false
        shopWasPlaying = false
        _uiState.update { it.copy(dailyOpen = false) }
        closeShop()
        closeLevels()
        audio.sfxUiClick()
        engine.startPlinkoRun()
    }

    fun dropPlinkoBall() = engine.dropPlinko()
    fun togglePause() {
        audio.sfxUiClick()
        engine.togglePause()
    }
    fun pauseIfPlaying() = engine.pauseIfPlaying()

    fun returnToMenu() {
        shopOpenedFromPause = false
        shopWasPlaying = false
        _uiState.update { it.copy(shopOpen = false, levelsOpen = false, dailyOpen = false, quitMenuOpen = false) }
        audio.sfxUiClick()
        engine.returnToMenu()
    }

    fun openQuitMenu() {
        audio.sfxUiClick()
        _uiState.update { it.copy(quitMenuOpen = true) }
    }

    fun closeQuitMenu() {
        audio.sfxUiClick()
        _uiState.update { it.copy(quitMenuOpen = false) }
    }

    fun saveAndQuit(onSaved: () -> Unit) {
        engine.pauseIfPlaying()
        _uiState.update { it.copy(quitMenuOpen = false, levelsOpen = false, levelsFromQuit = false) }
        viewModelScope.launch {
            saveWriteMutex.withLock {
                // Read the latest UI snapshot after earlier queued writes have drained.
                saveRevision.incrementAndGet()
                repo.save(_uiState.value.save)
            }
            onSaved()
        }
    }

    fun openLevels(fromQuit: Boolean = false) {
        audio.sfxUiClick()
        _uiState.update { it.copy(levelsOpen = true, levelsFromQuit = fromQuit) }
    }

    fun closeLevels() {
        _uiState.update { it.copy(levelsOpen = false, levelsFromQuit = false) }
    }

    fun chooseLevel(levelId: String) {
        val cur = _uiState.value.save
        val lv = GameCatalog.LEVELS.find { it.id == levelId } ?: return
        val isDailyChallenge = levelId == GameCatalog.dailyChallengeLevel().id
        val isDailyWeatherRun = levelId == GameCatalog.dailyWeatherChallengeLevel().id
        if (!cur.isLevelOpen(lv) && !isDailyChallenge && !isDailyWeatherRun) {
            showToast("Reach ${lv.goal} to open")
            return
        }
        audio.sfxUiClick()
        val updated = cur.copy(level = levelId)
        updateSaveAndSync(updated, resetTheme = true)
        if (_uiState.value.levelsFromQuit) {
            showToast("${lv.name} selected")
        } else {
            closeLevels()
            showToast(lv.name)
        }
    }

    fun openShop(tab: ShopTab = _uiState.value.shopTab, fromPause: Boolean = false) {
        val mode = _uiState.value.hud.mode
        shopWasPlaying = mode == GameMode.PLAYING
        shopOpenedFromPause = fromPause || mode == GameMode.PAUSED
        if (shopWasPlaying) engine.pauseIfPlaying()
        _uiState.update { it.copy(shopOpen = true, shopTab = tab) }
        if (tab == ShopTab.MAKER) updateMakerPreviewModel()
    }

    fun closeShop() {
        val resume = shopWasPlaying && !shopOpenedFromPause && _uiState.value.hud.mode == GameMode.PAUSED
        shopWasPlaying = false
        shopOpenedFromPause = false
        _uiState.update { it.copy(shopOpen = false) }
        if (resume) engine.togglePause()
    }

    fun selectShopTab(tab: ShopTab) {
        // Another tab hides the 3D viewer panel, so coming back shows the model grid again.
        _uiState.update {
            it.copy(
                shopTab = tab,
                viewerOpen = false,
                viewerCharId = null,
                viewerSkinThumbs = emptyMap(),
                viewerPuffSkin = null,
                labSkinTargetId = null
            )
        }
        if (tab == ShopTab.MAKER) updateMakerPreviewModel()
    }

    fun chooseSkinOrTrail(isSkin: Boolean, id: String) {
        val cur = _uiState.value.save
        if (isSkin) {
            val customChar = cur.customCharacters.find { it.id == id }
            if (customChar != null) {
                if (cur.skin == id) {
                    // A second tap on the model you play as shows or hides its own skin list.
                    toggleCharSkins(id)
                    return
                }
                var chars = cur.customCharacters
                var gems = cur.gems
                var crowns = cur.crowns
                if (!customChar.unlocked) {
                    when (customChar.unlockType) {
                        UnlockRuleType.SCORE -> {
                            showToast("Score ${customChar.unlockTarget} in a run to unlock ${customChar.name}!")
                            return
                        }
                        UnlockRuleType.GEMS -> {
                            if (gems < customChar.unlockTarget) {
                                _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
                                showToast("Need ${customChar.unlockTarget} ◆ to unlock ${customChar.name}")
                                return
                            }
                            gems -= customChar.unlockTarget
                            chars = chars.map { if (it.id == id) it.copy(unlocked = true) else it }
                        }
                        UnlockRuleType.COINS -> {
                            if (crowns < customChar.unlockTarget) {
                                _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
                                showToast("Need ${customChar.unlockTarget} 👑 to unlock ${customChar.name}")
                                return
                            }
                            crowns -= customChar.unlockTarget
                            chars = chars.map { if (it.id == id) it.copy(unlocked = true) else it }
                        }
                        UnlockRuleType.UNLOCKED -> {
                            chars = chars.map { if (it.id == id) it.copy(unlocked = true) else it }
                        }
                    }
                }
                val updated = cur.copy(gems = gems, crowns = crowns, customCharacters = chars, skin = id, maker = "")
                updateSaveAndSync(updated)
                applyHeroSkin(updated)
                showToast("Playing as ${customChar.name}")
                toggleCharSkins(id)
                return
            }
        }

        val price = if (isSkin) {
            GameCatalog.allSkins(cur.hasCustomSkin).find { it.id == id }?.price ?: return
        } else {
            GameCatalog.TRAILS.find { it.id == id }?.price ?: return
        }
        val transaction = cur.purchaseShopItem(
            category = if (isSkin) ShopCategory.SKIN else ShopCategory.TRAIL,
            id = id,
            price = price
        )
        if (!transaction.success) {
            _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
            showToast("Not enough gems. Need $price ◆, you have ${cur.gems}.")
            return
        }
        if (transaction.purchased) audio.sfxUnlock() else audio.sfxUiClick()
        // This list is the Puff ball only. A custom model takes its skins from its own list.
        val updated = transaction.save
        updateSaveAndSync(updated)
        applyHeroSkin(updated)
        val itemName = if (isSkin) GameCatalog.allSkins(cur.hasCustomSkin).first { it.id == id }.name
            else GameCatalog.TRAILS.first { it.id == id }.name
        showToast(if (transaction.purchased) "$itemName purchased and equipped!" else "$itemName equipped.")
    }

    /** Buys (once) and equips a pet companion; owned pets equip for free. */
    fun choosePet(id: String) {
        val cur = _uiState.value.save
        val pet = GameCatalog.PETS.find { it.id == id } ?: return
        if (id == CompanionPuffles.MASTERED_DRIPPLE_PET_ID &&
            cur.masteredCompanions.none { it.startsWith("dripple_") }) {
            showToast("Master Dripple by completing a Dripple Static Duet first.")
            audio.sfxUiClick()
            return
        }
        val transaction = cur.purchaseShopItem(ShopCategory.PET, id, pet.price)
        if (!transaction.success) {
            _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
            showToast("Not enough gems. Need ${pet.price} ◆, you have ${cur.gems}.")
            return
        }
        if (transaction.purchased) audio.sfxUnlock() else audio.sfxUiClick()
        val updated = if (transaction.purchased && id.startsWith("pet_companion_") &&
            id != CompanionPuffles.MASTERED_DRIPPLE_PET_ID) {
            transaction.save.bondYoungCompanion(id.removePrefix("pet_companion_"))
        } else transaction.save
        updateSaveAndSync(updated)
        showToast(if (transaction.purchased) "${pet.name} purchased and following you! ${pet.abilityLabel}" else "${pet.name} is following you! ${pet.abilityLabel}")
    }

    /** Opens the candy-static grotto from the Pets tab of the shop. */
    fun openGrotto() {
        audio.sfxUiClick()
        _uiState.update { it.copy(grottoOpen = true) }
    }

    fun closeGrotto() {
        audio.sfxUiClick()
        _uiState.update { it.copy(grottoOpen = false) }
    }

    /**
     * Bonds another individual copy of an owned companion (second-copy
     * acquisition), charged in gems at the companion's shop price. The new
     * copy starts young, so a Static Duet pair can actually be assembled.
     */
    fun bondCompanionCopy(companionKey: String) {
        val cur = _uiState.value.save
        val pet = CompanionPuffles.petByKey(companionKey)
        val result = cur.purchaseCompanionCopy(companionKey)
        if (!result.success) {
            _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
            showToast(
                if (pet != null && pet.id !in cur.pets) {
                    "Adopt ${pet.name} in the Pets tab first, then bond more copies here."
                } else {
                    "Not enough gems. Need ${pet?.price ?: 0} ◆, you have ${cur.gems}."
                }
            )
            return
        }
        audio.sfxUnlock()
        updateSaveAndSync(result.save)
        showToast("A young ${pet?.name ?: companionKey} bonded to you! Keep it young — raise a different copy, then duet in the grotto.")
    }

    /**
     * Runs the Static Duet for the two selected companion copies. On success
     * both come out Mastered, the pet-book stamp is recorded and the Mastered
     * Sparkle treats land (all inside [SaveData.performStaticDuet]).
     */
    fun performStaticDuet(youngInstanceId: String, raisedInstanceId: String) {
        val cur = _uiState.value.save
        val updated = cur.performStaticDuet(youngInstanceId, raisedInstanceId)
        if (updated == null) {
            audio.sfxUiClick()
            showToast(PuffleGlitch.hintFor(cur.companionInstances))
            return
        }
        audio.sfxUnlock()
        updateSaveAndSync(updated)
        val key = cur.companionInstances.firstOrNull { it.instanceId == youngInstanceId }?.companionKey ?: ""
        showToast("Static Duet! ${PuffleGlitch.masteredStamp(key)} — both Mastered ✦ +${PuffleGlitch.duetBonusTreats()} candy treats")
    }

    /** Opens or closes the skin list of one custom model. */
    fun toggleCharSkins(id: String) {
        val open = if (_uiState.value.skinCharId == id) null else id
        _uiState.update { it.copy(skinCharId = open, charSkinThumbs = if (open == null) emptyMap() else it.charSkinThumbs) }
        if (open != null) buildCharSkinThumbs(open)
    }

    fun closeCharSkins() {
        audio.sfxUiClick()
        _uiState.update { it.copy(skinCharId = null, charSkinThumbs = emptyMap()) }
    }

    /** Makes a small picture of one model in each of its own skins. */
    private fun buildCharSkinThumbs(charId: String) {
        val ch = _uiState.value.save.customCharacters.find { it.id == charId } ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val tex = repo.loadCharacterTexture(ch.texFile) ?: TexturePainter.drawnFurBitmap(ch.accentColor, 256)
            val thumbs = GameCatalog.skinsForModel(_uiState.value.save.hasCustomSkin).associate { skin ->
                skin.id to (skinnedTexture(tex, skin, charId, 96) ?: tex.scale(96, 96))
            }
            _uiState.update { st -> if (st.skinCharId == charId) st.copy(charSkinThumbs = thumbs) else st }
        }
    }

    /** Shows one model in the 3D viewer: "puff", or the id of a model the player has. */
    fun viewerSelectModel(id: String) {
        val st = _uiState.value
        val known = id == VIEWER_PUFF || st.save.customCharacters.any { it.id == id }
        if (!known) return
        audio.sfxUiClick()
        if (st.shopTab == ShopTab.MAKER) {
            // In the Character Lab a picked model takes the Lab skin tools at once.
            selectLabTarget(id)
            return
        }
        _uiState.update { it.copy(viewerCharId = id, viewerSkinThumbs = emptyMap(), viewerPuffSkin = null) }
        paintViewerModel()
        if (id != VIEWER_PUFF) buildViewerSkinThumbs(id)
    }

    /** Opens the 3D viewer from a model card, so the shop tab does not change. */
    fun openModelViewer(charId: String) {
        viewerSelectModel(charId)
        if (_uiState.value.viewerCharId != charId) return
        _uiState.update { it.copy(viewerOpen = true) }
    }

    /** Leaves the 3D viewer, so the preview shows the model you are making again. */
    fun viewerClose() {
        if (_uiState.value.viewerCharId == null && !_uiState.value.viewerOpen) return
        audio.sfxUiClick()
        _uiState.update {
            it.copy(
                viewerOpen = false,
                viewerCharId = null,
                viewerSkinThumbs = emptyMap(),
                viewerPuffSkin = null,
                labSkinTargetId = null,
                labUvMapOpen = false
            )
        }
        updateMakerStatusText()
        updateMakerPreviewModel()
    }

    /**
     * Shows one model and puts the Lab skin tools on it. The preview then shows the Lab look on
     * that model, and the eyes stay at their own places in that model's own texture.
     */
    private fun selectLabTarget(id: String) {
        val st = _uiState.value
        val builtInEyes = builtInCharacters.find { it.id == id }?.hasEyes
        // Picking a model leaves the editor of the model you edited before, so the tools paint
        // the picked model and never save over the model you edited.
        val leavingEdit = st.labEditingCharId != null
        if (leavingEdit) {
            importedModelHero = null
            uploadedAlbedoBitmap = null
            uploadedAlbedoWithEyes = null
            stampedFromModel = null
        }
        _uiState.update {
            it.copy(
                labSkinTargetId = id,
                viewerCharId = id,
                viewerSkinThumbs = emptyMap(),
                viewerPuffSkin = null,
                labUvMapOpen = false,
                labEditingCharId = null,
                labKeepModelEyes = if (id == VIEWER_PUFF) true else builtInEyes ?: true,
                labSourceMode = if (leavingEdit) LabSourceMode.PUFF_UV else it.labSourceMode,
                labKeepOriginalTexture = if (leavingEdit) false else it.labKeepOriginalTexture,
                makerSelection = if (leavingEdit) "original" else it.makerSelection,
                labModelLoadedName = if (leavingEdit) null else it.labModelLoadedName,
                labCharacterName = if (leavingEdit) "My Candy Bro" else it.labCharacterName
            )
        }
        updateMakerStatusText()
        updateMakerPreviewModel()
        if (leavingEdit) rebuildMakerThumbs()
        if (id == VIEWER_PUFF) return
        buildViewerSkinThumbs(id)
        // A model made by the player has no eye flag, so its own texture decides.
        if (builtInEyes == null) {
            viewModelScope.launch(Dispatchers.Default) {
                val ch = _uiState.value.save.customCharacters.find { it.id == id } ?: return@launch
                val tex = repo.loadCharacterTexture(ch.texFile)
                val hasEyes = modelHasEyes(tex)
                if (_uiState.value.labSkinTargetId == id && _uiState.value.labKeepModelEyes != hasEyes) {
                    _uiState.update { it.copy(labKeepModelEyes = hasEyes) }
                    updateMakerPreviewModel()
                }
            }
        }
    }

    /**
     * Chooses the model the Lab skin tools paint. Every model in the viewer can be picked: Puff
     * Bro, the models that come with the game and the models you made. With null, the tools go
     * back to the model you are making.
     */
    fun labTargetModel(id: String?) {
        val st = _uiState.value
        val known = id == null || id == VIEWER_PUFF || st.save.customCharacters.any { it.id == id }
        if (!known) return
        audio.sfxUiClick()
        if (id == null) {
            _uiState.update {
                it.copy(
                    labSkinTargetId = null,
                    viewerCharId = null,
                    viewerSkinThumbs = emptyMap(),
                    viewerPuffSkin = null,
                    labUvMapOpen = false
                )
            }
            updateMakerStatusText()
            updateMakerPreviewModel()
            showToast("Skin tools on your own model")
            return
        }
        // Opens the Character Lab on that model, so the tools paint it at once.
        _uiState.update { it.copy(shopTab = ShopTab.MAKER, viewerOpen = false) }
        selectLabTarget(id)
        showToast("Skin tools on ${labTargetName(id)}")
    }

    /**
     * Shows or hides the whole UV set of the model in the viewer. Every model with a mesh has its
     * own UV map, and the map stays the same when a skin goes on it.
     */
    fun toggleLabUvMap() {
        if (_uiState.value.labUvMapOpen) {
            audio.sfxUiClick()
            _uiState.update { it.copy(labUvMapOpen = false) }
            return
        }
        val st = _uiState.value
        val id = st.viewerCharId ?: st.labSkinTargetId ?: st.labEditingCharId
        if (id == null) {
            showToast("Pick a 3D model, then tap UV MAP")
            return
        }
        audio.sfxUiClick()
        viewModelScope.launch(Dispatchers.Default) {
            val mesh: com.example.graphics.MeshData?
            val tex: Bitmap?
            val label: String
            if (id == VIEWER_PUFF) {
                val hero = GltfMeshLoader.loadPuffHero(getApplication())
                mesh = hero?.mesh
                tex = baseAlbedoBitmap ?: hero?.baseColor
                label = "Puff Bro"
            } else {
                val ch = st.save.customCharacters.find { it.id == id }
                if (ch == null) {
                    showToast("Pick a 3D model, then tap UV MAP")
                    return@launch
                }
                mesh = repo.loadCharacterMesh(ch.meshFile)
                tex = repo.loadCharacterTexture(ch.texFile)
                label = ch.name
            }
            if (mesh == null) {
                showToast("$label has no mesh to show")
                return@launch
            }
            val bmp = UvLayoutPainter.draw(mesh, tex, 512)
            _uiState.update {
                it.copy(labUvMap = bmp, labUvMapOpen = true, labUvMapLabel = label)
            }
        }
    }

    /** The name of the model the Lab paints, for the buttons and the messages. */
    private fun labTargetName(id: String?): String = when {
        id == null -> "your own model"
        id == VIEWER_PUFF -> "Puff Bro"
        else -> _uiState.value.save.customCharacters.find { it.id == id }?.name ?: "this model"
    }

    /**
     * Puts the skin made in the Lab on the model the Lab paints. The skin is kept as My UV Skin,
     * so it goes on that model's own texture and the model keeps its own eyes.
     */
    fun labApplySkinToTarget() {
        val st = _uiState.value
        val id = st.labSkinTargetId ?: return
        val name = labTargetName(id)
        viewModelScope.launch(Dispatchers.Default) {
            val pattern = st.labSourceMode == LabSourceMode.PATTERN_LAB
            // The look goes into the own UV space of the picked model, so the preview and the
            // game show the same skin and the eyes of that model stay at their own places.
            val look: Bitmap?
            val sourceMade: Bitmap?
            if (id == VIEWER_PUFF) {
                look = baseAlbedoBitmap?.let { targetLookBitmap(it, st, id, 512) }
                sourceMade = look
            } else {
                val ch = st.save.customCharacters.find { it.id == id }
                val ownTex = ch?.let { repo.loadCharacterTexture(it.texFile) }
                look = ownTex?.let { targetLookBitmap(it, st, id, 512) }
                sourceMade = resolveLabPreviewBitmap(st, 512) ?: look
            }
            if (look == null) {
                withContext(Dispatchers.Main) { showToast("Could not make the skin for $name") }
                return@launch
            }
            val savedLook = if (id == VIEWER_PUFF) {
                repo.saveCustomSkinBitmap(look)
            } else {
                repo.saveCharacterCustomSkin(id, look)
            }
            // My UV Skin is also kept in the Lab space, so every model can wear it.
            val savedGlobal = if (id == VIEWER_PUFF || sourceMade == null) true else {
                repo.saveCustomSkinBitmap(sourceMade)
            }
            if (!savedLook || !savedGlobal) {
                withContext(Dispatchers.Main) { showToast("Could not save the skin") }
                return@launch
            }
            customSkinBitmap = if (id == VIEWER_PUFF) look else sourceMade
            withContext(Dispatchers.Main) {
                val cur = _uiState.value.save
                updateSaveAndSync(
                    cur.copy(
                        hasCustomSkin = true,
                        skins = (cur.skins + "custom").distinct(),
                        madeSkinPattern = if (pattern) st.patternId else "",
                        madeSkinRepeat = if (pattern) st.patternTileRepeat.coerceIn(1, 6) else 3
                    )
                )
                if (id == VIEWER_PUFF) {
                    viewerChoosePuffSkin("custom")
                } else {
                    buyAndWearCharSkin(id, "custom", equipModel = false)
                    updateMakerPreviewModel()
                }
                showToast("$name wears your Lab skin")
            }
        }
    }

    /**
     * Puts a skin on the model the 3D viewer shows, for this preview only. The model you play as
     * does not change, so looking at a model never changes your game.
     */
    fun viewerChooseSkin(skinId: String) {
        val charId = _uiState.value.viewerCharId ?: return
        if (charId == VIEWER_PUFF) return
        buyAndWearCharSkin(charId, skinId, equipModel = false)
        paintViewerModel()
        buildViewerSkinThumbs(charId)
    }

    /**
     * Puts one of the Puff Bro skins on the Puff Bro model in the viewer. The skin is bought, and
     * the Puff ball wears it only when you already play as the Puff ball.
     */
    fun viewerChoosePuffSkin(skinId: String) {
        val cur = _uiState.value.save
        val skin = GameCatalog.allSkins(cur.hasCustomSkin).find { it.id == skinId } ?: return
        val owned = skin.id in cur.skins
        var gems = cur.gems
        var skins = cur.skins
        if (!owned) {
            if (gems < skin.price) {
                _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
                showToast("Need ${skin.price} ◆ for ${skin.name}")
                return
            }
            gems -= skin.price
            skins = skins + skin.id
            audio.sfxUnlock()
        } else {
            audio.sfxUiClick()
        }
        val playsPuff = cur.customCharacters.none { it.id == cur.skin }
        val updated = cur.copy(gems = gems, skins = skins, skin = if (playsPuff) skin.id else cur.skin)
        updateSaveAndSync(updated)
        if (playsPuff) applyHeroSkin(updated)
        _uiState.update { it.copy(viewerPuffSkin = skin.id) }
        paintViewerModel()
        showToast(if (owned) "${skin.name} equipped on Puff Bro." else "${skin.name} purchased and equipped on Puff Bro!")
    }

    /**
     * The My UV Skin on the Puff ball. The skin stays in Puff's own UV space, and the eyes of
     * Puff are put back on top, so a skin from a picture never removes them.
     */
    private fun puffCustomSkinTexture(pattern: String, repeat: Int, size: Int = 512): Bitmap? {
        val base = baseAlbedoBitmap ?: return customSkinBitmap?.scale(size, size)
        if (pattern.isNotEmpty()) {
            val maps = runCatching { PatternLabPainter.generatePattern(pattern, size) }.getOrNull()
            if (maps != null) {
                val painted = TexturePainter.patternOnModelBitmap(
                    base, maps.color, repeat.coerceIn(1, 6), size
                )
                maps.color.recycle()
                maps.bump.recycle()
                if (painted != null) return painted
            }
        }
        val made = customSkinBitmap ?: return base.scale(size, size)
        return TexturePainter.stampFeaturePixels(made, base, size)
    }

    /** The Puff Bro texture of the skin the viewer shows. */
    private fun puffViewerTexture(st: CandyUiState): Bitmap? {
        val base = baseAlbedoBitmap ?: return null
        val skinId = st.viewerPuffSkin ?: st.save.skin
        if (skinId == "custom") {
            return puffCustomSkinTexture(st.save.madeSkinPattern, st.save.madeSkinRepeat, 512)
        }
        if (skinId == "plush") {
            val photo = plushPhotoBitmap
            if (photo != null) return TexturePainter.plushSkinBitmap(base, photo, 512)
        }
        val skin = GameCatalog.allSkins(st.save.hasCustomSkin).find { it.id == skinId }
            ?: GameCatalog.BASE_SKINS[0]
        return TexturePainter.recolorSkinBitmap(base, skin, 512)
    }

    /** Paints the model the viewer shows, with the skin that model wears. */
    private fun paintViewerModel() {
        paintViewerModelNow(++labPreviewToken)
    }

    private fun paintViewerModelNow(token: Int) {
        val st = _uiState.value
        val id = st.viewerCharId ?: return
        viewModelScope.launch(Dispatchers.Default) {
            if (id == VIEWER_PUFF) {
                val tex = puffViewerTexture(st)
                // A slow load must not paint over the model the player picked after it.
                if (token != labPreviewToken || _uiState.value.viewerCharId != id) return@launch
                makerPreviewRenderer.updatePreviewModel(customHero = null, texBmp = tex, resetToDefault = true)
                return@launch
            }
            val ch = st.save.customCharacters.find { it.id == id } ?: return@launch
            val ownTex = repo.loadCharacterTexture(ch.texFile)
            val skin = GameCatalog.skinsForModel(st.save.hasCustomSkin).find { it.id == ch.skin }
            // The same look the game puts on the model, so the viewer shows the real skin.
            val look = skinnedTexture(ownTex, skin, id, 512)
            val mesh = repo.loadCharacterMesh(ch.meshFile)
            if (mesh == null) {
                // A character made on the Puff shape has no mesh of its own, so it shows on Puff.
                if (token != labPreviewToken || _uiState.value.viewerCharId != id) return@launch
                makerPreviewRenderer.updatePreviewModel(customHero = null, texBmp = look, resetToDefault = true)
                return@launch
            }
            val hero = GltfMeshLoader.normalizeHeroMesh(
                mesh, look, eyesOf(ch), useFaceEyes = faceEyesFor(id), faceEyeHeight = faceEyeHeightFor(id)
            )
            // A slow load must not paint over the model the player picked after it.
            if (token != labPreviewToken || _uiState.value.viewerCharId != id) return@launch
            makerPreviewRenderer.updatePreviewModel(customHero = hero, texBmp = look, resetToDefault = false)
        }
    }

    /** Paints the model the Lab skin tools target, with the Lab look the tools make now. */
    private suspend fun paintLabTarget(id: String, token: Int) {
        val st = _uiState.value
        if (id == VIEWER_PUFF) {
            val base = baseAlbedoBitmap ?: return
            val look = targetLookBitmap(base, st, id, 512)
            if (token != labPreviewToken || _uiState.value.labSkinTargetId != id) return
            makerPreviewRenderer.updatePreviewModel(customHero = null, texBmp = look, resetToDefault = true)
            return
        }
        val ch = st.save.customCharacters.find { it.id == id } ?: return
        val ownTex = repo.loadCharacterTexture(ch.texFile)
        val mesh = repo.loadCharacterMesh(ch.meshFile)
        if (mesh == null) {
            // A character made on the Puff shape shows on the Puff model with the Lab look.
            val look = ownTex?.let { targetLookBitmap(it, st, id, 512) }
            if (token != labPreviewToken || _uiState.value.labSkinTargetId != id) return
            makerPreviewRenderer.updatePreviewModel(customHero = null, texBmp = look, resetToDefault = true)
            return
        }
        val look = ownTex?.let { targetLookBitmap(it, st, id, 512) }
        val hero = GltfMeshLoader.normalizeHeroMesh(
            mesh, look, eyesOf(ch), useFaceEyes = faceEyesFor(id)
        )
        if (token != labPreviewToken || _uiState.value.labSkinTargetId != id) return
        makerPreviewRenderer.updatePreviewModel(customHero = hero, texBmp = look, resetToDefault = false)
    }

    /**
     * The Lab look on the model the tools target, in that model's own UV space. The Lab look of
     * a picture, a colour, a palette, two colours or a pattern goes on its base texture, and the
     * eyes of that model are always put back from its own texture.
     */
    private fun targetLookBitmap(base: Bitmap, st: CandyUiState, targetId: String, size: Int = 512): Bitmap {
        val only = onlyEyesFor(targetId)
        val keep = st.labKeepModelEyes
        if (st.labSourceMode == LabSourceMode.PATTERN_LAB) {
            val maps = runCatching { PatternLabPainter.generatePattern(st.patternId, size) }.getOrNull()
            if (maps != null) {
                val painted = TexturePainter.patternOnModelBitmap(
                    base, maps.color, st.patternTileRepeat.coerceIn(1, 6), size, only, keep
                )
                maps.color.recycle()
                maps.bump.recycle()
                if (painted != null) return painted
            }
            return base.scale(size, size)
        }
        // A picture in the Lab becomes the skin of the picked model, with its eyes on top.
        val picture = uploadedAlbedoBitmap ?: if (st.labSourceMode == LabSourceMode.FROM_IMAGE) {
            image3DSourceBitmap
        } else {
            null
        }
        val work: Bitmap = if (picture != null) {
            if (keep) TexturePainter.stampFeaturePixels(picture, base, size, only)
            else picture.scale(size, size)
        } else {
            base.scale(size, size)
        }
        if (picture != null && st.labKeepOriginalTexture) return work
        if (st.labTwoTone) {
            return TexturePainter.twoToneBitmap(
                work, st.labTopColor, st.labBottomColor, size = size, preserveEyes = keep, onlyEyes = only
            ) ?: work
        }
        if (st.makerSelection == "uvskin" && st.save.hasCustomSkin) {
            return madeSkinTexture(work, size, only, keep) ?: work
        }
        if (st.labKeepOriginalTexture && st.labSourceMode != LabSourceMode.PUFF_UV) return work
        val makerDef = GameCatalog.MAKER_SKINS.find { it.id == st.makerSelection }
        return if (makerDef != null) {
            TexturePainter.recolorMakerBitmap(
                work, makerDef, null, size, preserveEyes = keep,
                mode = st.labRecolorMode, tintStrength = st.labTintStrength, onlyEyes = only
            ) ?: work
        } else {
            val customCol = if (st.makerSelection == "custom") st.makerColorHex else null
            TexturePainter.recolorMakerBitmap(
                work, null, customCol, size, preserveEyes = keep,
                mode = st.labRecolorMode, tintStrength = st.labTintStrength, onlyEyes = only
            ) ?: work
        }
    }

    /** Makes a small picture of the viewer model in each of its own skins. */
    private fun buildViewerSkinThumbs(charId: String) {
        val ch = _uiState.value.save.customCharacters.find { it.id == charId } ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val tex = repo.loadCharacterTexture(ch.texFile)
                ?: TexturePainter.drawnFurBitmap(ch.accentColor, 256)
            val thumbs = GameCatalog.skinsForModel(_uiState.value.save.hasCustomSkin).associate { skin ->
                skin.id to (skinnedTexture(tex, skin, charId, 96) ?: tex.scale(96, 96))
            }
            _uiState.update { s -> if (s.viewerCharId == charId) s.copy(viewerSkinThumbs = thumbs) else s }
        }
    }

    /** Buys a skin for one custom model and puts it on that model. */
    fun chooseCharSkin(skinId: String) {
        val charId = _uiState.value.skinCharId ?: return
        buyAndWearCharSkin(charId, skinId)
    }

    /**
     * Buys a skin and puts it on a custom model. With [equipModel] off, the model only wears the
     * skin and the model you play as stays the same.
     */
    private fun buyAndWearCharSkin(charId: String, skinId: String, equipModel: Boolean = true) {
        val cur = _uiState.value.save
        val ch = cur.customCharacters.find { it.id == charId } ?: return
        if (skinId.isEmpty()) {
            // Original: back to the texture the model came with.
            audio.sfxUiClick()
            val updated = cur.copy(
                skin = if (equipModel && ch.unlocked) ch.id else cur.skin,
                customCharacters = cur.customCharacters.map {
                    if (it.id == charId) it.copy(skin = "") else it
                }
            )
            updateSaveAndSync(updated)
            if (equipModel || updated.skin == charId) applyHeroSkin(updated)
            refreshCharThumb(ch.copy(skin = ""))
            showToast("${ch.name} original skin")
            return
        }
        val skin = GameCatalog.skinsForModel(cur.hasCustomSkin).find { it.id == skinId } ?: return
        val key = GameCatalog.characterSkinKey(charId, skinId)
        var gems = cur.gems
        var owned = cur.skins
        val purchased = key !in owned
        if (purchased) {
            if (gems < skin.price) {
                _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
                showToast("Not enough gems. Need ${skin.price} ◆, you have $gems.")
                return
            }
            gems -= skin.price
            owned = (owned + key).distinct()
            audio.sfxUnlock()
        } else {
            audio.sfxUiClick()
        }
        val updated = cur.copy(
            gems = gems,
            skins = owned,
            skin = if (equipModel && ch.unlocked) ch.id else cur.skin,
            customCharacters = cur.customCharacters.map {
                if (it.id == charId) it.copy(skin = skinId) else it
            }
        )
        updateSaveAndSync(updated)
        if (equipModel || updated.skin == charId) applyHeroSkin(updated)
        refreshCharThumb(ch.copy(skin = skinId))
        showToast(if (purchased) "${ch.name}: ${skin.name} purchased and equipped!" else "${ch.name}: ${skin.name} equipped.")
    }

    /** The main color of the skin made in the maker, for a custom 3D model. */
    private fun madeSkinColor(): Int? = customSkinBitmap?.let { TexturePainter.averageBodyColor(it) }

    /**
     * Paints the skin made in the maker on the texture of a model, in the model's own UV space.
     * A pattern is drawn again for the model, so it lines up and the model keeps its eyes.
     */
    private fun madeSkinTexture(
        base: Bitmap?,
        size: Int,
        onlyEyes: Boolean = false,
        preserveEyes: Boolean = true
    ): Bitmap? {
        if (base == null) return null
        val save = _uiState.value.save
        val repeat = save.madeSkinRepeat.coerceIn(1, 6)
        if (save.madeSkinPattern.isNotEmpty()) {
            val maps = runCatching { PatternLabPainter.generatePattern(save.madeSkinPattern, size) }.getOrNull()
            if (maps != null) {
                val painted = TexturePainter.patternOnModelBitmap(
                    base, maps.color, repeat, size, onlyEyes, preserveEyes
                )
                maps.color.recycle()
                maps.bump.recycle()
                if (painted != null) return painted
            }
        }
        return TexturePainter.patternOnModelBitmap(
            base, customSkinBitmap, repeat, size, onlyEyes, preserveEyes
        ) ?: madeSkinColor()?.let {
            TexturePainter.recolorMakerBitmap(
                base, null, it, size, preserveEyes = preserveEyes, onlyEyes = onlyEyes
            )
        }
    }

    /**
     * The texture of one model with one skin on it, or null when the model has no texture.
     * Every place that shows a model uses this, so a model made in the lab wears every skin the
     * hero wears: the shop skins, the plush photo, the skin from the maker and the made skin.
     */
    private suspend fun skinnedTexture(tex: Bitmap?, skin: SkinDef?, charId: String, size: Int): Bitmap? {
        if (tex == null) return null
        val only = onlyEyesFor(charId)
        // A model without eyes takes the whole skin on its body.
        val keep = keepsEyesFor(charId)
        return when {
            skin == null -> tex.scale(size, size)
            // A Lab skin of this model is kept in its own UV space. Other models of My UV Skin
            // take the made skin, so its eyes never copy the eyes of another model.
            skin.id == "custom" -> {
                repo.loadCharacterCustomSkin(charId)?.scale(size, size)
                    ?: madeSkinTexture(tex, size, only, keep)
                    ?: tex.scale(size, size)
            }
            skin.id == "plush" -> plushPhotoBitmap?.let {
                TexturePainter.plushSkinBitmap(tex, it, size, only, keep)
            } ?: tex.scale(size, size)
            else -> TexturePainter.recolorSkinBitmap(tex, skin, size, only, keep) ?: tex.scale(size, size)
        }
    }

    /** Rebuilds the shop card of one custom model after its skin changes. */
    private fun refreshCharThumb(ch: CustomCharacterDef) {
        viewModelScope.launch(Dispatchers.IO) {
            val tex = repo.loadCharacterTexture(ch.texFile)
            val skin = GameCatalog.skinsForModel(_uiState.value.save.hasCustomSkin).find { it.id == ch.skin }
            val bmp = skinnedTexture(tex, skin, ch.id, 96)
                ?: TexturePainter.drawnFurBitmap(ch.accentColor, 96)
            _uiState.update { st -> st.copy(customCharThumbs = st.customCharThumbs + (ch.id to bmp)) }
        }
    }

    /** Leaves the custom 3D model and plays as the Puff ball again. */
    fun playAsPuff() {
        val cur = _uiState.value.save
        if (cur.skin == "puff") return
        audio.sfxUiClick()
        val updated = cur.copy(skin = "puff", maker = "")
        updateSaveAndSync(updated)
        applyHeroSkin(updated)
        showToast("Playing as Puff Bro")
    }

    fun deleteCustomCharacter(id: String) {
        val cur = _uiState.value.save
        val target = cur.customCharacters.find { it.id == id } ?: return
        viewModelScope.launch {
            repo.deleteCharacterAssets(target)
            val remaining = cur.customCharacters.filterNot { it.id == id }
            val nextSkin = if (cur.skin == id) "puff" else cur.skin
            val updated = cur.copy(customCharacters = remaining, skin = nextSkin)
            _uiState.update { st -> st.copy(customCharThumbs = st.customCharThumbs - id) }
            updateSaveAndSync(updated)
            applyHeroSkin(updated)
            showToast("Removed ${target.name}")
        }
    }

    fun chooseWorldItem(key: String, id: String) {
        val cur = _uiState.value.save
        val item = when (key) {
            "sky" -> GameCatalog.WORLD_SKY.find { it.id == id }
            "coin" -> GameCatalog.WORLD_COIN.find { it.id == id }
            "gem" -> GameCatalog.WORLD_GEM.find { it.id == id }
            else -> null
        } ?: return
        val category = when (key) {
            "sky" -> ShopCategory.SKY
            "coin" -> ShopCategory.COIN
            else -> ShopCategory.GEM
        }
        val transaction = cur.purchaseShopItem(category, id, item.price)
        if (!transaction.success) {
            _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
            showToast("Not enough gems. Need ${item.price} ◆, you have ${cur.gems}.")
            return
        }
        if (transaction.purchased) audio.sfxUnlock() else audio.sfxUiClick()
        val updated = transaction.save
        updateSaveAndSync(updated)
        glRenderer.updatePickupStyles(updated.coin, updated.gem)
        showToast(if (transaction.purchased) "${item.name} purchased and equipped!" else "${item.name} equipped.")
    }

    // ------------------------------------------------------------------
    // Character Lab (UV Skins + Custom 3D Models + Image-to-3D + Unlockables)
    // ------------------------------------------------------------------
    fun setLabSourceMode(mode: LabSourceMode) {
        _uiState.update { st ->
            st.copy(
                labSourceMode = mode,
                labKeepOriginalTexture = mode != LabSourceMode.PUFF_UV && mode != LabSourceMode.PATTERN_LAB
            )
        }
        updateMakerStatusText()
        rebuildMakerThumbs()
        updateMakerPreviewModel()
    }

    fun selectPattern(id: String) {
        val pat = GameCatalog.LAB_PATTERNS.find { it.id == id } ?: return
        _uiState.update { st ->
            val autoKeepEyes = pat.category != "Calibration"
            val updatedName = if (st.labCharacterName == "My Candy Bro" ||
                GameCatalog.LAB_PATTERNS.any { it.name.take(22) == st.labCharacterName }
            ) {
                pat.name.take(22)
            } else {
                st.labCharacterName
            }
            st.copy(
                patternId = id,
                patternKeepEyes = autoKeepEyes,
                labCharacterName = updatedName
            )
        }
        updateMakerStatusText()
        updateMakerPreviewModel()
    }

    fun setPatternCategory(category: String) {
        _uiState.update { it.copy(patternCategory = category) }
    }

    fun cyclePatternTile() {
        _uiState.update { st ->
            val next = (st.patternTileRepeat % 3) + 1
            st.copy(patternTileRepeat = next)
        }
        updateMakerStatusText()
        updateMakerPreviewModel()
    }

    fun togglePatternBump() {
        _uiState.update { it.copy(patternBumpEnabled = !it.patternBumpEnabled) }
        updateMakerStatusText()
        updateMakerPreviewModel()
    }

    fun togglePatternSpin() {
        val next = !_uiState.value.patternSpinEnabled
        makerPreviewRenderer.autoSpin = next
        _uiState.update { it.copy(patternSpinEnabled = next) }
    }

    fun togglePatternKeepEyes() {
        _uiState.update { it.copy(patternKeepEyes = !it.patternKeepEyes) }
        updateMakerStatusText()
        updateMakerPreviewModel()
    }

    fun setLabCharacterName(name: String) {
        _uiState.update { it.copy(labCharacterName = name.take(22)) }
    }

    fun setLabImageStyle(style: CustomModelKind) {
        _uiState.update { it.copy(labImageStyle = style) }
        val src = image3DSourceBitmap ?: return
        viewModelScope.launch(Dispatchers.Default) {
            image3DHero = ImageTo3DGenerator.generateFromBitmap(src, style)
            updateMakerPreviewModel()
        }
    }

    fun setLabUnlockType(type: UnlockRuleType) {
        val defaultTarget = when (type) {
            UnlockRuleType.UNLOCKED -> 0
            UnlockRuleType.SCORE -> 500
            UnlockRuleType.GEMS -> 200
            UnlockRuleType.COINS -> 500
        }
        _uiState.update {
            // A skin that is free to play now cannot be a prize, so the prize flag steps down.
            it.copy(
                labUnlockType = type,
                labUnlockTarget = defaultTarget,
                labAsPrize = if (type == UnlockRuleType.UNLOCKED) false else it.labAsPrize
            )
        }
    }

    fun setLabUnlockTarget(target: Int) {
        _uiState.update { it.copy(labUnlockTarget = target) }
    }

    fun toggleLabAsPrize() {
        _uiState.update { st ->
            val on = !st.labAsPrize
            // A prize must be locked first. Free to play now becomes a gem goal.
            val type = if (on && st.labUnlockType == UnlockRuleType.UNLOCKED) UnlockRuleType.GEMS else st.labUnlockType
            val target = if (on && st.labUnlockType == UnlockRuleType.UNLOCKED) 200 else st.labUnlockTarget
            st.copy(labAsPrize = on, labUnlockType = type, labUnlockTarget = target)
        }
        updateMakerStatusText()
    }

    fun setLabKeepOriginalTexture(keep: Boolean) {
        _uiState.update { it.copy(labKeepOriginalTexture = keep) }
        updateMakerPreviewModel()
    }

    fun toggleLabKeepModelEyes() {
        _uiState.update { it.copy(labKeepModelEyes = !it.labKeepModelEyes) }
        rebuildMakerThumbs()
        updateMakerPreviewModel()
    }

    fun selectMakerPalette(id: String) {
        _uiState.update { it.copy(makerSelection = id, labKeepOriginalTexture = false) }
        updateMakerPreviewModel()
    }

    fun setMakerColor(hex: Int) {
        _uiState.update { it.copy(makerColorHex = hex, makerSelection = "custom", labKeepOriginalTexture = false) }
        rebuildMakerThumbs()
        updateMakerPreviewModel()
    }

    /**
     * Puts a random tone from the loaded picture on the model as a new skin colour, so you can
     * try one skin after another without picking a colour by hand.
     */
    fun randomSkinTone() {
        val st = _uiState.value
        val source = resolveLabBaseBitmap(st)
        val hex = TexturePainter.randomTone(source)
        _uiState.update {
            it.copy(makerColorHex = hex, makerSelection = "custom", labKeepOriginalTexture = false)
        }
        rebuildMakerThumbs()
        updateMakerPreviewModel()
        showToast("New random skin tone")
    }

    /** Turns the two colours of the model on or off. */
    fun setTwoTone(on: Boolean) {
        _uiState.update { it.copy(labTwoTone = on, labKeepOriginalTexture = false) }
        rebuildMakerThumbs()
        updateMakerPreviewModel()
    }

    fun setTwoToneTop(hex: Int) {
        _uiState.update { it.copy(labTopColor = hex, labTwoTone = true, labKeepOriginalTexture = false) }
        rebuildMakerThumbs()
        updateMakerPreviewModel()
    }

    fun setTwoToneBottom(hex: Int) {
        _uiState.update { it.copy(labBottomColor = hex, labTwoTone = true, labKeepOriginalTexture = false) }
        rebuildMakerThumbs()
        updateMakerPreviewModel()
    }

    fun setRecolorMode(mode: RecolorMode) {
        _uiState.update { it.copy(labRecolorMode = mode) }
        rebuildMakerThumbs()
        updateMakerPreviewModel()
    }

    fun setTintStrength(value: Float) {
        _uiState.update { it.copy(labTintStrength = value.coerceIn(0.25f, 1.5f)) }
        rebuildMakerThumbs()
        updateMakerPreviewModel()
    }

    /** The model file the lab last loaded, so a new UV wrap loads the same file again. */
    private var labModelUri: Uri? = null

    /**
     * Loads a 3D model into the lab. [keepLook] keeps the name, the skin and the eye choice, so a
     * new UV wrap only changes how the image wraps the model.
     */
    fun loadCustom3DModel(uri: Uri, keepLook: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val fileName = resolveFileName(ctx, uri) ?: "CustomModel.glb"
            val st0 = _uiState.value
            val hero = GltfMeshLoader.loadCustomModelFromUri(ctx, uri, st0.labUvMode, st0.labFlipV)
            if (hero == null) {
                showToast("Could not parse 3D model. Use .glb, .gltf, or .obj")
                return@launch
            }
            val hasEyes = modelHasEyes(hero.baseColor)
            importedModelHero = hero
            labModelUri = uri
            val baseName = fileName.substringBeforeLast('.').take(18).ifBlank { "3D Model" }
            _uiState.update {
                it.copy(
                    labSourceMode = LabSourceMode.MODEL_3D,
                    labModelLoadedName = fileName,
                    labCharacterName = if (keepLook || it.labCharacterName != "My Candy Bro" && it.labCharacterName.isNotBlank()) it.labCharacterName else baseName,
                    labKeepOriginalTexture = if (keepLook) it.labKeepOriginalTexture else uploadedAlbedoBitmap == null && hero.baseColor != null,
                    labModelHasEyes = hasEyes,
                    labKeepModelEyes = if (keepLook) it.labKeepModelEyes else hasEyes,
                    labEditingCharId = if (keepLook) it.labEditingCharId else null
                )
            }
            rebuildMakerThumbs()
            updateMakerPreviewModel()
            if (!keepLook) showToast("Loaded 3D model: $fileName")
        }
    }

    /** Picks how the skin image wraps the model, then loads the model again with that wrap. */
    fun setLabUvMode(mode: GltfMeshLoader.UvMode) {
        if (_uiState.value.labUvMode == mode) return
        _uiState.update { it.copy(labUvMode = mode) }
        reloadLabModel()
    }

    /** Turns the image upside down on the model. */
    fun toggleLabFlipV() {
        _uiState.update { it.copy(labFlipV = !it.labFlipV) }
        reloadLabModel()
    }

    private fun reloadLabModel() {
        val uri = labModelUri ?: return
        loadCustom3DModel(uri, keepLook = true)
    }

    fun loadImageFor3DCharacter(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val decoded = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (decoded == null) {
                showToast("Use a PNG or JPG image")
                return@launch
            }
            val scaled = decoded.scale(512, 512)
            image3DSourceBitmap = scaled
            val style = _uiState.value.labImageStyle
            val hero = withContext(Dispatchers.Default) {
                ImageTo3DGenerator.generateFromBitmap(scaled, style)
            }
            image3DHero = hero
            val label = resolveFileName(ctx, uri)?.substringBeforeLast('.')?.take(18)?.ifBlank { "Image Bro" } ?: "Image Bro"
            _uiState.update {
                it.copy(
                    labSourceMode = LabSourceMode.FROM_IMAGE,
                    labImageSourceLoaded = true,
                    labKeepOriginalTexture = true,
                    labCharacterName = if (it.labCharacterName == "My Candy Bro" || it.labCharacterName.isBlank()) label else it.labCharacterName
                )
            }
            rebuildMakerThumbs()
            updateMakerPreviewModel()
            showToast("Built 3D character from image!")
        }
    }

    fun loadMakerImage(uri: Uri, isAlbedo: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val decoded = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
            if (decoded == null) {
                showToast("Use a PNG or JPG image")
                return@launch
            }
            if (isAlbedo) {
                uploadedAlbedoBitmap = decoded.scale(512, 512)
                // The eyes are stamped on first use, from the model that is being textured.
                uploadedAlbedoWithEyes = null
                stampedFromModel = null
                // Open the shop on the lab, so the picture can be added as a skin at once.
                _uiState.update {
                    it.copy(
                        makerUploadedAlbedo = true,
                        labKeepOriginalTexture = true,
                        shopOpen = true,
                        shopTab = ShopTab.MAKER
                    )
                }
                rebuildMakerThumbs()
                updateMakerPreviewModel()
                showToast("Texture image attached · name it and press Add character")
            } else {
                uploadedRoughBitmap = decoded.scale(512, 512)
                _uiState.update { it.copy(makerUploadedRough = true) }
                updateMakerStatusText()
                updateMakerPreviewModel()
                showToast("Roughness scan loaded")
            }
        }
    }

    /** Whether a 3D model's texture has eye features to keep. A model without a texture has none. */
    private fun modelHasEyes(texture: Bitmap?): Boolean {
        if (texture == null) return false
        return TexturePainter.eyeMask(texture, 256).count { it != 0 } > 64
    }

    /** A plain base for models that come without a texture, so palettes paint the whole body. */
    private val plainModelBase: Bitmap by lazy { TexturePainter.drawnFurBitmap(0xF4F4F4, 512) }

    /** Opens a saved 3D character in the lab, so any skin can be put on its model. */
    fun editCustomCharacter(id: String) {
        val ch = _uiState.value.save.customCharacters.find { it.id == id } ?: return
        if (ch.meshFile == null) {
            // A character on the Puff shape has no mesh of its own. The Lab tools still paint it
            // when you pick it in the Lab model strip.
            showToast("${ch.name} has no 3D mesh to edit. Pick it in the Lab to skin it.")
            return
        }
        viewModelScope.launch {
            val mesh = repo.loadCharacterMesh(ch.meshFile)
            if (mesh == null) {
                showToast("Could not load ${ch.name}")
                return@launch
            }
            // The editor starts from the look the model wears now, so you change what you see.
            val savedLook = repo.loadCharacterTexture(ch.texFile)
            val hasEyes = builtInCharacters.find { it.id == id }?.hasEyes ?: modelHasEyes(savedLook)
            val worn = if (ch.skin.isEmpty()) {
                savedLook
            } else {
                val skin = GameCatalog.skinsForModel(_uiState.value.save.hasCustomSkin).find { it.id == ch.skin }
                skinnedTexture(savedLook, skin, id, 512) ?: savedLook
            }
            importedModelHero = GltfMeshLoader.normalizeHeroMesh(
                mesh, worn, eyesOf(ch), useFaceEyes = faceEyesFor(id), faceEyeHeight = faceEyeHeightFor(id)
            )
            uploadedAlbedoBitmap = null
            uploadedAlbedoWithEyes = null
            stampedFromModel = null
            _uiState.update {
                it.copy(
                    labSourceMode = LabSourceMode.MODEL_3D,
                    labModelLoadedName = ch.name,
                    labCharacterName = ch.name,
                    labEditingCharId = id,
                    labModelHasEyes = hasEyes,
                    labKeepModelEyes = hasEyes,
                    labKeepOriginalTexture = false,
                    makerSelection = "original",
                    makerColorHex = ch.accentColor,
                    viewerCharId = null,
                    viewerSkinThumbs = emptyMap(),
                    viewerPuffSkin = null,
                    labSkinTargetId = null,
                    labUvMapOpen = false
                )
            }
            openShop(ShopTab.MAKER)
            rebuildMakerThumbs()
            updateMakerPreviewModel()
        }
    }

    /** Puts a new skin on an existing character, keeping its id, name price and unlock state. */
    private suspend fun saveEditedCharacter(existing: CustomCharacterDef, st: CandyUiState) {
        val texBitmap = resolveLabPreviewBitmap(st) ?: TexturePainter.drawnFurBitmap(st.makerColorHex, 512)
        val texFile = repo.saveCharacterTexture(existing.id, texBitmap)
        if (texFile == null) {
            showToast("Could not save character assets")
            return
        }
        val cleanName = st.labCharacterName.trim().ifBlank { existing.name }
        // The edit becomes the look of the model, so the old skin does not hide it.
        val updatedChar = existing.copy(
            name = cleanName, texFile = texFile, accentColor = st.makerColorHex, skin = ""
        )
        val cur = _uiState.value.save
        val updated = cur.copy(
            customCharacters = cur.customCharacters.map { if (it.id == existing.id) updatedChar else it }
        )
        importedModelHero = null
        uploadedAlbedoBitmap = null
        uploadedAlbedoWithEyes = null
        stampedFromModel = null
        _uiState.update { state ->
            state.copy(
                customCharThumbs = state.customCharThumbs + (existing.id to texBitmap.scale(96, 96)),
                shopTab = ShopTab.SKINS,
                labEditingCharId = null,
                labSourceMode = LabSourceMode.PUFF_UV,
                labModelLoadedName = null,
                labCharacterName = "My Candy Bro",
                labSkinTargetId = null,
                viewerCharId = null,
                viewerSkinThumbs = emptyMap(),
                viewerPuffSkin = null
            )
        }
        updateSaveAndSync(updated)
        if (cur.skin == existing.id) applyHeroSkin(updated)
        showToast("Saved $cleanName's new look")
    }

    fun createAndAddCharacter() {
        val st = _uiState.value
        // A picked model takes the Lab skin here too, so the big button changes that model.
        if (st.labSkinTargetId != null) {
            labApplySkinToTarget()
            return
        }
        if (st.labSourceMode == LabSourceMode.MODEL_3D && importedModelHero == null) {
            showToast("Pick a .glb, .gltf, or .obj 3D model first")
            return
        }
        if (st.labSourceMode == LabSourceMode.FROM_IMAGE && image3DHero == null) {
            showToast("Pick an image to sculpt into 3D first")
            return
        }

        viewModelScope.launch(Dispatchers.Default) {
            val editing = st.labEditingCharId?.let { eid -> _uiState.value.save.customCharacters.find { it.id == eid } }
            if (editing != null) {
                saveEditedCharacter(editing, st)
                return@launch
            }
            val charId = "char_${System.currentTimeMillis()}"
            val cleanName = st.labCharacterName.trim().ifBlank {
                when (st.labSourceMode) {
                    LabSourceMode.MODEL_3D -> st.labModelLoadedName?.substringBeforeLast('.')?.take(16) ?: "3D Custom"
                    LabSourceMode.FROM_IMAGE -> "Image 3D"
                    LabSourceMode.PATTERN_LAB -> GameCatalog.LAB_PATTERNS.find { it.id == st.patternId }?.name?.take(20) ?: "Pattern Puff"
                    LabSourceMode.PUFF_UV -> "Custom Puff"
                }
            }

            val hero: LoadedGltfHero? = when (st.labSourceMode) {
                LabSourceMode.MODEL_3D -> importedModelHero
                LabSourceMode.FROM_IMAGE -> image3DHero
                // A pattern goes on the model you loaded, so it is saved as that same model.
                LabSourceMode.PATTERN_LAB -> importedModelHero ?: image3DHero
                LabSourceMode.PUFF_UV -> null
            }

            val modelKind = when (st.labSourceMode) {
                LabSourceMode.MODEL_3D -> CustomModelKind.IMPORTED_3D
                LabSourceMode.FROM_IMAGE -> st.labImageStyle
                LabSourceMode.PATTERN_LAB -> when {
                    importedModelHero != null -> CustomModelKind.IMPORTED_3D
                    image3DHero != null -> st.labImageStyle
                    else -> CustomModelKind.PUFF_BASE
                }
                LabSourceMode.PUFF_UV -> CustomModelKind.PUFF_BASE
            }

            val texBitmap = resolveLabPreviewBitmap(st) ?: TexturePainter.drawnFurBitmap(st.makerColorHex, 512)
            val meshFile = if (hero != null) repo.saveCharacterMesh(charId, hero.mesh) else null
            val texFile = repo.saveCharacterTexture(charId, texBitmap)

            if ((hero != null && meshFile == null) || texFile == null) {
                showToast("Could not save character assets")
                return@launch
            }

            val unlockedNow = st.labUnlockType == UnlockRuleType.UNLOCKED
            val newChar = CustomCharacterDef(
                id = charId,
                name = cleanName,
                modelKind = modelKind,
                meshFile = meshFile,
                texFile = texFile,
                accentColor = st.makerColorHex,
                unlockType = st.labUnlockType,
                unlockTarget = if (unlockedNow) 0 else st.labUnlockTarget,
                unlocked = unlockedNow,
                asPrize = st.labAsPrize && !unlockedNow,
                // The eyes of the model travel with it, so every skin keeps them.
                eyeData = hero?.eyes?.let { eyes -> eyeDataOf(eyes) } ?: emptyList()
            )

            // The skin maker also keeps the made skin as My UV Skin, so every model can wear it.
            // A picture added in the lab is kept as that skin too, also when the lab builds a 3D
            // model from the picture. The plain picture is kept, not the texture of this model, so
            // another model does not show the eyes of this one.
            val picture = uploadedAlbedoBitmap
            val madeSkin = st.labSourceMode == LabSourceMode.PUFF_UV ||
                st.labSourceMode == LabSourceMode.PATTERN_LAB || picture != null
            val madeSkinBitmap = if (picture != null && st.labSourceMode != LabSourceMode.PATTERN_LAB) {
                picture
            } else {
                texBitmap
            }
            val savedMade = madeSkin && repo.saveCustomSkinBitmap(madeSkinBitmap)
            if (savedMade) customSkinBitmap = madeSkinBitmap
            // A pattern is kept by id, so a model can be painted with it in the model's own UV space.
            val madePattern = if (savedMade && st.labSourceMode == LabSourceMode.PATTERN_LAB) st.patternId else ""
            val madeRepeat = if (st.labSourceMode == LabSourceMode.PATTERN_LAB) {
                st.patternTileRepeat.coerceIn(1, 6)
            } else {
                3
            }

            val thumb = texBitmap.scale(96, 96)
            val cur = _uiState.value.save
            // Only one created skin can be the prize, so the older one steps down.
            val keptChars = if (newChar.asPrize) cur.customCharacters.map { it.copy(asPrize = false) } else cur.customCharacters
            // A model with a mesh is played as itself. The made skin is worn when this screen
            // makes no model, so an image skin never hides the 3D model made from that image.
            val playsChar = hero != null && unlockedNow
            val updated = cur.copy(
                customCharacters = keptChars + newChar,
                skin = when {
                    playsChar -> charId
                    savedMade -> "custom"
                    unlockedNow -> charId
                    else -> cur.skin
                },
                skins = if (savedMade) (cur.skins + "custom").distinct() else cur.skins,
                hasCustomSkin = cur.hasCustomSkin || savedMade,
                madeSkinPattern = if (savedMade) madePattern else cur.madeSkinPattern,
                madeSkinRepeat = if (savedMade) madeRepeat else cur.madeSkinRepeat,
                maker = if (unlockedNow || savedMade) "" else cur.maker
            )

            _uiState.update { state ->
                state.copy(
                    customCharThumbs = state.customCharThumbs + (charId to thumb),
                    shopTab = ShopTab.SKINS
                )
            }
            updateSaveAndSync(updated)
            audio.sfxUnlock()
            if (updated.skin == charId) {
                applyHeroSkin(updated)
                showToast(
                    if (savedMade) "Added & playing as $cleanName — your image is My UV Skin too!"
                    else "Added & playing as $cleanName!"
                )
            } else if (savedMade) {
                applyHeroSkin(updated)
                showToast("Saved My UV Skin — playing as it!")
            } else {
                val hint = when {
                    newChar.asPrize -> "Added $cleanName — win it on day 7 of the daily reward, or on the Plinko board!"
                    newChar.unlockType == UnlockRuleType.SCORE -> "Added $cleanName — reach ${newChar.unlockTarget} pts in a run to unlock!"
                    newChar.unlockType == UnlockRuleType.COINS -> "Added $cleanName — unlock in Shop for ${newChar.unlockTarget} 👑!"
                    else -> "Added $cleanName — unlock in Shop for ${newChar.unlockTarget} ◆!"
                }
                showToast(hint)
            }
        }
    }

    fun saveMakerPngToPictures() {
        val st = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            // When the Lab paints a picked model, the PNG is that model's own texture.
            val target = st.labSkinTargetId
            val targetBase = if (target == null) null else if (target == VIEWER_PUFF) {
                baseAlbedoBitmap
            } else {
                val ch = st.save.customCharacters.find { it.id == target }
                ch?.let { repo.loadCharacterTexture(it.texFile) }
            }
            val bmp = if (target != null && targetBase != null) {
                targetLookBitmap(targetBase, st, target, 1024)
            } else {
                resolveLabPreviewBitmap(st, size = 1024)
            } ?: return@launch
            val safeId = st.labCharacterName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { st.makerSelection }
            val fileName = if (st.labSourceMode == LabSourceMode.PATTERN_LAB) {
                "puffle_${st.patternId}_color.png"
            } else if (target != null && target != VIEWER_PUFF) {
                val targetName = labTargetName(target).lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "model" }
                "candy_skin_${targetName}.png"
            } else {
                "candy_char_${safeId}.png"
            }
            val ok = writeBitmapToPictures(bmp, fileName)
            if (ok) showToast("Saved $fileName") else showToast("Could not save PNG")
        }
    }

    fun saveMakerBumpPngToPictures() {
        val st = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            val maps = PatternLabPainter.generatePattern(st.patternId, 512)
            maps.color.recycle()
            val fileName = "puffle_${st.patternId}_bump.png"
            val ok = writeBitmapToPictures(maps.bump, fileName)
            maps.bump.recycle()
            if (ok) showToast("Saved $fileName") else showToast("Could not save Bump PNG")
        }
    }

    fun saveAll32AtlasToPictures() {
        viewModelScope.launch(Dispatchers.IO) {
            showToast("Building 32-pattern sheet...")
            val atlas = PatternLabPainter.buildAll32AtlasBitmap()
            val ok = writeBitmapToPictures(atlas, "puffle_all_32_patterns_sheet.png")
            atlas.recycle()
            if (ok) showToast("Saved all 32 patterns sheet!") else showToast("Could not save sheet PNG")
        }
    }

    fun saveAll12UvSkinsToPictures() {
        val st = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            val source = resolveLabBaseBitmap(st) ?: TexturePainter.drawnFurBitmap(0xB07CF0, 512)
            var saved = 0
            for (ms in GameCatalog.MAKER_SKINS) {
                val bmp = TexturePainter.recolorMakerBitmap(
                    source, ms, null, 512,
                    mode = st.labRecolorMode, tintStrength = st.labTintStrength,
                    onlyEyes = onlyEyesFor(st.labEditingCharId)
                ) ?: continue
                val finalBmp = if (uploadedRoughBitmap != null) {
                    PatternLabPainter.applyRoughnessModulation(bmp, uploadedRoughBitmap!!).also { bmp.recycle() }
                } else {
                    bmp
                }
                if (writeBitmapToPictures(finalBmp, "puffle_uv_${ms.id}.png")) saved++
                finalBmp.recycle()
            }
            showToast("Saved $saved of 12 UV skins to Pictures/CandyRush!")
        }
    }

    private fun writeBitmapToPictures(bmp: Bitmap, fileName: String): Boolean {
        val ctx = getApplication<Application>()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CandyRush")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                ctx.contentResolver.openOutputStream(uri)?.use { out: OutputStream ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                true
            } else {
                val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: ctx.filesDir
                if (!dir.exists()) dir.mkdirs()
                FileOutputStream(File(dir, fileName)).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                true
            }
        }.getOrDefault(false)
    }

    /** The texture of the 3D model loaded in the lab, or null when none is loaded. */
    private fun loadedModelTexture(): Bitmap? =
        importedModelHero?.baseColor ?: image3DHero?.baseColor ?: image3DSourceBitmap

    /** The texture of the model that is being textured. Its own eyes live here. */
    private fun modelTextureOf(st: CandyUiState): Bitmap? = when (st.labSourceMode) {
        LabSourceMode.MODEL_3D -> importedModelHero?.baseColor ?: plainModelBase
        LabSourceMode.FROM_IMAGE -> image3DHero?.baseColor ?: image3DSourceBitmap ?: baseAlbedoBitmap
        LabSourceMode.PUFF_UV, LabSourceMode.PATTERN_LAB -> baseAlbedoBitmap
    }

    /** The uploaded texture, with the eyes of the textured model on top. */
    private fun uploadedTexture(st: CandyUiState): Bitmap? {
        val base = uploadedAlbedoBitmap ?: return null
        if (!st.labKeepModelEyes) return base
        val eyes = modelTextureOf(st) ?: return base
        val cached = uploadedAlbedoWithEyes
        if (cached != null && stampedFromModel === eyes) return cached
        val stamped = TexturePainter.stampFeaturePixels(
            base, eyes, 512, onlyEyesFor(st.labEditingCharId)
        )
        uploadedAlbedoWithEyes = stamped
        stampedFromModel = eyes
        return stamped
    }

    private fun resolveLabBaseBitmap(st: CandyUiState): Bitmap? = when (st.labSourceMode) {
        LabSourceMode.MODEL_3D -> uploadedTexture(st) ?: importedModelHero?.baseColor ?: plainModelBase
        LabSourceMode.FROM_IMAGE -> uploadedTexture(st) ?: image3DSourceBitmap ?: baseAlbedoBitmap
        LabSourceMode.PUFF_UV, LabSourceMode.PATTERN_LAB -> uploadedTexture(st) ?: baseAlbedoBitmap
    }

    private fun resolveLabPreviewBitmap(st: CandyUiState, size: Int = 512): Bitmap? {
        // The model in the lab decides if a skin paints its whole body or keeps a cream face.
        val only = onlyEyesFor(st.labEditingCharId)
        if (st.labSourceMode == LabSourceMode.PATTERN_LAB) {
            // The pattern goes on any model in the lab. Its own eyes stay on the pattern.
            return PatternLabPainter.composePlayableTexture(
                patternId = st.patternId,
                tileRepeat = st.patternTileRepeat,
                bumpEnabled = st.patternBumpEnabled,
                preserveEyes = st.patternKeepEyes,
                baseAlbedoForEyes = loadedModelTexture() ?: baseAlbedoBitmap,
                roughnessScan = uploadedRoughBitmap,
                size = size,
                onlyEyes = only
            )
        }
        val source = resolveLabBaseBitmap(st)
            ?: return TexturePainter.drawnFurBitmap(st.makerColorHex, size)
        val raw = if (st.labTwoTone) {
            TexturePainter.twoToneBitmap(
                source, st.labTopColor, st.labBottomColor,
                size = size, preserveEyes = st.labKeepModelEyes, onlyEyes = only
            ) ?: source.scale(size, size)
        } else if (st.makerSelection == "uvskin" && st.save.hasCustomSkin) {
            // The skin you made from an image goes on this model and keeps its own eyes.
            madeSkinTexture(source, size, only, st.labKeepModelEyes) ?: source.scale(size, size)
        } else if (st.labKeepOriginalTexture) {
            // A picture attached in the Lab shows itself first, with the eyes of the model on top.
            source.scale(size, size)
        } else {
            val makerDef = GameCatalog.MAKER_SKINS.find { it.id == st.makerSelection }
            if (makerDef != null) {
                TexturePainter.recolorMakerBitmap(
                    source, makerDef, null, size,
                    preserveEyes = st.labKeepModelEyes, mode = st.labRecolorMode,
                    tintStrength = st.labTintStrength, onlyEyes = only
                )
            } else {
                val customCol = if (st.makerSelection == "custom") st.makerColorHex else null
                TexturePainter.recolorMakerBitmap(
                    source, null, customCol, size,
                    preserveEyes = st.labKeepModelEyes, mode = st.labRecolorMode,
                    tintStrength = st.labTintStrength, onlyEyes = only
                )
            }
        }?.let { keepOwnEyes(it, st, size) } ?: return null
        val rough = uploadedRoughBitmap
        return if (rough != null && st.labSourceMode == LabSourceMode.PUFF_UV) {
            PatternLabPainter.applyRoughnessModulation(raw, rough).also { raw.recycle() }
        } else {
            raw
        }
    }

    /**
     * For a 3D model, the eyes live in its own texture at its own UV positions. Every colour or
     * type change puts them back from that texture, so the eyes stay on the model.
     */
    private fun keepOwnEyes(recolored: Bitmap, st: CandyUiState, size: Int): Bitmap {
        if (!st.labKeepModelEyes) return recolored
        val own = when (st.labSourceMode) {
            LabSourceMode.MODEL_3D -> importedModelHero?.baseColor
            LabSourceMode.FROM_IMAGE -> image3DSourceBitmap
            else -> null
        } ?: return recolored
        // Only the eye, mouth and cheek pixels come back, each at its own place in the model
        // texture. No box is copied, so a new skin never shows a square patch on the model.
        return TexturePainter.stampFeaturePixels(recolored, own, size, onlyEyesFor(st.labEditingCharId))
    }

    private fun rebuildMakerThumbs() {
        viewModelScope.launch(Dispatchers.Default) {
            val st = _uiState.value
            val only = onlyEyesFor(st.labEditingCharId)
            val source = resolveLabBaseBitmap(st) ?: TexturePainter.drawnFurBitmap(0xB07CF0, 128)
            val map = LinkedHashMap<String, Bitmap>()
            for (ms in GameCatalog.MAKER_SKINS) {
                TexturePainter.recolorMakerBitmap(
                    source, ms, null, 96,
                    mode = st.labRecolorMode, tintStrength = st.labTintStrength, onlyEyes = only
                )?.let { map[ms.id] = it }
            }
            TexturePainter.recolorMakerBitmap(
                source, null, st.makerColorHex, 96,
                mode = st.labRecolorMode, tintStrength = st.labTintStrength, onlyEyes = only
            )?.let {
                map["custom"] = it
            }
            if (st.labTwoTone) {
                TexturePainter.twoToneBitmap(
                    source, st.labTopColor, st.labBottomColor, size = 96, onlyEyes = only
                )?.let {
                    map["custom"] = it
                }
            }
            if (st.save.hasCustomSkin) {
                madeSkinTexture(source, 96, only, st.labKeepModelEyes)?.let { map["uvskin"] = it }
            }
            _uiState.update { it.copy(makerThumbs = map) }
            updateMakerStatusText()
            updateMakerPreviewModel()
        }
    }

    private fun updateMakerPreviewModel() {
        val st = _uiState.value
        val token = ++labPreviewToken
        // When the Lab paints a model, that model stays in the preview and shows the Lab look.
        val target = st.labSkinTargetId
        if (target != null) {
            if (st.viewerCharId != target) _uiState.update { it.copy(viewerCharId = target) }
            viewModelScope.launch(Dispatchers.Default) { paintLabTarget(target, token) }
            return
        }
        // In the Character Lab a picked model stays on the screen while the tools change.
        if (st.shopTab == ShopTab.MAKER && st.viewerCharId != null) {
            paintViewerModelNow(token)
            return
        }
        // A lab change takes the preview back from the viewer.
        if (st.viewerCharId != null) {
            _uiState.update { it.copy(viewerCharId = null, viewerSkinThumbs = emptyMap(), viewerPuffSkin = null) }
        }
        viewModelScope.launch(Dispatchers.Default) {
            val texBmp = resolveLabPreviewBitmap(st, 512)
            if (token != labPreviewToken) return@launch
            when (st.labSourceMode) {
                LabSourceMode.MODEL_3D -> {
                    makerPreviewRenderer.updatePreviewModel(
                        customHero = importedModelHero,
                        texBmp = texBmp,
                        resetToDefault = importedModelHero == null
                    )
                }
                LabSourceMode.FROM_IMAGE -> {
                    makerPreviewRenderer.updatePreviewModel(
                        customHero = image3DHero,
                        texBmp = texBmp,
                        resetToDefault = image3DHero == null
                    )
                }
                LabSourceMode.PUFF_UV -> {
                    // Show the UV skin on the model you loaded, so the eyes you see are its eyes.
                    val hero = importedModelHero ?: image3DHero
                    makerPreviewRenderer.updatePreviewModel(
                        customHero = hero,
                        texBmp = texBmp,
                        resetToDefault = hero == null
                    )
                }
                LabSourceMode.PATTERN_LAB -> {
                    // Show the pattern on the model you loaded, so every model takes a pattern.
                    val hero = importedModelHero ?: image3DHero
                    makerPreviewRenderer.updatePreviewModel(
                        customHero = hero,
                        texBmp = texBmp,
                        resetToDefault = hero == null
                    )
                }
            }
        }
    }

    private fun updateMakerStatusText() {
        val st = _uiState.value
        val modelDesc = when (st.labSourceMode) {
            LabSourceMode.PUFF_UV -> "Model: Puff Bro"
            LabSourceMode.PATTERN_LAB -> {
                val pat = GameCatalog.LAB_PATTERNS.find { it.id == st.patternId }
                "Pattern: ${pat?.name ?: st.patternId} (${st.patternTileRepeat}x)"
            }
            LabSourceMode.MODEL_3D -> "3D Model: ${st.labModelLoadedName ?: "None selected"}"
            LabSourceMode.FROM_IMAGE -> if (st.labImageSourceLoaded) "Image->3D: ${st.labImageStyle.name.removePrefix("IMAGE_3D_")}" else "Image->3D: Pick an image"
        }
        val texDesc = when {
            st.labSourceMode == LabSourceMode.PATTERN_LAB -> "Bump: ${if (st.patternBumpEnabled) "ON" else "OFF"}"
            st.makerUploadedAlbedo && st.makerUploadedRough -> "Albedo + Roughness scans"
            st.makerUploadedAlbedo -> "Custom Albedo scan"
            st.makerUploadedRough -> "Game UV + Roughness"
            st.labKeepModelEyes && !st.labKeepOriginalTexture -> "Body color changed, model eyes kept"
            st.labSourceMode == LabSourceMode.MODEL_3D && importedModelHero?.baseColor != null -> "Embedded texture"
            st.labSourceMode == LabSourceMode.FROM_IMAGE && st.labImageSourceLoaded -> "Image texture"
            else -> "Game UV texture"
        }
        val targetDesc = _uiState.value.labSkinTargetId?.let { " · Skin tools on ${labTargetName(it)}" } ?: ""
        _uiState.update { it.copy(makerStatus = "$modelDesc · $texDesc$targetDesc") }
    }

    /**
     * Playable characters shipped inside the app. Each is added once to the save,
     * locked behind 100 gold coins, and can then be given a custom skin in the lab.
     */
    /** [replaces] lists older ids of the same character; their unlock state and equip carry over. */
    private data class BuiltInCharacter(
        val id: String,
        val name: String,
        val asset: String,
        val accent: Int,
        val replaces: List<String> = emptyList(),
        /** Texture shipped with the model, used instead of a plain colour. */
        val texAsset: String? = null,
        /** True when the texture has eyes that stay when the skin changes. */
        val hasEyes: Boolean = false,
        /** True when the model takes its two eyes from the shape of its face. */
        val faceEyes: Boolean = false,
        /** Height of the face eyes on the model, as a part of its radius. */
        val faceEyeHeight: Float = GltfMeshLoader.FACE_EYE_HEIGHT,
        /** True when a skin paints the whole body of this model and keeps only its eyes. */
        val onlyEyes: Boolean = false
    )

    /** True when this model gets its two eyes from the shape of its face. */
    private fun faceEyesFor(charId: String?): Boolean =
        charId?.let { id -> builtInCharacters.find { it.id == id }?.faceEyes } ?: false

    /** The face eye height of a built-in model, or the default for any other model. */
    private fun faceEyeHeightFor(charId: String?): Float =
        charId?.let { id -> builtInCharacters.find { it.id == id }?.faceEyeHeight } ?: GltfMeshLoader.FACE_EYE_HEIGHT

    /** The eye balls saved with a character. They stay on the model with every skin. */
    private fun eyesOf(ch: CustomCharacterDef): List<HeroEye> =
        ch.eyeData.chunked(7).filter { it.size == 7 }.map {
            HeroEye(it[0], it[1], it[2], it[3], it[4], it[5], it[6])
        }

    /** The numbers kept in the save file for the eye balls of a model. */
    private fun eyeDataOf(eyes: List<HeroEye>): List<Float> =
        eyes.flatMap { listOf(it.x, it.y, it.z, it.nx, it.ny, it.nz, it.radius) }

    private val builtInCharacters = listOf(
        BuiltInCharacter(
            "char_donut3", "Donut Sphere", "models/donut_sphere.glb", 0xFF7AB8,
            replaces = listOf("char_donut", "char_donut2"),
            texAsset = "textures/sprinkles.jpg"
        ),
        BuiltInCharacter(
            // char_puffle5: new white-and-black eyes. Saves that hold the older ids are upgraded
            // (unlock state and equip carry over), so they get the new texture too.
            "char_puffle5", "Blue Puffle", "models/blue_puffle.glb", 0x5AA9FF,
            replaces = listOf("char_puffle", "char_puffle2", "char_puffle3"),
            texAsset = "textures/puffle_face.png", hasEyes = true,
            // The eyes are painted on the texture from the eye texture, at the model's eye places.
            faceEyes = false,
            // Height of the eyes on the model (the painted eyes sit at the middle of the face).
            faceEyeHeight = 0f
        ),
        BuiltInCharacter(
            // The Sketchfab puffle, baked into one texture: the body and the eye texture share it,
            // so a skin changes the body colour and the dark eyes stay on the model.
            "char_puffle7", "Sketch Puffle", "models/puffle_new.glb", 0x5AA9FF,
            texAsset = "textures/puffle_new_atlas.png", hasEyes = true
        ),
        BuiltInCharacter(
            // char_fluffy14: small eyes, each one in a fur hollow on the face, like the close-up of
            // the reference sheet. Each eye has a dark ring, an indigo middle and a white star, a
            // small mouth sits between them and a pale pink cheek on each side. The eye and the
            // cheek colors stay under the rules that keep them when a skin paints the body. Saves
            // that hold the older ids are upgraded, so the model is made again.
            "char_fluffy16", "Fluffy Creature", "models/fluffy_creature.glb", 0xFFD36B,
            replaces = listOf(
                "char_fluffy", "char_fluffy2", "char_fluffy3", "char_fluffy4", "char_fluffy5",
                "char_fluffy6", "char_fluffy7", "char_fluffy8", "char_fluffy9", "char_fluffy10",
                "char_fluffy11", "char_fluffy12", "char_fluffy13", "char_fluffy14", "char_fluffy15"
            ),
            texAsset = "textures/fluffy_face.png", hasEyes = true,
            // Each eye is a real ball in the fur, not paint, so it keeps its depth from the side.
            // The eyes sit in the middle of the face and come from the shape of the model, one
            // mirrored from the other, so they are always level and never too low.
            faceEyes = true
        ),
        // A marshmallow bunny, built by tools/bunny_build.py. It carries its own UV map: one
        // square per part in a 3x3 atlas, so the texture places of this model are kept and the
        // whole UV set can be shown. onlyEyes paints the whole body under a skin and keeps its
        // dark eyes and the grey-white shine, like the penguin.
        BuiltInCharacter(
            "char_bunny", "Mallow Bunny", "models/bunny.glb", 0xFFE0C0,
            texAsset = "textures/bunny_base.png", hasEyes = true, onlyEyes = true
        ),
        // Three characters with no texture in the file: their eyes are real eye balls on the face,
        // like the Fluffy Creature, so the eyes stay on the body when a skin paints it.
        BuiltInCharacter(
            "char_galaxy_ram", "Galaxy Ram", "models/galaxy_ram.glb", 0x7A4BFF,
            hasEyes = true, faceEyes = true,
            faceEyeHeight = -0.07f
        ),
        BuiltInCharacter(
            "char_pink_fluffy", "Pink Fluffy", "models/pink_fluffy.glb", 0xFF8FC8,
            hasEyes = true, faceEyes = true,
            faceEyeHeight = -0.15f
        ),
        BuiltInCharacter(
            "char_crystal_creature", "Crystal Creature", "models/crystal_creature.glb", 0x7FD8FF,
            hasEyes = true, faceEyes = true,
            faceEyeHeight = -0.07f
        ),
        // Merged offline into one mesh with one 512px atlas (body, eyes, grey fill), so it has no
        // separate texAsset: the loader takes the atlas embedded in the GLB.
        BuiltInCharacter(
            "char_puffle4", "Puffle", "models/puffle.glb", 0x4FB3E8,
            hasEyes = true
        ),
        // A second, separate Puffle from the same upload (puffle (1).glb), built by
        // tools/puffle_build.py into its own file. It has its own save entry, its own skins and
        // its own UVs and eyes, like Puffle above.
        BuiltInCharacter(
            "char_puffle6", "Puffle 2", "models/puffle2.glb", 0x4FB3E8,
            hasEyes = true
        ),
        // The penguin came as a 1,000,000-triangle sculpt. tools/penguin_build.py makes it small
        // (96,000 triangles) and paints it in the wrap-around texture space: dark body, cream
        // face and belly, orange beak and feet, two dark eyes. onlyEyes gives a skin the whole
        // body and keeps the dark eyes, so no colour rule has to decide what an eye is.
        BuiltInCharacter(
            "char_penguin", "Penguin", "models/penguin.glb", 0x6C4A96,
            texAsset = "textures/penguin_base.png", hasEyes = true,
            // A skin paints the whole penguin, cream face and belly included. Only its eyes stay.
            onlyEyes = true
        ),
        // New textured characters from the GitHub uploads, built by tools/character_build.py.
        // Each has its own baked wrap-around texture, so it keeps the face of its upload and
        // gets every built-in feature: gem unlock, shop card, skins, Character Lab and viewer.
        BuiltInCharacter(
            "char_blue_puffle2", "Blue Puffle 2", "models/blue_puffle2.glb", 0x5AA9FF,
            texAsset = "textures/blue_puffle2_base.png", hasEyes = true
        ),
        BuiltInCharacter(
            "char_crystal_creature2", "Crystal Creature 2", "models/crystal_creature2.glb", 0x7FD8FF,
            texAsset = "textures/crystal_creature2_base.png", hasEyes = true
        ),
        BuiltInCharacter(
            "char_cute_penguin", "Cute Penguin", "models/cute_penguin.glb", 0x6C4A96,
            texAsset = "textures/cute_penguin_base.png", hasEyes = true
        ),
        BuiltInCharacter(
            "char_donut4", "Donut Sphere 2", "models/donut_sphere2.glb", 0xFF7AB8,
            texAsset = "textures/donut_sphere2_base.png"
        ),
        BuiltInCharacter(
            "char_fluffy17", "Fluffy Creature 2", "models/fluffy_creature2.glb", 0xFFD36B,
            texAsset = "textures/fluffy_creature2_base.png", hasEyes = true
        ),
        BuiltInCharacter(
            "char_fluffy18", "Fluffy Creature 3", "models/fluffy_creature3.glb", 0xFF8FC8,
            texAsset = "textures/fluffy_creature3_base.png", hasEyes = true
        ),
        BuiltInCharacter(
            "char_galaxy_ram2", "Galaxy Ram 2", "models/galaxy_ram2.glb", 0x7A4BFF,
            texAsset = "textures/galaxy_ram2_base.png", hasEyes = true
        ),
        BuiltInCharacter(
            "char_penguin2", "Penguin 2", "models/penguin2.glb", 0x3E6BA8,
            texAsset = "textures/penguin2_base.png", hasEyes = true
        ),
        // Ported from the Puffle Rush repo, kept under "PR" names so they sit beside the characters above.
        // Meshes are decimated to 60k faces and saved as plain GLB with 16-bit indices, because the loader
        // reads no other index type. Their textures are PNG; no eye areas are mapped.
        BuiltInCharacter(
            "char_pr_blue", "PR Blue Puffle", "models/blue_puffle_pr.glb", 0x5AA9FF,
            texAsset = "textures/blue_puffle_pr.png"
        ),
        BuiltInCharacter(
            "char_pr_fluffy", "PR Fluffy Creature", "models/fluffy_creature_pr.glb", 0xFFD36B,
            texAsset = "textures/fluffy_creature_pr.png"
        ),
        BuiltInCharacter(
            "char_pr_crystal", "PR Crystal Creature", "models/pr_crystal_creature.glb", 0x7AA8FF,
            texAsset = "textures/pr_crystal_creature.png"
        ),
        BuiltInCharacter(
            "char_pr_galaxy", "PR Galaxy Ram", "models/pr_galaxy_ram.glb", 0x9B6BFF,
            texAsset = "textures/pr_galaxy_ram.png"
        ),
        BuiltInCharacter(
            "char_pr_penguin", "PR Penguin", "models/pr_penguin.glb", 0x3C5A8A,
            texAsset = "textures/pr_penguin.png"
        )
    )

    /**
     * True when this model paints its whole body under a skin and keeps only its eyes. It is a
     * choice of the model, not a colour rule, so a cream body never counts as an eye.
     */
    private fun onlyEyesFor(charId: String?): Boolean =
        charId != null && builtInCharacters.any { it.id == charId && it.onlyEyes }

    /**
     * True when a skin must keep the eyes of this model. A model with no eyes, like Donut Sphere,
     * takes the whole skin on its body, so its texture detail never holds the skin back.
     */
    private fun keepsEyesFor(charId: String?): Boolean {
        if (charId == null) return true
        return builtInCharacters.find { it.id == charId }?.hasEyes ?: true
    }

    private suspend fun seedBuiltInCharacters(save: SaveData): SaveData = withContext(Dispatchers.IO) {
        val missing = builtInCharacters.filter { b -> save.customCharacters.none { it.id == b.id } }
        if (missing.isEmpty()) return@withContext save

        val app = getApplication<Application>()
        var chars = save.customCharacters
        var skin = save.skin
        var owned = save.skins
        for (b in missing) {
            runCatching {
                val cacheFile = File(app.cacheDir, b.asset.substringAfterLast('/'))
                app.assets.open(b.asset).use { input ->
                    cacheFile.outputStream().use { input.copyTo(it) }
                }
                val hero = GltfMeshLoader.loadCustomModelFromUri(app, Uri.fromFile(cacheFile))
                    ?: return@runCatching
                val meshFile = repo.saveCharacterMesh(b.id, hero.mesh) ?: return@runCatching
                // The eye balls are put on the model when it is drawn.
                val texBmp = b.texAsset?.let { TexturePainter.loadAssetBitmap(app, it, 512) }
                    ?: hero.baseColor
                    ?: TexturePainter.drawnFurBitmap(b.accent, 512)
                val texFile = repo.saveCharacterTexture(b.id, texBmp) ?: return@runCatching

                // Only after the new model is ready, retire the older version of this character.
                val old = chars.filter { it.id in b.replaces }
                val newDef = CustomCharacterDef(
                    id = b.id,
                    name = b.name,
                    modelKind = CustomModelKind.IMPORTED_3D,
                    meshFile = meshFile,
                    texFile = texFile,
                    accentColor = b.accent,
                    unlockType = UnlockRuleType.GEMS,
                    unlockTarget = 100,
                    unlocked = old.any { it.unlocked },
                    asPrize = false,
                    // The eyes of the model are saved with it, so a skin never takes them away.
                    eyeData = eyeDataOf(
                        GltfMeshLoader.eyeAnchors(hero.mesh, useFaceEyes = b.faceEyes, heightFrac = b.faceEyeHeight)
                    )
                )
                old.forEach { repo.deleteCharacterAssets(it) }
                chars = chars.filterNot { it.id in b.replaces } + newDef
                if (skin in b.replaces) skin = b.id
                // The shop skins bought for the older id belong to the new id, so a player keeps
                // every skin bought for this model.
                owned = owned.map { key ->
                    val oldId = key.substringBefore("::", "")
                    if (oldId in b.replaces) "${b.id}::${key.substringAfter("::")}" else key
                }
            }
        }

        val seeded = save.copy(customCharacters = chars, skin = skin, skins = owned.distinct())
        repo.save(seeded)
        seeded
    }

    private fun applyHeroSkin(save: SaveData) {
        viewModelScope.launch(Dispatchers.IO) {
            val customChar = save.customCharacters.find { it.id == save.skin }
            if (customChar != null) {
                val meshData = repo.loadCharacterMesh(customChar.meshFile)
                val ownTex = repo.loadCharacterTexture(customChar.texFile)
                // The skin colors the model texture and keeps its own eyes, so the model stays readable.
                val charSkin = GameCatalog.skinsForModel(save.hasCustomSkin).find { it.id == customChar.skin }
                val texBmp = skinnedTexture(ownTex, charSkin, customChar.id, 512)
                val customHero = meshData?.let {
                    GltfMeshLoader.normalizeHeroMesh(
                        it, texBmp, eyesOf(customChar), useFaceEyes = faceEyesFor(customChar.id), faceEyeHeight = faceEyeHeightFor(customChar.id)
                    )
                }
                glRenderer.requestHeroAppearance(
                    customHero = customHero,
                    clearCustomMesh = customHero == null,
                    texBmp = texBmp
                )
                return@launch
            }

            if (save.skin == "custom" && customSkinBitmap != null) {
                // The eyes of Puff stay on top of My UV Skin, also when the skin is a picture.
                val bmp = puffCustomSkinTexture(save.madeSkinPattern, save.madeSkinRepeat, 512)
                    ?: customSkinBitmap
                glRenderer.requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = bmp)
                return@launch
            }
            val makerSkin = if (save.maker.isNotEmpty()) GameCatalog.MAKER_SKINS.find { it.id == save.maker } else null
            if (makerSkin != null) {
                val bmp = TexturePainter.recolorMakerBitmap(baseAlbedoBitmap, makerSkin, null, 512)
                glRenderer.requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = bmp)
                return@launch
            }
            val baseTex = baseAlbedoBitmap
            val plushPhoto = plushPhotoBitmap
            if (save.skin == "plush" && baseTex != null && plushPhoto != null) {
                // The fur colour and grain come from the plush photo, the eyes from the model.
                val bmp = TexturePainter.plushSkinBitmap(baseTex, plushPhoto, 512)
                glRenderer.requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = bmp)
                return@launch
            }
            val skin = GameCatalog.allSkins(save.hasCustomSkin).find { it.id == save.skin } ?: GameCatalog.BASE_SKINS[0]
            val bmp = TexturePainter.recolorSkinBitmap(baseAlbedoBitmap, skin, 512)
            glRenderer.requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = bmp)
        }
    }

    private fun resolveFileName(ctx: Application, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    private fun persistSave(data: SaveData) {
        val revision = saveRevision.incrementAndGet()
        viewModelScope.launch {
            saveWriteMutex.withLock {
                if (revision == saveRevision.get()) repo.save(data)
            }
        }
    }

    private fun updateSaveAndSync(updated: SaveData, resetTheme: Boolean = false) {
        _uiState.update { it.copy(save = updated) }
        engine.syncSave(updated, resetTheme = resetTheme)
        persistSave(updated)
    }

    override fun onCleared() {
        audio.shutdown()
        super.onCleared()
    }
}
