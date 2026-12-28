package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrystalCatalogTest {

    @Test
    fun tenCrystalCharactersWithUniqueIdsNamesCrownsAndPrices() {
        val chars = GameCatalog.CRYSTAL_CHARACTERS
        assertEquals(10, chars.size)
        assertEquals(chars.size, chars.map { it.id }.distinct().size)
        assertEquals(chars.size, chars.map { it.name }.distinct().size)
        // One crown geometry per character: no recolors of a shared model.
        assertEquals(chars.size, chars.map { it.crown }.distinct().size)
        assertEquals(CrystalCrownKind.entries.size, chars.map { it.crown }.distinct().size)
        assertEquals(chars.size, chars.map { it.bodyColor to it.coreColor }.distinct().size)
        chars.forEach { ch ->
            assertTrue("${ch.id} price ${ch.price}", ch.price in 400..1000)
            assertTrue("${ch.id} bonus", ch.crystalBonus in 1..3)
            assertTrue(ch.flavor.isNotBlank())
            assertTrue(ch.traitLabel.contains("${ch.crystalBonus}"))
            assertTrue("${ch.id} facets", ch.facetCount in 6..12)
        }
    }

    @Test
    fun crystalCharactersAreShopSkinsButNotCustomModelRecolors() {
        val skins = GameCatalog.allSkins(false)
        GameCatalog.CRYSTAL_CHARACTERS.forEach { ch ->
            val skin = skins.firstOrNull { it.id == ch.id }
            assertTrue("${ch.id} in shop catalog", skin != null)
            assertEquals(ch.name, skin!!.name)
            assertEquals(ch.price, skin.price)
            assertEquals(ch.hue, GameCatalog.SKIN_HUES[ch.id])
            assertEquals(ch.sat, GameCatalog.SKIN_SAT[ch.id])
            assertEquals(ch.light, GameCatalog.SKIN_LIGHT[ch.id])
            // Full characters, not recolors a custom model can wear.
            assertFalse(GameCatalog.CHARACTER_SKINS.any { it.id == ch.id })
            assertTrue(GameCatalog.isCrystalCharacter(ch.id))
        }
        // Classic skins are preserved for existing saves.
        assertEquals("puff", skins.first().id)
        assertTrue(skins.any { it.id == "crystal_wraith" })
        assertEquals(skins.size, skins.map { it.id }.distinct().size)
        assertNull(GameCatalog.crystalCharacterById("puff"))
        assertFalse(GameCatalog.isCrystalCharacter("not_a_character"))
    }

    @Test
    fun buyingCrystalCharacterChargesOnceAndEquips() {
        val ch = GameCatalog.CRYSTAL_CHARACTERS.first()
        val start = SaveData(gems = ch.price + 10)
        val first = start.purchaseShopItem(ShopCategory.SKIN, ch.id, ch.price)
        assertTrue(first.success)
        assertTrue(first.purchased)
        assertEquals(10, first.save.gems)
        assertEquals(ch.id, first.save.skin)
        assertTrue(ch.id in first.save.skins)

        val again = first.save.purchaseShopItem(ShopCategory.SKIN, ch.id, ch.price)
        assertTrue(again.success)
        assertFalse(again.purchased)
        assertEquals(10, again.save.gems)

        val broke = SaveData(gems = ch.price - 1)
            .purchaseShopItem(ShopCategory.SKIN, ch.id, ch.price)
        assertFalse(broke.success)
        assertEquals(ch.price - 1, broke.save.gems)
        assertEquals("puff", broke.save.skin)
    }

    @Test
    fun twelveCandyCrystalsWithUniqueShapesAndRarityRewards() {
        val crystals = GameCatalog.CANDY_CRYSTALS
        assertEquals(12, crystals.size)
        assertEquals(crystals.size, crystals.map { it.id }.distinct().size)
        assertEquals(crystals.size, crystals.map { it.name }.distinct().size)
        assertEquals(crystals.size, crystals.map { it.shape }.distinct().size)
        assertEquals(CrystalShape.entries.size, crystals.map { it.shape }.distinct().size)
        assertEquals(CrystalRarity.entries.toSet(), crystals.map { it.rarity }.toSet())
        crystals.forEach { c ->
            assertTrue("${c.id} gems", c.gemReward > 0)
            assertTrue("${c.id} score", c.scoreReward > 0)
            assertTrue("${c.id} weight", c.spawnWeight > 0)
        }
        // Rarer pays more and spawns less, on average per rarity tier.
        fun avgGem(r: CrystalRarity) = crystals.filter { it.rarity == r }.map { it.gemReward }.average()
        fun avgWeight(r: CrystalRarity) = crystals.filter { it.rarity == r }.map { it.spawnWeight }.average()
        assertTrue(avgGem(CrystalRarity.COMMON) < avgGem(CrystalRarity.RARE))
        assertTrue(avgGem(CrystalRarity.RARE) < avgGem(CrystalRarity.EPIC))
        assertTrue(avgGem(CrystalRarity.EPIC) < avgGem(CrystalRarity.LEGENDARY))
        assertTrue(avgWeight(CrystalRarity.COMMON) > avgWeight(CrystalRarity.RARE))
        assertTrue(avgWeight(CrystalRarity.RARE) > avgWeight(CrystalRarity.EPIC))
        assertTrue(avgWeight(CrystalRarity.EPIC) > avgWeight(CrystalRarity.LEGENDARY))
    }

    @Test
    fun weightedCrystalPickCoversEveryTypeInProportion() {
        val total = GameCatalog.CANDY_CRYSTAL_TOTAL_WEIGHT
        assertEquals(GameCatalog.CANDY_CRYSTALS.sumOf { it.spawnWeight }, total)
        val counts = (0 until total).map { GameCatalog.pickCandyCrystal(it).id }
            .groupingBy { it }.eachCount()
        GameCatalog.CANDY_CRYSTALS.forEach { c ->
            assertEquals("${c.id} weighted share", c.spawnWeight, counts[c.id])
        }
        // Rolls wrap deterministically, including negatives.
        assertEquals(GameCatalog.pickCandyCrystal(0), GameCatalog.pickCandyCrystal(total))
        assertEquals(GameCatalog.pickCandyCrystal(total - 1), GameCatalog.pickCandyCrystal(-1))
    }

    @Test
    fun collectingCrystalsPersistsCountsRewardsAndCharacterBonus() {
        val crystal = GameCatalog.CANDY_CRYSTALS.first()
        val plain = SaveData(gems = 5)
        val first = plain.collectCandyCrystal(crystal.id)!!
        assertTrue(first.firstOfType)
        assertEquals(1, first.newCount)
        assertEquals(0, first.characterBonus)
        assertEquals(crystal.gemReward, first.gemsAwarded)
        assertEquals(5 + crystal.gemReward, first.save.gems)
        assertEquals(1, first.save.crystalCount(crystal.id))
        assertEquals(1, first.save.totalCrystalsCollected())
        assertEquals(1, first.save.distinctCrystalsCollected())

        val second = first.save.collectCandyCrystal(crystal.id)!!
        assertFalse(second.firstOfType)
        assertEquals(2, second.save.crystalCount(crystal.id))

        // Equipped crystal-gummy character adds its trait bonus.
        val hero = GameCatalog.CRYSTAL_CHARACTERS.maxByOrNull { it.crystalBonus }!!
        val withHero = SaveData(gems = 0, skin = hero.id).collectCandyCrystal(crystal.id)!!
        assertEquals(hero.crystalBonus, withHero.characterBonus)
        assertEquals(crystal.gemReward + hero.crystalBonus, withHero.gemsAwarded)
        assertEquals(crystal.gemReward + hero.crystalBonus, withHero.save.gems)

        // Unknown ids change nothing.
        val start = SaveData(gems = 7, candyCrystals = mapOf(crystal.id to 3))
        assertNull(start.collectCandyCrystal("not_a_crystal"))
        assertEquals(3, start.crystalCount(crystal.id))
        assertEquals(0, start.crystalCount("missing"))
        // Default (old) saves start with an empty collection.
        assertTrue(SaveData().candyCrystals.isEmpty())
        assertEquals(0, SaveData().totalCrystalsCollected())
    }

    @Test
    fun crystalWorldsAppendTwelveStagesWithoutRenumbering() {
        assertEquals(221, GameCatalog.THEMES.size)
        assertEquals(1551 + ArmyverseCosmosCatalog.WORLD_COUNT, GameCatalog.LEVELS.size)
        assertEquals(695, GameCatalog.CRYSTAL_FIRST_INDEX)
        assertEquals(12, GameCatalog.CRYSTAL_LEVEL_COUNT)
        assertEquals(109, GameCatalog.CRYSTAL_THEME_FIRST)
        assertEquals(4, GameCatalog.CRYSTAL_THEME_COUNT)
        // Existing stages keep their ids and names.
        assertEquals("lv1", GameCatalog.LEVELS.first().id)
        assertEquals("lv695", GameCatalog.LEVELS[694].id)
        assertEquals("Golden Honeycomb Garden", GameCatalog.LEVELS[694].name)
        assertEquals(GameCatalog.LEVELS.size, GameCatalog.LEVELS.map { it.id }.distinct().size)
        GameCatalog.LEVELS.take(1551).forEachIndexed { i, level ->
            assertEquals(i, level.index)
            assertEquals("lv${i + 1}", level.id)
            assertTrue(level.themeIndex in GameCatalog.THEMES.indices)
        }
        val cosmos = GameCatalog.LEVELS.drop(1551)
        assertEquals(ArmyverseCosmosCatalog.WORLD_COUNT, cosmos.size)
        cosmos.forEachIndexed { offset, level ->
            assertEquals(1551 + offset, level.index)
            assertTrue(level.id.startsWith("armyverse-galaxy-"))
            assertTrue(level.themeIndex in GameCatalog.THEMES.indices)
        }
        val crystal = GameCatalog.LEVELS.drop(GameCatalog.CRYSTAL_FIRST_INDEX).take(GameCatalog.CRYSTAL_LEVEL_COUNT)
        assertEquals(12, crystal.size)
        assertEquals(4, crystal.map { it.themeIndex }.distinct().size)
        crystal.forEachIndexed { offset, level ->
            assertEquals(695 + offset, level.index)
            assertTrue(GameCatalog.isCrystalLevel(level.index))
            assertTrue(GameCatalog.isCrystalTheme(level.themeIndex))
            assertTrue(GameCatalog.isPictureTheme(level.themeIndex))
            assertTrue(GameCatalog.isFixedNightTheme(level.themeIndex))
            assertEquals(offset / 3, GameCatalog.crystalStyle(level.index))
            assertTrue(level.goal > GameCatalog.LEVELS[694].goal)
        }
        assertEquals(
            listOf(
                "Amethyst Geode Grotto", "Prism Sugar Falls",
                "Mint Emerald Hollow", "Obsidian Cola Depths"
            ),
            crystal.filterIndexed { i, _ -> i % 3 == 0 }
                .map { GameCatalog.THEMES[it.themeIndex].name }
        )
        assertEquals("Amethyst Geode Gate", crystal.first().name)
        assertEquals("Onyx Prism Throne", crystal.last().name)
        assertFalse(GameCatalog.isCrystalLevel(694))
        assertEquals(-1, GameCatalog.crystalStyle(694))
        assertFalse(GameCatalog.isCrystalTheme(108))
    }
}
