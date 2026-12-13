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
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.CandyAudio
import com.example.data.CustomCharacterDef
import com.example.data.CustomModelKind
import com.example.data.GameCatalog
import com.example.data.GameMode
import com.example.data.SaveData
import com.example.data.SaveRepository
import com.example.data.UnlockRuleType
import com.example.engine.CandyRushEngine
import com.example.engine.CandyRushGLRenderer
import com.example.engine.EngineEventListener
import com.example.engine.HudSnapshot
import com.example.engine.MakerPreviewGLRenderer
import com.example.graphics.GltfMeshLoader
import com.example.graphics.ImageTo3DGenerator
import com.example.graphics.LoadedGltfHero
import com.example.graphics.TexturePainter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

enum class ShopTab { SKINS, TRAILS, WORLD, CODE, MAKER }
enum class LabSourceMode { PUFF_UV, MODEL_3D, FROM_IMAGE }

@Immutable
data class CandyUiState(
    val save: SaveData = SaveData(),
    val hud: HudSnapshot = HudSnapshot(),
    val shopOpen: Boolean = false,
    val shopTab: ShopTab = ShopTab.SKINS,
    val levelsOpen: Boolean = false,
    val codeModalOpen: Boolean = false,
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
    val trailThumbs: Map<String, Bitmap> = emptyMap(),
    val worldThumbs: Map<String, Bitmap> = emptyMap(),
    val plushThumb: Bitmap? = null,
    val skyThumb: Bitmap? = null,
    // Character Lab state
    val labSourceMode: LabSourceMode = LabSourceMode.PUFF_UV,
    val labCharacterName: String = "My Candy Bro",
    val labModelLoadedName: String? = null,
    val labImageSourceLoaded: Boolean = false,
    val labImageStyle: CustomModelKind = CustomModelKind.IMAGE_3D_RELIEF,
    val labUnlockType: UnlockRuleType = UnlockRuleType.UNLOCKED,
    val labUnlockTarget: Int = 500,
    val labKeepOriginalTexture: Boolean = true,
    // Daily awards state
    val dailyOpen: Boolean = false,
    val dailyClaimable: Boolean = false,
    val dailyNextDayIndex: Int = 0
)

class GameViewModel(application: Application) : AndroidViewModel(application), EngineEventListener {

    private val repo = SaveRepository(application)
    val audio = CandyAudio(application)
    val engine = CandyRushEngine(audio, this)
    val glRenderer = CandyRushGLRenderer(application, engine)
    val makerPreviewRenderer = MakerPreviewGLRenderer(application)

    private val _uiState = MutableStateFlow(CandyUiState())
    val uiState: StateFlow<CandyUiState> = _uiState.asStateFlow()

    private var baseAlbedoBitmap: Bitmap? = null
    private var uploadedAlbedoBitmap: Bitmap? = null
    private var customSkinBitmap: Bitmap? = null

    private var importedModelHero: LoadedGltfHero? = null
    private var image3DSourceBitmap: Bitmap? = null
    private var image3DHero: LoadedGltfHero? = null

    private var shopOpenedFromPause = false
    private var shopWasPlaying = false
    private var toastJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            val loadedSave = repo.load()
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

            // Pre-generate shop thumbnails & custom character thumbnails in background
            val skinThumbs = withContext(Dispatchers.Default) {
                GameCatalog.BASE_SKINS.associate { skin ->
                    val thumb = if (skin.isPlushImage && plushBmp != null) {
                        Bitmap.createScaledBitmap(plushBmp, 96, 96, true)
                    } else {
                        TexturePainter.recolorSkinBitmap(baseBmp, skin, 96)
                            ?: TexturePainter.drawnFurBitmap(skin.color, 96)
                    }
                    skin.id to thumb
                }
            }
            val customThumbs = withContext(Dispatchers.IO) {
                buildMap {
                    for (ch in loadedSave.customCharacters) {
                        val bmp = repo.loadCharacterTexture(ch.texFile)
                        if (bmp != null) {
                            put(ch.id, Bitmap.createScaledBitmap(bmp, 96, 96, true))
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
            audio.enabled = loadedSave.soundEnabled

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
        viewModelScope.launch {
            repo.save(engine.save)
        }
    }

    override fun onSaveMutated(newSave: SaveData) {
        _uiState.update { it.copy(save = newSave) }
        viewModelScope.launch {
            repo.save(newSave)
        }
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

    fun toggleSound() {
        val cur = _uiState.value.save
        val next = !cur.soundEnabled
        audio.enabled = next
        val updated = cur.copy(soundEnabled = next)
        updateSaveAndSync(updated)
        if (next) audio.sfxUiClick()
        showToast(if (next) "Sound effects on" else "Sound effects muted")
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
        val cur = _uiState.value.save
        val today = currentLocalEpochDay()
        if (!cur.canClaimDaily(today)) {
            showToast("Today's reward already claimed!")
            return
        }
        val dayIdx = cur.nextDailyDayIndex(today)
        val reward = GameCatalog.DAILY_REWARDS[dayIdx]
        val newStreak = if (cur.lastClaimEpochDay >= 0L && today - cur.lastClaimEpochDay == 1L) {
            cur.dailyStreak + 1
        } else {
            1
        }
        val bonusSkins = if (reward.bonusSkinId != null && reward.bonusSkinId !in cur.skins) {
            cur.skins + reward.bonusSkinId
        } else {
            cur.skins
        }
        val updated = cur.copy(
            gems = cur.gems + reward.gems,
            crowns = cur.crowns + reward.crowns,
            skins = bonusSkins,
            dailyStreak = newStreak,
            lastClaimEpochDay = today
        )
        audio.sfxDailyReward()
        onVibrate(45L)
        _uiState.update {
            it.copy(
                dailyClaimable = false,
                dailyNextDayIndex = dayIdx,
                dailyOpen = false
            )
        }
        updateSaveAndSync(updated)
        val bonusSuffix = if (reward.bonusSkinId != null) " + Gold Puff!" else ""
        showToast("Day ${reward.day} Reward: +${reward.gems} ◆, +${reward.crowns} 👑$bonusSuffix")
    }

    private fun currentLocalEpochDay(): Long {
        val cal = java.util.Calendar.getInstance()
        val offsetMs = cal.timeZone.getOffset(cal.timeInMillis)
        return (cal.timeInMillis + offsetMs) / 86_400_000L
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
        _uiState.update { it.copy(shopOpen = false, levelsOpen = false, codeModalOpen = false, dailyOpen = false) }
        audio.sfxUiClick()
        engine.returnToMenu()
    }

    fun openLevels() {
        audio.sfxUiClick()
        _uiState.update { it.copy(levelsOpen = true) }
    }

    fun closeLevels() {
        _uiState.update { it.copy(levelsOpen = false) }
    }

    fun chooseLevel(levelId: String) {
        val cur = _uiState.value.save
        val lv = GameCatalog.LEVELS.find { it.id == levelId } ?: return
        if (!cur.isLevelOpen(lv)) {
            showToast("Reach ${lv.goal} to open")
            return
        }
        audio.sfxUiClick()
        val updated = cur.copy(level = levelId)
        updateSaveAndSync(updated, resetTheme = true)
        closeLevels()
        showToast(lv.name)
    }

    fun openShop(tab: ShopTab = _uiState.value.shopTab, fromPause: Boolean = false) {
        val mode = _uiState.value.hud.mode
        shopWasPlaying = mode == GameMode.PLAYING
        shopOpenedFromPause = fromPause || mode == GameMode.PAUSED
        if (shopWasPlaying) engine.pauseIfPlaying()
        _uiState.update { it.copy(shopOpen = true, shopTab = tab, codeModalOpen = tab == ShopTab.CODE) }
        if (tab == ShopTab.MAKER) updateMakerPreviewModel()
    }

    fun closeShop() {
        val resume = shopWasPlaying && !shopOpenedFromPause && _uiState.value.hud.mode == GameMode.PAUSED
        shopWasPlaying = false
        shopOpenedFromPause = false
        _uiState.update { it.copy(shopOpen = false, codeModalOpen = false) }
        if (resume) engine.togglePause()
    }

    fun selectShopTab(tab: ShopTab) {
        if (tab == ShopTab.CODE) {
            _uiState.update { it.copy(codeModalOpen = true) }
        } else {
            _uiState.update { it.copy(shopTab = tab, codeModalOpen = false) }
            if (tab == ShopTab.MAKER) updateMakerPreviewModel()
        }
    }

    fun closeCodeModal() {
        _uiState.update { it.copy(codeModalOpen = false) }
    }

    fun chooseSkinOrTrail(isSkin: Boolean, id: String) {
        val cur = _uiState.value.save
        if (isSkin) {
            val customChar = cur.customCharacters.find { it.id == id }
            if (customChar != null) {
                var chars = cur.customCharacters
                var gems = cur.gems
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
                        UnlockRuleType.UNLOCKED -> {
                            chars = chars.map { if (it.id == id) it.copy(unlocked = true) else it }
                        }
                    }
                }
                val updated = cur.copy(gems = gems, customCharacters = chars, skin = id, maker = "")
                updateSaveAndSync(updated)
                applyHeroSkin(updated)
                showToast("Playing as ${customChar.name}")
                return
            }
        }

        val price = if (isSkin) {
            GameCatalog.allSkins(cur.hasCustomSkin).find { it.id == id }?.price ?: return
        } else {
            GameCatalog.TRAILS.find { it.id == id }?.price ?: return
        }
        val owned = if (isSkin) cur.skins else cur.trails
        var gems = cur.gems
        var newOwned = owned
        val purchased = id !in owned
        if (purchased) {
            if (gems < price) {
                _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
                return
            }
            gems -= price
            newOwned = owned + id
        }
        if (purchased) audio.sfxUnlock() else audio.sfxUiClick()
        val updated = if (isSkin) {
            cur.copy(gems = gems, skins = newOwned, skin = id, maker = "")
        } else {
            cur.copy(gems = gems, trails = newOwned, trail = id)
        }
        updateSaveAndSync(updated)
        applyHeroSkin(updated)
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
        val tag = "$key:$id"
        var gems = cur.gems
        var worldList = cur.world
        val purchased = tag !in worldList
        if (purchased) {
            if (gems < item.price) {
                _uiState.update { it.copy(walletShakeTick = it.walletShakeTick + 1) }
                return
            }
            gems -= item.price
            worldList = worldList + tag
        }
        if (purchased) audio.sfxUnlock() else audio.sfxUiClick()
        val updated = when (key) {
            "sky" -> cur.copy(gems = gems, world = worldList, sky = id)
            "coin" -> cur.copy(gems = gems, world = worldList, coin = id)
            else -> cur.copy(gems = gems, world = worldList, gem = id)
        }
        updateSaveAndSync(updated)
        glRenderer.updatePickupStyles(updated.coin, updated.gem)
    }

    // ------------------------------------------------------------------
    // Character Lab (UV Skins + Custom 3D Models + Image-to-3D + Unlockables)
    // ------------------------------------------------------------------
    fun setLabSourceMode(mode: LabSourceMode) {
        _uiState.update { st ->
            st.copy(
                labSourceMode = mode,
                labKeepOriginalTexture = mode != LabSourceMode.PUFF_UV
            )
        }
        updateMakerStatusText()
        rebuildMakerThumbs()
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
        }
        _uiState.update { it.copy(labUnlockType = type, labUnlockTarget = defaultTarget) }
    }

    fun setLabUnlockTarget(target: Int) {
        _uiState.update { it.copy(labUnlockTarget = target) }
    }

    fun setLabKeepOriginalTexture(keep: Boolean) {
        _uiState.update { it.copy(labKeepOriginalTexture = keep) }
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

    fun loadCustom3DModel(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val fileName = resolveFileName(ctx, uri) ?: "CustomModel.glb"
            val hero = GltfMeshLoader.loadCustomModelFromUri(ctx, uri)
            if (hero == null) {
                showToast("Could not parse 3D model. Use .glb, .gltf, or .obj")
                return@launch
            }
            importedModelHero = hero
            val baseName = fileName.substringBeforeLast('.').take(18).ifBlank { "3D Model" }
            _uiState.update {
                it.copy(
                    labSourceMode = LabSourceMode.MODEL_3D,
                    labModelLoadedName = fileName,
                    labCharacterName = if (it.labCharacterName == "My Candy Bro" || it.labCharacterName.isBlank()) baseName else it.labCharacterName,
                    labKeepOriginalTexture = uploadedAlbedoBitmap == null && hero.baseColor != null
                )
            }
            rebuildMakerThumbs()
            updateMakerPreviewModel()
            showToast("Loaded 3D model: $fileName")
        }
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
            val scaled = Bitmap.createScaledBitmap(decoded, 512, 512, true)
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
                uploadedAlbedoBitmap = Bitmap.createScaledBitmap(decoded, 512, 512, true)
                _uiState.update { it.copy(makerUploadedAlbedo = true, labKeepOriginalTexture = true) }
                rebuildMakerThumbs()
                updateMakerPreviewModel()
                showToast("Texture image attached")
            } else {
                _uiState.update { it.copy(makerUploadedRough = true) }
                updateMakerStatusText()
                showToast("Roughness scan loaded")
            }
        }
    }

    fun createAndAddCharacter() {
        val st = _uiState.value
        if (st.labSourceMode == LabSourceMode.MODEL_3D && importedModelHero == null) {
            showToast("Pick a .glb, .gltf, or .obj 3D model first")
            return
        }
        if (st.labSourceMode == LabSourceMode.FROM_IMAGE && image3DHero == null) {
            showToast("Pick an image to sculpt into 3D first")
            return
        }

        viewModelScope.launch(Dispatchers.Default) {
            val charId = "char_${System.currentTimeMillis()}"
            val cleanName = st.labCharacterName.trim().ifBlank {
                when (st.labSourceMode) {
                    LabSourceMode.MODEL_3D -> st.labModelLoadedName?.substringBeforeLast('.')?.take(16) ?: "3D Custom"
                    LabSourceMode.FROM_IMAGE -> "Image 3D"
                    LabSourceMode.PUFF_UV -> "Custom Puff"
                }
            }

            val hero: LoadedGltfHero? = when (st.labSourceMode) {
                LabSourceMode.MODEL_3D -> importedModelHero
                LabSourceMode.FROM_IMAGE -> image3DHero
                LabSourceMode.PUFF_UV -> null
            }

            val modelKind = when (st.labSourceMode) {
                LabSourceMode.MODEL_3D -> CustomModelKind.IMPORTED_3D
                LabSourceMode.FROM_IMAGE -> st.labImageStyle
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
                unlocked = unlockedNow
            )

            val thumb = Bitmap.createScaledBitmap(texBitmap, 96, 96, true)
            val cur = _uiState.value.save
            val updated = cur.copy(
                customCharacters = cur.customCharacters + newChar,
                skin = if (unlockedNow) charId else cur.skin,
                maker = if (unlockedNow) "" else cur.maker
            )

            _uiState.update { state ->
                state.copy(
                    customCharThumbs = state.customCharThumbs + (charId to thumb),
                    shopTab = ShopTab.SKINS
                )
            }
            updateSaveAndSync(updated)
            audio.sfxUnlock()
            if (unlockedNow) {
                applyHeroSkin(updated)
                showToast("Added & playing as $cleanName!")
            } else {
                val hint = if (newChar.unlockType == UnlockRuleType.SCORE) {
                    "Added $cleanName — reach ${newChar.unlockTarget} pts in a run to unlock!"
                } else {
                    "Added $cleanName — unlock in Shop for ${newChar.unlockTarget} ◆!"
                }
                showToast(hint)
            }
        }
    }

    fun applyMakerSkin() {
        createAndAddCharacter()
    }

    fun saveMakerPngToPictures() {
        val st = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = resolveLabPreviewBitmap(st, size = 1024) ?: return@launch
            val safeId = st.labCharacterName.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { st.makerSelection }
            val fileName = "candy_char_${safeId}.png"
            val ctx = getApplication<Application>()
            val ok = runCatching {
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
            if (ok) showToast("Saved $fileName")
            else showToast("Could not save PNG")
        }
    }

    private fun resolveLabBaseBitmap(st: CandyUiState): Bitmap? = when (st.labSourceMode) {
        LabSourceMode.MODEL_3D -> uploadedAlbedoBitmap ?: importedModelHero?.baseColor ?: baseAlbedoBitmap
        LabSourceMode.FROM_IMAGE -> uploadedAlbedoBitmap ?: image3DSourceBitmap ?: baseAlbedoBitmap
        LabSourceMode.PUFF_UV -> uploadedAlbedoBitmap ?: baseAlbedoBitmap
    }

    private fun resolveLabPreviewBitmap(st: CandyUiState, size: Int = 512): Bitmap? {
        val source = resolveLabBaseBitmap(st)
            ?: return TexturePainter.drawnFurBitmap(st.makerColorHex, size)
        if (st.labKeepOriginalTexture && st.labSourceMode != LabSourceMode.PUFF_UV) {
            return Bitmap.createScaledBitmap(source, size, size, true)
        }
        val makerDef = GameCatalog.MAKER_SKINS.find { it.id == st.makerSelection }
        if (makerDef != null) {
            return TexturePainter.recolorMakerBitmap(source, makerDef, null, size)
        }
        val customCol = if (st.makerSelection == "custom") st.makerColorHex else null
        return TexturePainter.recolorMakerBitmap(source, null, customCol, size)
    }

    private fun rebuildMakerThumbs() {
        viewModelScope.launch(Dispatchers.Default) {
            val st = _uiState.value
            val source = resolveLabBaseBitmap(st) ?: TexturePainter.drawnFurBitmap(0xB07CF0, 128)
            val map = LinkedHashMap<String, Bitmap>()
            for (ms in GameCatalog.MAKER_SKINS) {
                TexturePainter.recolorMakerBitmap(source, ms, null, 96)?.let { map[ms.id] = it }
            }
            TexturePainter.recolorMakerBitmap(source, null, st.makerColorHex, 96)?.let {
                map["custom"] = it
            }
            _uiState.update { it.copy(makerThumbs = map) }
            updateMakerStatusText()
            updateMakerPreviewModel()
        }
    }

    private fun updateMakerPreviewModel() {
        val st = _uiState.value
        viewModelScope.launch(Dispatchers.Default) {
            val texBmp = resolveLabPreviewBitmap(st, 512)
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
                    makerPreviewRenderer.updatePreviewModel(
                        customHero = null,
                        texBmp = texBmp,
                        resetToDefault = true
                    )
                }
            }
        }
    }

    private fun updateMakerStatusText() {
        val st = _uiState.value
        val modelDesc = when (st.labSourceMode) {
            LabSourceMode.PUFF_UV -> "Model: Puff Bro"
            LabSourceMode.MODEL_3D -> "3D Model: ${st.labModelLoadedName ?: "None selected"}"
            LabSourceMode.FROM_IMAGE -> if (st.labImageSourceLoaded) "Image->3D: ${st.labImageStyle.name.removePrefix("IMAGE_3D_")}" else "Image->3D: Pick an image"
        }
        val texDesc = when {
            st.makerUploadedAlbedo -> "Custom texture"
            st.labSourceMode == LabSourceMode.MODEL_3D && importedModelHero?.baseColor != null -> "Embedded texture"
            st.labSourceMode == LabSourceMode.FROM_IMAGE && st.labImageSourceLoaded -> "Image texture"
            else -> "Game UV texture"
        }
        _uiState.update { it.copy(makerStatus = "$modelDesc · $texDesc") }
    }

    private fun applyHeroSkin(save: SaveData) {
        viewModelScope.launch(Dispatchers.IO) {
            val customChar = save.customCharacters.find { it.id == save.skin }
            if (customChar != null) {
                val meshData = repo.loadCharacterMesh(customChar.meshFile)
                val texBmp = repo.loadCharacterTexture(customChar.texFile)
                val customHero = meshData?.let { GltfMeshLoader.normalizeHeroMesh(it, texBmp) }
                glRenderer.requestHeroAppearance(
                    customHero = customHero,
                    clearCustomMesh = customHero == null,
                    texBmp = texBmp,
                    isPlush = false
                )
                return@launch
            }

            if (save.skin == "custom" && customSkinBitmap != null) {
                glRenderer.requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = customSkinBitmap, isPlush = false)
                return@launch
            }
            if (save.skin == "plush") {
                glRenderer.requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = null, isPlush = true)
                return@launch
            }
            val makerSkin = if (save.maker.isNotEmpty()) GameCatalog.MAKER_SKINS.find { it.id == save.maker } else null
            if (makerSkin != null) {
                val bmp = TexturePainter.recolorMakerBitmap(baseAlbedoBitmap, makerSkin, null, 512)
                glRenderer.requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = bmp, isPlush = false)
                return@launch
            }
            val skin = GameCatalog.allSkins(save.hasCustomSkin).find { it.id == save.skin } ?: GameCatalog.BASE_SKINS[0]
            val bmp = TexturePainter.recolorSkinBitmap(baseAlbedoBitmap, skin, 512)
            glRenderer.requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = bmp, isPlush = false)
        }
    }

    private fun resolveFileName(ctx: Application, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    private fun updateSaveAndSync(updated: SaveData, resetTheme: Boolean = false) {
        _uiState.update { it.copy(save = updated) }
        engine.syncSave(updated, resetTheme = resetTheme)
        viewModelScope.launch {
            repo.save(updated)
        }
    }

    override fun onCleared() {
        audio.shutdown()
        super.onCleared()
    }
}
