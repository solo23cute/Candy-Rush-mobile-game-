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
    fun duetNeedsYoungAndFullyRaisedPairOfSameKey() {
        val key = CompanionPuffles.key("dripple", CompanionFinish.CLASSIC)
        assertFalse(PuffleGlitch.canDuet(key, emptyList(), emptyMap(), emptyList()))
        assertFalse(
            PuffleGlitch.canDuet(key, listOf(key), mapOf(key to 50), emptyList())
        )
        assertTrue(
            PuffleGlitch.canDuet(
                key, listOf(key), mapOf(key to PuffleGlitch.MAX_FRIENDSHIP), emptyList()
            )
        )
        // Once per puffle: a Mastered key can never duet again.
        assertFalse(
            PuffleGlitch.canDuet(
                key, listOf(key), mapOf(key to PuffleGlitch.MAX_FRIENDSHIP), listOf(key)
            )
        )
        assertTrue(PuffleGlitch.isYoung(0))
        assertTrue(PuffleGlitch.isYoung(PuffleGlitch.YOUNG_MAX_FRIENDSHIP))
        assertFalse(PuffleGlitch.isYoung(PuffleGlitch.YOUNG_MAX_FRIENDSHIP + 1))
    }

    @Test
    fun staticDuetMastersBothAndDropsBonusCandyTreats() {
        val key = CompanionPuffles.key("fizzit", CompanionFinish.INFINITE)
        val save = SaveData(
            companionFriendship = mapOf(key to PuffleGlitch.MAX_FRIENDSHIP),
            youngCompanions = listOf(key)
        )
        val after = save.performStaticDuet(key)
        assertTrue(after != null)
        assertTrue(after!!.isMastered(key))
        assertEquals(PuffleGlitch.duetBonusTreats(), after.candyTreats)
        assertEquals(2 * PuffleGlitch.SPARKLE_TREATS_PER_PUFFLE, after.candyTreats)
        // Kind rules: nothing was taken away and nothing was charged.
        assertTrue(key in after.youngCompanions)
        assertEquals(PuffleGlitch.MAX_FRIENDSHIP, after.companionFriendshipPoints(key))
        assertEquals(save.crowns, after.crowns)
        assertEquals(save.gems, after.gems)
        // And it cannot be Mastered twice.
        assertNull(after.performStaticDuet(key))
        assertEquals("Mastered · Fizzit · Infinite", PuffleGlitch.masteredStamp(key))
    }

    @Test
    fun raisingIsCappedAndUnknownKeysAreIgnored() {
        val key = CompanionPuffles.key("paige", CompanionFinish.FROZEN)
        val save = SaveData().raiseCompanion(key, 250)
        assertEquals(PuffleGlitch.MAX_FRIENDSHIP, save.companionFriendshipPoints(key))
        assertEquals(save, save.raiseCompanion("not_a_companion", 10))
        assertEquals(save, save.bondYoungCompanion("not_a_companion"))
    }

    @Test
    fun grottoHintIsFriendlyWhenNoPairIsReady() {
        val hint = PuffleGlitch.hintFor(emptyList(), emptyMap(), emptyList())
        assertTrue(hint.contains("is humming…"))
        assertTrue(hint.contains("can duet here"))
        val key = CompanionPuffles.key("emburr", CompanionFinish.CLASSIC)
        val ready = PuffleGlitch.hintFor(
            listOf(key), mapOf(key to PuffleGlitch.MAX_FRIENDSHIP), emptyList()
        )
        assertTrue(ready.contains("Static Duet is ready"))
    }
}
