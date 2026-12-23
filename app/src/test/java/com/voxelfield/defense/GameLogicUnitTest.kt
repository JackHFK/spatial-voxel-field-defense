package com.voxelfield.defense

import com.voxelfield.defense.game.*
import org.junit.Assert.*
import org.junit.Test

class GameLogicUnitTest {
    @Test
    fun batchQuoteHandlesMultipliersAndCap() {
        val q1 = GameCatalog.calcBatch(0, 10, 20, 1.25f, BatchMult.X1, 100)
        assertEquals(1, q1.count)
        assertEquals(20, q1.cost)

        val qMax = GameCatalog.calcBatch(0, 10, 20, 1.25f, BatchMult.MAX, 50)
        assertEquals(2, qMax.count)
        assertEquals(45, qMax.cost)

        val qCapped = GameCatalog.calcBatch(10, 10, 20, 1.25f, BatchMult.X5, 999)
        assertEquals(0, qCapped.count)
        assertEquals(0, qCapped.cost)
    }

    @Test
    fun implicitBreakpointsStepUpAt10_25_50_100() {
        assertEquals(1.0f, GameCatalog.breakpointMult(9), 0.001f)
        assertEquals(1.70f, GameCatalog.breakpointMult(10), 0.001f)
        assertEquals(1.70f * 2.20f, GameCatalog.breakpointMult(25), 0.01f)
        assertEquals(1.70f * 2.20f * 2.90f, GameCatalog.breakpointMult(50), 0.02f)

        val progNear = GameCatalog.breakpointProgress(9)
        assertTrue(progNear.nearBreakthrough)
        assertEquals(10, progNear.nextThreshold)

        // Tuning Relic amplifies breakpoint multipliers!
        assertTrue(GameCatalog.breakpointMult(25, tuningRelicLv = 5) > GameCatalog.breakpointMult(25, tuningRelicLv = 0))
    }

    @Test
    fun skillTreeEnforcesProgressiveGrowth() {
        val unlocked = mutableSetOf("root", "el_1", "tk_1", "ec_1")
        val el2 = GameCatalog.skillTreeNodes.first { it.id == "el_2" }
        val el4 = GameCatalog.skillTreeNodes.first { it.id == "el_4" }
        assertTrue(GameCatalog.isTreeNodeVisible(el2, unlocked))
        assertFalse(GameCatalog.isTreeNodeVisible(el4, unlocked))

        unlocked.add("el_2")
        assertTrue(GameCatalog.isTreeNodeVisible(el4, unlocked))
    }

    @Test
    fun draftPoolExpandsToFourAndInjectsUnlockedEvolutions() {
        val baseTree = setOf("root", "el_1", "tk_1", "ec_1")
        val three = GameCatalog.buildDraftPool(CoreType.ICE, baseTree, emptySet(), count = 3, seed = 7)
        assertEquals(3, three.size)
        assertTrue(three.none { it.isEvolution })

        val evoTree = baseTree + setOf("el_2", "tk_2", "tk_4")
        val four = GameCatalog.buildDraftPool(CoreType.FIRE, evoTree, emptySet(), count = 4, seed = 7)
        assertEquals(4, four.size)
        assertTrue(four.any { it.isEvolution && it.evolutionId == "evo_lava" })
    }

    @Test
    fun segmentOrderMatchesPhysicalTopToBottomAndCorner() {
        assertEquals(
            listOf(SegmentId.TOP, SegmentId.MID, SegmentId.BASE, SegmentId.HOPPER),
            SegmentId.entries,
        )
    }

    @Test
    fun offlinePatrolStorageAndMonotonicStageRateScaleProperly() {
        val profile = MetaProfile.freshNewPlayer()
        assertEquals(8, profile.storageCapHours())
        profile.unlockedTree.add("ec_2")
        assertEquals(12, profile.storageCapHours())
        profile.relicLevels["rel_hourglass"] = 5
        assertEquals(14, profile.storageCapHours())

        // Patrol base rate strictly increases monotonically across T1-1..T1-4 -> T2-1!
        val rT1_4 = GameCatalog.stageBasePatrolRate(1, 3)
        val rT2_1 = GameCatalog.stageBasePatrolRate(2, 0)
        assertTrue("T2-1 patrol must strictly exceed T1-4!", rT2_1 > rT1_4)
    }

    @Test
    fun progressiveDisclosureGatesUnlockUnderPressureInOrder() {
        val p = MetaProfile.freshNewPlayer()
        assertEquals(TutorialStep.INTRO_HOME, p.tutorialStep)
        assertFalse(p.isWorkshopUnlocked)
        assertFalse(p.isExpandedDeckUnlocked)
        assertFalse(p.isTopCoreUnlocked)
        assertFalse(p.isSkillTreeUnlocked)
        assertFalse(p.isRelicVaultUnlocked)
        assertFalse(p.isEpochUnlocked)

        p.tutorialStep = TutorialStep.OPEN_WORKSHOP
        assertTrue(p.isWorkshopUnlocked)
        assertFalse(p.isExpandedDeckUnlocked)

        p.tutorialStep = TutorialStep.COMPLETE
        p.highestCampaignWave = 10
        assertTrue(p.isExpandedDeckUnlocked)
        assertTrue(p.isHopperUnlocked)
        assertFalse(p.isTopCoreUnlocked)

        p.clearedStages.add(0)
        assertTrue(p.isTopCoreUnlocked)
        p.clearedStages.add(1)
        assertTrue(p.isSkillTreeUnlocked)
        p.clearedStages.add(2)
        assertTrue(p.isRelicVaultUnlocked)
        assertTrue(p.isDailyEndlessUnlocked)
        p.clearedStages.add(3)
        assertTrue(p.isEpochUnlocked)
    }

    @Test
    fun dailyEndlessPaysStrictlyIncrementalRewardsWithUnlimitedRetries() {
        val p = MetaProfile.fromDevPreset(DevPreset.DAY4_RELICS)
        p.relicShards = 0
        p.dailyDayKey = "2026-12-22"
        p.dailyBestWaveToday = 0
        p.dailyBestKillsToday = 0
        p.dailyClaimedWaveIdx = -1
        p.dailyClaimedKillIdx = -1

        // Run #1: reaches W18, 240 kills -> claims W5/10/15 + 60/150 kills
        val d1 = p.settleDailyRun(waveReached = 18, killsCount = 240, today = "2026-12-22")
        assertEquals(listOf(5, 10, 15), d1.newlyClaimedWaves)
        assertEquals(listOf(60, 150), d1.newlyClaimedKills)
        assertTrue(d1.shardsAwarded > 0)
        val afterRun1 = p.relicShards

        // Run #2 (same day, weaker run W12 / 120 kills): strictly ZERO duplicate shards!
        val d2 = p.settleDailyRun(waveReached = 12, killsCount = 120, today = "2026-12-22")
        assertTrue(d2.newlyClaimedWaves.isEmpty())
        assertTrue(d2.newlyClaimedKills.isEmpty())
        assertEquals(0, d2.shardsAwarded)
        assertEquals(afterRun1, p.relicShards)

        // Run #3 (same day, new high W26 / 360 kills): strictly ONLY W20/25 + 300 kills delta!
        val d3 = p.settleDailyRun(waveReached = 26, killsCount = 360, today = "2026-12-22")
        assertEquals(listOf(20, 25), d3.newlyClaimedWaves)
        assertEquals(listOf(300), d3.newlyClaimedKills)
        assertTrue(d3.shardsAwarded > 0)
        assertEquals(afterRun1 + d3.shardsAwarded, p.relicShards)

        // Next day resets cleanly!
        val dNext = p.settleDailyRun(waveReached = 10, killsCount = 80, today = "2026-12-23")
        assertEquals(listOf(5, 10), dNext.newlyClaimedWaves)
        assertEquals(listOf(60), dNext.newlyClaimedKills)
    }

    @Test
    fun globalRelicsPersistAcrossEpochAndSingularityPrestiges() {
        val p = MetaProfile.fromDevPreset(DevPreset.DAY6_EPOCH)
        p.permLevels["p_atk"] = 20
        val relicsBefore = p.relicLevels.toMap()
        val treeBefore = p.unlockedTree.toSet()
        val structsBefore = p.unlockedStructs.toSet()
        assertTrue(p.relicSetMultiplier() >= 1.20f) // >=3 relics owned -> 3-piece set bonus active!

        val gainedCores = p.performEpochAscend()
        assertTrue(gainedCores > 0)
        assertTrue(p.permLevels.isEmpty()) // Workshop numerical levels reset
        assertEquals(relicsBefore, p.relicLevels) // Relics 100% preserved!
        assertEquals(treeBefore, p.unlockedTree)  // Skill tree preserved!
        assertEquals(structsBefore, p.unlockedStructs) // 3D structs preserved!
        assertTrue(p.maxBattleSpeed() >= 2.0f) // Speed unlocked via Epochs!
        assertTrue(p.warpSkipWaves() >= 4)

        // Singularity Tier-2 prestige also preserves all Relics & enables AI Auto-Draft!
        p.lifetimeAetherCores = 200
        val gainedPrisms = p.performSingularity()
        assertTrue(gainedPrisms > 0)
        assertEquals(relicsBefore, p.relicLevels)
        assertTrue(p.ambientAutoDraft)
    }

    @Test
    fun tacticalEnemyCounterplayWorksAsDesigned() {
        val atlas = Atlas()

        // 1. Splitter: spawns 3 mites normally, vs ZERO split when killed while burning!
        val pFire = MetaProfile.fromDevPreset(DevPreset.DAY4_RELICS).apply { coreType = CoreType.FIRE }
        val b = Battle(atlas, pFire)
        b.enemies.clear()
        val normalSplitter = Enemy(901, "splitter", false, 20f, 0f, 10f, 10f, 0f)
        b.enemies.add(normalSplitter)
        b.kill(normalSplitter)
        assertEquals(3, b.enemies.count { it.typeId == "mite" })

        b.enemies.clear()
        val burningSplitter = Enemy(902, "splitter", false, 20f, 0f, 10f, 10f, 0f, burnUntil = b.time + 5f)
        b.enemies.add(burningSplitter)
        b.kill(burningSplitter)
        assertEquals(0, b.enemies.count { it.typeId == "mite" }) // Chain detonation prevents split!

        // 2. Skater: dashing inside stasis ring cancels dash and applies 200% destabilized state!
        b.enemies.clear()
        val skater = Enemy(903, "skater", false, 12f, 0f, 500f, 500f, 0f, abilityActiveUntil = b.time + 2f)
        b.enemies.add(skater)
        b.step(0.05f)
        assertTrue("Skater slowed inside stasis ring must become destabilized!", skater.destabilizedUntil > b.time)

        // 3. Boss Vanguard: Nova Pulse interrupts raised Iron Shield and triggers destabilized backlash!
        b.enemies.clear()
        val boss = Enemy(904, "boss_vanguard", true, 30f, 0f, 1000f, 1000f, 0f, abilityActiveUntil = b.time + 3f)
        b.enemies.add(boss)
        b.pulseCharge = 1f
        b.triggerNovaPulse()
        assertEquals(0f, boss.abilityActiveUntil, 0.001f)
        assertTrue(boss.destabilizedUntil > b.time)
        assertTrue(boss.hp < 900f)
    }

    @Test
    fun motionChannelAndStaggerRespectScopeCadence() {
        val fast = MotionChannel(MotionCadence.MICRO_SEC)
        val slow = MotionChannel(MotionCadence.LARGE_IN_SEC)
        fast.setTarget(true)
        slow.setTarget(true)
        repeat(10) {
            fast.step(0.016f)
            slow.step(0.016f)
        }
        assertEquals(1f, fast.raw, 0.01f)
        assertTrue(slow.raw in 0.28f..0.40f)

        val c0 = MotionCadence.staggered(0.40f, 0, 3, spread = 0.26f)
        val c2 = MotionCadence.staggered(0.40f, 2, 3, spread = 0.26f)
        assertTrue(c0 > c2)
    }

    @Test
    fun voxelFieldSpatialIndexMatchesFullGridReferenceAcrossAllNewModels() {
        val profile = MetaProfile.fromDevPreset(DevPreset.DAY20_SINGULARITY)
        val atlas = Atlas()
        val battle = Battle(atlas, profile)
        battle.explodedFactor = 1f
        battle.workshopCoresFactor = 1f
        battle.topFocusFactor = 1f

        // Inject all tactical enemies, bosses, shields & raised vanguard iron shield into live grid!
        battle.enemies.clear()
        val roster = listOf("scuttler", "armored", "brute", "skater", "shielder", "splitter", "sniper", "mite", "boss_vanguard", "boss_glacier", "boss_copper", "boss_twin")
        roster.forEachIndexed { idx, id ->
            val x = -60f + (idx % 6) * 24f
            val z = if (idx < 6) -24f else 24f
            val isBoss = id.startsWith("boss_")
            battle.enemies.add(
                Enemy(
                    id = 500 + idx, typeId = id, isBoss = isBoss, x = x, z = z, hp = 500f, maxHp = 500f, phase = 0f,
                    shieldHp = if (id == "shielder" || id == "boss_twin") 120f else 0f,
                    abilityActiveUntil = if (id == "boss_vanguard") 10f else 0f,
                ),
            )
        }

        val sources = battle.sources()
        assertTrue(sources.any { it.id == "ws-core-fire" })
        assertTrue(sources.any { it.id == "ws-core-ice" })
        assertTrue(sources.any { it.id == "ws-core-arc" })
        assertTrue(sources.any { it.id.startsWith("esh-") })   // Orbiting voxel shield VFX
        assertTrue(sources.any { it.id.startsWith("biron-") }) // Boss Vanguard raised iron shield VFX

        val local = Field()
        val reference = Field()
        local.update(sources, battle.effects, battle.time, full = false, spatialIndex = true)
        reference.update(sources, battle.effects, battle.time, full = true, spatialIndex = false)
        assertArrayEquals(reference.state, local.state, 0f)
    }

    @Test
    fun tutorialChecklistHasSixOrderedStepsEndingWithReturnToBattle() {
        assertEquals(6, TutorialStep.checklistSteps.size)
        assertEquals(
            listOf(
                TutorialStep.INTRO_HOME,
                TutorialStep.FIRST_UPGRADE,
                TutorialStep.FIRST_DRAFT,
                TutorialStep.OPEN_WORKSHOP,
                TutorialStep.FIRST_PERM_UPGRADE,
                TutorialStep.RETURN_BATTLE,
            ),
            TutorialStep.checklistSteps,
        )
        TutorialStep.checklistSteps.forEachIndexed { idx, step ->
            assertEquals(idx, step.index)
            assertTrue(step.title.isNotBlank())
            assertTrue(step.actionHint.isNotBlank())
        }
        assertEquals(6, TutorialStep.COMPLETE.index)
        assertEquals(TutorialStep.COMPLETE, TutorialStep.fromIndex(6))
    }

    @Test
    fun roguelikeDraftTriggersReliablyEveryThreeWavesEvenWhenEnemiesRemain() {
        val profile = MetaProfile.fromDevPreset(DevPreset.DAY2_CORES)
        val atlas = Atlas()
        val battle = Battle(atlas, profile)
        battle.reset()
        // Advance to wave 3 with enemies still alive and expire wave timer -> MUST trigger draft!
        battle.wave = 3
        battle.nextWave = battle.time - 0.1f
        assertTrue(battle.enemies.isNotEmpty())
        battle.step(0.05f)
        assertEquals(3, battle.pendingDraftWave)
        assertEquals(3, battle.lastDraftedWave)
        // Does NOT double-trigger on wave 3
        battle.pendingDraftWave = 0
        battle.nextWave = battle.time - 0.1f
        battle.step(0.05f)
        assertEquals(0, battle.pendingDraftWave)
    }

    @Test
    fun bulletSpawnsAtBarrelMuzzleNotTowerCenterAndEnemyHpDrainsSmoothly() {
        val profile = MetaProfile.fromDevPreset(DevPreset.DAY2_CORES)
        val atlas = Atlas()
        val battle = Battle(atlas, profile)
        battle.reset()
        battle.enemies.clear()
        val enemy = Enemy(999, "armored", false, 30f, 0f, hp = 500f, maxHp = 500f, phase = 0f)
        battle.enemies.add(enemy)
        battle.cooldown = 0f
        battle.step(0.05f)
        assertTrue("Expected shot fired", battle.shots.isNotEmpty())
        val shot = battle.shots.first()
        val muzzleDist = kotlin.math.hypot(shot.fromX, shot.fromZ)
        assertTrue("Shot must spawn at barrel muzzle (~10vx from center), got $muzzleDist", muzzleDist in 8.5f..11.5f)
        assertTrue("Enemy took damage", enemy.hp < 500f)
        assertTrue("Enemy displayHp should ease down smoothly (still >= hp)", enemy.displayHp >= enemy.hp)
        // Step further so displayHp drains toward hp
        val hpSnapshot = enemy.hp
        battle.cooldown = 99f
        repeat(20) { battle.step(0.05f) }
        assertTrue("displayHp should smoothly converge toward actual hp", enemy.displayHp < 500f && enemy.displayHp >= hpSnapshot - 1f)
    }

    @Test
    fun roguelikeCardPoolHas50DistinctCardsWithUniqueDrawsAndRealMechanics() {
        val totalCards = GameCatalog.draftCardsCatalog.size + GameCatalog.evolutions.size
        assertEquals("Expected 50 total roguelike cards (44 base + 6 golden evolutions)", 50, totalCards)
        val allIds = GameCatalog.draftCardsCatalog.map { it.id } + GameCatalog.evolutions.map { "d_${it.id}" }
        assertEquals("All 50 card IDs must be unique", totalCards, allIds.toSet().size)

        // Repeated draws never duplicate within a hand and respect maxStacks
        val seenIds = HashSet<String>()
        for (seed in 1..40) {
            val hand = GameCatalog.buildDraftPool(CoreType.FIRE, setOf("root", "el_1"), emptySet(), count = 3, seed = seed, wave = seed)
            assertEquals(3, hand.size)
            assertEquals("No duplicate cards in single draw", 3, hand.map { it.id }.toSet().size)
            seenIds.addAll(hand.map { it.id })
        }
        assertTrue("Rich pool should surface wide variety across seeds (got ${seenIds.size})", seenIds.size >= 25)

        // Picking cards tracks stacks, orders Evolutions first, and fires real combat effects (e.g. Split Shot + Glass Cannon + Execute)
        val profile = MetaProfile.fromDevPreset(DevPreset.DAY4_RELICS)
        val battle = Battle(Atlas(), profile)
        battle.reset()
        val splitCard = GameCatalog.draftCardsCatalog.first { it.id == "d_split_shot" }
        val glassCard = GameCatalog.draftCardsCatalog.first { it.id == "d_pact_glass" }
        val evoCard = DraftCardDef("d_evo_starlance", SegmentId.TOP, "✦ 金色跨段超频", "星轨穿透光矛", "desc", 0xFFFFE07DL, "☄", DraftRarity.EVOLUTION, 1, null, true, "evo_starlance")
        val hpBefore = battle.maxHealth
        val dmgBefore = battle.effectiveDamage(false)
        battle.applyDraftCard(splitCard)
        battle.applyDraftCard(splitCard)
        battle.applyDraftCard(glassCard)
        battle.applyDraftCard(evoCard)
        assertTrue("Glass Cannon must boost damage by +55%", battle.effectiveDamage(false) > dmgBefore * 1.50f)
        assertTrue("Glass Cannon must lower max HP by 20%", battle.maxHealth < hpBefore)

        val snaps = battle.pickedDraftSnapshots()
        assertEquals(3, snaps.size)
        assertEquals("Evolution should sort first in summary view", "d_evo_starlance", snaps[0].card.id)
        assertEquals(2, snaps.first { it.card.id == "d_split_shot" }.stacks)
    }

    @Test
    fun batchQuoteAndCurrencyNeverOverflowIntAtHighLevels() {
        val pAtk = GameCatalog.permStats.first { it.id == "p_atk" }
        val qHigh10 = GameCatalog.calcBatch(185, pAtk.maxLevel, pAtk.baseCost, pAtk.growth, BatchMult.X10, 500_000_000)
        assertTrue("High-level ×10 batch cost must stay positive (no Int overflow!)", qHigh10.cost > 0)
        assertTrue(qHigh10.cost <= GameCatalog.MAX_SAFE_CURRENCY)

        val qHighMax = GameCatalog.calcBatch(190, pAtk.maxLevel, pAtk.baseCost, pAtk.growth, BatchMult.MAX, 999_999_999)
        assertTrue("High-level MAX batch cost must stay positive (no Int overflow!)", qHighMax.cost > 0)

        val profile = MetaProfile.freshNewPlayer()
        profile.addParts(GameCatalog.MAX_SAFE_CURRENCY)
        profile.addParts(500_000_000)
        assertEquals("Parts must saturate safely without Int overflow", GameCatalog.MAX_SAFE_CURRENCY, profile.parts)
    }

    @Test
    fun offlineEarningsHandlesWarmResumeClockSkewOverflowAndNeverLosesHopperParts() {
        val p = MetaProfile.fromDevPreset(DevPreset.DAY4_RELICS)
        p.parts = 100
        p.offlinePendingParts = 0
        p.offlineElapsedMinutes = 0
        p.hopperParts = 0
        val t0 = 1_750_000_000_000L
        p.lastActiveEpochMs = t0

        // 1. 2 hours away -> accrues 120 minutes
        val added1 = p.accrueOfflineEarnings(t0 + 120L * 60_000L)
        assertEquals(120, added1)
        assertEquals(120, p.offlineElapsedMinutes)
        assertTrue(p.offlinePendingParts > 0)
        val after2h = p.offlinePendingParts

        // 2. Warm resume after another 3 hours -> cumulative 300 minutes
        val added2 = p.accrueOfflineEarnings(t0 + 300L * 60_000L)
        assertEquals(180, added2)
        assertEquals(300, p.offlineElapsedMinutes)
        assertTrue(p.offlinePendingParts > after2h)

        // 3. Backwards device clock tamper -> 0 added, never corrupts state!
        val addedSkew = p.accrueOfflineEarnings(t0 - 999_999_999L)
        assertEquals(0, addedSkew)
        assertEquals(300, p.offlineElapsedMinutes)

        // 4. Extreme 100-year RTC forward jump -> safely clamped to storage cap, ZERO Long->Int overflow!
        p.lastActiveEpochMs = t0
        val addedHuge = p.accrueOfflineEarnings(t0 + 100L * 365L * 24L * 60L * 60_000L)
        assertTrue(addedHuge > 0)
        assertEquals(p.storageCapHours() * 60, p.offlineElapsedMinutes)
        assertEquals(p.hopperCapParts(), p.offlinePendingParts)

        // 5. Ambient Desk surplus: hopperParts > offlinePendingParts -> claimAllPatrolParts NEVER loses difference!
        p.offlinePendingParts = 40
        p.hopperParts = 75
        val partsBefore = p.parts
        val claimed = p.claimAllPatrolParts(t0 + 1000L)
        assertEquals(75, claimed)
        assertEquals(partsBefore + 75, p.parts)
        assertEquals(0, p.offlinePendingParts)
        assertEquals(0, p.hopperParts)
        assertEquals(0, p.offlineElapsedMinutes)
    }

    @Test
    fun bossCopperSpawningMitesInsideStepDoesNotThrowCmeAndEmits3dVfx() {
        val profile = MetaProfile.fromDevPreset(DevPreset.DAY4_RELICS)
        val battle = Battle(Atlas(), profile)
        battle.reset()
        battle.enemies.clear()
        battle.pendingVfx.clear()
        // Boss Copper about to trigger its mite-spawn ability inside step() iterator!
        val copperBoss = Enemy(888, "boss_copper", true, 24f, 0f, hp = 800f, maxHp = 800f, phase = 0f, abilityTimer = 0.01f)
        battle.enemies.add(copperBoss)
        battle.cooldown = 0f
        battle.step(0.05f)
        assertTrue("Boss Copper should safely spawn 2 mites without CME", battle.enemies.count { it.typeId == "mite" } == 2)
        val vfxTypes = battle.pendingVfx.map { it.kind }.toSet()
        assertTrue("Shot must emit MUZZLE_FLASH", VfxKind.MUZZLE_FLASH in vfxTypes)
        assertTrue("Shot must emit BEAM_BOLT", VfxKind.BEAM_BOLT in vfxTypes)

        battle.pulseCharge = 1f
        assertTrue(battle.triggerNovaPulse())
        val novaTypes = battle.pendingVfx.map { it.kind }.toSet()
        assertTrue("Nova Pulse must emit NOVA_WAVE", VfxKind.NOVA_WAVE in novaTypes)
        assertTrue("Nova Pulse must emit TOWER_AURA", VfxKind.TOWER_AURA in novaTypes)
    }
}
