package com.example.engine

import com.example.data.PhysicsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelDesignProfileTest {
    @Test
    fun lowCollectiblesMoveToNearestUnblockedLane() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val obstacle = ObstacleObj(ObstacleKind.FENCE, 0f, 0f, 1.72f, 2.0f)

        val safeX = coinLaneAvoidingObstacles(0f, 1.3f, 0f, lanes, listOf(obstacle))

        assertTrue("A low reward should move out of the obstacle hit zone", safeX != null && safeX != 0f)
        assertTrue(lanes.contains(safeX))
        assertTrue(kotlin.math.abs(safeX!! - obstacle.x) >= PhysicsConfig.obstacleCollisionRadius(obstacle.hitRadius) + 0.55f)
    }

    @Test
    fun highJumpRewardsRemainOnTheirAuthoredLane() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val obstacle = ObstacleObj(ObstacleKind.FENCE, 0f, 0f, 1.72f, 2.0f)

        val safeX = coinLaneAvoidingObstacles(0f, 4.0f, 0f, lanes, listOf(obstacle))

        assertEquals(0f, safeX!!, 0.0001f)
    }

    @Test
    fun collectibleIsOmittedWhenEveryLaneIsBlockedAtItsHeight() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val blockers = lanes.map { lane -> ObstacleObj(ObstacleKind.FENCE, lane, 0f, 3.0f, 2.0f) }

        val safeX = coinLaneAvoidingObstacles(0f, 1.3f, 0f, lanes, blockers)

        assertEquals(null, safeX)
    }

    @Test
    fun collectiblesIgnoreObstaclesAtDifferentDepths() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val obstacle = ObstacleObj(ObstacleKind.FENCE, 0f, 4f, 1.72f, 2.0f)

        val safeX = coinLaneAvoidingObstacles(0f, 1.3f, 0f, lanes, listOf(obstacle))

        assertEquals(0f, safeX!!, 0.0001f)
    }

    @Test
    fun obstacleSpawnGuardKeepsAtLeastOneRunnerLaneOpen() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS
        assertTrue(hasSafeRunnerLane(lanes, emptyList()))

        val blockers = lanes.dropLast(1).map { it to 1.72f }
        assertTrue("One lane should remain traversable", hasSafeRunnerLane(lanes, blockers))
        assertTrue(
            "A proposed obstacle must not close the final safe lane",
            !hasSafeRunnerLane(lanes, blockers, lanes.last() to 1.72f)
        )
    }

    @Test
    fun obstacleSpawnGuardAccountsForLargeAndOffsetBlockers() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS
        val bossLane = lanes[0] to 2.35f
        val centerBlocker = 0f to 1.72f
        assertTrue(hasSafeRunnerLane(lanes, listOf(bossLane, centerBlocker)))
        val remaining = lanes.filter { lane ->
            lane != lanes[0] && kotlin.math.abs(lane) > 1.72f + PhysicsConfig.BALL_R * 0.9f + 0.2f
        }
        assertTrue("Test setup should retain outer safe lanes", remaining.isNotEmpty())
    }

    @Test
    fun everyRunnerArchetypeAppearsAcrossAFullLevelCycle() {
        val profiles = (0 until 28).map { segment -> levelDesignProfile(0, segment * 4) }
        assertEquals(LevelDesignArchetype.entries.toSet(), profiles.map { it.archetype }.toSet())
    }

    @Test
    fun levelDesignIsDeterministicButChangesWithLevelAndSegment() {
        for (level in 0 until 300) {
            for (segment in 0 until 120 step 4) {
                assertEquals(levelDesignProfile(level, segment), levelDesignProfile(level, segment))
            }
        }
        val sequence = (0 until 28).map { levelDesignProfile(7, it * 4).archetype }
        assertTrue("A level should cycle through several runner patterns", sequence.distinct().size >= 6)
    }

    @Test
    fun eachArchetypeBuildsAValidRewardTrailWithinTheRoadAndHeightRange() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        for (level in 0 until 300) {
            for (segment in 0 until 120 step 4) {
                val profile = levelDesignProfile(level, segment)
                val points = buildCoinTrail(
                    lanes,
                    profile.coinPattern,
                    phase = level * 0.17f,
                    count = 7 + profile.trailCountBonus,
                    jumpHeightScale = profile.jumpHeightScale
                )
                assertTrue(points.size in 7..9)
                assertTrue(points.all { it.x in -PhysicsConfig.HALF_W..PhysicsConfig.HALF_W })
                assertTrue(points.all { it.y in 0.9f..4.3f })
                assertTrue(points.all { it.z in -7f..7f })
            }
        }
    }

    @Test
    fun obstacleLanePreferencesUseDistinctReadableFormations() {
        val laneCount = PhysicsConfig.RUNNER_LANE_CENTERS.size
        for (archetype in LevelDesignArchetype.entries) {
            for (level in 0 until 300) {
                for (segment in 0 until 120 step 4) {
                    for (obstacle in 0..2) {
                        val lane = preferredObstacleLaneIndex(archetype, level, segment, obstacle, laneCount)
                        assertTrue(lane in 0 until laneCount)
                    }
                }
            }
        }

        val sideSwitch = (0..3).map {
            preferredObstacleLaneIndex(LevelDesignArchetype.SIDE_SWITCH, 0, 0, it, laneCount)
        }
        assertEquals(listOf(0, laneCount - 1, 0, laneCount - 1), sideSwitch)
        val centerReward = (0..3).map {
            preferredObstacleLaneIndex(LevelDesignArchetype.CENTER_REWARD, 0, 0, it, laneCount)
        }
        assertEquals(listOf(0, laneCount - 1, 0, laneCount - 1), centerReward)
    }

    @Test
    fun jumpArcAndSideSwitchProfilesCreateMeaningfullyDifferentPatterns() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val jump = buildCoinTrail(lanes, 1, count = 8, jumpHeightScale = 1.08f)
        val side = buildCoinTrail(lanes, 3, count = 8)
        assertTrue(jump.maxOf { it.y } > side.maxOf { it.y })
        assertTrue(jump.map { it.x }.distinct().size > 2)
        assertTrue(side.map { it.x }.distinct().size >= 2)
    }

    @Test
    fun sugarRailAndSpringCoilHaveReachableRewardTrails() {
        val x = PhysicsConfig.RUNNER_LANE_CENTERS[2]
        val rail = buildBoosterRewardTrail(x, -4.5f, BoosterKind.SUGAR_RAIL)
        val spring = buildBoosterRewardTrail(x, -3.5f, BoosterKind.SPRING_COIL)

        assertEquals(5, rail.size)
        assertEquals(5, spring.size)
        assertTrue(rail.all { it.x == x && it.y in 1.0f..2.0f && it.z in -7f..7f })
        assertTrue(spring.all { it.x == x && it.y in 1.0f..3.0f && it.z in -7f..7f })
        assertTrue("Spring rewards should form a jump arc", spring.maxOf { it.y } > rail.maxOf { it.y })
        assertTrue(rail.zipWithNext().all { (a, b) -> a.z > b.z })
        assertTrue(spring.zipWithNext().all { (a, b) -> a.z > b.z })
    }

    @Test
    fun movingGateSweepsWithinItsConfiguredLaneBounds() {
        val base = 3.2f
        val amplitude = 1.65f
        assertEquals(base, movingObstacleX(base, 0f, amplitude), 0.0001f)
        assertEquals(base + amplitude, movingObstacleX(base, (Math.PI / 2.0).toFloat(), amplitude), 0.0001f)
        assertEquals(base - amplitude, movingObstacleX(base, (Math.PI * 1.5).toFloat(), amplitude), 0.0001f)
    }

    @Test
    fun movingGateCollisionUsesItsAnimatedWorldPosition() {
        val baseX = 2.8f
        val amplitude = 1.65f
        val movedX = movingObstacleX(baseX, (Math.PI / 2.0).toFloat(), amplitude)
        assertTrue(runnerCollisionOverlaps(4.45f, -8f, movedX, -8f, 1.2f))
        assertTrue(!runnerCollisionOverlaps(4.45f, -8f, baseX, -8f, 1.2f))
    }

    @Test
    fun traversalArchetypesSpawnTheirMatchingPlayableBoosters() {
        assertEquals(BoosterKind.PAD, levelTraversalBoosterKind(LevelDesignArchetype.MOVING_GATE))
        assertEquals(BoosterKind.RAMP, levelTraversalBoosterKind(LevelDesignArchetype.PLATFORM_HOP))
        assertEquals(BoosterKind.SUGAR_RAIL, levelTraversalBoosterKind(LevelDesignArchetype.WINDING_RUSH))
        assertEquals(BoosterKind.BOUNCY, levelTraversalBoosterKind(LevelDesignArchetype.SECRET_SWEEP))
        assertTrue(levelTraversalBoosterKind(LevelDesignArchetype.SLALOM) == null)
    }

    @Test
    fun newArchetypesProduceDistinctObstacleLaneRhythms() {
        val laneCount = PhysicsConfig.RUNNER_LANE_CENTERS.size
        val archetypes = listOf(
            LevelDesignArchetype.MOVING_GATE,
            LevelDesignArchetype.PLATFORM_HOP,
            LevelDesignArchetype.WINDING_RUSH,
            LevelDesignArchetype.SECRET_SWEEP
        )
        val rhythms = archetypes.map { archetype ->
            (0..5).map { obstacle ->
                preferredObstacleLaneIndex(archetype, 37, 28, obstacle, laneCount)
            }
        }
        assertTrue(rhythms.distinct().size >= 3)
        assertTrue(rhythms.all { rhythm -> rhythm.all { it in 0 until laneCount } })
    }

    @Test
    fun newCollectiblePatternIdsDoNotWrapIntoTheOriginalTenPatterns() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        for (pattern in 10..13) {
            val expanded = buildCoinTrail(lanes, pattern, phase = 0.73f, count = 9)
            val wrapped = buildCoinTrail(lanes, pattern - 10, phase = 0.73f, count = 9)
            assertTrue("Pattern $pattern must have its own lane formation", expanded.map { it.x } != wrapped.map { it.x })
        }
    }

    @Test
    fun newGatePlatformWindingAndSecretPatternsStayPlayableAndDistinct() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val patterns = (10..13).map { buildCoinTrail(lanes, it, phase = 0.7f, count = 10) }
        assertTrue(patterns.all { points ->
            points.size == 10 && points.all {
                it.x in -PhysicsConfig.HALF_W..PhysicsConfig.HALF_W &&
                    it.y in 0.9f..4.3f && it.z in -7f..7f
            }
        })
        assertTrue(patterns.map { points -> points.map { it.x }.distinct().size }.distinct().size >= 2)
        assertTrue(patterns.map { points -> points.maxOf { it.y } }.distinct().size >= 2)
        for (archetype in LevelDesignArchetype.entries) {
            val profile = levelDesignProfile(42, archetype.ordinal * 4)
            assertTrue(profile.coinPattern in 0..13)
        }
    }

    @Test
    fun expandedRiskAndJumpPatternsStayOnRoadAndOfferDistinctHeights() {
        val lanes = PhysicsConfig.RUNNER_LANE_CENTERS.toList()
        val patterns = (7..9).map { buildCoinTrail(lanes, it, phase = 0.4f, count = 9) }
        assertTrue(patterns.all { points -> points.size == 9 && points.all { it.x in -PhysicsConfig.HALF_W..PhysicsConfig.HALF_W } })
        assertTrue(patterns.all { points -> points.all { it.y in 0.9f..4.3f && it.z in -7f..7f } })
        assertTrue(patterns.map { points -> points.maxOf { it.y } }.distinct().size >= 2)
        assertTrue("Risk/reward trail must alternate its outer lanes",
            patterns[0].zipWithNext().all { (a, b) -> a.x != b.x })
        assertTrue("Low/high mix must visit multiple lanes", patterns[1].map { it.x }.distinct().size >= 3)
        assertTrue("Double-jump trail must use its three-stage lane sequence",
            patterns[2].map { it.x }.distinct().size >= 3)
    }
}
