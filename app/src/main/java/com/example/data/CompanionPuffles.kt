package com.example.data

/**
 * Companion Puffles — the sprite-inspired companion line (Solo's approved
 * preview, DESIGN.md in the puffle-sprite-preview set), ported into Candy
 * Rush with Candy's own pet-book treatment.
 *
 * Every companion type comes in 8 finishes (families). The four preview
 * types (Dripple, Emburr, Booberry, Paige) carry the approved 3D models
 * for Classic / Frozen / Infinite, built on the ONE true Puffle body
 * (body vertices byte-identical to the source puffle, clean skin, face
 * untouched — verified mechanically in the preview set), plus the
 * approved Mastered Dripple model. Every other type/finish follows the
 * same pattern Candy Rush already uses for its GLB pets (for example the
 * alien puffles in [RushFeatures]): the shared `models/puffle.glb` body
 * with the pet's own Candy colours, rendered procedurally by the
 * renderer from [PetDef.color] / [PetDef.accent].
 *
 * The Puffle Glitch (the candy-static grotto) lives in [PuffleGlitch]:
 * a young + a fully-raised companion of the same type and finish play
 * the Static Duet and BOTH come out Mastered. It never takes a puffle
 * away, never costs money or currency, and a companion key can only be
 * Mastered once.
 */

enum class CompanionFinish(val label: String, val bookTier: String, val price: Int) {
    CLASSIC("Classic", "Common", 300),
    GOLDEN("Golden", "Rare", 800),
    GUMMY("Gummy", "Uncommon", 450),
    GALAXY("Galaxy", "Epic", 900),
    GEM("Gem", "Rare", 850),
    HOLOFOIL("Holofoil", "Epic", 950),
    FROZEN("Frozen", "Rare", 550),
    INFINITE("Infinite", "Legendary", 1500)
}

data class CompanionTypeDef(
    val id: String,
    val name: String,
    /** Flavour hint from the design: what this companion helps with. */
    val helpsWith: String,
    val color: Int,
    val accent: Int,
    val ability: PetAbility,
    val abilityLabel: String
)

object CompanionPuffles {
    const val BOOK_FAMILY = "Companion Puffles"

    val TYPES: List<CompanionTypeDef> = listOf(
        CompanionTypeDef("dripple", "Dripple", "Sliding & swimming", 0x4FB3E8, 0xFFD166, PetAbility.BOUNCE, "Higher bounce"),
        CompanionTypeDef("emburr", "Emburr", "Sprinting, campfires", 0xFF8C42, 0xFFD166, PetAbility.SCORE_BONUS, "+10% score"),
        CompanionTypeDef("booberry", "Booberry", "Gentle scares, night paths", 0xC9B8FF, 0x8FE8FF, PetAbility.SHIELD_CHANCE, "Bubble shield chance"),
        CompanionTypeDef("vesper", "Vesper", "Stealth & shade", 0x5A4A8A, 0xB07CFF, PetAbility.MAGNET, "Candy magnet pull"),
        CompanionTypeDef("nanapuff", "Nanapuff", "Snacks & energy", 0xFFE94D, 0xFFF3C4, PetAbility.COIN_BONUS, "+1 coin value"),
        CompanionTypeDef("ninjapaw", "Ninjapaw", "Sneaking, rooftops", 0x3A3F4A, 0xE83A5C, PetAbility.MAGNET, "Candy magnet pull"),
        CompanionTypeDef("paige", "Paige", "Hints, maps, lore", 0xD88FD8, 0xFFF3C4, PetAbility.SPARK_BONUS, "+2 spark value"),
        CompanionTypeDef("patcha", "Patcha", "Healing & revives", 0xFFF0F3, 0xFF6FA8, PetAbility.SHIELD_CHANCE, "Bubble shield chance"),
        CompanionTypeDef("boltie", "Boltie", "Fixing, building", 0x9AB8CC, 0xFFD93D, PetAbility.SCORE_BONUS, "+10% score"),
        CompanionTypeDef("swirla", "Swirla", "Treats, celebrations", 0xFFB7D5, 0xFFF0B8, PetAbility.COIN_BONUS, "+1 coin value"),
        CompanionTypeDef("valor", "Valor", "Courage, guarding", 0xE84A3A, 0xFFD166, PetAbility.SHIELD_CHANCE, "Bubble shield chance"),
        CompanionTypeDef("ribbita", "Ribbita", "Jumping, ponds", 0x63D66B, 0xFFF3C4, PetAbility.BOUNCE, "Higher bounce"),
        CompanionTypeDef("scoutie", "Scoutie", "Exploring, camping", 0x7A9A5B, 0xFFD9A8, PetAbility.MAGNET, "Candy magnet pull"),
        CompanionTypeDef("gloam", "Gloam", "Dark places, bravery", 0x4A2A3A, 0xFF6B4A, PetAbility.SPARK_BONUS, "+2 spark value"),
        CompanionTypeDef("twirla", "Twirla", "Dancing, shows", 0xFF9AD5, 0xB07CFF, PetAbility.COIN_BONUS, "+1 coin value"),
        CompanionTypeDef("snowbie", "Snowbie", "Snow days, sledding", 0xF4FAFF, 0xFF9A3D, PetAbility.BOUNCE, "Higher bounce"),
        CompanionTypeDef("shardie", "Shardie", "Mining, shiny things", 0x7FD8FF, 0xB89AFF, PetAbility.SPARK_BONUS, "+2 spark value"),
        CompanionTypeDef("dwellie", "Dwellie", "Home, resting", 0xB07A4A, 0xFFD9A8, PetAbility.COIN_BONUS, "+1 coin value"),
        CompanionTypeDef("wickie", "Wickie", "Light, cozy corners", 0xFFC46B, 0xFF8C42, PetAbility.SPARK_BONUS, "+2 spark value"),
        CompanionTypeDef("fizzit", "Fizzit", "Weird luck, surprises", 0x5CE8D8, 0xFF6FC4, PetAbility.MAGNET, "Candy magnet pull")
    )

    fun typeById(id: String): CompanionTypeDef? = TYPES.firstOrNull { it.id == id }

    /** Stable companion key, e.g. "dripple_frozen". */
    fun key(typeId: String, finish: CompanionFinish): String =
        "${typeId}_${finish.name.lowercase()}"

    fun petId(typeId: String, finish: CompanionFinish): String = "pet_companion_${key(typeId, finish)}"

    /** Display name used in the pet book, hints and Mastered stamps. */
    fun displayName(type: CompanionTypeDef, finish: CompanionFinish): String =
        if (finish == CompanionFinish.CLASSIC) type.name else "${type.name} · ${finish.label}"

    /**
     * The approved preview models, by companion key. These GLBs are the
     * Solo-approved builds: one true Puffle body, clean skin, face
     * untouched (see the preview DESIGN.md §7/§9).
     */
    val APPROVED_MODELS: Map<String, String> = mapOf(
        "dripple_classic" to "models/companion_dripple_classic.glb",
        "dripple_frozen" to "models/companion_dripple_frozen.glb",
        "dripple_infinite" to "models/companion_dripple_infinite.glb",
        "emburr_classic" to "models/companion_emburr_classic.glb",
        "emburr_frozen" to "models/companion_emburr_frozen.glb",
        "emburr_infinite" to "models/companion_emburr_infinite.glb",
        "booberry_classic" to "models/companion_booberry_classic.glb",
        "booberry_frozen" to "models/companion_booberry_frozen.glb",
        "booberry_infinite" to "models/companion_booberry_infinite.glb",
        "paige_classic" to "models/companion_paige_classic.glb",
        "paige_frozen" to "models/companion_paige_frozen.glb",
        "paige_infinite" to "models/companion_paige_infinite.glb"
    )

    /** The one approved Mastered model (clean gold, crown accessory). */
    const val MASTERED_DRIPPLE_MODEL = "models/companion_dripple_mastered.glb"
    const val MASTERED_DRIPPLE_PET_ID = "pet_companion_dripple_mastered"

    /** Body colour a finish wears when it has no approved model of its own. */
    private fun finishColor(type: CompanionTypeDef, finish: CompanionFinish): Int = when (finish) {
        CompanionFinish.CLASSIC, CompanionFinish.GUMMY, CompanionFinish.GEM -> type.color
        CompanionFinish.GOLDEN -> 0xF5B81A
        CompanionFinish.GALAXY -> 0x4A2A8A
        CompanionFinish.HOLOFOIL -> 0xFFB7E8
        CompanionFinish.FROZEN -> 0xBFEFFF
        CompanionFinish.INFINITE -> 0x7A4BFF
    }

    private fun petFor(type: CompanionTypeDef, finish: CompanionFinish, index: Int): PetDef {
        val k = key(type.id, finish)
        return PetDef(
            id = petId(type.id, finish),
            name = displayName(type, finish),
            price = finish.price,
            modelAsset = APPROVED_MODELS[k] ?: "models/puffle.glb",
            color = if (APPROVED_MODELS.containsKey(k)) type.color else finishColor(type, finish),
            accent = type.accent,
            ability = type.ability,
            abilityLabel = type.abilityLabel,
            followSide = if (index % 2 == 0) 1f else -1f,
            bobSpeed = 5.0f + (index % 7) * 0.4f,
            scale = 0.55f,
            body = PetBodyKind.ROUND,
            bookId = "companion_$k",
            bookFamily = BOOK_FAMILY,
            bookTier = finish.bookTier
        )
    }

    /** The approved Mastered Dripple, wearing its real Mastered model. */
    val MASTERED_DRIPPLE_PET: PetDef = PetDef(
        id = MASTERED_DRIPPLE_PET_ID,
        name = "Dripple · Mastered",
        price = 0,
        modelAsset = MASTERED_DRIPPLE_MODEL,
        color = 0xF5B81A,
        accent = 0xFFF3C4,
        ability = PetAbility.SPARK_BONUS,
        abilityLabel = "+2 spark value",
        followSide = 1f,
        bobSpeed = 5.0f,
        scale = 0.55f,
        body = PetBodyKind.ROUND,
        bookId = "companion_dripple_mastered",
        bookFamily = BOOK_FAMILY,
        bookTier = "Legendary"
    )

    /** All 20 types × 8 finishes = 160 companion pets, plus Mastered Dripple. */
    val PETS: List<PetDef> = TYPES.flatMapIndexed { typeIndex, type ->
        CompanionFinish.entries.mapIndexed { finishIndex, finish ->
            petFor(type, finish, typeIndex * CompanionFinish.entries.size + finishIndex)
        }
    } + MASTERED_DRIPPLE_PET

    fun petByKey(k: String): PetDef? = PETS.firstOrNull { it.bookId == "companion_$k" }

    fun isCompanionKey(k: String): Boolean = petByKey(k) != null

    /** Every valid companion key, in catalog order. */
    val KEYS: List<String> = TYPES.flatMap { type ->
        CompanionFinish.entries.map { finish -> key(type.id, finish) }
    }
}

/**
 * The Puffle Glitch in Candy Rush: the candy-static grotto.
 *
 * Candy Rush had no friendship/raising tracking before this port, so
 * this is the minimal honest version: friendship points per companion
 * key (earned by playing with that companion equipped — see the
 * SaveData helpers in SaveRepository), a list of newly bonded young
 * companions, and the list of Mastered stamps. The grotto rules are
 * exactly the design's kind rules: never takes a puffle, never costs
 * anything, once per companion key, friendly hint when there is no pair.
 */
object PuffleGlitch {
    /** Friendship points at which a companion counts as fully raised. */
    const val MAX_FRIENDSHIP = 100

    /** At or below this, a companion still counts as young (newly bonded). */
    const val YOUNG_MAX_FRIENDSHIP = 10

    /** Bonus candy treats the Mastered Sparkle drops per Mastered puffle. */
    const val SPARKLE_TREATS_PER_PUFFLE = 3

    fun isYoung(friendship: Int): Boolean = friendship in 0..YOUNG_MAX_FRIENDSHIP

    fun isFullyRaised(friendship: Int): Boolean = friendship >= MAX_FRIENDSHIP

    /**
     * A duet needs, for the same companion key: one young companion and
     * one fully-raised companion, and that key not already Mastered.
     * [youngKeys] holds newly bonded companions; [friendship] holds the
     * raised track per key.
     */
    fun canDuet(
        companionKey: String,
        youngKeys: Collection<String>,
        friendship: Map<String, Int>,
        masteredKeys: Collection<String>
    ): Boolean =
        companionKey in CompanionPuffles.KEYS &&
            companionKey in youngKeys &&
            isFullyRaised(friendship[companionKey] ?: 0) &&
            companionKey !in masteredKeys

    fun duetReadyKeys(
        youngKeys: Collection<String>,
        friendship: Map<String, Int>,
        masteredKeys: Collection<String>
    ): List<String> = CompanionPuffles.KEYS.filter { canDuet(it, youngKeys, friendship, masteredKeys) }

    /** The pet-book stamp written when a duet Masters a companion key. */
    fun masteredStamp(companionKey: String): String {
        val pet = CompanionPuffles.petByKey(companionKey)
        return "Mastered · ${pet?.name ?: companionKey}"
    }

    /** Bonus candy treats from one duet: both puffles sparkle. */
    fun duetBonusTreats(): Int = SPARKLE_TREATS_PER_PUFFLE * 2

    /**
     * Friendly grotto hint, shown instead of an error when no pair can
     * duet yet (DESIGN.md §4). Names the first companion that is closest
     * to a pair, in the design's own words.
     */
    fun hintFor(
        youngKeys: Collection<String>,
        friendship: Map<String, Int>,
        masteredKeys: Collection<String>
    ): String {
        if (duetReadyKeys(youngKeys, friendship, masteredKeys).isNotEmpty()) {
            return "The candy-static is humming — a Static Duet is ready in the grotto!"
        }
        val candidate = CompanionPuffles.KEYS.firstOrNull { k ->
            k !in masteredKeys && (k in youngKeys || (friendship[k] ?: 0) > 0)
        } ?: CompanionPuffles.KEYS.first()
        val name = CompanionPuffles.petByKey(candidate)?.name ?: candidate
        return "$name is humming… a young $name and a raised $name can duet here"
    }
}
