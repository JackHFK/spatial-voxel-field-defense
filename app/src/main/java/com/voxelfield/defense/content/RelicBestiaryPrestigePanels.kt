package com.voxelfield.defense.content

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.voxelfield.defense.game.*
import com.pico.spatial.ui.platform.Material

/**
 * Spatial Collectible Relic Vault (1120 × 560) — 12 global relics persisting across ALL prestiges!
 * Powered exclusively by Relic Shards (秘境晶屑) earned from Daily Endless Trial & Stage Milestones.
 */
@Composable
fun RelicVaultSurface(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val selected = GameCatalog.relics.firstOrNull { it.id == ui.selectedRelicId } ?: GameCatalog.relics.first()
    val selLv = ui.relicLevels[selected.id] ?: 0
    val selCost = GameCatalog.relicUpgradeCost(selected, selLv)
    val selColor = Color(selected.rarity.colorHex)
    val dummyProfile = MetaProfile(
        highestWorldTier = ui.highestWorldTier,
        epochCount = ui.epochCount,
        singularityCount = ui.singularityCount,
        bestDailyWaveEver = ui.bestDailyWaveEver,
    )
    val gateMet = selLv > 0 || selected.isGateMet(dummyProfile)
    val canAct = selLv < selected.maxLevel && gateMet && ui.relicShards >= selCost

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xA40A151B))
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // LEFT + CENTER: Header + Set Resonance Strip + 3×4 Collectible Vault Grid
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SpatialGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = Color(0x99FFD059),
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
                                SpatialText("❖ 空间遗物展台（全局覆盖 · 跨轮回永久保留）", 15f, SpatialPalette.BrightGold, bold = true)
                                SpatialText(
                                    "已收集 ${ui.ownedRelicCount}/12 · 套装共鸣 ×${String.format("%.2f", ui.relicSetMult)}（3/6/9/12 件递进点亮沙盘角座）",
                                    10.5f, SpatialPalette.TextSecondary,
                                )
                            }
                        }
                        SpatialText("✦ ${ui.relicShards} 晶屑", 18f, SpatialPalette.HoloCyan, bold = true)
                    }
                }

                // 3×4 Relic Vault Grid
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (r in 0..2) {
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (c in 0..3) {
                                val rel = GameCatalog.relics.getOrNull(r * 4 + c) ?: continue
                                val lv = ui.relicLevels[rel.id] ?: 0
                                val owned = lv > 0
                                val isSel = rel.id == selected.id
                                val rCol = Color(rel.rarity.colorHex)
                                val eligible = owned || rel.isGateMet(dummyProfile)
                                val cardBorder by animateColorAsState(
                                    targetValue = when {
                                        isSel -> Color.White
                                        owned -> rCol
                                        eligible -> rCol.copy(alpha = 0.42f)
                                        else -> Color(0x22FFFFFF)
                                    },
                                    animationSpec = tween(MotionCadence.MICRO_MS, easing = SpatialCurves.EaseOut),
                                    label = "relBorder_${rel.id}",
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .spatialInteractive(shape = RoundedCornerShape(16.dp)) { onAction(GameAction.SelectRelic(rel.id)) }
                                        .background(
                                            when {
                                                owned -> rCol.copy(alpha = 0.20f)
                                                eligible -> Color(0xB814232A)
                                                else -> Color(0x880D161A)
                                            },
                                        )
                                        .border(if (isSel) 2.2.dp else 1.2.dp, cardBorder, RoundedCornerShape(16.dp))
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SpatialText(rel.rarity.label, 9.5f, rCol, bold = true)
                                        SpatialText(
                                            if (owned) "Lv.$lv" else if (eligible) "可合成" else "🔒",
                                            10f,
                                            if (owned) SpatialPalette.BrightGold else SpatialPalette.TextMuted,
                                            bold = true,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (owned) rCol.copy(alpha = 0.28f) else Color(0x16FFFFFF))
                                            .border(1.dp, if (owned) rCol else Color(0x26FFFFFF), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        SpatialText(if (owned || eligible) rel.icon else "?", 22f, if (owned) rCol else SpatialPalette.TextMuted, bold = true)
                                    }
                                    SpatialText(
                                        if (owned || eligible) rel.name else "未解封远古藏品",
                                        11.5f,
                                        if (owned) Color.White else SpatialPalette.TextSecondary,
                                        bold = owned,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT: Single-Relic Inspector Card
            SpatialGlassSurface(
                modifier = Modifier.width(326.dp).fillMaxHeight(),
                cornerRadius = 22.dp,
                borderColor = selColor,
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
                        targetState = Pair(selected, selLv),
                        transitionSpec = {
                            fadeIn(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut))
                                .togetherWith(fadeOut(tween(130)))
                        },
                        label = "relicInspect",
                    ) { (rel, lv) ->
                        val c = Color(rel.rarity.colorHex)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.copy(alpha = 0.24f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    SpatialText("${rel.rarity.label}遗物 · 跨轮回保留", 11f, c, bold = true)
                                }
                                SpatialText(
                                    if (lv > 0) "Lv.$lv / ${rel.maxLevel}" else "未收集",
                                    12f,
                                    if (lv > 0) SpatialPalette.BrightGold else SpatialPalette.TextMuted,
                                    bold = true,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(c.copy(alpha = 0.24f))
                                        .border(1.5.dp, c, RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SpatialText(rel.icon, 28f, c, bold = true)
                                }
                                Column {
                                    SpatialText(rel.name, 20f, Color.White, bold = true)
                                    SpatialText(rel.gateLabel, 11f, SpatialPalette.TextMuted)
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SpatialPalette.GlassChip)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                SpatialText("全局覆盖属性（全战区 / 日挑通用）", 10.5f, SpatialPalette.TextMuted, bold = true)
                                SpatialText(rel.effectSummary(lv.coerceAtLeast(1)), 14f, SpatialPalette.TextPrimary, bold = true, maxLines = 2)
                                if (lv in 1 until rel.maxLevel) {
                                    SpatialText("下一级：${rel.effectSummary(lv + 1)}", 12f, SpatialPalette.MintPositive, bold = true)
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (lv >= 5) Color(0x2CFFD059) else Color(0x18FFFFFF))
                                    .border(1.dp, if (lv >= 5) SpatialPalette.BrightGold else Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                SpatialText(
                                    if (lv >= 5) "✦ Lv.5 质变词条（已激活）" else "◆ Lv.5 突破质变",
                                    11f,
                                    if (lv >= 5) SpatialPalette.BrightGold else SpatialPalette.HoloCyan,
                                    bold = true,
                                )
                                SpatialText(rel.lv5Breakthrough, 13f, SpatialPalette.TextSecondary, maxLines = 2)
                            }

                            SpatialText(
                                "秘境晶屑来源：每日无尽试炼（无限次增量发奖）· 图鉴首次发现 · 高波首通",
                                10.5f, SpatialPalette.TextMuted, maxLines = 2,
                            )
                        }
                    }

                    SpatialPillButton(
                        text = when {
                            selLv >= selected.maxLevel -> "✓ 已臻圆满（Lv.${selected.maxLevel}）"
                            !gateMet -> "🔒 ${selected.gateLabel}"
                            selLv == 0 -> "合成收集 · ✦ $selCost 晶屑"
                            else -> "注入晶屑升级 · ✦ $selCost"
                        },
                        onClick = { onAction(GameAction.BuyOrUpgradeRelic(selected.id)) },
                        enabled = canAct,
                        modifier = Modifier.fillMaxWidth(),
                        bgColor = if (selLv >= selected.maxLevel) Color(0x2E5CE8A7) else SpatialPalette.BrassGold,
                        borderColor = if (selLv >= selected.maxLevel) SpatialPalette.MintPositive else SpatialPalette.BrightGold,
                        textColor = if (selLv >= selected.maxLevel) SpatialPalette.MintPositive else SpatialPalette.InkDark,
                        fontSizeSp = 15f,
                        cornerRadius = 18.dp,
                        verticalPadding = 12.dp,
                    )
                }
            }
        }
    }
}

/**
 * Spatial Enemy & Boss Tactical Bestiary (1120 × 560).
 * Teaches counterplay organically, rewards +15 Relic Shards per first discovery,
 * and unlocks +12% permanent hunter damage on mastery!
 */
@Composable
fun BestiarySurface(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val selected = GameCatalog.bestiary.firstOrNull { it.id == ui.selectedBestiaryId } ?: GameCatalog.bestiary.first()
    val selDiscovered = selected.id in ui.discoveredEnemies
    val selClaimed = selected.id in ui.claimedBestiaryBounties
    val selKills = ui.enemyKills[selected.id] ?: 0
    val selMastered = selKills >= selected.masteryKills
    val selCol = Color(selected.accentHex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xA40A151B))
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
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
                                SpatialText("📖 战术敌怪与首领图鉴（招式解析与塔核克制）", 15f, SpatialPalette.HoloCyan, bold = true)
                                SpatialText(
                                    "已遭遇 ${ui.discoveredEnemies.size}/${GameCatalog.bestiary.size} · 首次遭遇领 +15 晶屑 · 击杀精通永久 +12% 克制增伤",
                                    10.5f, SpatialPalette.TextSecondary,
                                )
                            }
                        }
                        SpatialText("✦ ${ui.relicShards} 晶屑", 17f, SpatialPalette.BrightGold, bold = true)
                    }
                }

                // 3×4 Bestiary Grid (8 Enemies + 4 Biome Bosses)
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (r in 0..2) {
                        Row(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (c in 0..3) {
                                val def = GameCatalog.bestiary.getOrNull(r * 4 + c) ?: continue
                                val disc = def.id in ui.discoveredEnemies
                                val unclaimed = disc && def.id !in ui.claimedBestiaryBounties
                                val kills = ui.enemyKills[def.id] ?: 0
                                val mastered = kills >= def.masteryKills
                                val isSel = def.id == selected.id
                                val col = Color(def.accentHex)

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .spatialInteractive(shape = RoundedCornerShape(15.dp)) { onAction(GameAction.SelectBestiary(def.id)) }
                                        .background(if (disc) col.copy(alpha = 0.16f) else Color(0x880D161A))
                                        .border(
                                            if (isSel) 2.2.dp else 1.2.dp,
                                            when {
                                                isSel -> Color.White
                                                unclaimed -> SpatialPalette.BrightGold
                                                disc -> col.copy(alpha = 0.72f)
                                                else -> Color(0x20FFFFFF)
                                            },
                                            RoundedCornerShape(15.dp),
                                        )
                                        .padding(9.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SpatialText(if (def.isBoss) "首领" else "敌怪", 9.5f, if (def.isBoss) SpatialPalette.BrightGold else SpatialPalette.TextMuted, bold = true)
                                        when {
                                            unclaimed -> Box(Modifier.size(8.dp).clip(CircleShape).background(SpatialPalette.BrightGold))
                                            mastered -> SpatialText("★精通", 9.5f, SpatialPalette.MintPositive, bold = true)
                                            disc -> SpatialText("${kills}杀", 9.5f, SpatialPalette.TextMuted)
                                            else -> SpatialText("🔒", 9.5f, SpatialPalette.TextMuted)
                                        }
                                    }
                                    SpatialText(if (disc) def.icon else "?", 24f, if (disc) col else SpatialPalette.TextMuted, bold = true)
                                    SpatialText(if (disc) def.name else "未遭遇目标", 11.5f, if (disc) Color.White else SpatialPalette.TextMuted, bold = disc)
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT: Tactical Counterplay & Mastery Inspector
            SpatialGlassSurface(
                modifier = Modifier.width(336.dp).fillMaxHeight(),
                cornerRadius = 22.dp,
                borderColor = if (selDiscovered) selCol else Color(0x44FFFFFF),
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
                        targetState = selected,
                        transitionSpec = {
                            fadeIn(tween(MotionCadence.SMALL_MS, easing = SpatialCurves.EaseOut))
                                .togetherWith(fadeOut(tween(130)))
                        },
                        label = "bestiaryDetail",
                    ) { def ->
                        val disc = def.id in ui.discoveredEnemies
                        val kills = ui.enemyKills[def.id] ?: 0
                        val mastered = kills >= def.masteryKills
                        val col = Color(def.accentHex)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(col.copy(alpha = 0.24f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    SpatialText(def.biomeTag, 11f, col, bold = true)
                                }
                                SpatialText(
                                    if (!disc) "未遭遇" else if (mastered) "★ 精通 (+12% 增伤)" else "击杀 $kills/${def.masteryKills}",
                                    11.5f,
                                    if (mastered) SpatialPalette.MintPositive else SpatialPalette.TextSecondary,
                                    bold = true,
                                )
                            }

                            SpatialText(if (disc) "${def.icon} ${def.name}" else "???（探索对应战区解锁）", 21f, Color.White, bold = true)

                            if (disc) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SpatialPalette.GlassChip)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    SpatialText("招式与特效 · ${def.abilityTitle}", 11.5f, SpatialPalette.BrightGold, bold = true)
                                    SpatialText(def.abilityDesc, 12.5f, SpatialPalette.TextPrimary, maxLines = 4)
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x225AE3DB))
                                        .border(1.dp, Color(0x667FF2E2), RoundedCornerShape(14.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val coreNote = def.recommendedCore?.let { "推荐主核：${it.label} · ${it.shortTag}" } ?: "推荐塔段专精克制"
                                    SpatialText("✦ 战术克制解法（$coreNote）", 11.5f, SpatialPalette.HoloCyan, bold = true)
                                    SpatialText(def.counterTip, 12.5f, SpatialPalette.TextPrimary, maxLines = 3)
                                }

                                SpatialProgressBar(
                                    progress = (kills.toFloat() / def.masteryKills).coerceIn(0f, 1f),
                                    fillColor = if (mastered) SpatialPalette.MintPositive else col,
                                    modifier = Modifier.fillMaxWidth(),
                                    height = 7.dp,
                                )
                            } else {
                                SpatialText(
                                    "推进至【${def.biomeTag}】遭遇该目标后，即可自动记录其招式弱点并领取首次发现晶屑赏金。",
                                    13f, SpatialPalette.TextMuted, maxLines = 4,
                                )
                            }
                        }
                    }

                    SpatialPillButton(
                        text = when {
                            !selDiscovered -> "尚未遭遇此目标"
                            !selClaimed -> "✦ 领取首次发现赏金 · +15 晶屑"
                            selMastered -> "✓ 已达成猎杀精通（永久 +12% 伤害）"
                            else -> "已收录 · 击杀满 ${selected.masteryKills} 激活精通"
                        },
                        onClick = { onAction(GameAction.ClaimBestiaryBounty(selected.id)) },
                        enabled = selDiscovered && !selClaimed,
                        modifier = Modifier.fillMaxWidth(),
                        bgColor = if (selDiscovered && !selClaimed) SpatialPalette.BrassGold else Color(0x22FFFFFF),
                        borderColor = if (selDiscovered && !selClaimed) SpatialPalette.BrightGold else Color(0x30FFFFFF),
                        textColor = if (selDiscovered && !selClaimed) SpatialPalette.InkDark else SpatialPalette.TextSecondary,
                        fontSizeSp = 14f,
                        cornerRadius = 18.dp,
                        verticalPadding = 12.dp,
                    )
                }
            }
        }
    }
}

/**
 * Dual-Layer Prestige Overlay (Tier-1 Epoch Ascend + Tier-2 Singularity) inside the upright Home surface.
 */
@Composable
fun EpochPrestigeOverlay(
    ui: SpatialUiState,
    onAction: (GameAction) -> Unit,
) {
    val canEpoch = ui.pendingEpochCores > 0
    val canSing = ui.isSingularityUnlocked && ui.pendingSingularityPrisms > 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xC8081218))
            .padding(horizontal = 46.dp, vertical = 26.dp),
        contentAlignment = Alignment.Center,
    ) {
        SpatialGlassSurface(
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 26.dp,
            borderColor = SpatialPalette.BrightGold,
            borderWidth = 2.dp,
            dark = true,
            material = Material.Thick,
            contentPadding = PaddingValues(22.dp),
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
                    Column {
                        SpatialText("大周期轮回跃迁 · PRESTIGE ASCENSION", 12f, SpatialPalette.BrightGold, bold = true)
                        SpatialText("纪元跃迁（第 ${ui.epochCount + 1} 纪元）与奇点重构", 22f, Color.White, bold = true)
                    }
                    SpatialPillButton(
                        text = "✕ 返回首页",
                        onClick = { onAction(GameAction.ToggleEpochModal(false)) },
                        bgColor = Color(0x28FFFFFF),
                        fontSizeSp = 13f,
                        horizontalPadding = 14.dp,
                        verticalPadding = 8.dp,
                    )
                }

                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Left Card: Tier-1 Epoch Ascend (Day 4-6 first unlock, every 3-4 days thereafter)
                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x22FFD059))
                            .border(1.4.dp, SpatialPalette.BrightGold, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpatialText("★ 一级轮回 · 纪元跃迁", 16f, SpatialPalette.BrightGold, bold = true)
                            SpatialText("本次跃迁预计获得：★ +${ui.pendingEpochCores} 跃迁星核（当前持有 ${ui.aetherCores}）", 15f, Color.White, bold = true)
                            SpatialText("• 永久加速：全局火力与巡逻产率大幅乘算跃升，解锁更高战斗倍速（最高 ×3.0）与开局折跃跳波。", 12f, SpatialPalette.TextSecondary, maxLines = 3)
                            SpatialText("• 仅重置：工坊 24 项基础数值等级（退回至多 1 个世界阶，不回 T1-1 坐牢）。", 12f, Color(0xFFFFC8A8), maxLines = 2)
                            SpatialText("• 100% 永久保留：全部 3D 结构件、构筑星图、12 件全局遗物、敌怪图鉴与晶屑！", 12f, SpatialPalette.MintPositive, bold = true, maxLines = 2)
                        }
                        SpatialPillButton(
                            text = if (canEpoch) "★ 确认纪元跃迁 (+${ui.pendingEpochCores} 星核)" else "需首通 T1-4 或本纪元累计 ≥650 零件",
                            onClick = { onAction(GameAction.ConfirmEpochAscend) },
                            enabled = canEpoch,
                            modifier = Modifier.fillMaxWidth(),
                            bgColor = SpatialPalette.BrassGold,
                            borderColor = SpatialPalette.BrightGold,
                            textColor = SpatialPalette.InkDark,
                            fontSizeSp = 15f,
                            cornerRadius = 18.dp,
                            verticalPadding = 12.dp,
                        )
                    }

                    // Right Card: Tier-2 Singularity (Unlocks at 140 lifetime cores ~Day 18-22)
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (ui.isSingularityUnlocked) Color(0x26B589FF) else Color(0x16FFFFFF))
                            .border(1.4.dp, if (ui.isSingularityUnlocked) SpatialPalette.ArcViolet else Color(0x30FFFFFF), RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpatialText("✦✦ 二级终局轮回 · 奇点重构", 16f, SpatialPalette.ArcViolet, bold = true)
                            if (ui.isSingularityUnlocked) {
                                SpatialText("本次重构预计获得：✦✦ +${ui.pendingSingularityPrisms} 奇点晶魄（持有 ${ui.singularityPrisms}）", 14.5f, Color.White, bold = true)
                                SpatialText("• 解锁「桌角 AI 自动选牌冲层」与「双星环终极体素塔体」外观，保留 25% 星核底蕴与全部遗物星图！", 12f, SpatialPalette.TextSecondary, maxLines = 4)
                            } else {
                                SpatialText("锁定中（地平线终局目标）", 14f, SpatialPalette.TextMuted, bold = true)
                                SpatialText("生涯累计获得 140 枚跃迁星核解锁（当前 ${ui.lifetimeAetherCores}/140）。重构后进入次月终局维度！", 12.5f, SpatialPalette.TextSecondary, maxLines = 4)
                                SpatialProgressBar(
                                    progress = (ui.lifetimeAetherCores / 140f).coerceIn(0f, 1f),
                                    fillColor = SpatialPalette.ArcViolet,
                                    modifier = Modifier.fillMaxWidth(),
                                    height = 8.dp,
                                )
                            }
                        }
                        SpatialPillButton(
                            text = if (canSing) "✦✦ 执行奇点重构 (+${ui.pendingSingularityPrisms} 晶魄)" else "累计星核达标后开启",
                            onClick = { onAction(GameAction.ConfirmSingularity) },
                            enabled = canSing,
                            modifier = Modifier.fillMaxWidth(),
                            bgColor = SpatialPalette.ArcViolet,
                            borderColor = Color.White,
                            textColor = SpatialPalette.InkDark,
                            fontSizeSp = 14.5f,
                            cornerRadius = 18.dp,
                            verticalPadding = 12.dp,
                        )
                    }
                }
            }
        }
    }
}
