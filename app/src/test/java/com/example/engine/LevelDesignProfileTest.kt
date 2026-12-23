package com.example.engine

import com.example.data.PhysicsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelDesignProfileTest {
    @Test
    fun rampLaunchRequiresGroundContactAndUsesAControlledJumpArc() {
        assertTrue(rampContactReady(0f, 0f, 0.9f))
        assertTrue(rampContactReady(2.0f, 0f, 0.9f))
        assertTrue(!rampContactReady(2.81f, 0f, 0.9f))
        assertTrue(!rampContactReady(0f, 0f, 1.65f))
        assertEquals(PhysicsConfig.RAMP_VY, rampLaunchVelocity(1f, false), 0.0001f)
        assertEquals(PhysicsConfig.RAMP_VY * 1.5f, rampLaunchVelocity(1.5f, false), 0.0001f)
        assertEquals(PhysicsConfig.RAMP_VY * 1.15f, rampLaunchVelocity(1f, true), 0.0001f)
        assertTrue(rampLaunchVelocity(1f, false) < PhysicsConfig.HOP_VY)
    }

    @Test
    fun floatingWorldSceneryUsesBoundedDeterministicMotion() {
        val balloon = sceneryMotion(SceneryKind.BALLOON, 1.25f, 0.4f)
        assertTrue(kotlin.math.abs(balloon.vertical) <= 0.28f)
        assertTrue(kotlin.math.abs(balloon.lateral) <= 0.22f)
        assertEquals(balloon, sceneryMotion(SceneryKind.BALLOON, 1.25f, 0.4f))
        assertTrue("Floating scenery should visibly move over time",
            balloon != sceneryMotion(SceneryKind.BALLOON, 2.1f, 0.4f))
        assertEquals(SceneryMotion(), sceneryMotion(SceneryKind.GINGER_HOUSE, 1.25f, 0.4f))
    }

    @Test
    fun landmarkSetPiecesUseReadableAuthoredCadenceAndLayouts() {
        for (level in 0 until 30) {
            for (segment in 0 until 120) {
                val plan = landmarkSetPiecePlan(level, segment)
                if (segment % 3 != 1) {
                    assertTrue("Landmarks should leave breathing room between set pieces", plan == null)
                    continue
                }
                assertTrue(plan != null)
                assertTrue(plan!!.kind in setOf(
                    SceneryKind.PRISM_CRYSTAL_TOWER,
                    SceneryKind.GUMMY_GEAR_ORBIT,
                    SceneryKind.RAINBOW_FOUNTAIN
                ))
                assertTrue(plan.xPositions.size in 1..2)
                assertEquals(plan.xPositions.size, plan.zOffsets.size)
                assertTrue(plan.xPositions.all { kotlin.math.abs(it) in 16f..21f })
                assertTrue(plan.zOffsets.all { it in -3f..3f })
                assertTrue(plan.scale in 0.9f..1.3f)
                assertTrue(plan.variant in 0..3)
            }
        }

        val firstWorld = (0 until 18).mapNotNull { landmarkSetPiecePlan(0, it) }
        val secondWorld = (0 until 18).mapNotNull { landmarkSetPiecePlan(1, it) }
        assertTrue("World progression should change the landmark silhouette sequence",
            firstWorld.map { it.kind } != secondWorld.map { it.kind })
        assertTrue("The set-piece system should include both paired and solo compositions",
            firstWorld.map { it.xPositions.size }.distinct().size >= 2)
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
    fun obstacleFormationsUseDistinctAuthoredDepthRhythmsInsideSpawnWindow() {
        val maxOffset = 2.6f
        for (archetype in LevelDesignArchetype.entries) {
            for (count in 1..3) {
                val offsets = (0 until count).map { index ->
                    obstacleFormationDepthOffset(archetype, index, count, maxOffset)
                }
                assertEquals(count, offsets.size)
                assertTrue("Offsets must stay in the authored spawn window", offsets.all { it in -maxOffset..maxOffset })
                if (count > 1) {
                    assertEquals("Each obstacle in a formation needs its own depth", count, offsets.distinct().size)
                } else {
                    assertEquals(0f, offsets.single(), 0.0001f)
                }
            }
        }

        val slalom = (0..2).map {
            obstacleFormationDepthOffset(LevelDesignArchetype.SLALOM, it, 3, maxOffset)
        }
        val dash = (0..2).map {
            obstacleFormationDepthOffset(LevelDesignArchetype.DOUBLE_DASH, it, 3, maxOffset)
        }
        val curved = (0..2).map {
            obstacleFormationDepthOffset(LevelDesignArchetype.CURVED_WEAVE, it, 3, maxOffset)
        }
        assertTrue("Slalom and double-dash formations need different rhythms", slalom != dash)
        assertTrue("Curved weave needs its own approach rhythm", curved != slalom)
    }

    @Test
    fun airborneJumpInputIsBufferedEvenDuringTheInitialJumpCooldown() {
        val duration = PhysicsConfig.JUMP_BUFFER
        val firstTap = queuedJumpBuffer(true, true, 0f, duration)
        assertEquals(duration, firstTap!!, 0.0001f)

        val refreshedTap = queuedJumpBuffer(true, true, duration * 0.5f, duration)
        assertEquals("A new tap refreshes rather than shortens the buffer", duration, refreshedTap!!, 0.0001f)

        assertTrue("Grounded taps should not be queued by the airborne buffer", queuedJumpBuffer(true, false, 0f, duration) == null)
        assertTrue("Inputs outside gameplay should not be queued", queuedJumpBuffer(false, true, 0f, duration) == null)
    }

    @Test
    fun comboMilestoneRewardsPayOnlyWhenCrossingEachSkillThreshold() {
        assertEquals(0, comboMilestoneReward(0, 6))
        assertEquals(5, comboMilestoneReward(6, 7))
        assertEquals(8, comboMilestoneReward(7, 12))
        assertEquals(12, comboMilestoneReward(12, 18))
        assertEquals(20, comboMilestoneReward(18, 25))
        assertEquals(0, comboMilestoneReward(25, 30))
        assertEquals(0, comboMilestoneReward(12, 11))
        assertEquals("A fast pickup may cross multiple milestones", 45, comboMilestoneReward(6, 25))
    }

    @Test
    fun jumpAndSlideTimingWindowsRemainWithinResponsiveBounds() {
        assertTrue(PhysicsConfig.JUMP_BUFFER in 0.12f..0.20f)
        assertTrue(PhysicsConfig.DUCK_TIME in 0.65f..0.85f)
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

    @Test
    fun heroBlinkIsBriefSmoothAndNeverChangesGameplayScaleBounds() {
        assertEquals(1f, heroBlinkScale(0f), 0.0001f)
        assertTrue(heroBlinkScale(4.8f + 0.07f) in 0.11f..0.13f)
        assertEquals(1f, heroBlinkScale(4.8f + 0.14f), 0.0001f)
        for (time in 0..480) {
            assertTrue(heroBlinkScale(time / 10f) in 0.12f..1f)
        }
    }

    @Test
    fun branchRoutesHaveDistinctCollectibleChallengeRewards() {
        val plan = createBranchRoutePlan(levelIndex = 4, segmentIndex = 26)!!
        val bonus = branchRouteReward(plan.bonusRouteIndex, plan, 0.5f)
        val airborne = branchRouteReward(plan.airborneRouteIndex, plan, 0.5f)
        assertEquals(PickupKind.SPARK, bonus.kind)
        assertEquals(PickupKind.COIN, airborne.kind)
        assertTrue("The airborne route should create a clear jump arc", airborne.height > bonus.height)

        if (plan.secretRouteIndex >= 0) {
            val secret = branchRouteReward(plan.secretRouteIndex, plan, 0.5f)
            assertEquals(PickupKind.SPARK, secret.kind)
            assertTrue(secret.height > 1.32f)
        }

        val safeRoute = plan.openLaneIndices.indices.first {
            it != plan.bonusRouteIndex && it != plan.airborneRouteIndex && it != plan.secretRouteIndex
        }
        assertEquals(PickupKind.COIN, branchRouteReward(safeRoute, plan, 0.5f).kind)
    }

    @Test
    fun branchRouteRewardHeightsStayPredictableAcrossTheTrail() {
        val plan = createBranchRoutePlan(levelIndex = 2, segmentIndex = 44)!!
        for (routeIndex in plan.openLaneIndices.indices) {
            val rewards = (0..6).map { branchRouteReward(routeIndex, plan, it / 6f) }
            assertTrue(rewards.all { it.height in 1.18f..2.67f })
            assertEquals(rewards.first().height, rewards.last().height, 0.0001f)
            assertTrue(rewards[3].height >= rewards[0].height)
        }
    }

    @Test
    fun heroSteeringPoseIsSymmetricBoundedAndNeutralAtRest() {
        val neutral = heroSteeringPose(lateralDelta = 0f, deltaSeconds = 1f / 60f)
        val left = heroSteeringPose(lateralDelta = -0.4f, deltaSeconds = 1f / 60f)
        val right = heroSteeringPose(lateralDelta = 0.4f, deltaSeconds = 1f / 60f)

        assertEquals(0f, neutral.bodyYaw, 0.0001f)
        assertEquals(0f, neutral.groupLean, 0.0001f)
        assertEquals(-left.bodyYaw, right.bodyYaw, 0.0001f)
        assertEquals(-left.groupLean, right.groupLean, 0.0001f)
        assertTrue(kotlin.math.abs(left.bodyYaw) <= 0.22f)
        assertTrue(kotlin.math.abs(left.groupLean) <= 0.4f)
    }

    @Test
    fun heroSteeringPoseRemainsBoundedForLargeInputAndTinyFrames() {
        val pose = heroSteeringPose(lateralDelta = 20f, deltaSeconds = 0f)
        assertEquals(-0.22f, pose.bodyYaw, 0.0001f)
        assertEquals(-0.4f, pose.groupLean, 0.0001f)
    }

}
