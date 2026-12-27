package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionPufflesTest {

    @Test
    fun allTwentyTypesInAllEightFinishesPlusMasteredDripple() {
        assertEquals(20, CompanionPuffles.TYPES.size)
        assertEquals(8, CompanionFinish.entries.size)
        assertEquals(161, CompanionPuffles.PETS.size)
        assertEquals(160, CompanionPuffles.KEYS.size)
        // 436 pre-existing pets + 161 companions.
        assertEquals(597, GameCatalog.PETS.size)
        assertEquals(
            GameCatalog.PETS.size,
            GameCatalog.PETS.map { it.id }.toSet().size
        )
        assertEquals(
            GameCatalog.PETS.size,
            GameCatalog.PETS.map { it.name }.toSet().size
        )
        assertTrue(CompanionPuffles.PETS.all { it.bookFamily == "Companion Puffles" })
        assertTrue(CompanionPuffles.PETS.all { it.body == PetBodyKind.ROUND })
    }

    @Test
    fun approvedPreviewModelsAreBundledForTheFourPreviewTypes() {
        assertEquals(12, CompanionPuffles.APPROVED_MODELS.size)
        for ((key, asset) in CompanionPuffles.APPROVED_MODELS) {
            val pet = CompanionPuffles.petByKey(key)
            assertTrue("missing pet for $key", pet != null)
            assertEquals(asset, pet!!.modelAsset)
        }
        val mastered = GameCatalog.petById(CompanionPuffles.MASTERED_DRIPPLE_PET_ID)
        assertEquals(CompanionPuffles.MASTERED_DRIPPLE_MODEL, mastered.modelAsset)
        assertEquals(0, mastered.price)
        // Every non-approved companion follows Candy's existing GLB-pet
        // pattern: the shared puffle body asset with its own colours.
        val approvedIds = CompanionPuffles.APPROVED_MODELS.keys
            .map { CompanionPuffles.petByKey(it)!!.id }.toSet()
        assertTrue(
            CompanionPuffles.PETS
                .filter { it.id !in approvedIds && it.id != CompanionPuffles.MASTERED_DRIPPLE_PET_ID }
                .all { it.modelAsset == "models/puffle.glb" }
        )
    }

    @Test
    fun duetRequiresTwoDistinctCopiesOfTheSameKey() {
        val key = CompanionPuffles.key("dripple", CompanionFinish.CLASSIC)
        val young = CompanionInstance("young-1", key, friendship = 5)
        val raised = CompanionInstance("raised-1", key, friendship = PuffleGlitch.MAX_FRIENDSHIP)
        val unrelated = CompanionInstance("other", CompanionPuffles.key("emburr", CompanionFinish.CLASSIC), friendship = 100)
        val save = SaveData(companionInstances = listOf(young, raised, unrelated))
        assertNull(save.performStaticDuet("young-1", "young-1"))
        assertNull(save.performStaticDuet("young-1", "other"))
        assertNull(SaveData(companionInstances = listOf(young)).performStaticDuet("young-1", "raised-1"))
        val after = save.performStaticDuet("young-1", "raised-1")
        assertTrue(after != null)
        assertTrue(after!!.companionInstances.filter { it.instanceId == "young-1" || it.instanceId == "raised-1" }.all { it.mastered })
        assertFalse(after.companionInstances.first { it.instanceId == "other" }.mastered)
        assertEquals(PuffleGlitch.duetBonusTreats(), after.candyTreats)
        assertNull(after.performStaticDuet("young-1", "raised-1"))
        assertTrue(PuffleGlitch.isYoung(0))
        assertTrue(PuffleGlitch.isYoung(PuffleGlitch.YOUNG_MAX_FRIENDSHIP))
        assertFalse(PuffleGlitch.isYoung(PuffleGlitch.YOUNG_MAX_FRIENDSHIP + 1))
    }

    @Test
    fun oldKeyBasedSavesDoNotInventASecondCompanion() {
        val key = CompanionPuffles.key("fizzit", CompanionFinish.INFINITE)
        val legacy = SaveData(companionFriendship = mapOf(key to 100), youngCompanions = listOf(key))
        // The legacy shape only describes one copy; it cannot be used to fabricate a duet.
        assertEquals(0, legacy.companionInstances.size)
        val young = legacy.bondYoungCompanion(key)
        assertEquals(1, young.companionInstances.size)
    }

    @Test
    fun raisingIsCappedPerInstanceAndUnknownKeysAreIgnored() {
        val key = CompanionPuffles.key("paige", CompanionFinish.FROZEN)
        val save = SaveData().bondCompanion(key, "paige-1").raiseCompanionInstance("paige-1", 250)
        assertEquals(PuffleGlitch.MAX_FRIENDSHIP, save.companionInstances.single().friendship)
        assertEquals(save, save.raiseCompanion("not_a_companion", 10))
        assertEquals(save, save.bondYoungCompanion("not_a_companion"))
    }

}
