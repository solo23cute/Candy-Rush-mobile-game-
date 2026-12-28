package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignThemeCatalogTest {
    @Test
    fun designPictureWorldsArePlayableThemesWithTwoStagesEach() {
        assertEquals(221, GameCatalog.THEMES.size)
        assertEquals(1551 + ArmyverseCosmosCatalog.WORLD_COUNT, GameCatalog.LEVELS.size)
        assertEquals(647, GameCatalog.DESIGN_FIRST_INDEX)
        assertEquals(24, GameCatalog.DESIGN_LEVEL_COUNT)
        val design = GameCatalog.LEVELS.drop(GameCatalog.DESIGN_FIRST_INDEX).take(GameCatalog.DESIGN_LEVEL_COUNT)
        assertEquals(24, design.size)
        assertEquals(12, design.map { it.themeIndex }.distinct().size)
        design.forEachIndexed { offset, level ->
            assertEquals(647 + offset, level.index)
            assertTrue(GameCatalog.isDesignLevel(level.index))
            assertTrue(GameCatalog.isPictureTheme(level.themeIndex))
            assertEquals(offset / 2, GameCatalog.designStyle(level.index))
        }
        assertEquals(
            listOf(
                "Marigold Festival", "Lantern Festival", "Ice Castle", "Toy Workshop",
                "Holiday Train Station", "Storybook Sky Library", "Bamboo Forest",
                "Desert Oasis", "Autumn Maple Forest", "Pirate Cove", "Snowy Hills",
                "Neon City Night"
            ),
            design.filterIndexed { i, _ -> i % 2 == 0 }.map { GameCatalog.THEMES[it.themeIndex].name }
        )
    }

    @Test
    fun namedStagesUseTheirDesignWorldInsideTheLevel() {
        fun themeOf(name: String) =
            GameCatalog.THEMES[GameCatalog.LEVELS.first { it.name == name }.themeIndex].name
        assertEquals("Holiday Train Station", themeOf("North Pole Express"))
        assertEquals("Toy Workshop", themeOf("Santa's Toy Workshop"))
        assertEquals("Ice Castle", themeOf("Frost Castle Run"))
        assertEquals("Lantern Festival", themeOf("Lantern Festival Boulevard"))
        assertEquals("Marigold Festival", themeOf("Marigold Sugar Fiesta"))
        assertEquals("Toy Workshop", themeOf("Toy Box Mayhem"))
        assertEquals("Storybook Sky Library", themeOf("Library of Lost Sweets"))
        assertEquals("Storybook Sky Library", themeOf("Fairy Tale Storybook"))
        assertEquals("Neon City Night", themeOf("Neon Arcade City"))
        assertEquals("Desert Oasis", themeOf("Desert Treasure Run"))
    }
}

class FoodThemeCatalogTest {
    @Test
    fun foodCandyWorldsArePlayableThemesWithTwoStagesEach() {
        assertEquals(671, GameCatalog.FOOD_FIRST_INDEX)
        assertEquals(24, GameCatalog.FOOD_LEVEL_COUNT)
        val food = GameCatalog.LEVELS.drop(GameCatalog.FOOD_FIRST_INDEX).take(GameCatalog.FOOD_LEVEL_COUNT)
        assertEquals(24, food.size)
        assertEquals(12, food.map { it.themeIndex }.distinct().size)
        food.forEachIndexed { offset, level ->
            assertEquals(671 + offset, level.index)
            assertTrue(GameCatalog.isFoodLevel(level.index))
            assertTrue(GameCatalog.isPictureTheme(level.themeIndex))
            assertEquals(offset / 2, GameCatalog.foodStyle(level.index))
        }
        assertEquals(
            listOf(
                "Pizza Party", "Sushi Roll", "Taco Fiesta", "Popcorn Movie Night",
                "Bubble Gum Pop", "Sour Candy Splash", "Rock Candy Crystal",
                "Jellybean Falls", "Lollipop Lane", "Caramel River", "Pretzel Twist",
                "Honeycomb Hive"
            ),
            food.filterIndexed { i, _ -> i % 2 == 0 }.map { GameCatalog.THEMES[it.themeIndex].name }
        )
        assertEquals("Golden Honeycomb Garden", food.last().name)
    }
}

class PetCatalogTest {
    @Test
    fun petsAreDistinctModelsWithAbilitiesAndFreeStarter() {
        assertEquals(597, GameCatalog.PETS.size)
        assertEquals(597, GameCatalog.PETS.map { it.id }.distinct().size)
        assertEquals(0, GameCatalog.PETS.first().price)
        assertTrue(GameCatalog.PETS.all { it.abilityLabel.isNotBlank() })
        assertEquals(GameCatalog.PETS.first(), GameCatalog.petById("missing"))
    }


    private val classicIds = listOf(
        "pet_puffle", "pet_bunny", "pet_penguin", "pet_crystal", "pet_galaxy_ram",
        "pet_donut", "pet_fluffy", "pet_pink_fluffy", "pet_christmas", "pet_halloween",
        "pet_easter", "pet_valentine", "pet_stpatricks", "pet_fireworks", "pet_birthday",
        "pet_galaxy", "pet_rainbow", "pet_golden", "pet_ice", "pet_lava"
    )

    private val newPets get() = GameCatalog.PETS.filter { it.bookId.isEmpty() && it.body != PetBodyKind.ROUND }

    @Test
    fun catalogHas597PetsWithUniqueIdsAndNames() {
        assertEquals(597, GameCatalog.PETS.size)
        assertEquals(GameCatalog.PETS.size, GameCatalog.PETS.map { it.id }.distinct().size)
        assertEquals(GameCatalog.PETS.size, GameCatalog.PETS.map { it.name }.distinct().size)
    }

    @Test
    fun classicPetsArePreservedForExistingSaves() {
        assertEquals(classicIds, GameCatalog.PETS.take(20).map { it.id })
        assertTrue(GameCatalog.PETS.take(20).all { it.body == PetBodyKind.ROUND })
        val free = GameCatalog.petById("pet_puffle")
        assertEquals(0, free.price)
        assertEquals("pet_puffle", SaveData().pet)
        assertTrue("pet_puffle" in SaveData().pets)
    }

    @Test
    fun newPetsEachHaveADistinctOriginalBodyDesign() {
        assertEquals(27, newPets.size)
        // One body kind per new pet: no recolors of a shared mesh.
        assertEquals(newPets.size, newPets.map { it.body }.distinct().size)
        assertEquals(
            PetBodyKind.entries.size - 1,
            newPets.map { it.body }.distinct().size
        )
        // Procedural models are built in the renderer, not loaded from a GLB.
        assertTrue(newPets.all { it.modelAsset.isEmpty() })
        // Distinct color pairs too.
        assertEquals(newPets.size, newPets.map { it.color to it.accent }.distinct().size)
    }

    @Test
    fun newPetPricesAndFollowSettingsFitTheExistingEconomy() {
        newPets.forEach { pet ->
            assertTrue("${pet.id} price ${pet.price}", pet.price in 300..1000)
            assertTrue("${pet.id} followSide", pet.followSide == 1f || pet.followSide == -1f)
            assertTrue("${pet.id} bobSpeed", pet.bobSpeed in 4f..9.5f)
            assertTrue("${pet.id} scale", pet.scale in 0.45f..0.7f)
        }
        // Both follow sides are used so pets do not all crowd one side.
        assertTrue(newPets.any { it.followSide > 0f })
        assertTrue(newPets.any { it.followSide < 0f })
    }

    @Test
    fun everyAbilityIsRepresentedWithItsStandardLabel() {
        val labels = mapOf(
            PetAbility.COIN_BONUS to "+1 coin value",
            PetAbility.SPARK_BONUS to "+2 spark value",
            PetAbility.MAGNET to "Candy magnet pull",
            PetAbility.BOUNCE to "Higher bounce",
            PetAbility.SHIELD_CHANCE to "Bubble shield chance",
            PetAbility.SCORE_BONUS to "+10% score"
        )
        assertEquals(PetAbility.entries.toSet(), newPets.map { it.ability }.toSet())
        GameCatalog.PETS.forEach { pet ->
            assertEquals("${pet.id} ability label", labels[pet.ability], pet.abilityLabel)
        }
    }

    @Test
    fun buyingANewPetChargesOnceAndEquipsIt() {
        val pet = GameCatalog.petById("pet_dragon")
        val start = SaveData(gems = pet.price + 50)
        val bought = start.purchaseShopItem(ShopCategory.PET, pet.id, pet.price)
        assertTrue(bought.success)
        assertTrue(bought.purchased)
        assertEquals(50, bought.save.gems)
        assertEquals(pet.id, bought.save.pet)
        assertTrue(pet.id in bought.save.pets)

        // Re-equipping an owned pet never double-charges.
        val again = bought.save.purchaseShopItem(ShopCategory.PET, pet.id, pet.price)
        assertTrue(again.success)
        assertFalse(again.purchased)
        assertEquals(50, again.save.gems)
    }

    @Test
    fun everyNewPetCanBeBoughtThroughTheSharedTransaction() {
        newPets.forEach { pet ->
            val start = SaveData(gems = pet.price)
            val result = start.purchaseShopItem(ShopCategory.PET, pet.id, pet.price)
            assertTrue("${pet.id} should purchase", result.success)
            assertEquals("${pet.id} should equip", pet.id, result.save.pet)
            assertEquals("${pet.id} should spend exactly its price", 0, result.save.gems)
        }
    }

    @Test
    fun insufficientGemsCannotBuyANewPet() {
        val pet = GameCatalog.petById("pet_phoenix")
        val start = SaveData(gems = pet.price - 1)
        val result = start.purchaseShopItem(ShopCategory.PET, pet.id, pet.price)
        assertFalse(result.success)
        assertEquals(start, result.save)
    }

    @Test
    fun unknownPetIdFallsBackToTheFreePet() {
        assertEquals("pet_puffle", GameCatalog.petById("pet_does_not_exist").id)
        assertEquals("pet_puffle", GameCatalog.petById("").id)
    }
}

