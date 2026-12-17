package com.example.engine

import com.example.data.GameCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KingdomGameplayFamiliesTest {
    private fun assertFamily(
        style: Int,
        themeIndex: Int,
        expectedNames: List<String>,
        expectedObstacles: Set<ObstacleKind>
    ) {
        val first = GameCatalog.KINGDOM_FIRST_INDEX + style * 4
        val levels = GameCatalog.LEVELS.subList(first, first + 4)

        assertEquals(4, levels.size)
        assertEquals(List(4) { style }, levels.map { GameCatalog.kingdomStyle(it.index) })
        assertEquals(List(4) { themeIndex }, levels.map { it.themeIndex })
        assertEquals(expectedNames, levels.map { it.name.removePrefix("Rainbow ") })

        val pool = kingdomObstaclePool(style)
        assertNotNull("Family $style must have an obstacle pool", pool)
        assertEquals(expectedObstacles, pool!!.toSet())
        assertTrue("Family $style needs multiple obstacle types", pool.size >= 3)
    }

    @Test
    fun familyOneBerryAndBridgeRouteHasItsOwnThemeAndObstacles() = assertFamily(
        0, 0,
        listOf("Cloudberry Bridge Run", "Berry Blush Switchback", "Raspberry Ribbon Road", "Strawberry Swirl Sprint"),
        setOf(ObstacleKind.DONUT, ObstacleKind.CITRUS, ObstacleKind.JELLYBEAN_TAXI, ObstacleKind.PEPPERMINT)
    )

    @Test
    fun familyTwoChocolateAndFudgeRouteHasItsOwnThemeAndObstacles() = assertFamily(
        1, 1,
        listOf("Chocolate Fondant Falls", "Cocoa Crumble Crossing", "Fudge River Rush", "Truffle Tunnel Dash"),
        setOf(ObstacleKind.CHOCOLATE, ObstacleKind.CARAMEL_CUBE, ObstacleKind.MARSHMALLOW, ObstacleKind.DONUT)
    )

    @Test
    fun familyThreeCosmicRouteHasItsOwnThemeAndObstacles() = assertFamily(
        2, 2,
        listOf("Starlight Sprinkle Speedway", "Moonbeam Macaron Run", "Comet Candy Causeway", "Galaxy Gumdrop Gauntlet"),
        setOf(ObstacleKind.NEON_GATE, ObstacleKind.CLOUD, ObstacleKind.JAWBREAKER)
    )

    @Test
    fun familyFourHarvestRouteHasItsOwnThemeAndObstacles() = assertFamily(
        3, 3,
        listOf("Candy Corn Carousel", "Pumpkin Sugar Switchbacks", "Harvest Honey Hop", "Golden Toffee Trail"),
        setOf(ObstacleKind.PEPPERMINT, ObstacleKind.HARD_CANDY, ObstacleKind.CARAMEL_CUBE, ObstacleKind.LOLLIPOP)
    )

    @Test
    fun familyFiveGummyJungleRouteHasItsOwnThemeAndObstacles() = assertFamily(
        4, 4,
        listOf("Gumdrop Grove Dash", "Jellybean Jungle Run", "Sour Swirl Slalom", "Gummy Bear Bridgeway"),
        setOf(ObstacleKind.GUMMY_BEAR, ObstacleKind.JAWBREAKER, ObstacleKind.SOUR_WORM, ObstacleKind.MARSHMALLOW)
    )

    @Test
    fun familySixCupcakeRouteHasItsOwnThemeAndObstacles() = assertFamily(
        5, 6,
        listOf("Cupcake Castle Climb", "Buttercream Balcony Run", "Frosting Fountain Flight", "Cherry Icing Circuit"),
        setOf(ObstacleKind.MACARON, ObstacleKind.DONUT, ObstacleKind.MARSHMALLOW)
    )

    @Test
    fun familySevenLollipopCoastRouteHasItsOwnThemeAndObstacles() = assertFamily(
        6, 7,
        listOf("Lollipop Lagoon Leap", "Peppermint Pier Run", "Taffy Tideway Dash", "Sugar Shell Shoreline"),
        setOf(ObstacleKind.LOLLIPOP, ObstacleKind.PEPPERMINT, ObstacleKind.CLOUD, ObstacleKind.CITRUS)
    )

    @Test
    fun familyEightMarshmallowSkyRouteHasItsOwnThemeAndObstacles() = assertFamily(
        7, 8,
        listOf("Marshmallow Cloud Crossing", "Vanilla Vapor Valley", "Cotton Candy Skyway", "Rainbow Fluff Finale"),
        setOf(ObstacleKind.MARSHMALLOW, ObstacleKind.CLOUD, ObstacleKind.CARAMEL_CUBE, ObstacleKind.JELLYBEAN_TAXI)
    )
}
