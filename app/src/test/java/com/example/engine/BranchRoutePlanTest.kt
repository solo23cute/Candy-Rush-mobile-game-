package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BranchRoutePlanTest {
    @Test
    fun branchJunctionsOfferFourOpenLanesAndOneBlockedLane() {
        for (level in 0 until 300) {
            for (segment in listOf(26, 44, 62, 80, 98, 116)) {
                val plan = createBranchRoutePlan(level, segment)
                    ?: throw AssertionError("Expected a branch plan at segment $segment")
                assertEquals(4, plan.openLaneIndices.size)
                assertEquals(5, (plan.openLaneIndices + plan.blockedLaneIndex).distinct().size)
                assertTrue(plan.blockedLaneIndex in 0 until 5)
                assertTrue(plan.bonusRouteIndex in plan.openLaneIndices.indices)
                assertTrue(plan.airborneRouteIndex in plan.openLaneIndices.indices)
                assertNotEquals(plan.bonusRouteIndex, plan.airborneRouteIndex)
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
                assertEquals(laneCount, (plan.openLaneIndices + plan.blockedLaneIndex).distinct().size)
            }
        }
    }

    @Test
    fun blockedAndBonusRoutesVaryAcrossLevelsAndJunctions() {
        val first = createBranchRoutePlan(0, 26)!!
        val nextLevel = createBranchRoutePlan(1, 26)!!
        val nextJunction = createBranchRoutePlan(0, 44)!!
        assertNotEquals(first.blockedLaneIndex, nextLevel.blockedLaneIndex)
        assertNotEquals(first.bonusRouteIndex, nextJunction.bonusRouteIndex)
    }
}
