package com.example.engine

import com.example.data.PhysicsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BranchRoutePlanTest {
    @Test
    fun branchJunctionsOfferSixOpenLanesAndOneBlockedLane() {
        for (level in 0 until 300) {
            for (segment in listOf(26, 44, 62, 80, 98, 116)) {
                val plan = createBranchRoutePlan(level, segment)
                    ?: throw AssertionError("Expected a branch plan at segment $segment")
                assertEquals(6, plan.openLaneIndices.size)
                assertEquals(7, (plan.openLaneIndices + plan.blockedLaneIndex).distinct().size)
                assertTrue(plan.blockedLaneIndex in 0 until 7)
                assertTrue(plan.bonusRouteIndex in plan.openLaneIndices.indices)
                assertTrue(plan.airborneRouteIndex in plan.openLaneIndices.indices)
                assertNotEquals(plan.bonusRouteIndex, plan.airborneRouteIndex)
                assertTrue(plan.secretRouteIndex in plan.openLaneIndices.indices)
                assertNotEquals(plan.secretRouteIndex, plan.bonusRouteIndex)
                assertNotEquals(plan.secretRouteIndex, plan.airborneRouteIndex)
                assertTrue(plan.blockedLaneIndex !in plan.openLaneIndices)
            }
        }
    }

    @Test
    fun branchPlanAppearsOnlyAtReadableJunctionSegments() {
        assertNull(createBranchRoutePlan(0, 7))
        assertNull(createBranchRoutePlan(0, 12))
        assertNull(createBranchRoutePlan(0, 25))
        assertNull(createBranchRoutePlan(0, 26, laneCount = 2))
        assertTrue(createBranchRoutePlan(0, 26) != null)
    }

    @Test
    fun routePlannerSupportsDifferentLaneCountsWithoutLosingDistinctChoices() {
        for (laneCount in 3..8) {
            for (level in 0 until 40) {
                val plan = createBranchRoutePlan(level, 26, laneCount)
                    ?: throw AssertionError("Expected a plan for $laneCount lanes")
                assertEquals(laneCount - 1, plan.openLaneIndices.size)
                assertTrue(plan.bonusRouteIndex in plan.openLaneIndices.indices)
                assertTrue(plan.airborneRouteIndex in plan.openLaneIndices.indices)
                assertNotEquals(plan.bonusRouteIndex, plan.airborneRouteIndex)
                if (laneCount >= 4) {
                    assertTrue(plan.secretRouteIndex in plan.openLaneIndices.indices)
                    assertNotEquals(plan.secretRouteIndex, plan.bonusRouteIndex)
                    assertNotEquals(plan.secretRouteIndex, plan.airborneRouteIndex)
                } else {
                    assertEquals(-1, plan.secretRouteIndex)
                }
                assertEquals(laneCount, (plan.openLaneIndices + plan.blockedLaneIndex).distinct().size)
            }
        }
    }

    @Test
    fun blockedBranchFenceLeavesAdjacentOpenRoutesOutsideItsCollisionRadius() {
        val laneX = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val fenceCollisionRadius = PhysicsConfig.obstacleCollisionRadius(1.05f)
        for (level in 0 until 300) {
            val plan = createBranchRoutePlan(level, 26)!!
            val blockedX = laneX[plan.blockedLaneIndex]
            val nearestOpenLaneDistance = plan.openLaneIndices.minOf { lane ->
                abs(laneX[lane] - blockedX)
            }
            assertTrue(
                "An open route must have a safe gap beside the blocked-lane fence",
                nearestOpenLaneDistance > fenceCollisionRadius + 0.5f
            )
        }
    }

    @Test
    fun branchChoiceSelectsTheNearestOpenLaneAndNeverTheBlockedLane() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        for (level in 0 until 120) {
            val plan = createBranchRoutePlan(level, 26)!!
            for (desiredLane in plan.openLaneIndices) {
                val chosen = chooseBranchRouteIndex(lanes[desiredLane], plan, PhysicsConfig.RUNNER_LANE_CENTERS)
                assertEquals(desiredLane, plan.openLaneIndices[chosen])
                assertTrue(plan.openLaneIndices[chosen] != plan.blockedLaneIndex)
            }
        }
    }

    @Test
    fun playerWorldPositionFollowsSelectedCurvedDeckAndAllowsSmallLocalSteering() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        for (level in 0 until 80) {
            val plan = createBranchRoutePlan(level, 26)!!
            for ((routeIndex, laneIndex) in plan.openLaneIndices.withIndex()) {
                val laneX = lanes[laneIndex]
                val start = branchRoutePlayerX(laneX, 0f, 0f, level, 26, routeIndex)
                val middle = branchRoutePlayerX(laneX, 0f, 0.5f, level, 26, routeIndex)
                val end = branchRoutePlayerX(laneX, 0f, 1f, level, 26, routeIndex)
                assertEquals(0f, start, 0.0001f)
                assertEquals(branchRouteCenterX(laneX, 0.5f, level, 26, routeIndex), middle, 0.0001f)
                assertEquals(laneX, end, 0.0001f)
                assertEquals(
                    branchRouteCenterX(laneX, 0.5f, level, 26, routeIndex) + 0.9f,
                    branchRoutePlayerX(laneX, 0.9f, 0.5f, level, 26, routeIndex),
                    0.0001f
                )
            }
        }
    }

    @Test
    fun branchRewardTrailsUseTheSameCurvedCenterlineAsTheRenderedDeck() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS
        for (level in 0 until 80) {
            for (segment in listOf(26, 44, 62, 80)) {
                val plan = createBranchRoutePlan(level, segment)!!
                for ((routeIndex, laneIndex) in plan.openLaneIndices.withIndex()) {
                    val targetX = lanes[laneIndex]
                    for (sample in 0..6) {
                        val progress = 1f / 6f + sample / 9f
                        assertEquals(
                            branchRouteCenterX(targetX, progress, level, segment, routeIndex),
                            branchRoutePickupX(targetX, sample, level, segment, routeIndex),
                            0.0001f
                        )
                    }
                    assertEquals(
                        branchRouteCenterX(targetX, 1f / 6f, level, segment, routeIndex),
                        branchRoutePickupX(targetX, -10, level, segment, routeIndex),
                        0.0001f
                    )
                    assertEquals(
                        branchRouteCenterX(targetX, 5f / 6f, level, segment, routeIndex),
                        branchRoutePickupX(targetX, 99, level, segment, routeIndex),
                        0.0001f
                    )
                }
            }
        }
    }

    @Test
    fun everyCurvedBranchRewardSampleStaysInsideItsRoadAndFollowsTheDeckSmoothly() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS
        val deckHalfWidth = 1.26f
        val roadHalfWidth = PhysicsConfig.HALF_W
        val junctions = listOf(26, 44, 62, 80, 98, 116)

        for (level in 0 until 300) {
            for (segment in junctions) {
                val plan = createBranchRoutePlan(level, segment)!!
                for ((routeIndex, laneIndex) in plan.openLaneIndices.withIndex()) {
                    val targetX = lanes[laneIndex]
                    val samples = (0..6).map {
                        branchRoutePickupX(targetX, it, level, segment, routeIndex)
                    }
                    assertTrue(
                        "Level $level segment $segment reward deck leaves the road",
                        samples.all { abs(it) + deckHalfWidth < roadHalfWidth }
                    )
                    val steps = samples.zipWithNext { a, b -> abs(b - a) }
                    assertTrue(
                        "Level $level segment $segment reward trail must follow a smooth deck",
                        steps.all { it < 1.6f }
                    )
                }
            }
        }
    }


    @Test
    fun curvedRouteDecksJoinTheRoadSmoothlyAndStayInsideItsBounds() {
        val laneX = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        for (level in 0 until 300) {
            for (segment in listOf(26, 44, 62, 80, 98, 116)) {
                val plan = createBranchRoutePlan(level, segment)!!
                for ((routeIndex, laneIndex) in plan.openLaneIndices.withIndex()) {
                    val target = laneX[laneIndex]
                    val samples = (0..20).map {
                        branchRouteCenterX(target, it / 20f, level, segment, routeIndex)
                    }
                    assertEquals(0f, samples.first(), 0.0001f)
                    assertEquals(target, samples.last(), 0.0001f)
                    assertTrue("Branch entry should ease out of the straight road",
                        kotlin.math.abs(samples[1] - samples[0]) < 0.15f)
                    assertTrue("Branch exit should ease back into the straight road",
                        kotlin.math.abs(samples.last() - samples[samples.lastIndex - 1]) < 0.15f)
                    assertTrue(samples.all { kotlin.math.abs(it) + 1.26f < PhysicsConfig.HALF_W })
                    val steps = samples.zipWithNext { a, b -> kotlin.math.abs(b - a) }
                    assertTrue("Route bend must not form a sharp lateral jump", steps.all { it < 0.75f })
                }
            }
        }
    }

    @Test
    fun secretBranchChoiceRotatesAcrossTheLevelCatalog() {
        val secrets = (0 until 300).map { level ->
            createBranchRoutePlan(level, 26)!!.secretRouteIndex
        }
        assertTrue("Secret route should use more than one lane position", secrets.distinct().size > 1)
    }

    @Test
    fun coinTrailsUseAllSevenLanesAndIncludeReachableJumpRewards() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val patterns = (0..6).map { buildCoinTrail(lanes, it) }
        assertEquals(7, lanes.size)
        assertTrue(lanes.zipWithNext().all { (a, b) -> b - a in 2.7f..2.9f })
        assertTrue(patterns.flatten().all { it.x in -PhysicsConfig.HALF_W..PhysicsConfig.HALF_W })
        assertTrue(patterns.flatten().all { it.y in 1.0f..3.8f })
        assertTrue(patterns[1].any { it.y >= 3.5f })
        assertTrue(patterns.map { it.map(CoinTrailPoint::x).distinct().size }.distinct().size > 1)
    }

    @Test
    fun lowCoinTrailsMoveToClearLanesButHighJumpRewardsStayPut() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val fence = ObstacleObj(ObstacleKind.FENCE, 0f, 0f, 1.05f, 2.0f)
        val safeLane = coinLaneAvoidingObstacles(0f, 1.1f, 0f, lanes, listOf(fence))
        assertTrue(abs(safeLane!!) >= 2.8f)
        assertEquals(0f, coinLaneAvoidingObstacles(0f, 3.8f, 0f, lanes, listOf(fence))!!, 0.0001f)
    }

    @Test
    fun blockedAndBonusRoutesVaryAcrossLevelsAndJunctions() {
        val first = createBranchRoutePlan(0, 26)!!
        val nextLevel = createBranchRoutePlan(1, 26)!!
        val nextJunction = createBranchRoutePlan(0, 44)!!
        assertNotEquals(first.blockedLaneIndex, nextLevel.blockedLaneIndex)
        assertNotEquals(first.bonusRouteIndex, nextJunction.bonusRouteIndex)
    }
    @Test
    fun branchPlayerCollisionUsesTheSameCurvedWorldPositionAsTheRenderedDeck() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS
        for (level in 0 until 80) {
            val plan = createBranchRoutePlan(level, 26)!!
            for ((routeIndex, laneIndex) in plan.openLaneIndices.withIndex()) {
                val laneX = lanes[laneIndex]
                for (progress in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
                    val playerX = branchRoutePlayerX(laneX, 0f, progress, level, 26, routeIndex)
                    val deckX = branchRouteCenterX(laneX, progress, level, 26, routeIndex)
                    assertTrue(runnerCollisionOverlaps(playerX, 0f, deckX, 0f, 0.35f))
                    assertTrue(
                        "A nearby object outside the collision radius must remain clear",
                        !runnerCollisionOverlaps(playerX, 0f, deckX + 0.5f, 0f, 0.35f)
                    )
                }
            }
        }
    }

    @Test
    fun collisionRadiusUsesCircularWorldSpaceBoundary() {
        assertTrue(runnerCollisionOverlaps(0f, 0f, 0.59f, 0.8f, 1f))
        assertTrue(!runnerCollisionOverlaps(0f, 0f, 0.6f, 0.8f, 1f))
        assertTrue(!runnerCollisionOverlaps(0f, 0f, 1f, 0f, 1f))
    }

}
