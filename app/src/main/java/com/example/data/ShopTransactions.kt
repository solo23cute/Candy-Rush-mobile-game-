package com.example.data

/**
 * The five persistent shop categories. Each item is charged only on its first purchase;
 * selecting an owned item only changes the equipped id.
 */
enum class ShopCategory { SKIN, TRAIL, SKY, COIN, GEM }

data class ShopPurchaseResult(
    val save: SaveData,
    val purchased: Boolean,
    val success: Boolean
)

fun SaveData.purchaseShopItem(category: ShopCategory, id: String, price: Int): ShopPurchaseResult {
    if (id.isBlank() || price < 0) return ShopPurchaseResult(this, purchased = false, success = false)

    val worldTag = when (category) {
        ShopCategory.SKY, ShopCategory.COIN, ShopCategory.GEM -> "${category.name.lowercase()}:$id"
        else -> null
    }
    val owned = when (category) {
        ShopCategory.SKIN -> id in skins
        ShopCategory.TRAIL -> id in trails
        ShopCategory.SKY, ShopCategory.COIN, ShopCategory.GEM -> worldTag != null && worldTag in world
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
    }
    return ShopPurchaseResult(next, purchased = purchased, success = true)
}
