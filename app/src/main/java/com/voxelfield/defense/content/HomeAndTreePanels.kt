package com.voxelfield.defense.content

import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.voxelfield.defense.BuildConfig
import com.voxelfield.defense.game.*
import com.pico.spatial.ui.platform.Material

/**
 * Upright Map-Bounded Root Surface hosting smooth Large-Scope (420ms) transitions
 * between Home and Option 1's Skill Tree Constellation, PLUS ArenaOpening's signature
 * outward wing glide & fade when deploying into 3D battle!
 */
@Composable
fun OpeningRootSurface(
    ui: SpatialUiState,
    introElapsed: State<Float>,
    onAction: (GameAction) -> Unit,
) {
    val activeScreen = when (ui.mode) {
        GameMode.TREE, GameMode.RELICS, GameMode.BESTIARY -> ui.mode
        else -> GameMode.HOME
    }
    // Smooth 320ms cubic fade-in whenever Home remounts (e.g., returning from Battle/Workshop!)
    val enterAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterAlpha.animateTo(1f, tween(320, easing = SpatialCurves.EaseOut))
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = enterAlpha.value }) {
        AnimatedContent(
            targetState = activeScreen,
            transitionSpec = {
                if (targetState != GameMode.HOME) {
                    (fadeIn(tween(MotionCadence.LARGE_MS, easing = SpatialCurves.EaseOut)) +
                        scaleIn(initialScale = 0.95f, animationSpec = tween(MotionCadence.LARGE_MS, easing = SpatialCurves.EaseOut)))
                        .togetherWith(
                            fadeOut(tween(240, easing = SpatialCurves.EaseInOut)) +
                                scaleOut(targetScale = 1.03f, animationSpec = tween(240, easing = SpatialCurves.EaseInOut)),
                        )
                } else {
                    (fadeIn(tween(380, easing = SpatialCurves.EaseOut)) +
                        scaleIn(initialScale = 1.03f, animationSpec = tween(380, easing = SpatialCurves.EaseOut)))
                        .togetherWith(
                            fadeOut(tween(220, easing = SpatialCurves.EaseInOut)) +
                                scaleOut(targetScale = 0.96f, animationSpec = tween(220, easing = SpatialCurves.EaseInOut)),
                        )
                }
            },
            label = "uprightScreenTransition",
        ) { screen ->
            when (screen) {
                GameMode.TREE -> SkillTreeConstellationSurface(ui, onAction)
                GameMode.RELICS -> RelicVaultSurface(ui, onAction)
                GameMode.BESTIARY -> BestiarySurface(ui, onAction)
                else -> MapBoundedHomeSurface(ui, introElapsed, onAction)
            }
        }

        AnimatedVisibility(
            visible = ui.epochModalOpen && activeScreen == GameMode.HOME,
            enter = fadeIn(tween(MotionCadence.MEDIUM_MS, easing = SpatialCurves.EaseOut)) +
                scaleIn(initialScale = 0.93f, animationSpec = tween(MotionCadence.MEDIUM_MS, easing = SpatialCurves.EaseOut)),
            exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.95f, animationSpec = tween(220)),
        ) {
            EpochPrestigeOverlay(ui, onAction)
        }
    }
}

/** ArenaOpening signature wing exit modifier: left/right glide outward while center fades in place. */
private fun Modifier.openingExit(elapsed: State<Float>, direction: Float) = graphicsLayer {
    val sec = elapsed.value
    if (sec >= 0f) {
        val progress = ArenaOpening.uiProgress(sec)
        alpha = (1f - progress).coerceIn(0f, 1f)
        translationX = direction * size.width * 0.38f * progress
    }
}

/**
 * Map-Bounded Spatial Home UI (1120 × 560 mapped 1:1 to the upright 90° game map).
 */
@Composable
fun MapBoundedHomeSurface(
    ui: SpatialUiState,
    introElapsed: State<Float>,
    onAction: (GameAction) -> Unit,
) {
    val arena = GameCatalog.arenas[ui.arenaId.coerceIn(0, GameCatalog.arenas.lastIndex)]
    val stageIdx = GameCatalog.globalStageIndex(ui.worldTier, ui.arenaId)
    val cleared = stageIdx in ui.clearedStages
    val isFirstLaunchFtue = ui.tutorialStep == TutorialStep.INTRO_HOME

    // Tutorial Step 0: Upright diorama + checklist step 1/5 + spotlight CTA + one-click Skip Tutorial!
    if (isFirstLaunchFtue) {
        val pulse = rememberTutorialPulse()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 22.dp),
        ) {
            SpatialGlassSurface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .openingExit(introElapsed, 0f),
                cornerRadius = 22.dp,
                borderColor = Color(0x887FF2E2),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SpatialPalette.BrassGold),
                        contentAlignment = Alignment.Center,
                    ) {
                        SpatialText("❖", 20f, SpatialPalette.InkDark, bold = true)
                    }
                    Column {
                        SpatialText("格点阵地", 24f, SpatialPalette.TextPrimary, bold = true)
                        SpatialText("SPATIAL VOXEL IDLE · 01 苔原前哨", 11f, SpatialPalette.HoloCyan, bold = true)
                    }
                }
            }

            // Top-right Skip Tutorial button (one click permanently disables tutorial!)
            SpatialPillButton(
                text = "跳过教程 ✕",
                onClick = { onAction(GameAction.SkipTutorial) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .openingExit(introElapsed, 1f),
                bgColor = Color(0xCC16242C),
                borderColor = Color(0x66FFFFFF),
                textColor = SpatialPalette.TextSecondary,
                fontSizeSp = 12.5f,
                cornerRadius = 16.dp,
                horizontalPadding = 14.dp,
                verticalPadding = 8.dp,
            )

            SpatialGlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(388.dp)
                    .openingExit(introElapsed, 0f),
                cornerRadius = 26.dp,
                borderColor = SpatialPalette.BrightGold.copy(alpha = 0.65f + 0.35f * pulse),
                borderWidth = (2.0f + 1.2f * pulse).dp,
                dark = true,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SpatialText("✦ 新手指引 1/5", 11.5f, SpatialPalette.BrightGold, bold = true)
                        SpatialText(TutorialStep.INTRO_HOME.title, 11.5f, SpatialPalette.HoloCyan, bold = true)
                    }
                    SpatialPillButton(
                        text = if (!ui.introReady) "沙盘展开准备中…" else "▶  启动防线",
                        onClick = { onAction(GameAction.DeployToBattle(showOffline = false)) },
                        enabled = ui.introReady,
                        modifier = Modifier.fillMaxWidth(),
                        bgColor = SpatialPalette.BrassGold,
                        borderColor = SpatialPalette.BrightGold,
                        textColor = SpatialPalette.InkDark,
                        fontSizeSp = 21f,
                        cornerRadius = 20.dp,
                        verticalPadding = 12.dp,
                    )
                    if (BuildConfig.ENABLE_DEV_PRESETS) {
                        DevPresetStrip(onAction)
                    }
                }
            }
        }
        return
    }

    val litTree = ui.unlockedTree.size
    val totalTree = GameCatalog.skillTreeNodes.size
    val unclaimedBestiary = ui.discoveredEnemies.count { it !in ui.claimedBestiaryBounties }
    val basePatrol = GameCatalog.stageBasePatrolRate(ui.worldTier, ui.arenaId).toInt()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        // LEFT COLUMN: Title + World Tier + In-Place Stage Switcher + Daily Endless Trial + Ambient
        SpatialGlassSurface(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(322.dp)
                .openingExit(introElapsed, -1f),
            cornerRadius = 22.dp,
            borderColor = Color(0x667FF2E2),
            contentPadding = PaddingValues(14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(SpatialPalette.BrassGold),
                                contentAlignment = Alignment.Center,
                            ) {
                                SpatialText("❖", 18f, SpatialPalette.InkDark, bold = true)
                            }
                            Column {
                                SpatialText("格点阵地", 20f, SpatialPalette.TextPrimary, bold = true)
                                SpatialText(GameCatalog.worldTierName(ui.worldTier), 10f, SpatialPalette.HoloCyan, bold = true)
                            }
                        }
                        if (ui.highestWorldTier > 1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                SpatialPillButton(
                                    text = "T-",
                                    onClick = { onAction(GameAction.SelectWorldTier(-1)) },
                                    enabled = ui.worldTier > 1,
                                    modifier = Modifier.size(32.dp, 24.dp),
                                    fontSizeSp = 10.5f,
                                    horizontalPadding = 0.dp,
                                    verticalPadding = 0.dp,
                                )
                                SpatialPillButton(
                                    text = "T+",
                                    onClick = { onAction(GameAction.SelectWorldTier(1)) },
                                    enabled = ui.worldTier < ui.highestWorldTier,
                                    modifier = Modifier.size(32.dp, 24.dp),
                                    fontSizeSp = 10.5f,
                                    horizontalPadding = 0.dp,
                                    verticalPadding = 0.dp,
                                )
                            }
                        }
                    }

                    // In-Place Stage Switcher (01..04)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        GameCatalog.arenas.forEach { a ->
                            val selected = a.id == ui.arenaId
                            val gIdx = GameCatalog.globalStageIndex(ui.worldTier, a.id)
                            val isClr = gIdx in ui.clearedStages
                            val prevIdx = GameCatalog.globalStageIndex(ui.worldTier, a.id - 1)
                            val unlocked = a.id == 0 || prevIdx in ui.clearedStages || ui.worldTier > 1 || ui.epochCount >= 1
                            SpatialPillButton(
                                text = when {
                                    !unlocked -> "🔒${a.code}"
                                    isClr -> "${a.code}✓"
                                    else -> a.code
                                },
                                onClick = { onAction(GameAction.SelectHomeStage(a.id)) },
                                modifier = Modifier.weight(1f),
                                bgColor = if (selected) SpatialPalette.HoloCyan else SpatialPalette.GlassChip,
                                borderColor = if (selected) SpatialPalette.HoloCyan else Color(0x2EFFFFFF),
                                textColor = if (selected) SpatialPalette.InkDark else if (unlocked) SpatialPalette.TextPrimary else SpatialPalette.TextMuted,
                                selected = selected,
                                fontSizeSp = 12f,
                                cornerRadius = 10.dp,
                                horizontalPadding = 3.dp,
                                verticalPadding = 6.dp,
                            )
                        }
                    }

                    // Active Stage Stepper Card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x225AE3DB))
                            .border(1.dp, Color(0x667FF2E2), RoundedCornerShape(14.dp))
                            .padding(horizontal = 7.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SpatialPillButton(
                            text = "‹",
                            onClick = { onAction(GameAction.SelectHomeStage(ui.arenaId - 1)) },
                            modifier = Modifier.size(30.dp),
                            cornerRadius = 15.dp,
                            fontSizeSp = 16f,
                            horizontalPadding = 0.dp,
                            verticalPadding = 0.dp,
                        )
                        AnimatedContent(
                            targetState = arena,
                            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                            transitionSpec = {
                                val dir = if (targetState.id >= initialState.id) 1 else -1
                                (fadeIn(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) +
                                    slideInHorizontally(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) { it / 4 * dir })
                                    .togetherWith(
                                        fadeOut(tween(150, easing = SpatialCurves.EaseInOut)) +
                                            slideOutHorizontally(tween(150, easing = SpatialCurves.EaseInOut)) { -it / 4 * dir },
                                    )
                            },
                            label = "stageTitleAnim",
                        ) { targetArena ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                SpatialText("T${ui.worldTier}-${targetArena.code} ${targetArena.name}", 17.5f, SpatialPalette.TextPrimary, bold = true)
                                SpatialText(targetArena.subtitle, 10.5f, SpatialPalette.TextSecondary, maxLines = 1)
                            }
                        }
                        SpatialPillButton(
                            text = "›",
                            onClick = { onAction(GameAction.SelectHomeStage(ui.arenaId + 1)) },
                            modifier = Modifier.size(30.dp),
                            cornerRadius = 15.dp,
                            fontSizeSp = 16f,
                            horizontalPadding = 0.dp,
                            verticalPadding = 0.dp,
                        )
                    }

                    // Stage Tactical Brief & Patrol Tier
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SpatialPalette.GlassChip)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SpatialText("目标：30 波防线 · 首领【${arena.bossName}】", 11f, SpatialPalette.TextPrimary, bold = true)
                        SpatialText(arena.tacticalHint, 10.5f, SpatialPalette.HoloCyan, maxLines = 2)
                        SpatialText(
                            "基础巡逻：$basePatrol 零件/时${if (cleared) " · 已首通(可无尽)" else " · 首通大幅提产"}",
                            10.5f, SpatialPalette.BrightGold, bold = true,
                        )
                    }

                    // Daily Endless Challenge Card (Pressure 5 unlock: Unlimited attempts + Incremental Shards!)
                    if (ui.isDailyEndlessUnlocked) {
                        val dm = ui.dailyMutator
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .spatialInteractive(shape = RoundedCornerShape(14.dp)) { onAction(GameAction.DeployDailyEndless) }
                                .background(Color(0x28FF7A3D))
                                .border(1.2.dp, Color(0xAAFF7A3D), RoundedCornerShape(14.dp))
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SpatialText("⚔ 每日无尽试炼 · ${dm.name}", 12.5f, Color(0xFFFFB07C), bold = true)
                                SpatialText("无限次 ▸", 11f, SpatialPalette.BrightGold, bold = true)
                            }
                            SpatialText(dm.desc, 10f, SpatialPalette.TextSecondary, maxLines = 1)
                            SpatialText(
                                "今日最高 W${ui.dailyBestWaveToday} / ${ui.dailyBestKillsToday}杀 · 增量补发 ✦ 秘境晶屑",
                                10f, SpatialPalette.HoloCyan, bold = true,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (ui.isHopperUnlocked) {
                        SpatialPillButton(
                            text = if (ui.ambientAutoDraft) "◧ 桌角伴随挂机（AI自动选牌中）" else "◧ 直接桌角伴随挂机",
                            onClick = { onAction(GameAction.DeployToAmbient) },
                            modifier = Modifier.fillMaxWidth(),
                            bgColor = Color(0x22FFFFFF),
                            borderColor = Color(0x4DFFFFFF),
                            textColor = SpatialPalette.TextPrimary,
                            fontSizeSp = 12.5f,
                            cornerRadius = 14.dp,
                            verticalPadding = 8.dp,
                        )
                    }
                    if (BuildConfig.ENABLE_DEV_PRESETS) {
                        DevPresetStrip(onAction)
                    }
                }
            }
        }

        // CENTER CORRIDOR: Strictly open for the central voxel tower + Bottom-Center CTA + Single Horizon Goal!
        SpatialGlassSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(356.dp)
                .openingExit(introElapsed, 0f),
            cornerRadius = 24.dp,
            borderColor = SpatialPalette.BrightGold,
            borderWidth = 1.8.dp,
            dark = true,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val pendingPatrol = maxOf(ui.offlinePendingParts, ui.hopperParts)
                val showOffline = ui.isHopperUnlocked && pendingPatrol > 0
                SpatialPillButton(
                    text = if (!ui.introReady) "沙盘展开准备中…" else if (ui.hasSavedRun) "▶  继续战斗" else "▶  开始防线",
                    onClick = { onAction(GameAction.DeployToBattle(showOffline)) },
                    enabled = ui.introReady,
                    modifier = Modifier.fillMaxWidth(),
                    bgColor = SpatialPalette.BrassGold,
                    borderColor = SpatialPalette.BrightGold,
                    textColor = SpatialPalette.InkDark,
                    fontSizeSp = 19.5f,
                    cornerRadius = 18.dp,
                    verticalPadding = 10.dp,
                )
                SpatialText(
                    if (showOffline) "展开沙盘并结算 +$pendingPatrol 离线巡逻零件"
                    else "下一目标：${ui.nextHorizonHint}",
                    10.5f,
                    if (showOffline) SpatialPalette.BrightGold else SpatialPalette.TextSecondary,
                    bold = showOffline,
                )
            }
        }

        // RIGHT COLUMN: Currencies + Progressively Disclosed Modules (Workshop / Tree / Relics / Bestiary / Prestige)
        SpatialGlassSurface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(322.dp)
                .openingExit(introElapsed, 1f),
            cornerRadius = 22.dp,
            borderColor = Color(0x66E8A555),
            contentPadding = PaddingValues(14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    // Multi-Currency Header Strip (progressive: only displays unlocked currencies!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color(0x28FFD059))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SpatialText("❖ ${ui.parts}", 18f, SpatialPalette.BrightGold, bold = true)
                        if (ui.isRelicVaultUnlocked || ui.relicShards > 0) {
                            SpatialText("✦ ${ui.relicShards}", 14f, SpatialPalette.HoloCyan, bold = true)
                        }
                        if (ui.isEpochUnlocked || ui.aetherCores > 0) {
                            SpatialText("★ ${ui.aetherCores}", 14f, SpatialPalette.ArcViolet, bold = true)
                        }
                    }

                    // Compact Tower Loadout Ribbon
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SpatialPalette.GlassChip)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SpatialText(
                            if (ui.isTopCoreUnlocked) "${ui.coreType.label}·${ui.coreType.shortTag}" else "基础火炮塔",
                            11f, SpatialPalette.ArcViolet, bold = true,
                        )
                        SpatialText(
                            SegmentId.MID.specs[ui.selectedSpecs[SegmentId.MID] ?: 0].take(2) + "/" +
                                SegmentId.BASE.specs[ui.selectedSpecs[SegmentId.BASE] ?: 0].take(2),
                            11f, SpatialPalette.HoloCyan, bold = true,
                        )
                    }

                    // 1. Workshop (unlocked after FTUE Step 3!)
                    if (ui.isWorkshopUnlocked) {
                        HomePortalCard(
                            title = "⚙ 塔体工坊 · 硬件装配",
                            subtitle = if (ui.isTopCoreUnlocked) "3D 拆塔换核 / 24 项阶跃数值 ▸" else "中段火力 & 下段护盾强化 ▸",
                            accent = SpatialPalette.ArcViolet,
                            badgeDot = ui.parts >= 25,
                            onClick = { onAction(GameAction.DeployToWorkshop) },
                        )
                    }

                    // 2. Skill Tree (Pressure 4 unlock!)
                    if (ui.isSkillTreeUnlocked) {
                        HomePortalCard(
                            title = "✦ 构筑图谱 · 牌池与超频 ($litTree/$totalTree)",
                            subtitle = "渐进生长星图 · 金色跨段超频 ▸",
                            accent = SpatialPalette.HoloCyan,
                            badgeDot = false,
                            onClick = { onAction(GameAction.OpenMode(GameMode.TREE)) },
                        )
                    }

                    // 3. Relic Vault + Bestiary Compact 2-Column Row (Pressure 5 & Discovery!)
                    if (ui.isRelicVaultUnlocked || ui.isBestiaryUnlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            if (ui.isRelicVaultUnlocked) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .spatialInteractive(shape = RoundedCornerShape(13.dp)) { onAction(GameAction.OpenMode(GameMode.RELICS)) }
                                        .background(Color(0x28FFD059))
                                        .border(1.2.dp, Color(0x99FFD059), RoundedCornerShape(13.dp))
                                        .padding(horizontal = 9.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    SpatialText("❖ 遗物展台", 11.5f, SpatialPalette.BrightGold, bold = true)
                                    SpatialText("${ui.ownedRelicCount}/12 · ×${String.format("%.1f", ui.relicSetMult)}", 12.5f, Color.White, bold = true)
                                }
                            }
                            if (ui.isBestiaryUnlocked) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .spatialInteractive(shape = RoundedCornerShape(13.dp)) { onAction(GameAction.OpenMode(GameMode.BESTIARY)) }
                                        .background(Color(0x245AE3DB))
                                        .border(1.2.dp, if (unclaimedBestiary > 0) SpatialPalette.BrightGold else Color(0x777FF2E2), RoundedCornerShape(13.dp))
                                        .padding(horizontal = 9.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    SpatialText(
                                        if (unclaimedBestiary > 0) "📖 图鉴 (+$unclaimedBestiary)" else "📖 敌怪图鉴",
                                        11.5f,
                                        if (unclaimedBestiary > 0) SpatialPalette.BrightGold else SpatialPalette.HoloCyan,
                                        bold = true,
                                    )
                                    SpatialText("${ui.discoveredEnemies.size}/${GameCatalog.bestiary.size} 弱点", 12.5f, Color.White, bold = true)
                                }
                            }
                        }
                    }

                    // 4. Epoch Ascend / Singularity Prestige Gate (Pressure 6: Day 4-6!)
                    if (ui.isEpochUnlocked) {
                        HomePortalCard(
                            title = if (ui.isSingularityUnlocked) "★ 纪元跃迁 & 奇点重构" else "★ 纪元跃迁 · 第 ${ui.epochCount + 1} 纪元",
                            subtitle = if (ui.pendingEpochCores > 0) "可跃迁获 ★ +${ui.pendingEpochCores} 星核 · 解锁倍速跳波 ▸" else "推进高阶累积星核收益 ▸",
                            accent = SpatialPalette.BrightGold,
                            badgeDot = ui.pendingEpochCores > 0 || ui.pendingSingularityPrisms > 0,
                            onClick = { onAction(GameAction.ToggleEpochModal(true)) },
                        )
                    }

                    // Single Gray-Locked Horizon Preview (if not all unlocked yet -> Curiosity drive!)
                    if (!ui.isEpochUnlocked) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(Color(0x16FFFFFF))
                                .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(11.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SpatialText("🔒", 12f, SpatialPalette.TextMuted)
                            SpatialText(ui.nextHorizonHint, 10.5f, SpatialPalette.TextSecondary, maxLines = 2)
                        }
                    }
                }

                // Bottom Offline Patrol Bar (only once Hopper unlocked!)
                if (ui.isHopperUnlocked) {
                    val pendingPatrol = maxOf(ui.offlinePendingParts, ui.hopperParts)
                    val hasOff = pendingPatrol > 0
                    val hours = ui.offlineElapsedMinutes / 60
                    val mins = ui.offlineElapsedMinutes % 60
                    val capMin = ui.storageCapHours * 60
                    val prog = if (capMin > 0) (ui.offlineElapsedMinutes.toFloat() / capMin).coerceIn(0f, 1f) else 0f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .spatialInteractive(shape = RoundedCornerShape(13.dp)) { onAction(GameAction.DeployToBattle(showOffline = true)) }
                            .background(if (hasOff) Color(0x2CFFD059) else SpatialPalette.GlassChip)
                            .border(1.dp, if (hasOff) Color(0xAAFFD059) else Color(0x28FFFFFF), RoundedCornerShape(13.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        SpatialText(
                            if (hasOff) "⏳ 离线巡逻待领 · +$pendingPatrol 零件" else "⏳ 巡逻记录中 · ${ui.patrolRatePerHour}/时",
                            11.5f, SpatialPalette.BrightGold, bold = true,
                        )
                        SpatialText(
                            String.format("累计 %02d:%02d / %02d:00", hours, mins, ui.storageCapHours),
                            10f, Color(0xDDEBD9B0),
                        )
                        SpatialProgressBar(progress = if (hasOff) prog.coerceAtLeast(0.08f) else 0.04f, fillColor = SpatialPalette.BrightGold, modifier = Modifier.fillMaxWidth(), height = 5.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomePortalCard(
    title: String,
    subtitle: String,
    accent: Color,
    badgeDot: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .spatialInteractive(shape = RoundedCornerShape(13.dp), onClick = onClick)
            .background(accent.copy(alpha = 0.18f))
            .border(1.2.dp, accent.copy(alpha = 0.68f), RoundedCornerShape(13.dp))
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpatialText(title, 11.5f, accent, bold = true)
            if (badgeDot) Box(Modifier.size(8.dp).clip(CircleShape).background(SpatialPalette.BrightGold))
        }
        SpatialText(subtitle, 12.5f, SpatialPalette.TextPrimary, bold = true)
    }
}

/** Debug-Only Stage Preset Strip (strictly stripped in Release APK via BuildConfig.ENABLE_DEV_PRESETS!). */
@Composable
private fun DevPresetStrip(onAction: (GameAction) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x28FF5C4D))
            .border(1.dp, Color(0x66FF5C4D), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpatialText("DEV", 9f, Color(0xFFFFA8A0), bold = true)
        DevPreset.entries.forEach { preset ->
            val shortTag = if (preset == DevPreset.NEW_PLAYER) "新人" else preset.label.substringBefore("·")
            SpatialPillButton(
                text = shortTag,
                onClick = { onAction(GameAction.ApplyDevPreset(preset)) },
                modifier = Modifier.weight(1f),
                bgColor = Color(0x26FFFFFF),
                borderColor = Color(0x44FFFFFF),
                fontSizeSp = 9.5f,
                cornerRadius = 7.dp,
                horizontalPadding = 2.dp,
                verticalPadding = 3.dp,
            )
        }
    }
}

/**
 * Option 1: Progressive-Growth Build Skill Tree Constellation strictly inside upright map bounds (1120 × 560).
 * - Newly revealed child nodes smoothly sprout outward from their parent along the extending glowing conduit (360ms)!
 * - Node selection smoothly scales the crystal (160ms) & cross-fades the Right Inspector Card (220ms)!
 */
@Composable
fun SkillTreeConstellationSurface(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val selectedNode = GameCatalog.skillTreeNodes.firstOrNull { it.id == ui.selectedTreeNodeId }
        ?: GameCatalog.skillTreeNodes[2]
    val selBranchColor = Color(selectedNode.branch.colorHex)
    val selUnlocked = selectedNode.id in ui.unlockedTree
    val selVisible = GameCatalog.isTreeNodeVisible(selectedNode, ui.unlockedTree)
    val canUnlock = !selUnlocked && selVisible && ui.parts >= selectedNode.cost
    val childCount = GameCatalog.skillTreeNodes.count { it.parentId == selectedNode.id }

    // Track per-node sprout animation progress so newly unlocked children visibly grow from parent!
    val sproutProgress = remember {
        mutableStateMapOf<String, Animatable<Float, *>>().apply {
            GameCatalog.skillTreeNodes.forEach { n ->
                val visNow = GameCatalog.isTreeNodeVisible(n, ui.unlockedTree)
                put(n.id, Animatable(if (visNow) 1f else 0f))
            }
        }
    }
    LaunchedEffect(ui.unlockedTree) {
        GameCatalog.skillTreeNodes.forEach { n ->
            val visNow = GameCatalog.isTreeNodeVisible(n, ui.unlockedTree)
            val anim = sproutProgress[n.id] ?: return@forEach
            if (visNow && anim.value < 0.99f) {
                anim.animateTo(1f, tween(MotionCadence.MEDIUM_MS, easing = SpatialCurves.EaseOut))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x9E0A151B))
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // LEFT + CENTER: Header + Progressive Constellation Graph
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SpatialGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = Color(0x887FF2E2),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpatialPillButton(
                                text = "← 返回首页",
                                onClick = { onAction(GameAction.OpenMode(GameMode.HOME)) },
                                bgColor = Color(0x28FFFFFF),
                                fontSizeSp = 13f,
                                horizontalPadding = 12.dp,
                                verticalPadding = 6.dp,
                            )
                            Column {
                                SpatialText("✦ 构筑技能树图谱（牌池 · 超频 · 规则）", 15f, SpatialPalette.HoloCyan, bold = true)
                                SpatialText(
                                    "点亮父节点生长后继枝桠 · 已点亮 ${ui.unlockedTree.size}/${GameCatalog.skillTreeNodes.size}",
                                    10.5f, SpatialPalette.TextSecondary,
                                )
                            }
                        }
                        SpatialText("❖ ${ui.parts}", 18f, SpatialPalette.BrightGold, bold = true)
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    val canvasW = maxWidth
                    val canvasH = maxHeight
                    val visibleNodes = GameCatalog.skillTreeNodes.filter { GameCatalog.isTreeNodeVisible(it, ui.unlockedTree) }

                    // Glowing branch conduits grow smoothly outward from parent to newly sprouted child!
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (node in visibleNodes) {
                            val parentId = node.parentId ?: continue
                            val parent = GameCatalog.skillTreeNodes.firstOrNull { it.id == parentId } ?: continue
                            val p = (sproutProgress[node.id]?.value ?: 1f).coerceIn(0f, 1f)
                            if (p <= 0.01f) continue
                            val pOff = Offset(parent.normX * size.width, parent.normY * size.height)
                            val cOff = Offset(
                                MotionCadence.lerp(parent.normX, node.normX, p) * size.width,
                                MotionCadence.lerp(parent.normY, node.normY, p) * size.height,
                            )
                            val lit = node.id in ui.unlockedTree
                            val col = Color(node.branch.colorHex).copy(alpha = (if (lit) 0.90f else 0.38f) * p)
                            drawLine(
                                color = col,
                                start = pOff,
                                end = cOff,
                                strokeWidth = if (lit) 4.6f else 2.6f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Interactive Node Crystals + Micro-Selection Easing (160ms!)
                    visibleNodes.forEach { node ->
                        val unlocked = node.id in ui.unlockedTree
                        val selected = node.id == ui.selectedTreeNodeId
                        val bColor = Color(node.branch.colorHex)
                        val p = (sproutProgress[node.id]?.value ?: 1f).coerceIn(0f, 1f)
                        val parent = node.parentId?.let { pid -> GameCatalog.skillTreeNodes.firstOrNull { it.id == pid } }
                        val curNormX = if (parent != null) MotionCadence.lerp(parent.normX, node.normX, p) else node.normX
                        val curNormY = if (parent != null) MotionCadence.lerp(parent.normY, node.normY, p) else node.normY

                        val selScale by animateFloatAsState(
                            targetValue = if (selected) 1.13f else 1.0f,
                            animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                            label = "nodeSelScale_${node.id}",
                        )
                        val crystalBg by animateColorAsState(
                            targetValue = if (unlocked) bColor else bColor.copy(alpha = 0.28f),
                            animationSpec = tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut),
                            label = "nodeBg_${node.id}",
                        )
                        val borderCol by animateColorAsState(
                            targetValue = if (selected) Color.White else bColor,
                            animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                            label = "nodeBorder_${node.id}",
                        )
                        val borderW by animateDpAsState(
                            targetValue = if (selected) 2.8.dp else 1.4.dp,
                            animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                            label = "nodeBorderW_${node.id}",
                        )

                        val nodeW = 92.dp
                        val nodeH = 56.dp
                        val xOff = (canvasW * curNormX) - nodeW / 2
                        val yOff = (canvasH * curNormY) - nodeH / 2
                        val totalScale = MotionCadence.lerp(0.35f, 1.0f, p) * selScale

                        Column(
                            modifier = Modifier
                                .offset(x = xOff, y = yOff)
                                .width(nodeW)
                                .graphicsLayer {
                                    alpha = p
                                    scaleX = totalScale
                                    scaleY = totalScale
                                }
                                .spatialInteractive(shape = RoundedCornerShape(12.dp)) { onAction(GameAction.SelectTreeNode(node.id)) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (node.parentId == null) 32.dp else 28.dp)
                                    .clip(RoundedCornerShape(if (node.parentId == null) 8.dp else 14.dp))
                                    .background(crystalBg)
                                    .border(borderW, borderCol, RoundedCornerShape(if (node.parentId == null) 8.dp else 14.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                SpatialText(
                                    if (unlocked) "✓" else "◆",
                                    13f,
                                    if (unlocked) SpatialPalette.InkDark else Color.White,
                                    bold = true,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) Color(0xEE18323B) else Color(0xCC0E1A20))
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) Color.White else if (unlocked) bColor else Color(0x44FFFFFF),
                                        shape = RoundedCornerShape(10.dp),
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                SpatialText(
                                    if (unlocked) node.shortName else "${node.shortName}·${node.cost}",
                                    10.5f,
                                    if (unlocked || selected) Color.White else SpatialPalette.TextSecondary,
                                    bold = true,
                                )
                            }
                        }
                    }
                }
            }

            // RIGHT: Single-Node Spatial Inspector Card (Smooth cross-fade on node select!)
            SpatialGlassSurface(
                modifier = Modifier
                    .width(322.dp)
                    .fillMaxHeight(),
                cornerRadius = 22.dp,
                borderColor = selBranchColor,
                borderWidth = 1.6.dp,
                dark = true,
                material = Material.Thick,
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    AnimatedContent(
                        targetState = selectedNode,
                        transitionSpec = {
                            (fadeIn(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) +
                                slideInVertically(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) { it / 10 })
                                .togetherWith(fadeOut(tween(140)))
                        },
                        label = "treeInspectorBody",
                    ) { node ->
                        val bCol = Color(node.branch.colorHex)
                        val isLit = node.id in ui.unlockedTree
                        val kids = GameCatalog.skillTreeNodes.count { it.parentId == node.id }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bCol.copy(alpha = 0.22f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    SpatialText(node.branch.label, 11.5f, bCol, bold = true)
                                }
                                SpatialText(
                                    if (isLit) "✓ 已点亮" else "待解锁",
                                    12f,
                                    if (isLit) SpatialPalette.MintPositive else SpatialPalette.BrightGold,
                                    bold = true,
                                )
                            }

                            SpatialText(node.name, 22f, SpatialPalette.TextPrimary, bold = true)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SpatialPalette.GlassChip)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                SpatialText("构筑规则变化", 11f, SpatialPalette.TextMuted, bold = true)
                                SpatialText(node.ruleSummary, 13.5f, SpatialPalette.TextPrimary, bold = true, maxLines = 3)
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x1E5AE3DB))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                SpatialText("局内 / 放置生效说明", 11f, SpatialPalette.HoloCyan, bold = true)
                                SpatialText(node.effectSummary, 13f, SpatialPalette.TextSecondary, maxLines = 3)
                            }

                            SpatialText(
                                when {
                                    kids == 0 -> "本星枝终极里程碑节点"
                                    isLit -> "已向星图生长出 $kids 枚后继枝桠"
                                    else -> "点亮后将在星图长出 $kids 枚后继节点"
                                },
                                11.5f, SpatialPalette.TextMuted,
                            )
                        }
                    }

                    SpatialPillButton(
                        text = if (selUnlocked) "✓ 已融入当前构筑池" else "点亮并生长 · ❖ ${selectedNode.cost}",
                        onClick = { onAction(GameAction.UnlockTreeNode(selectedNode.id)) },
                        enabled = !selUnlocked && canUnlock,
                        modifier = Modifier.fillMaxWidth(),
                        bgColor = if (selUnlocked) Color(0x2E5CE8A7) else SpatialPalette.BrassGold,
                        borderColor = if (selUnlocked) SpatialPalette.MintPositive else SpatialPalette.BrightGold,
                        textColor = if (selUnlocked) SpatialPalette.MintPositive else SpatialPalette.InkDark,
                        fontSizeSp = 15.5f,
                        cornerRadius = 18.dp,
                        verticalPadding = 12.dp,
                    )
                }
            }
        }
    }
}
