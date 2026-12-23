package com.voxelfield.defense.content

import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.voxelfield.defense.game.*
import com.pico.spatial.ui.platform.Material

/**
 * Layer 0: Compact -22° Front-Rim Command Rail (1080 × 148).
 */
@Composable
fun BattleFrontRailPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val hpRatio = if (ui.maxHealth > 0) (ui.health.toFloat() / ui.maxHealth).coerceIn(0f, 1f) else 0f
    val urgent = ui.waveRemainingSec <= 3.2f
    val pulseReady = ui.pulseCharge >= 0.99f
    val disc = (ui.permLevels["p_disc"] ?: 0) * 0.02f
    val tuningLv = ui.relicLevels["rel_tuning"] ?: 0
    val inTutorial = ui.tutorialStep != TutorialStep.COMPLETE
    val tutPulse = if (inTutorial) rememberTutorialPulse() else 0f
    val dimAlpha by animateFloatAsState(
        targetValue = if (inTutorial) 0.34f else 1f,
        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
        label = "railTutDim",
    )
    val speedLabel = if (ui.battleSpeed % 1f == 0f) "${ui.battleSpeed.toInt()}×" else "${ui.battleSpeed}×"

    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left Capsule: Core HP + Shield + Gold + Parts (compact 116dp profile!)
        SpatialGlassSurface(
            modifier = Modifier.width(248.dp).fillMaxHeight(),
            cornerRadius = 18.dp,
            borderColor = if (hpRatio < 0.35f) SpatialPalette.AlertRed else SpatialPalette.BorderSoft,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpatialText("♥ ${ui.health}/${ui.maxHealth}", 14.5f, SpatialPalette.TextPrimary, bold = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0x287FF2E2))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        SpatialText("◈ 盾 ${ui.shield}", 11f, SpatialPalette.HoloCyan, bold = true)
                    }
                }
                SpatialProgressBar(
                    progress = hpRatio,
                    fillColor = if (hpRatio > 0.35f) SpatialPalette.BrassGold else SpatialPalette.AlertRed,
                    modifier = Modifier.fillMaxWidth(),
                    height = 6.dp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SpatialText("◈ ${ui.gold} 金晶", 13.5f, SpatialPalette.BrightGold, bold = true)
                    SpatialText("❖ ${ui.parts} 零件", 12.5f, SpatialPalette.TextSecondary, bold = true)
                }
            }
        }

        // Center Capsule: Wave Timer + Speed + Pause + Workshop + Ambient + Home + Nova Pulse
        SpatialGlassSurface(
            modifier = Modifier.width(326.dp).fillMaxHeight(),
            cornerRadius = 18.dp,
            borderColor = if (urgent) SpatialPalette.AlertRed else Color(0x667FF2E2),
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val waveTitle = when {
                        ui.runMode == RunMode.DAILY_ENDLESS -> "日挑 W${ui.wave} · 杀${ui.kills}"
                        ui.endlessMode -> "无尽 W${ui.wave} · 敌${ui.enemies}"
                        else -> "W${ui.wave}/${ui.maxWaves} · 敌${ui.enemies}"
                    }
                    SpatialText(waveTitle, 14f, SpatialPalette.TextPrimary, bold = true)
                    SpatialText(
                        String.format("%.1fs", ui.waveRemainingSec),
                        13f,
                        if (urgent) SpatialPalette.AlertRed else SpatialPalette.HoloCyan,
                        bold = true,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!inTutorial) {
                        SpatialPillButton(
                            text = speedLabel,
                            onClick = { onAction(GameAction.ToggleSpeed) },
                            modifier = Modifier.size(46.dp, 26.dp),
                            bgColor = if (ui.battleSpeed > 1.01f) Color(0x447FF2E2) else SpatialPalette.GlassChip,
                            textColor = if (ui.battleSpeed > 1.01f) SpatialPalette.HoloCyan else SpatialPalette.TextPrimary,
                            selected = ui.battleSpeed > 1.01f,
                            fontSizeSp = 11.5f,
                            cornerRadius = 13.dp,
                            horizontalPadding = 0.dp,
                            verticalPadding = 0.dp,
                        )
                    }
                    SpatialPillButton(
                        text = if (ui.paused) "▶" else "❚❚",
                        onClick = { onAction(GameAction.TogglePause) },
                        enabled = !inTutorial,
                        modifier = Modifier
                            .size(34.dp, 26.dp)
                            .graphicsLayer { alpha = dimAlpha },
                        selected = ui.paused,
                        fontSizeSp = 11.5f,
                        cornerRadius = 13.dp,
                        horizontalPadding = 0.dp,
                        verticalPadding = 0.dp,
                    )
                    if (ui.isWorkshopUnlocked) {
                        val spotWs = ui.tutorialStep == TutorialStep.OPEN_WORKSHOP
                        val allowWs = !inTutorial || spotWs
                        SpatialPillButton(
                            text = if (spotWs) "✦ 工坊" else "⚙ 工坊",
                            onClick = { onAction(GameAction.OpenMode(GameMode.WORKSHOP)) },
                            enabled = allowWs,
                            modifier = Modifier
                                .size(70.dp, 26.dp)
                                .graphicsLayer {
                                    alpha = if (allowWs) 1f else dimAlpha
                                    if (spotWs) {
                                        val sc = 1f + 0.05f * tutPulse
                                        scaleX = sc; scaleY = sc
                                    }
                                },
                            bgColor = if (spotWs) SpatialPalette.BrassGold else Color(0x34B589FF),
                            borderColor = if (spotWs) SpatialPalette.BrightGold else SpatialPalette.ArcViolet,
                            textColor = if (spotWs) SpatialPalette.InkDark else Color.White,
                            selected = spotWs,
                            fontSizeSp = 11.5f,
                            cornerRadius = 13.dp,
                            horizontalPadding = 0.dp,
                            verticalPadding = 0.dp,
                        )
                    }
                    if (ui.isHopperUnlocked && ui.runMode == RunMode.CAMPAIGN) {
                        SpatialPillButton(
                            text = "◧ 伴随",
                            onClick = { onAction(GameAction.OpenMode(GameMode.AMBIENT)) },
                            enabled = !inTutorial,
                            modifier = Modifier
                                .size(62.dp, 26.dp)
                                .graphicsLayer { alpha = dimAlpha },
                            fontSizeSp = 11.5f,
                            cornerRadius = 13.dp,
                            horizontalPadding = 0.dp,
                            verticalPadding = 0.dp,
                        )
                    }
                    SpatialPillButton(
                        text = "⌂",
                        onClick = { onAction(GameAction.ReturnToHome) },
                        enabled = !inTutorial,
                        modifier = Modifier
                            .size(34.dp, 26.dp)
                            .graphicsLayer { alpha = dimAlpha },
                        fontSizeSp = 12.5f,
                        cornerRadius = 13.dp,
                        horizontalPadding = 0.dp,
                        verticalPadding = 0.dp,
                    )
                }
                // Dedicated Nova Pulse Row (100% independent of alerts!) + Auto-Cast toggle
                Row(
                    modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = dimAlpha },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(22.dp)
                            .spatialInteractive(enabled = !inTutorial, shape = RoundedCornerShape(9.dp)) {
                                onAction(GameAction.TriggerNovaPulse)
                            }
                            .background(if (pulseReady) Color(0x3EFFD059) else Color(0x1AFFFFFF))
                            .border(
                                1.dp,
                                if (pulseReady) SpatialPalette.BrightGold else Color(0x2AFFFFFF),
                                RoundedCornerShape(9.dp),
                            )
                            .padding(horizontal = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SpatialText(
                            if (pulseReady) "⚡ 释放脉冲" else "⚡ 脉冲 ${(ui.pulseCharge * 100).toInt()}%",
                            10f,
                            if (pulseReady) SpatialPalette.BrightGold else SpatialPalette.TextSecondary,
                            bold = true,
                        )
                        SpatialProgressBar(
                            progress = ui.pulseCharge,
                            fillColor = if (pulseReady) SpatialPalette.BrightGold else SpatialPalette.MidCyan,
                            modifier = Modifier.weight(1f),
                            height = 4.dp,
                        )
                    }
                    SpatialPillButton(
                        text = if (ui.autoCastPulse) "自动:开" else "自动:关",
                        onClick = { onAction(GameAction.ToggleAutoCastPulse) },
                        enabled = !inTutorial,
                        modifier = Modifier.size(54.dp, 22.dp),
                        bgColor = if (ui.autoCastPulse) Color(0x3A5CE8A7) else SpatialPalette.GlassChip,
                        borderColor = if (ui.autoCastPulse) SpatialPalette.MintPositive else Color(0x30FFFFFF),
                        textColor = if (ui.autoCastPulse) SpatialPalette.MintPositive else SpatialPalette.TextSecondary,
                        selected = ui.autoCastPulse,
                        fontSizeSp = 9.5f,
                        cornerRadius = 9.dp,
                        horizontalPadding = 0.dp,
                        verticalPadding = 0.dp,
                    )
                }
            }
        }

        // Right Wing: Clear 4-field cards (Name + Lv | Current -> Next(+N) Value | Cost) — ZERO cryptic bars!
        Row(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val slots = if (inTutorial) listOf("dmg", "rate", "range") else ui.pinnedIds.take(3)
            if (slots.isEmpty() && !inTutorial) {
                SpatialGlassSurface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .spatialInteractive(enabled = ui.isExpandedDeckUnlocked, shape = RoundedCornerShape(16.dp)) {
                            onAction(GameAction.ToggleDeckExpanded)
                        },
                    cornerRadius = 16.dp,
                    borderColor = Color(0x34FFFFFF),
                    borderWidth = 1.dp,
                    contentPadding = PaddingValues(10.dp),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        SpatialText(
                            "前排快捷槽为空 (0/3) · 点右侧「18项 战术盘」勾选 ★",
                            12f,
                            SpatialPalette.TextSecondary,
                            bold = true,
                        )
                    }
                }
            } else {
                slots.forEach { id ->
                    val def = GameCatalog.inRunUpgrades.firstOrNull { it.id == id } ?: return@forEach
                    val lvl = ui.inRunLevels[id] ?: 0
                    val effMult = if (inTutorial) BatchMult.X1 else ui.deckMult
                    val quote = GameCatalog.calcBatch(lvl, def.maxLevel, def.baseCost, def.growth, effMult, ui.gold, disc)
                    val canBuy = quote.count > 0 && ui.gold >= quote.cost
                    val nextLv = (lvl + quote.count).coerceAtMost(def.maxLevel)
                    val isJump = def.supportsBreakpoint && GameCatalog.crossesBreakpoint(lvl, nextLv, tuningLv)
                    val isSpotTarget = ui.tutorialStep == TutorialStep.FIRST_UPGRADE && id == "dmg"
                    val cardEnabled = !inTutorial || isSpotTarget

                    SpatialGlassSurface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                alpha = if (cardEnabled) 1f else dimAlpha
                                if (isSpotTarget) {
                                    val sc = 1f + 0.03f * tutPulse
                                    scaleX = sc; scaleY = sc
                                }
                            }
                            .spatialInteractive(enabled = cardEnabled, shape = RoundedCornerShape(16.dp)) {
                                onAction(GameAction.BuyInRun(id))
                            },
                        cornerRadius = 16.dp,
                        borderColor = when {
                            isSpotTarget -> SpatialPalette.BrightGold.copy(alpha = 0.72f + 0.28f * tutPulse)
                            isJump && canBuy -> SpatialPalette.BrightGold
                            canBuy -> SpatialPalette.BrassGold
                            else -> Color(0x34FFFFFF)
                        },
                        borderWidth = when {
                            isSpotTarget -> (2.2f + 1.0f * tutPulse).dp
                            canBuy -> 1.5.dp
                            else -> 1.dp
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // Row 1: Name + Lv
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SpatialText("${def.icon} ${def.name}", 11.5f, SpatialPalette.TextPrimary, bold = true)
                                SpatialText("Lv.$lvl", 10.5f, SpatialPalette.HoloCyan, bold = true)
                            }
                            // Row 2: Explicit Stat Attribute Name + Current -> Next(+N) Value
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                SpatialText(def.statLabel, 9.5f, Color(0xDDA4E4EE), bold = true)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (quote.count == 0) {
                                        SpatialText("${def.formatValue(lvl)} (满级)", 11.5f, SpatialPalette.MintPositive, bold = true)
                                    } else {
                                        SpatialText(def.formatValue(lvl), 11.5f, SpatialPalette.TextSecondary, bold = true)
                                        SpatialText(" → ", 11f, SpatialPalette.TextMuted, bold = true)
                                        SpatialText(
                                            "${if (isJump) "✦" else ""}${def.formatValue(nextLv)}",
                                            12.5f,
                                            if (isJump) SpatialPalette.BrightGold else SpatialPalette.MintPositive,
                                            bold = true,
                                        )
                                    }
                                }
                            }
                            // Row 3: Upgrade Cost (with +N when batch > 1)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (canBuy) SpatialPalette.BrassGold else Color(0x1CFFFFFF))
                                    .padding(vertical = 3.5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val costLabel = when {
                                    isSpotTarget && canBuy -> "✦ ◈ ${quote.cost}"
                                    quote.count == 0 -> "MAX"
                                    quote.count > 1 -> "+${quote.count} · ◈${quote.cost}"
                                    else -> "◈ ${quote.cost}"
                                }
                                SpatialText(
                                    costLabel,
                                    11.5f,
                                    if (canBuy) SpatialPalette.InkDark else SpatialPalette.TextMuted,
                                    bold = true,
                                )
                            }
                        }
                    }
                }
                // Keep uniform slot width when 1 or 2 items are pinned!
                repeat((3 - slots.size).coerceAtLeast(0)) {
                    SpatialGlassSurface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer { alpha = if (inTutorial) dimAlpha else 0.58f }
                            .spatialInteractive(enabled = !inTutorial && ui.isExpandedDeckUnlocked, shape = RoundedCornerShape(16.dp)) {
                                onAction(GameAction.ToggleDeckExpanded)
                            },
                        cornerRadius = 16.dp,
                        borderColor = Color(0x28FFFFFF),
                        borderWidth = 1.dp,
                        contentPadding = PaddingValues(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            SpatialText("☆", 16f, SpatialPalette.TextMuted, bold = true)
                            SpatialText("空快捷槽", 10.5f, SpatialPalette.TextMuted)
                        }
                    }
                }
            }

            SpatialGlassSurface(
                modifier = Modifier
                    .width(68.dp)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = dimAlpha }
                    .spatialInteractive(enabled = !inTutorial, shape = RoundedCornerShape(16.dp)) {
                        onAction(GameAction.ToggleDeckExpanded)
                    },
                cornerRadius = 16.dp,
                borderColor = if (ui.isExpandedDeckUnlocked) SpatialPalette.HoloCyan else Color(0x30FFFFFF),
                contentPadding = PaddingValues(5.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    SpatialText(if (ui.isExpandedDeckUnlocked) "▲" else "🔒", 15f, if (ui.isExpandedDeckUnlocked) SpatialPalette.HoloCyan else SpatialPalette.TextMuted, bold = true)
                    SpatialText(if (ui.isExpandedDeckUnlocked) "18项" else "W10", 12.5f, SpatialPalette.TextPrimary, bold = true)
                    SpatialText(if (ui.isExpandedDeckUnlocked) "战术盘" else "解锁", 9.5f, SpatialPalette.TextSecondary)
                }
            }
        }
    }
}

/**
 * Layer 0 Expanded: Gentle -18° Front-Rim 3-Tab × 6-Slot = 18 In-Run Upgrades Deck (1120 × 316).
 * Smooth AnimatedContent cross-slide between the 3 tabs (Small-Scope 240ms)!
 */
@Composable
fun BattleExpandedDeckPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val disc = (ui.permLevels["p_disc"] ?: 0) * 0.02f
    val tabColor = Color(ui.deckTab.colorHex)

    SpatialGlassSurface(
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 20.dp,
        borderColor = tabColor.copy(alpha = 0.8f),
        dark = true,
        material = Material.Thick,
        contentPadding = PaddingValues(10.dp),
    ) {
        val tuningLv = ui.relicLevels["rel_tuning"] ?: 0
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InRunTab.entries.forEach { tab ->
                        val active = ui.deckTab == tab
                        val c = Color(tab.colorHex)
                        SpatialPillButton(
                            text = tab.label,
                            onClick = { onAction(GameAction.SelectDeckTab(tab)) },
                            bgColor = if (active) c.copy(alpha = 0.28f) else SpatialPalette.GlassChip,
                            borderColor = if (active) c else Color(0x28FFFFFF),
                            textColor = if (active) Color.White else SpatialPalette.TextSecondary,
                            selected = active,
                            fontSizeSp = 13.5f,
                            horizontalPadding = 14.dp,
                            verticalPadding = 6.dp,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (ui.pinWarningText.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x44FF5C4D))
                                .border(1.dp, SpatialPalette.AlertRed, RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            SpatialText(ui.pinWarningText, 10.5f, SpatialPalette.BrightGold, bold = true)
                        }
                    } else {
                        SpatialText("前排 ★ ${ui.pinnedIds.size}/3", 11.5f, SpatialPalette.TextSecondary, bold = true)
                    }
                    SpatialText("◈ ${ui.gold} 金晶", 15f, SpatialPalette.BrightGold, bold = true)
                    listOf(BatchMult.X1, BatchMult.X5, BatchMult.MAX).forEach { m ->
                        val active = ui.deckMult == m
                        SpatialPillButton(
                            text = m.label,
                            onClick = { onAction(GameAction.SelectDeckMult(m)) },
                            modifier = Modifier.size(46.dp, 26.dp),
                            bgColor = if (active) SpatialPalette.BrassGold else SpatialPalette.GlassChip,
                            borderColor = if (active) SpatialPalette.BrightGold else Color(0x28FFFFFF),
                            textColor = if (active) SpatialPalette.InkDark else SpatialPalette.TextPrimary,
                            selected = active,
                            fontSizeSp = 12f,
                            cornerRadius = 13.dp,
                            horizontalPadding = 0.dp,
                            verticalPadding = 0.dp,
                        )
                    }
                    SpatialPillButton(
                        text = "▼ 收起",
                        onClick = { onAction(GameAction.ToggleDeckExpanded) },
                        modifier = Modifier.size(68.dp, 26.dp),
                        bgColor = Color(0x28FFFFFF),
                        fontSizeSp = 12f,
                        cornerRadius = 13.dp,
                        horizontalPadding = 0.dp,
                        verticalPadding = 0.dp,
                    )
                }
            }

            // Smooth Small-Scope (240ms) cross-slide between the 3 upgrade tabs!
            AnimatedContent(
                targetState = ui.deckTab,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    (fadeIn(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) +
                        slideInHorizontally(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) { it / 16 * dir })
                        .togetherWith(
                            fadeOut(tween(150, easing = SpatialCurves.EaseInOut)) +
                                slideOutHorizontally(tween(150, easing = SpatialCurves.EaseInOut)) { -it / 16 * dir },
                        )
                },
                label = "deckTabGrid",
            ) { currentTab ->
                val curColor = Color(currentTab.colorHex)
                val items = GameCatalog.inRunUpgrades.filter { it.tab == currentTab }
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (col in 0..2) {
                                val item = items.getOrNull(row * 3 + col) ?: continue
                                val lvl = ui.inRunLevels[item.id] ?: 0
                                val quote = GameCatalog.calcBatch(lvl, item.maxLevel, item.baseCost, item.growth, ui.deckMult, ui.gold, disc)
                                val canBuy = quote.count > 0 && ui.gold >= quote.cost
                                val nextLv = (lvl + quote.count).coerceAtMost(item.maxLevel)
                                val isJump = item.supportsBreakpoint && GameCatalog.crossesBreakpoint(lvl, nextLv, tuningLv)
                                val pinned = item.id in ui.pinnedIds
                                val cardBorder by animateColorAsState(
                                    targetValue = when {
                                        isJump && canBuy -> SpatialPalette.BrightGold
                                        canBuy -> curColor.copy(alpha = 0.65f)
                                        else -> Color(0x26FFFFFF)
                                    },
                                    animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                                    label = "deckCardBorder_${item.id}",
                                )

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .spatialInteractive(shape = RoundedCornerShape(13.dp)) { onAction(GameAction.BuyInRun(item.id)) }
                                        .background(if (canBuy) Color(0xCC1C2E36) else Color(0x99141E24))
                                        .border(1.2.dp, cardBorder, RoundedCornerShape(13.dp))
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        // Row 1: Name + Lv + Fixed-size circular Pin toggle
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            SpatialText("${item.icon} ${item.name}", 13f, SpatialPalette.TextPrimary, bold = true)
                                            SpatialText("Lv.$lvl", 11f, SpatialPalette.HoloCyan, bold = true)
                                            SpatialPillButton(
                                                text = if (pinned) "★" else "☆",
                                                onClick = { onAction(GameAction.PinInRun(item.id)) },
                                                modifier = Modifier.size(22.dp),
                                                bgColor = if (pinned) Color(0x34FFD059) else Color(0x16FFFFFF),
                                                borderColor = if (pinned) SpatialPalette.BrightGold else Color(0x28FFFFFF),
                                                textColor = if (pinned) SpatialPalette.BrightGold else SpatialPalette.TextMuted,
                                                selected = pinned,
                                                fontSizeSp = 11f,
                                                cornerRadius = 11.dp,
                                                horizontalPadding = 0.dp,
                                                verticalPadding = 0.dp,
                                            )
                                        }
                                        // Row 2: Explicit Stat Name + Current -> Next(+N) Value
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            SpatialText(item.statLabel, 11f, Color(0xDDA4E4EE), bold = true)
                                            if (quote.count == 0) {
                                                SpatialText("${item.formatValue(lvl)}（满级）", 12f, SpatialPalette.MintPositive, bold = true)
                                            } else {
                                                SpatialText(item.formatValue(lvl), 12f, SpatialPalette.TextSecondary, bold = true)
                                                SpatialText("→", 11f, SpatialPalette.TextMuted, bold = true)
                                                SpatialText(
                                                    "${if (isJump) "✦" else ""}${item.formatValue(nextLv)}",
                                                    13f,
                                                    if (isJump) SpatialPalette.BrightGold else SpatialPalette.MintPositive,
                                                    bold = true,
                                                )
                                            }
                                        }
                                        // Row 3: Clean level-only progress bar (NO confusing multiplier ticks!)
                                        SpatialProgressBar(
                                            progress = lvl.toFloat() / item.maxLevel,
                                            fillColor = curColor,
                                            modifier = Modifier.fillMaxWidth(),
                                            height = 4.dp,
                                        )
                                    }

                                    Spacer(Modifier.width(7.dp))

                                    Box(
                                        modifier = Modifier
                                            .width(70.dp)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (canBuy) SpatialPalette.BrassGold else Color(0x18FFFFFF)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            SpatialText(
                                                if (quote.count == 0) "已满" else "+${quote.count}级",
                                                10.5f,
                                                if (canBuy) SpatialPalette.InkDark else SpatialPalette.TextMuted,
                                                bold = true,
                                            )
                                            SpatialText(
                                                if (quote.count == 0) "MAX" else "◈${quote.cost}",
                                                12.5f,
                                                if (canBuy) SpatialPalette.InkDark else SpatialPalette.TextMuted,
                                                bold = true,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Compact Breathing Icon + Number Floating Badge above the 3D Voxel Parts Hopper (112 × 44). */
@Composable
fun HopperClaimBadge(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val full = ui.hopperParts >= ui.hopperCap
    SpatialGlassSurface(
        modifier = Modifier
            .fillMaxSize()
            .spatialInteractive(shape = RoundedCornerShape(22.dp)) { onAction(GameAction.HarvestHopper) },
        cornerRadius = 22.dp,
        borderColor = if (full) SpatialPalette.BrightGold else Color(0xBBFFD059),
        borderWidth = if (full) 2.dp else 1.5.dp,
        dark = true,
        material = Material.Thick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpatialText(
                "❖ +${ui.hopperParts}",
                16f,
                SpatialPalette.BrightGold,
                bold = true,
            )
        }
    }
}

/** Spatial Offline Patrol Earnings Popup (680 × 448). */
@Composable
fun OfflineEarningsPopupPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val arena = GameCatalog.arenas[ui.arenaId.coerceIn(0, GameCatalog.arenas.lastIndex)]
    val h = ui.offlineElapsedMinutes / 60
    val m = ui.offlineElapsedMinutes % 60
    val capMin = ui.storageCapHours * 60
    val prog = if (capMin > 0) (ui.offlineElapsedMinutes.toFloat() / capMin).coerceIn(0f, 1f) else 0f

    SpatialGlassSurface(
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 28.dp,
        borderColor = SpatialPalette.BrightGold,
        borderWidth = 2.dp,
        dark = true,
        material = Material.Thick,
        contentPadding = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SpatialText("离线巡逻结算 · OFFLINE PATROL REWARD", 13f, Color(0xFFFFE099), bold = true)
                SpatialText(
                    String.format("欢迎回到 %s，已自动巡逻 %02d 小时 %02d 分", arena.name, h, m),
                    20f, SpatialPalette.TextPrimary, bold = true,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SpatialProgressBar(progress = prog.coerceAtLeast(0.06f), fillColor = SpatialPalette.BrightGold, modifier = Modifier.fillMaxWidth(), height = 10.dp)
                SpatialText(
                    "仓储进度 ${(prog * 100).toInt()}%（上限 ${ui.storageCapHours}h） · 档位速率 ${ui.patrolRatePerHour} 零件/时",
                    12.5f, SpatialPalette.TextSecondary,
                )
            }

            val totalOfflineClaim = maxOf(ui.offlinePendingParts, ui.hopperParts)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0x28FFD059))
                    .border(1.4.dp, Color(0x99FFD059), RoundedCornerShape(20.dp))
                    .padding(vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SpatialText("❖  +$totalOfflineClaim  永久零件", 32f, SpatialPalette.BrightGold, bold = true)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SpatialPillButton(
                    text = "收取并继续战斗",
                    onClick = { onAction(GameAction.ClaimOffline(goWorkshop = false)) },
                    modifier = Modifier.weight(1.4f),
                    bgColor = SpatialPalette.BrassGold,
                    borderColor = SpatialPalette.BrightGold,
                    textColor = SpatialPalette.InkDark,
                    fontSizeSp = 17f,
                    cornerRadius = 22.dp,
                    verticalPadding = 14.dp,
                )
                SpatialPillButton(
                    text = "去工坊强化",
                    onClick = { onAction(GameAction.ClaimOffline(goWorkshop = true)) },
                    modifier = Modifier.weight(1f),
                    bgColor = Color(0x307FF2E2),
                    borderColor = SpatialPalette.HoloCyan,
                    textColor = SpatialPalette.HoloCyan,
                    fontSizeSp = 16f,
                    cornerRadius = 22.dp,
                    verticalPadding = 14.dp,
                )
            }
        }
    }
}

/**
 * Workshop Left Segment Selector (290 × 448).
 * Ordered physically Top -> Mid -> Base -> Corner with smooth Micro-Selection (160ms) slide & highlight!
 */
@Composable
fun WorkshopSegmentNavPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val inTut = ui.tutorialStep != TutorialStep.COMPLETE
    val spotReturn = ui.tutorialStep == TutorialStep.RETURN_BATTLE
    val tutPulse = if (spotReturn) rememberTutorialPulse() else 0f
    val segDimAlpha by animateFloatAsState(
        targetValue = if (inTut) 0.34f else 1f,
        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
        label = "wsNavTutAlpha",
    )
    SpatialGlassSurface(
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 24.dp,
        borderColor = if (spotReturn) SpatialPalette.BrightGold.copy(alpha = 0.6f + 0.35f * tutPulse) else SpatialPalette.BorderSoft,
        dark = true,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.graphicsLayer { alpha = segDimAlpha },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpatialText("直触塔段 / 聚焦工坊", 12.5f, SpatialPalette.TextSecondary, bold = true)
                SegmentId.entries.forEach { seg ->
                    val segUnlocked = when (seg) {
                        SegmentId.TOP -> ui.isTopCoreUnlocked
                        SegmentId.HOPPER -> ui.isHopperUnlocked
                        else -> true
                    }
                    val active = ui.focusSegment == seg
                    val segColor = Color(seg.colorHex)
                    val totalLv = GameCatalog.permStats.filter { it.segment == seg }.sumOf { ui.permLevels[it.id] ?: 0 }
                    val rowBg by animateColorAsState(
                        targetValue = if (active) segColor.copy(alpha = 0.24f) else SpatialPalette.GlassChip,
                        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                        label = "segBg_${seg.id}",
                    )
                    val rowBorder by animateColorAsState(
                        targetValue = if (active) segColor else Color(0x20FFFFFF),
                        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                        label = "segBorder_${seg.id}",
                    )
                    val rowBorderW by animateDpAsState(
                        targetValue = if (active) 1.8.dp else 1.dp,
                        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                        label = "segBorderW_${seg.id}",
                    )
                    val nudgeX by animateDpAsState(
                        targetValue = if (active) 5.dp else 0.dp,
                        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                        label = "segNudge_${seg.id}",
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(x = nudgeX)
                            .spatialInteractive(enabled = !inTut, shape = RoundedCornerShape(16.dp)) {
                                onAction(GameAction.FocusWorkshopSegment(seg))
                            }
                            .background(if (segUnlocked) rowBg else Color(0x10FFFFFF))
                            .border(rowBorderW, if (segUnlocked) rowBorder else Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(if (segUnlocked) segColor else Color(0x44FFFFFF)))
                        Column {
                            SpatialText(
                                if (segUnlocked) seg.label else "🔒 ${seg.label}",
                                15f,
                                if (segUnlocked) SpatialPalette.TextPrimary else SpatialPalette.TextMuted,
                                bold = true,
                            )
                            SpatialText(
                                when {
                                    segUnlocked -> "已投入 Lv.$totalLv · 6 项数值"
                                    seg == SegmentId.TOP -> "突破 W20 解锁三尊元素核"
                                    else -> "推进 W10 解锁离线收集箱"
                                },
                                10.5f, SpatialPalette.TextSecondary,
                            )
                        }
                    }
                }
            }

            val returnEnabled = !inTut || spotReturn
            SpatialPillButton(
                text = if (spotReturn) "✦ ← 返回指挥战场" else "← 返回指挥战场",
                onClick = { onAction(GameAction.OpenMode(GameMode.BATTLE)) },
                enabled = returnEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = if (returnEnabled) 1f else segDimAlpha
                        if (spotReturn) {
                            val sc = 1f + 0.04f * tutPulse
                            scaleX = sc; scaleY = sc
                        }
                    },
                bgColor = if (spotReturn) SpatialPalette.BrassGold else Color(0x28FFFFFF),
                borderColor = if (spotReturn) SpatialPalette.BrightGold else Color(0x38FFFFFF),
                textColor = if (spotReturn) SpatialPalette.InkDark else SpatialPalette.TextPrimary,
                selected = spotReturn,
                fontSizeSp = 14f,
                cornerRadius = 16.dp,
                verticalPadding = 11.dp,
            )
        }
    }
}

/**
 * Workshop Right Spatial Subwindow (620 × 480) with smooth Small-Scope (240ms) cross-fade
 * when switching focused segments or sub-tabs!
 */
@Composable
fun WorkshopSubwindowPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val seg = ui.focusSegment
    val segColor = Color(seg.colorHex)
    val inTutPerm = ui.tutorialStep == TutorialStep.FIRST_PERM_UPGRADE
    val inTutReturn = ui.tutorialStep == TutorialStep.RETURN_BATTLE
    val lockSubControls = inTutPerm || inTutReturn
    val tutPulse = if (inTutPerm) rememberTutorialPulse() else 0f
    val nonTargetAlpha by animateFloatAsState(
        targetValue = if (lockSubControls) 0.34f else 1f,
        animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
        label = "wsSubTutAlpha",
    )

    SpatialGlassSurface(
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 24.dp,
        borderColor = segColor.copy(alpha = 0.85f),
        borderWidth = 1.8.dp,
        dark = true,
        material = Material.Thick,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    SpatialText("SPATIAL SUBWINDOW · 硬件装配工坊", 11f, segColor, bold = true)
                    SpatialText(seg.label, 21f, SpatialPalette.TextPrimary, bold = true)
                }
                SpatialText("❖ ${ui.parts} 零件", 19f, SpatialPalette.BrightGold, bold = true)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.graphicsLayer { alpha = nonTargetAlpha }) {
                    listOf("部位数值(6)", "3D结构件(3)", "超频图鉴(${GameCatalog.evolutions.size})").forEachIndexed { idx, label ->
                        val act = ui.workshopSubTab == idx
                        SpatialPillButton(
                            text = label,
                            onClick = { onAction(GameAction.SelectWorkshopSubTab(idx)) },
                            enabled = !lockSubControls,
                            bgColor = if (act) segColor.copy(alpha = 0.28f) else SpatialPalette.GlassChip,
                            borderColor = if (act) segColor else Color(0x28FFFFFF),
                            selected = act,
                            fontSizeSp = 12f,
                            horizontalPadding = 10.dp,
                            verticalPadding = 6.dp,
                        )
                    }
                }
                if (ui.workshopSubTab == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.graphicsLayer { alpha = nonTargetAlpha }) {
                        listOf(BatchMult.X1, BatchMult.X10, BatchMult.MAX).forEach { m ->
                            val act = ui.permMult == m
                            SpatialPillButton(
                                text = m.label,
                                onClick = { onAction(GameAction.SelectPermMult(m)) },
                                enabled = !lockSubControls,
                                modifier = Modifier.size(44.dp, 26.dp),
                                bgColor = if (act) SpatialPalette.BrassGold else SpatialPalette.GlassChip,
                                textColor = if (act) SpatialPalette.InkDark else SpatialPalette.TextPrimary,
                                selected = act,
                                fontSizeSp = 11.5f,
                                cornerRadius = 13.dp,
                                horizontalPadding = 0.dp,
                                verticalPadding = 0.dp,
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = Pair(ui.focusSegment, ui.workshopSubTab),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    (fadeIn(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) +
                        slideInVertically(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) { it / 18 })
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "wsSubContent",
            ) { (curSeg, curTab) ->
                val cColor = Color(curSeg.colorHex)
                when (curTab) {
                    0 -> {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer { alpha = nonTargetAlpha }
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SpatialPalette.GlassChip)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SpatialText("当前专精", 11.5f, SpatialPalette.TextSecondary, bold = true)
                                curSeg.specs.forEachIndexed { idx, sp ->
                                    val sel = (ui.selectedSpecs[curSeg] ?: 0) == idx
                                    SpatialPillButton(
                                        text = sp,
                                        onClick = { onAction(GameAction.SelectSpec(curSeg, idx)) },
                                        enabled = !lockSubControls,
                                        modifier = Modifier.weight(1f),
                                        bgColor = if (sel) cColor else Color(0x1CFFFFFF),
                                        textColor = if (sel) SpatialPalette.InkDark else SpatialPalette.TextPrimary,
                                        selected = sel,
                                        fontSizeSp = 11.5f,
                                        horizontalPadding = 6.dp,
                                        verticalPadding = 5.dp,
                                    )
                                }
                            }

                            val stats = GameCatalog.permStats.filter { it.segment == curSeg }
                            Column(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                for (r in 0..2) {
                                    Row(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        for (c in 0..1) {
                                            val st = stats.getOrNull(r * 2 + c) ?: continue
                                            val lvl = ui.permLevels[st.id] ?: 0
                                            val quote = GameCatalog.calcBatch(lvl, st.maxLevel, st.baseCost, st.growth, ui.permMult, ui.parts)
                                            val canBuy = quote.count > 0 && ui.parts >= quote.cost
                                            val nextLv = (lvl + quote.count).coerceAtMost(st.maxLevel)
                                            val isJump = st.supportsBreakpoint && GameCatalog.crossesBreakpoint(lvl, nextLv, ui.relicLevels["rel_tuning"] ?: 0)
                                            val isSpotTarget = inTutPerm && st.id == "p_atk"
                                            val cardEnabled = !lockSubControls || isSpotTarget
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .graphicsLayer {
                                                        alpha = if (cardEnabled) 1f else nonTargetAlpha
                                                        if (isSpotTarget) {
                                                            val sc = 1f + 0.03f * tutPulse
                                                            scaleX = sc; scaleY = sc
                                                        }
                                                    }
                                                    .spatialInteractive(enabled = cardEnabled, shape = RoundedCornerShape(14.dp)) {
                                                        onAction(GameAction.BuyPermStat(st.id))
                                                    }
                                                    .background(if (isSpotTarget || canBuy) Color(0xCC1C2C34) else Color(0x99141E24))
                                                    .border(
                                                        if (isSpotTarget) (2.2f + 1.0f * tutPulse).dp else 1.2.dp,
                                                        when {
                                                            isSpotTarget -> SpatialPalette.BrightGold.copy(alpha = 0.72f + 0.28f * tutPulse)
                                                            isJump && canBuy -> SpatialPalette.BrightGold
                                                            canBuy -> cColor.copy(alpha = 0.55f)
                                                            else -> Color(0x22FFFFFF)
                                                        },
                                                        RoundedCornerShape(14.dp),
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                                    verticalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        SpatialText(st.name, 13f, SpatialPalette.TextPrimary, bold = true)
                                                        SpatialText("Lv.$lvl", 10.5f, SpatialPalette.HoloCyan, bold = true)
                                                    }
                                                    SpatialText(st.statLabel, 10f, Color(0xDDA4E4EE), bold = true)
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        if (quote.count == 0) {
                                                            SpatialText("${st.formatValue(lvl)} (满)", 11.5f, SpatialPalette.MintPositive, bold = true)
                                                        } else {
                                                            SpatialText(st.formatValue(lvl), 11.5f, SpatialPalette.TextSecondary, bold = true)
                                                            SpatialText("→", 10.5f, SpatialPalette.TextMuted, bold = true)
                                                            SpatialText(
                                                                "${if (isJump) "✦" else ""}${st.formatValue(nextLv)}",
                                                                12.5f,
                                                                if (isJump) SpatialPalette.BrightGold else SpatialPalette.MintPositive,
                                                                bold = true,
                                                            )
                                                        }
                                                    }
                                                    SpatialProgressBar(
                                                        progress = lvl.toFloat() / st.maxLevel,
                                                        fillColor = cColor,
                                                        modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                                                        height = 4.dp,
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .width(64.dp)
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(11.dp))
                                                        .background(if (canBuy) SpatialPalette.BrassGold else Color(0x18FFFFFF)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        SpatialText(
                                                            if (isSpotTarget) "✦ 点此" else if (quote.count == 0) "MAX" else "+${quote.count}",
                                                            11f,
                                                            if (canBuy) SpatialPalette.InkDark else SpatialPalette.TextMuted,
                                                            bold = true,
                                                        )
                                                        SpatialText(
                                                            if (quote.count == 0) "—" else "❖${quote.cost}",
                                                            12.5f,
                                                            if (canBuy) SpatialPalette.InkDark else SpatialPalette.TextMuted,
                                                            bold = true,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        val nodes = GameCatalog.structuralNodes.filter { it.segment == curSeg }
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            nodes.forEach { node ->
                                val unlocked = node.id in ui.unlockedStructs
                                val canBuy = !unlocked && ui.parts >= node.cost
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .spatialInteractive(enabled = canBuy && !lockSubControls, shape = RoundedCornerShape(16.dp)) {
                                            onAction(GameAction.UnlockStructNode(node.id))
                                        }
                                        .background(if (unlocked) Color(0x30FFD059) else Color(0xCC19272F))
                                        .border(1.4.dp, if (unlocked) SpatialPalette.BrightGold else cColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        SpatialText("${if (unlocked) "✦" else "◆"} ${node.name}", 15.5f, if (unlocked) SpatialPalette.BrightGold else Color.White, bold = true)
                                        SpatialText(node.desc, 12f, SpatialPalette.TextSecondary, maxLines = 2)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    SpatialPillButton(
                                        text = if (unlocked) "✓ 已装载" else "解锁 ❖${node.cost}",
                                        onClick = { onAction(GameAction.UnlockStructNode(node.id)) },
                                        enabled = canBuy,
                                        bgColor = if (unlocked) Color(0x2E5CE8A7) else SpatialPalette.BrassGold,
                                        textColor = if (unlocked) SpatialPalette.MintPositive else SpatialPalette.InkDark,
                                        fontSizeSp = 12.5f,
                                        horizontalPadding = 12.dp,
                                        verticalPadding = 8.dp,
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        val evos = GameCatalog.evolutions
                        val rows = (evos.size + 1) / 2
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            for (r in 0 until rows) {
                                Row(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    for (c in 0..1) {
                                        val ev = evos.getOrNull(r * 2 + c) ?: continue
                                        val unlocked = ev.requiredTreeNode in ui.unlockedTree
                                        val evColor = Color(ev.colorHex)
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (unlocked) Color(0xCC1C2C34) else Color(0x88121B20))
                                                .border(1.2.dp, if (unlocked) evColor.copy(alpha = 0.78f) else Color(0x24FFFFFF), RoundedCornerShape(14.dp))
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                SpatialText("${if (unlocked) ev.icon else "🔒"} ${ev.name}", 13f, if (unlocked) evColor else SpatialPalette.TextMuted, bold = true)
                                            }
                                            SpatialText(ev.comboText, 10f, Color(0xFFFFDC96), bold = true)
                                            SpatialText(ev.desc, 10.5f, SpatialPalette.TextSecondary, maxLines = 2)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Between-Wave Curved Spatial Draft Header (580 × 80). */
@Composable
fun DraftHeaderPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    SpatialGlassSurface(
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 26.dp,
        borderColor = SpatialPalette.HoloCyan,
        dark = true,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpatialText("第 ${ui.wave} 波休整 · 选择构筑强化", 17f, SpatialPalette.TextPrimary, bold = true)
            if (ui.rerollsLeft > 0) {
                SpatialPillButton(
                    text = "↻ 免费重抽 (${ui.rerollsLeft})",
                    onClick = { onAction(GameAction.RerollDraft) },
                    bgColor = Color(0x347FF2E2),
                    borderColor = SpatialPalette.HoloCyan,
                    textColor = SpatialPalette.HoloCyan,
                    fontSizeSp = 12.5f,
                    horizontalPadding = 12.dp,
                    verticalPadding = 8.dp,
                )
            }
        }
    }
}

/** Single Curved Spatial Relic Card (250 × 330) with smooth Micro-Selection (160ms) border & glow easing! */
@Composable
fun DraftCardPanel(
    card: DraftCardDef,
    highlighted: Boolean,
    ownedStacks: Int = 0,
    tutorialSpotlight: Boolean = false,
    onHighlight: () -> Unit,
    onPick: () -> Unit,
) {
    val accent = Color(card.accentHex)
    val rarityColor = Color(card.rarity.colorHex)
    val pulse = if (tutorialSpotlight) rememberTutorialPulse() else 0f
    SpatialGlassSurface(
        modifier = Modifier
            .fillMaxSize()
            .spatialInteractive(shape = RoundedCornerShape(24.dp), pressScale = 0.96f) {
                if (highlighted) onPick() else onHighlight()
            },
        cornerRadius = 24.dp,
        borderColor = when {
            tutorialSpotlight && highlighted -> SpatialPalette.BrightGold.copy(alpha = 0.72f + 0.28f * pulse)
            highlighted -> accent
            tutorialSpotlight -> SpatialPalette.BrightGold.copy(alpha = 0.55f)
            card.rarity == DraftRarity.EVOLUTION || card.rarity == DraftRarity.CURSED -> rarityColor.copy(alpha = 0.72f)
            else -> accent.copy(alpha = 0.48f)
        },
        borderWidth = when {
            tutorialSpotlight && highlighted -> (2.8f + 1.0f * pulse).dp
            highlighted -> 2.6.dp
            card.rarity == DraftRarity.EVOLUTION -> 2.0.dp
            else -> 1.3.dp
        },
        dark = true,
        material = Material.Thick,
        contentPadding = PaddingValues(15.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(rarityColor.copy(alpha = 0.24f))
                        .border(1.dp, rarityColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    SpatialText(card.rarity.label, 10.5f, rarityColor, bold = true)
                }
                if (ownedStacks > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x34FFD059))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        SpatialText("已有 ×$ownedStacks", 10.5f, SpatialPalette.BrightGold, bold = true)
                    }
                } else {
                    SpatialText(card.badge, 10.5f, accent, bold = true)
                }
            }

            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(accent.copy(alpha = if (highlighted) 0.30f else 0.18f))
                    .border(if (highlighted) 2.2.dp else 1.4.dp, accent, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                SpatialText(card.icon, 33f, accent, bold = true)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                SpatialText(card.title, 18.5f, SpatialPalette.TextPrimary, bold = true)
                SpatialText(card.subtitle, 12f, SpatialPalette.TextSecondary, maxLines = 3)
            }

            SpatialPillButton(
                text = if (highlighted) "✦ 装填此构筑" else "预览投影",
                onClick = if (highlighted) onPick else onHighlight,
                modifier = Modifier.fillMaxWidth(),
                bgColor = if (highlighted) accent else Color(0x24FFFFFF),
                borderColor = accent,
                textColor = if (highlighted) SpatialPalette.InkDark else SpatialPalette.TextPrimary,
                selected = highlighted,
                fontSizeSp = 14f,
                cornerRadius = 16.dp,
                verticalPadding = 10.dp,
            )
        }
    }
}

/** Compact Ambient Desk Expand Pill (350 × 82). */
@Composable
fun AmbientExpandPill(
    isDedicatedVolumetric: Boolean,
    showAutoDraftToggle: Boolean = false,
    autoDraftEnabled: Boolean = false,
    onToggleAutoDraft: () -> Unit = {},
    onExpand: () -> Unit,
    onOpenStandaloneVolumetric: () -> Unit,
) {
    SpatialGlassSurface(
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 26.dp,
        borderColor = SpatialPalette.HoloCyan,
        dark = true,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpatialPillButton(
                text = if (isDedicatedVolumetric) "⤢ 回到主指挥台" else "⤢ 展开指挥台",
                onClick = onExpand,
                modifier = Modifier.weight(1f),
                bgColor = Color(0x347FF2E2),
                borderColor = SpatialPalette.HoloCyan,
                textColor = SpatialPalette.HoloCyan,
                fontSizeSp = 13f,
                cornerRadius = 18.dp,
                verticalPadding = 10.dp,
            )
            if (showAutoDraftToggle) {
                SpatialPillButton(
                    text = if (autoDraftEnabled) "🤖 AI选牌:开" else "🤖 AI选牌:关",
                    onClick = onToggleAutoDraft,
                    bgColor = if (autoDraftEnabled) Color(0x36B589FF) else SpatialPalette.GlassChip,
                    borderColor = if (autoDraftEnabled) SpatialPalette.ArcViolet else Color(0x34FFFFFF),
                    textColor = if (autoDraftEnabled) SpatialPalette.ArcViolet else SpatialPalette.TextSecondary,
                    selected = autoDraftEnabled,
                    fontSizeSp = 11.5f,
                    cornerRadius = 16.dp,
                    horizontalPadding = 8.dp,
                    verticalPadding = 10.dp,
                )
            }
            if (!isDedicatedVolumetric) {
                SpatialPillButton(
                    text = "⧉ 42cm浮窗",
                    onClick = onOpenStandaloneVolumetric,
                    bgColor = Color(0x28FFD059),
                    borderColor = SpatialPalette.BrightGold,
                    textColor = SpatialPalette.BrightGold,
                    fontSizeSp = 12f,
                    cornerRadius = 18.dp,
                    horizontalPadding = 9.dp,
                    verticalPadding = 10.dp,
                )
            }
        }
    }
}

/** Victory / Defeat / Tutorial First-Wall / Daily Endless Incremental Settlement Slate (620 × 400). */
@Composable
fun ResultPopupPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val win = ui.runOutcome == "victory"
    val isDaily = ui.runMode == RunMode.DAILY_ENDLESS
    val arena = GameCatalog.arenas[ui.arenaId.coerceIn(0, GameCatalog.arenas.lastIndex)]
    val accent = when {
        win -> SpatialPalette.BrightGold
        isDaily -> SpatialPalette.HoloCyan
        else -> SpatialPalette.AlertRed
    }

    SpatialGlassSurface(
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 26.dp,
        borderColor = accent,
        borderWidth = 2.dp,
        dark = true,
        material = Material.Thick,
        contentPadding = PaddingValues(22.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SpatialText(
                    when {
                        isDaily -> "⚔ 每日无尽结算 · 增量奖励核算"
                        win -> "✦ 战区防线稳固 · VICTORY"
                        else -> "防线突破 · DEFEAT"
                    },
                    13f, accent, bold = true,
                )
                SpatialText(
                    when {
                        isDaily -> "本局止步 W${ui.wave} · 击杀 ${ui.kills}（今日新高 W${ui.dailyBestWaveToday}）"
                        win -> "已攻克 T${ui.worldTier}-${arena.code}【${arena.name}】"
                        else -> "坚守至第 ${ui.wave} 波 · 击败 ${ui.kills} 敌"
                    },
                    19.5f, SpatialPalette.TextPrimary, bold = true,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0x26FFD059))
                    .border(1.2.dp, Color(0x88FFD059), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isDaily) {
                    val delta = ui.lastDailyDelta
                    val shGain = delta?.shardsAwarded ?: ui.runShardsEarned
                    SpatialText(
                        if (shGain > 0) "✦ +$shGain 秘境晶屑 · ❖ +${ui.runPartsEarned} 零件" else "本局未超越今日已领水位（可强化后再战！）",
                        if (shGain > 0) 23f else 15.5f,
                        if (shGain > 0) SpatialPalette.HoloCyan else SpatialPalette.TextSecondary,
                        bold = true,
                    )
                    val detail = buildString {
                        if (delta != null && delta.newlyClaimedWaves.isNotEmpty()) append("新增跨越波次档：W${delta.newlyClaimedWaves.joinToString("/W")}  ")
                        if (delta != null && delta.newlyClaimedKills.isNotEmpty()) append("新增杀敌档：${delta.newlyClaimedKills.joinToString("/")}")
                        if (isEmpty()) append("无限次免费挑战 · 每次破今日新高即刻增量补发剩余晶屑")
                    }
                    SpatialText(detail, 11.5f, SpatialPalette.BrightGold)
                } else {
                    SpatialText(
                        "❖ +${ui.runPartsEarned} 永久零件${if (ui.runShardsEarned > 0) " · ✦ +${ui.runShardsEarned} 晶屑" else ""}",
                        25f, SpatialPalette.BrightGold, bold = true,
                    )
                    SpatialText(
                        "仓库余量 ❖ ${ui.parts} · 当前巡逻档位 ${ui.patrolRatePerHour} 零件/时",
                        12f, SpatialPalette.TextSecondary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (win) {
                    SpatialPillButton(
                        text = "∞ 继续无尽冲层",
                        onClick = { onAction(GameAction.ContinueEndless) },
                        modifier = Modifier.weight(1.2f),
                        bgColor = SpatialPalette.BrassGold,
                        textColor = SpatialPalette.InkDark,
                        fontSizeSp = 15f,
                        cornerRadius = 18.dp,
                        verticalPadding = 12.dp,
                    )
                } else {
                    SpatialPillButton(
                        text = if (isDaily) "↻ 无限次再冲新高" else "↻ 再次挑战",
                        onClick = { onAction(GameAction.RestartRun) },
                        modifier = Modifier.weight(1.2f),
                        bgColor = SpatialPalette.BrassGold,
                        textColor = SpatialPalette.InkDark,
                        fontSizeSp = 15f,
                        cornerRadius = 18.dp,
                        verticalPadding = 12.dp,
                    )
                }
                SpatialPillButton(
                    text = "⚙ 工坊强化",
                    onClick = { onAction(GameAction.OpenMode(GameMode.WORKSHOP)) },
                    modifier = Modifier.weight(1f),
                    bgColor = Color(0x30B589FF),
                    borderColor = SpatialPalette.ArcViolet,
                    fontSizeSp = 14.5f,
                    cornerRadius = 18.dp,
                    verticalPadding = 12.dp,
                )
                SpatialPillButton(
                    text = "⌂ 返回首页",
                    onClick = { onAction(GameAction.ReturnToHome) },
                    modifier = Modifier.weight(0.9f),
                    bgColor = Color(0x26FFFFFF),
                    fontSizeSp = 14.5f,
                    cornerRadius = 18.dp,
                    verticalPadding = 12.dp,
                )
            }
        }
    }
}

/**
 * Progressive Interactive Tutorial Checklist Panel (352 × 224).
 * Reveals completed items + current active step only; unlocks next step upon completion;
 * includes permanent one-click "跳过教程" button.
 */
@Composable
fun TutorialChecklistPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val cur = ui.tutorialStep
    if (cur == TutorialStep.COMPLETE) return
    val pulse = rememberTutorialPulse()
    val visibleSteps = TutorialStep.checklistSteps.take(cur.index + 1)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        SpatialGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .animateContentSize(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)),
            cornerRadius = 18.dp,
            borderColor = SpatialPalette.BrightGold.copy(alpha = 0.65f + 0.30f * pulse),
            borderWidth = 1.6.dp,
            dark = true,
            material = Material.Thick,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SpatialText("✦ 新手指引  ${cur.index}/${TutorialStep.checklistSteps.size}", 12.5f, SpatialPalette.BrightGold, bold = true)
                    SpatialPillButton(
                        text = "跳过教程",
                        onClick = { onAction(GameAction.SkipTutorial) },
                        bgColor = Color(0x26FFFFFF),
                        borderColor = Color(0x55FFFFFF),
                        textColor = SpatialPalette.TextSecondary,
                        fontSizeSp = 10f,
                        cornerRadius = 10.dp,
                        horizontalPadding = 8.dp,
                        verticalPadding = 3.dp,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    visibleSteps.forEach { step ->
                        val done = step.index < cur.index
                        val active = step == cur
                        if (done) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 0.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                SpatialText("✓", 11f, SpatialPalette.MintPositive, bold = true)
                                SpatialText(step.title, 11f, SpatialPalette.TextMuted)
                            }
                        } else if (active) {
                            val cue = when {
                                step == TutorialStep.FIRST_DRAFT && ui.mode == GameMode.DRAFT -> "轻捏高亮浮空石板并确认"
                                else -> step.actionHint
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x2CFFD059))
                                    .border(1.2.dp, SpatialPalette.BrightGold.copy(alpha = 0.6f + 0.4f * pulse), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                SpatialText("▸ ${step.title}", 12f, SpatialPalette.TextPrimary, bold = true)
                                SpatialText(cue, 10f, SpatialPalette.BrightGold, bold = true)
                            }
                        }
                    }
                }
            }
        }
    }
}


/**
 * Dedicated Floating Alert / Boss Telegraph / Milestone / Pin Warning Pill (540 × 44).
 * Completely decoupled from the Nova Pulse bar so alerts never hide or block ultimate casting!
 */
@Composable
fun FloatingAlertBannerPanel(ui: SpatialUiState) {
    val msg = when {
        ui.pinWarningText.isNotEmpty() -> ui.pinWarningText
        ui.bossAlertText.isNotEmpty() -> ui.bossAlertText
        ui.milestoneToast.isNotEmpty() -> ui.milestoneToast
        else -> ""
    }
    if (msg.isEmpty()) return
    val isUrgent = ui.bossAlertText.isNotEmpty() || ui.pinWarningText.isNotEmpty()
    SpatialGlassSurface(
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 22.dp,
        borderColor = if (isUrgent) SpatialPalette.AlertRed else SpatialPalette.BrightGold,
        borderWidth = 1.6.dp,
        dark = true,
        material = Material.Thick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            SpatialText(
                msg,
                13.5f,
                if (isUrgent) Color(0xFFFFD089) else SpatialPalette.BrightGold,
                bold = true,
            )
        }
    }
}

/**
 * Bottom-Left Acquired Roguelike Draft Status Icon Strip (408 × 54).
 * Shows acquired cards as compact color-coded status icons with stack badges; click to open full modal!
 */
@Composable
fun DraftBuffStripPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val picks = ui.pickedDrafts
    if (picks.isEmpty()) return
    val visibleIcons = picks.take(6)
    val overflow = (picks.size - visibleIcons.size).coerceAtLeast(0)
    val totalStacks = picks.sumOf { it.stacks }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterStart,
    ) {
        SpatialGlassSurface(
            modifier = Modifier
                .wrapContentWidth()
                .fillMaxHeight()
                .animateContentSize(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut))
                .spatialInteractive(shape = RoundedCornerShape(16.dp), pressScale = 0.97f) {
                    onAction(GameAction.ToggleDraftSummary(true))
                },
            cornerRadius = 16.dp,
            borderColor = if (picks.any { it.card.isEvolution }) SpatialPalette.BrightGold else SpatialPalette.HoloCyan.copy(alpha = 0.72f),
            borderWidth = 1.4.dp,
            dark = true,
            material = Material.Thick,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    visibleIcons.forEach { entry ->
                        val rColor = Color(entry.card.rarity.colorHex)
                        val aColor = Color(entry.card.accentHex)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(aColor.copy(alpha = 0.24f))
                                .border(
                                    if (entry.card.isEvolution) 1.6.dp else 1.1.dp,
                                    rColor.copy(alpha = 0.90f),
                                    RoundedCornerShape(10.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            SpatialText(entry.card.icon, 19f, aColor, bold = true)
                            if (entry.stacks > 1) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .clip(RoundedCornerShape(topStart = 6.dp))
                                        .background(Color(0xDD10181F))
                                        .padding(horizontal = 3.dp, vertical = 0.5.dp),
                                ) {
                                    SpatialText("×${entry.stacks}", 8.5f, SpatialPalette.BrightGold, bold = true)
                                }
                            }
                        }
                    }
                    if (overflow > 0) {
                        Box(
                            modifier = Modifier
                                .size(36.dp, 38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x2AFFFFFF))
                                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            SpatialText("+$overflow", 11.5f, SpatialPalette.TextPrimary, bold = true)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(0x287FF2E2))
                        .border(1.dp, SpatialPalette.HoloCyan.copy(alpha = 0.65f), RoundedCornerShape(11.dp))
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SpatialText("✦ $totalStacks 项 ▸", 11.5f, SpatialPalette.HoloCyan, bold = true)
                }
            }
        }
    }
}

/**
 * Full Acquired Roguelike Draft Inventory Modal (736 × 456).
 * Displays EVERY acquired roguelike card with rarity badge, icon, stack count, and full effect details.
 */
@Composable
fun DraftSummaryModalPanel(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val picks = ui.pickedDrafts
    val pageSize = 8
    val totalPages = ((picks.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    var page by remember(picks.size) { mutableIntStateOf(0) }
    val safePage = page.coerceIn(0, totalPages - 1)
    val pageItems = picks.drop(safePage * pageSize).take(pageSize)
    val totalStacks = picks.sumOf { it.stacks }
    val evoCount = picks.count { it.card.isEvolution }

    val rowCount = ((pageItems.size + 1) / 2).coerceIn(1, 4)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        SpatialGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .animateContentSize(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)),
            cornerRadius = 24.dp,
            borderColor = if (evoCount > 0) SpatialPalette.BrightGold else SpatialPalette.HoloCyan,
            borderWidth = 1.8.dp,
            dark = true,
            material = Material.Thick,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header Row: Summary + Pagination + Fixed-Size Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SpatialText("✦ 本局已获取肉鸽构筑总览", 18.5f, SpatialPalette.TextPrimary, bold = true)
                        SpatialText(
                            "已激活 ${picks.size} 种构筑 · 累计 $totalStacks 层${if (evoCount > 0) " · 含 $evoCount 项金色跨段超频" else ""}（查看时战斗自动暂停）",
                            11.5f,
                            SpatialPalette.TextSecondary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (totalPages > 1) {
                            SpatialPillButton(
                                text = "◀",
                                onClick = { page = (safePage - 1).coerceAtLeast(0) },
                                enabled = safePage > 0,
                                modifier = Modifier.size(34.dp, 30.dp),
                                fontSizeSp = 12f,
                                cornerRadius = 15.dp,
                                horizontalPadding = 0.dp,
                                verticalPadding = 0.dp,
                            )
                            SpatialText("${safePage + 1}/$totalPages", 12f, SpatialPalette.TextPrimary, bold = true)
                            SpatialPillButton(
                                text = "▶",
                                onClick = { page = (safePage + 1).coerceAtMost(totalPages - 1) },
                                enabled = safePage < totalPages - 1,
                                modifier = Modifier.size(34.dp, 30.dp),
                                fontSizeSp = 12f,
                                cornerRadius = 15.dp,
                                horizontalPadding = 0.dp,
                                verticalPadding = 0.dp,
                            )
                        }
                        SpatialPillButton(
                            text = "✕ 关闭",
                            onClick = { onAction(GameAction.ToggleDraftSummary(false)) },
                            modifier = Modifier.size(76.dp, 32.dp),
                            bgColor = SpatialPalette.BrassGold,
                            borderColor = SpatialPalette.BrightGold,
                            textColor = SpatialPalette.InkDark,
                            fontSizeSp = 12.5f,
                            cornerRadius = 16.dp,
                            horizontalPadding = 0.dp,
                            verticalPadding = 0.dp,
                        )
                    }
                }

                // Auto-sized 2-Column × 1..4 Row Crisp Spatial Card Grid (zero empty void!)
                AnimatedContent(
                    targetState = safePage,
                    modifier = Modifier.fillMaxWidth(),
                    transitionSpec = {
                        val dir = if (targetState >= initialState) 1 else -1
                        (fadeIn(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) +
                            slideInHorizontally(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut)) { it / 16 * dir })
                            .togetherWith(
                                fadeOut(tween(150, easing = SpatialCurves.EaseInOut)) +
                                    slideOutHorizontally(tween(150, easing = SpatialCurves.EaseInOut)) { -it / 16 * dir },
                            )
                    },
                    label = "draftSummaryPage",
                ) { _ ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (row in 0 until rowCount) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(84.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (col in 0..1) {
                                    val entry = pageItems.getOrNull(row * 2 + col)
                                    if (entry == null) {
                                        Spacer(Modifier.weight(1f).fillMaxHeight())
                                    } else {
                                        val c = entry.card
                                        val accent = Color(c.accentHex)
                                        val rColor = Color(c.rarity.colorHex)
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color(0xCC18262E))
                                                .border(
                                                    if (c.isEvolution) 1.6.dp else 1.1.dp,
                                                    rColor.copy(alpha = 0.72f),
                                                    RoundedCornerShape(14.dp),
                                                )
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(accent.copy(alpha = 0.24f))
                                                    .border(1.3.dp, rColor, RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                SpatialText(c.icon, 22f, accent, bold = true)
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                                verticalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    ) {
                                                        SpatialText(c.title, 13.5f, SpatialPalette.TextPrimary, bold = true)
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(7.dp))
                                                                .background(rColor.copy(alpha = 0.22f))
                                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                                        ) {
                                                            SpatialText(c.rarity.label, 9.5f, rColor, bold = true)
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(Color(0x30FFD059))
                                                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                                                    ) {
                                                        SpatialText("×${entry.stacks}", 11f, SpatialPalette.BrightGold, bold = true)
                                                    }
                                                }
                                                SpatialText(c.subtitle, 11f, SpatialPalette.TextSecondary, maxLines = 2)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
