package com.example.data

/**
 * The five persistent shop categories. Each item is charged only on its first purchase;
 * selecting an owned item only changes the equipped id.
 */
enum class ShopCategory { SKIN, TRAIL, SKY, COIN, GEM, PET }

data class ShopPurchaseResult(
    val save: SaveData,
    val purchased: Boolean,
    val success: Boolean
)

fun SaveData.purchaseShopItem(category: ShopCategory, id: String, price: Int): ShopPurchaseResult {
    if (id.isBlank() || price < 0) return ShopPurchaseResult(this, purchased = false, success = false)

    // Reject IDs that are not in the live catalog before touching currency or ownership.
    // This prevents stale or malformed UI requests from charging gems for unusable items.
    val catalogContainsItem = when (category) {
        ShopCategory.SKIN -> GameCatalog.allSkins(hasCustomSkin).any { it.id == id }
        ShopCategory.TRAIL -> GameCatalog.TRAILS.any { it.id == id }
        ShopCategory.SKY -> GameCatalog.WORLD_SKY.any { it.id == id }
        ShopCategory.COIN -> GameCatalog.WORLD_COIN.any { it.id == id }
        ShopCategory.GEM -> GameCatalog.WORLD_GEM.any { it.id == id }
        ShopCategory.PET -> GameCatalog.PETS.any { it.id == id }
    }
    if (!catalogContainsItem) return ShopPurchaseResult(this, purchased = false, success = false)

    val worldTag = when (category) {
        ShopCategory.SKY, ShopCategory.COIN, ShopCategory.GEM -> "${category.name.lowercase()}:$id"
        ShopCategory.PET -> null
        else -> null
    }
    val owned = when (category) {
        ShopCategory.SKIN -> id in skins
        ShopCategory.TRAIL -> id in trails
        ShopCategory.SKY, ShopCategory.COIN, ShopCategory.GEM -> worldTag != null && worldTag in world
        ShopCategory.PET -> id in pets
    }
    val purchased = !owned
    if (purchased && gems < price) return ShopPurchaseResult(this, purchased = false, success = false)

    val nextGems = if (purchased) gems - price else gems
    val next = when (category) {
        ShopCategory.SKIN -> copy(
            gems = nextGems,
            skins = if (purchased) (skins + id).distinct() else skins,
            skin = id,
            maker = ""
        )
        ShopCategory.TRAIL -> copy(
            gems = nextGems,
            trails = if (purchased) (trails + id).distinct() else trails,
            trail = id
        )
        ShopCategory.SKY -> copy(
            gems = nextGems,
            world = if (purchased) (world + worldTag!!).distinct() else world,
            sky = id
        )
        ShopCategory.COIN -> copy(
            gems = nextGems,
            world = if (purchased) (world + worldTag!!).distinct() else world,
            coin = id
        )
        ShopCategory.GEM -> copy(
            gems = nextGems,
            world = if (purchased) (world + worldTag!!).distinct() else world,
            gem = id
        )
        ShopCategory.PET -> copy(
            gems = nextGems,
            pets = if (purchased) (pets + id).distinct() else pets,
            pet = id
        )
    }
    return ShopPurchaseResult(next, purchased = purchased, success = true)
}

data class CompanionCopyResult(
    val save: SaveData,
    val success: Boolean,
    /** The newly bonded copy, present only when [success]. */
    val instance: CompanionInstance? = null
)

/**
 * Second-copy acquisition for Companion Puffles: bonds one more individual
 * copy of a companion the player already owns, charged once in gems at the
 * companion's normal shop price (in-game currency only, never real money).
 *
 * The Static Duet needs two distinct copies of the same companion — one
 * young, one fully raised — but the pet shop charges only on first purchase,
 * so without this there was no legitimate way to ever own a second copy.
 * The new copy starts young (friendship 0), ready to stay young for a duet
 * while an older copy is raised, or to be raised itself. Mastered Dripple is
 * excluded: it is earned through a Dripple duet, never bought.
 */
fun SaveData.purchaseCompanionCopy(companionKey: String): CompanionCopyResult {
    val pet = CompanionPuffles.petByKey(companionKey)
    if (pet == null || pet.id == CompanionPuffles.MASTERED_DRIPPLE_PET_ID) {
        return CompanionCopyResult(this, success = false)
    }
    // Only copies of an already-owned companion can be bonded.
    if (pet.id !in pets) return CompanionCopyResult(this, success = false)
    if (gems < pet.price) return CompanionCopyResult(this, success = false)

    var n = companionInstances.count { it.companionKey == companionKey } + 1
    var instanceId = "${companionKey}_copy$n"
    while (companionInstances.any { it.instanceId == instanceId }) {
        n++
        instanceId = "${companionKey}_copy$n"
    }
    val bonded = copy(gems = gems - pet.price).bondCompanion(companionKey, instanceId)
    val instance = bonded.companionInstances.firstOrNull { it.instanceId == instanceId }
    return if (instance != null) {
        CompanionCopyResult(bonded, success = true, instance = instance)
    } else {
        CompanionCopyResult(this, success = false)
    }
}
