package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpriteHollowPetsTest {
    @Test
    fun allSpriteHollowBookPufflesArePets() {
        // 47 native + 377 book pets = 424; the other 3 book creatures
        // (Christmas, Valentine, Rainbow) already existed by name.
        assertEquals(597, GameCatalog.PETS.size) // 424 book/native + 12 alien puffles + 161 companions
        assertEquals(377, SpriteHollowPets.PETS.size)
        assertEquals(380, SpriteHollowPets.BOOK_TOTAL)
        assertEquals(541, GameCatalog.PETS.count { it.bookId.isNotEmpty() }) // 380 book + 161 companions
        assertEquals(GameCatalog.PETS.size, GameCatalog.PETS.map { it.id }.toSet().size)
        assertEquals(GameCatalog.PETS.size, GameCatalog.PETS.map { it.name }.toSet().size)
        val tiers = GameCatalog.PETS.map { it.bookTier }.filter { it.isNotEmpty() }.toSet()
        assertEquals(12, tiers.size)
        assertTrue(GameCatalog.PETS.all { it.price >= 0 && it.abilityLabel.isNotEmpty() })
        assertEquals("Christmas Puffle", GameCatalog.petById("pet_christmas").name)
        assertTrue(GameCatalog.PETS.any { it.bookId == "pb_classic_transcendent" })
        assertTrue(GameCatalog.PETS.any { it.bookId == "pb_3d_moonmane" })
    }
}
