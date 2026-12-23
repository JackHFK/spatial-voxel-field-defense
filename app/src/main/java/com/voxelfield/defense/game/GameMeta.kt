package com.voxelfield.defense.game

import android.content.Context
import java.util.Calendar
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class GameMode {
    HOME,
    TREE,
    RELICS,
    BESTIARY,
    BATTLE,
    WORKSHOP,
    DRAFT,
    AMBIENT,
    RESULT,
}

enum class RunMode(val label: String) {
    CAMPAIGN("主线推关"),
    DAILY_ENDLESS("每日无尽试炼"),
}

/** Progressive 6-step Spatial Checklist Tutorial (ending with Return to Battle) + permanent one-click skip. */
enum class TutorialStep(
    val index: Int,
    val title: String,
    val actionHint: String,
) {
    INTRO_HOME(0, "展开 3D 防线沙盘", "点击高亮「▶ 启动防线」"),
    FIRST_UPGRADE(1, "强化炮塔单发伤害", "点击右下高亮「⊕ 火力校准」"),
    FIRST_DRAFT(2, "完成首次波间构筑", "清完首波并选择 1 张构筑石板"),
    OPEN_WORKSHOP(3, "拆解中央塔进入工坊", "点击高亮「⚙ 工坊」或中央体素塔"),
    FIRST_PERM_UPGRADE(4, "永久强化塔体攻击", "点击工坊高亮「永久火力」"),
    RETURN_BATTLE(5, "返回战场检验战力", "点击左侧高亮「← 返回指挥战场」"),
    COMPLETE(6, "新手引导已完成", "");

    companion object {
        val checklistSteps: List<TutorialStep> = listOf(
            INTRO_HOME, FIRST_UPGRADE, FIRST_DRAFT, OPEN_WORKSHOP, FIRST_PERM_UPGRADE, RETURN_BATTLE,
        )
        fun fromIndex(idx: Int): TutorialStep = entries.firstOrNull { it.index == idx } ?: INTRO_HOME
    }
}

/** Debug-only stage presets (strictly gated behind BuildConfig.ENABLE_DEV_PRESETS). */
enum class DevPreset(val label: String) {
    NEW_PLAYER("新人教程"),
    DAY2_CORES("D2·三核星图"),
    DAY4_RELICS("D4·遗物日挑"),
    DAY6_EPOCH("D6·纪元跃迁"),
    DAY20_SINGULARITY("D20·奇点终局"),
}

enum class CoreType(
    val id: String,
    val label: String,
    val shortTag: String,
    val desc: String,
    val colorHex: Long,
    val r: Float,
    val g: Float,
    val b: Float,
) {
    FIRE("fire", "火核", "爆裂溅射", "命中爆裂溅射 + 余火灼烧，专克聚团与分裂母体", 0xFFFF7A3DL, 1.0f, 0.44f, 0.16f),
    ICE("ice", "冰核", "深寒碎裂", "深寒减速 + 三击冰屑碎裂，强制打断滑行与寒霜冲锋", 0xFF7FF2E2L, 0.44f, 0.94f, 0.88f),
    ARC("arc", "雷核", "连锁导流", "跨目标电弧跳转，300% 过载击破能量护盾", 0xFFB589FFL, 0.66f, 0.44f, 1.0f);

    companion object {
        fun fromId(id: String?): CoreType = entries.firstOrNull { it.id == id } ?: FIRE
    }
}

/** Ordered physically Top -> Mid -> Base -> Corner per UX design. */
enum class SegmentId(
    val id: String,
    val label: String,
    val shortLabel: String,
    val colorHex: Long,
    val specTitle: String,
    val specs: List<String>,
) {
    TOP("top", "上段 · 塔顶", "上段", 0xFFB589FFL, "元素主核（免费换装）", listOf("火核 · 爆裂", "冰核 · 碎裂", "雷核 · 连锁")),
    MID("mid", "中段 · 机芯", "中段", 0xFF5AE3DBL, "机芯专精（战前免费切换）", listOf("高频 · 密集快怪", "聚焦 · 破甲重装")),
    BASE("base", "下段 · 底座", "下段", 0xFFE8A555L, "底座专精（战前免费切换）", listOf("壁垒 · 护盾格挡", "滞留 · 截停减速")),
    HOPPER("hopper", "角落 · 收集箱", "角落", 0xFFFFD059L, "巡逻策略与仓储", listOf("稳健巡逻 (1.0×)", "高危突袭 (1.35×)"));
}

enum class InRunTab(val id: String, val label: String, val colorHex: Long) {
    MID("mid", "⚙ 机芯火力", 0xFF5AE3DBL),
    BASE("base", "🛡 底座防御", 0xFFE8A555L),
    ECON("econ", "◈ 战术经济", 0xFFC197FFL),
}

enum class BatchMult(val label: String, val count: Int) {
    X1("×1", 1),
    X5("×5", 5),
    X10("×10", 10),
    MAX("MAX", -1),
}

enum class RelicRarity(val label: String, val colorHex: Long) {
    RARE("精良", 0xFF5AE3DBL),
    EPIC("史诗", 0xFFB589FFL),
    ANCIENT("远古", 0xFFFFD059L),
}

data class ArenaSpec(
    val id: Int,
    val code: String,
    val name: String,
    val subtitle: String,
    val bossId: String,
    val bossName: String,
    val threatDirs: IntArray, // 0=North(-Z), 1=East(+X), 2=South(+Z), 3=West(-X)
    val groundR: Float,
    val groundG: Float,
    val groundB: Float,
    val ringR: Float,
    val ringG: Float,
    val ringB: Float,
    val accentHex: Long,
    val speedMul: Float,
    val tacticalHint: String,
)

data class UpgradeDef(
    val id: String,
    val tab: InRunTab,
    val icon: String,
    val name: String,
    val statLabel: String,
    val maxLevel: Int,
    val baseCost: Int,
    val growth: Float,
    val deltaText: String,
    val supportsBreakpoint: Boolean = false,
    val formatValue: (Int) -> String,
)

data class PermStatDef(
    val id: String,
    val segment: SegmentId,
    val name: String,
    val statLabel: String,
    val maxLevel: Int,
    val baseCost: Int,
    val growth: Float,
    val deltaText: String,
    val supportsBreakpoint: Boolean = false,
    val formatValue: (Int) -> String,
)

data class StructuralNodeDef(
    val id: String,
    val segment: SegmentId,
    val name: String,
    val desc: String,
    val cost: Int,
    val addonKey: String?,
)

enum class TreeBranch(val label: String, val colorHex: Long) {
    ROOT("塔芯原典", 0xFFFFFFFFL),
    ELEM("元素超频枝", 0xFFFF8A4CL),
    TACT("构筑特权枝", 0xFF5AE3DBL),
    IDLE("放置经济枝", 0xFFFFD059L),
}

data class SkillTreeNodeDef(
    val id: String,
    val parentId: String?,
    val branch: TreeBranch,
    val name: String,
    val shortName: String,
    val normX: Float,
    val normY: Float,
    val cost: Int,
    val ruleSummary: String,
    val effectSummary: String,
)

enum class DraftRarity(val label: String, val colorHex: Long, val weight: Int) {
    COMMON("普通", 0xFF8DD8E8L, 62),
    RARE("稀有", 0xFF5CE8A7L, 28),
    EPIC("史诗", 0xFFD29BFFL, 12),
    CURSED("契约", 0xFFFF6B7AL, 8),
    EVOLUTION("金色超频", 0xFFFFD059L, 20),
}

data class EvolutionDef(
    val id: String,
    val name: String,
    val comboText: String,
    val desc: String,
    val colorHex: Long,
    val requiredTreeNode: String,
    val icon: String = "✦",
    val coreAffinity: CoreType? = null,
)

data class DraftCardDef(
    val id: String,
    val segment: SegmentId,
    val badge: String,
    val title: String,
    val subtitle: String,
    val accentHex: Long,
    val icon: String = "✦",
    val rarity: DraftRarity = DraftRarity.COMMON,
    val maxStacks: Int = 5,
    val coreAffinity: CoreType? = null,
    val isEvolution: Boolean = false,
    val evolutionId: String? = null,
)

data class PickedDraftSnapshot(
    val card: DraftCardDef,
    val stacks: Int,
)

data class RelicDef(
    val id: String,
    val name: String,
    val icon: String,
    val rarity: RelicRarity,
    val unlockShards: Int,
    val upgradeBaseCost: Int,
    val maxLevel: Int,
    val gateLabel: String,
    val effectSummary: (Int) -> String,
    val lv5Breakthrough: String,
    val isGateMet: (MetaProfile) -> Boolean,
)

data class EnemyBestiaryDef(
    val id: String,
    val name: String,
    val icon: String,
    val isBoss: Boolean,
    val biomeTag: String,
    val accentHex: Long,
    val abilityTitle: String,
    val abilityDesc: String,
    val counterTip: String,
    val recommendedCore: CoreType?,
    val masteryKills: Int,
)

data class DailyMutatorDef(
    val id: String,
    val name: String,
    val arenaId: Int,
    val desc: String,
    val enemySpeedMul: Float = 1f,
    val enemyHpMul: Float = 1f,
    val goldMul: Float = 1f,
    val critDmgBonus: Float = 0f,
    val armorPenBonus: Float = 0f,
    val extraSwarm: Int = 0,
)

data class BreakpointProgress(
    val currentMult: Float,
    val prevThreshold: Int,
    val nextThreshold: Int,
    val nextMult: Float,
    val stepsFilled: Int,
    val stepsTotal: Int,
    val nearBreakthrough: Boolean,
)

data class BatchQuote(val count: Int, val cost: Int)

data class DailySettleDelta(
    val newlyClaimedWaves: List<Int>,
    val newlyClaimedKills: List<Int>,
    val shardsAwarded: Int,
    val partsAwarded: Int,
    val isNewWaveRecord: Boolean,
)

object GameCatalog {
    const val STAGE_MAX_WAVES = 30
    const val TUTORIAL_WALL_WAVE = 5

    val dailyWaveMilestones = listOf(5, 10, 15, 20, 25, 30, 40, 50, 65, 80, 100, 120, 140)
    val dailyKillMilestones = listOf(60 to 8, 150 to 12, 300 to 16, 500 to 22, 800 to 28, 1200 to 38)
    val stageMilestoneWaves = listOf(5, 10, 15, 20, 25, 30)

    /** Implicit Short-Cycle Breakpoint Multipliers (Lv.10 / 25 / 50 / 75 / 100+). */
    fun breakpointMult(level: Int, tuningRelicLv: Int = 0): Float {
        val bonus = 1f + 0.04f * tuningRelicLv
        var mult = 1f
        val thresholds = arrayOf(10 to 1.70f, 25 to 2.20f, 50 to 2.90f, 75 to 3.40f, 100 to 4.40f)
        for ((th, m) in thresholds) {
            if (level >= th) mult *= (m * bonus)
        }
        if (level >= 125) {
            val extra = (level - 100) / 25
            mult *= (2.15f * bonus).pow(extra)
        }
        return mult
    }

    fun crossesBreakpoint(fromLv: Int, toLv: Int, tuningRelicLv: Int = 0): Boolean =
        toLv > fromLv && breakpointMult(toLv, tuningRelicLv) > breakpointMult(fromLv, tuningRelicLv) + 0.01f

    fun breakpointProgress(level: Int, tuningRelicLv: Int = 0): BreakpointProgress {
        val ths = intArrayOf(0, 10, 25, 50, 75, 100, 125, 150, 175, 200)
        val mults = floatArrayOf(1f, 1.70f, 2.20f, 2.90f, 3.40f, 4.40f, 2.15f, 2.15f, 2.15f, 2.15f)
        var idx = 1
        while (idx < ths.lastIndex && level >= ths[idx]) idx++
        val prev = ths[idx - 1]
        val next = ths[idx]
        val span = max(1, next - prev)
        val filled = (level - prev).coerceIn(0, span)
        val pipsTotal = min(10, span)
        val pipsFilled = ((filled.toFloat() / span) * pipsTotal).roundToInt().coerceIn(0, pipsTotal)
        return BreakpointProgress(
            currentMult = breakpointMult(level, tuningRelicLv),
            prevThreshold = prev,
            nextThreshold = next,
            nextMult = mults[idx] * (1f + 0.04f * tuningRelicLv),
            stepsFilled = pipsFilled,
            stepsTotal = pipsTotal,
            nearBreakthrough = (next - level) in 1..2,
        )
    }

    /** Monotonic global stage index s = (tier - 1) * 4 + arenaId (0..39). */
    fun globalStageIndex(worldTier: Int, arenaId: Int): Int =
        (worldTier.coerceAtLeast(1) - 1) * arenas.size + arenaId.coerceIn(0, arenas.lastIndex)

    fun stageHpMultiplier(worldTier: Int, arenaId: Int): Float {
        val s = globalStageIndex(worldTier, arenaId)
        return 2.85f.pow(s) * 2.10f.pow(worldTier.coerceAtLeast(1) - 1)
    }

    fun stageBasePatrolRate(worldTier: Int, arenaId: Int): Float {
        val s = globalStageIndex(worldTier, arenaId)
        return 12f * 1.48f.pow(s)
    }

    fun worldTierName(tier: Int): String = when (tier) {
        1 -> "T1 · 初阶防线"
        2 -> "T2 · 护盾共生阶"
        3 -> "T3 · 分裂蚀刻阶"
        4 -> "T4 · 高压双词缀阶"
        else -> "T$tier · 深渊无尽阶"
    }

    fun worldTierAffixDesc(tier: Int): String = when (tier) {
        1 -> "标准防线 · 掌握三段拆塔与克制换核"
        2 -> "敌群混编棱镜护盾卫 · 推荐雷核连锁破盾"
        3 -> "重甲/母体触发分裂增殖 · 推荐火核灼烧殉爆"
        else -> "护盾共生 + 分裂增殖 + 电磁远射全混编高压"
    }

    val arenas: List<ArenaSpec> = listOf(
        ArenaSpec(
            id = 0, code = "01", name = "苔原前哨",
            subtitle = "四向围攻 · 铁甲龟与重甲先驱",
            bossId = "boss_vanguard", bossName = "重甲先驱",
            threatDirs = intArrayOf(0, 1, 2, 3),
            groundR = 0.24f, groundG = 0.34f, groundB = 0.12f,
            ringR = 0.39f, ringG = 0.44f, ringB = 0.25f,
            accentHex = 0xFFC2B27CL, speedMul = 1.0f,
            tacticalHint = "重甲偏折 -35% · 推荐中段「聚焦破甲」对抗举盾首领",
        ),
        ArenaSpec(
            id = 1, code = "02", name = "霜脊堤",
            subtitle = "东西高速冰道 · 霜刃滑行突袭",
            bossId = "boss_glacier", bossName = "苔原门卫",
            threatDirs = intArrayOf(1, 3),
            groundR = 0.28f, groundG = 0.36f, groundB = 0.41f,
            ringR = 0.45f, ringG = 0.66f, ringB = 0.74f,
            accentHex = 0xFFAEDCF0L, speedMul = 1.22f,
            tacticalHint = "冲刺敌受减速立陷 200% 失稳 · 强烈推荐「冰核 + 滞留圈」",
        ),
        ArenaSpec(
            id = 2, code = "03", name = "赤铜矿场",
            subtitle = "三向夹击 · 分裂母体与棱镜护盾",
            bossId = "boss_copper", bossName = "赤铜破阵者",
            threatDirs = intArrayOf(0, 1, 3),
            groundR = 0.42f, groundG = 0.29f, groundB = 0.20f,
            ringR = 0.68f, ringG = 0.47f, ringB = 0.26f,
            accentHex = 0xFFE6A15CL, speedMul = 1.08f,
            tacticalHint = "灼烧击杀分裂体直触殉爆 · 推荐「火核 / 熔岩焦土」清场",
        ),
        ArenaSpec(
            id = 3, code = "04", name = "断电机库",
            subtitle = "四角能量信标 · 远射炮与极性双炉",
            bossId = "boss_twin", bossName = "双炉行者",
            threatDirs = intArrayOf(0, 1, 2, 3),
            groundR = 0.19f, groundG = 0.28f, groundB = 0.27f,
            ringR = 0.30f, ringG = 0.64f, ringB = 0.60f,
            accentHex = 0xFF6CE5D8L, speedMul = 1.15f,
            tacticalHint = "首领 7s 切热甲/电盾双态 · 推荐「雷核 / 双核挂槽 + 射程」",
        ),
    )

    val inRunUpgrades: List<UpgradeDef> = listOf(
        // Mid (6)
        UpgradeDef("dmg", InRunTab.MID, "⊕", "火力校准", "单发伤害", 100, 22, 1.21f, "+5", supportsBreakpoint = true) {
            val v = (16 + it * 5) * breakpointMult(it)
            formatCompact(v)
        },
        UpgradeDef("rate", InRunTab.MID, "☼", "高频供弹", "攻击速度", 60, 26, 1.24f, "+0.20/s", supportsBreakpoint = true) {
            String.format("%.1f/s", (1.6f + it * 0.20f) * (1f + 0.15f * (it / 10)))
        },
        UpgradeDef("range", InRunTab.MID, "↔", "射程扩展", "攻击射程", 20, 30, 1.26f, "+2格") { "${34 + it * 2}格" },
        UpgradeDef("crit", InRunTab.MID, "✦", "暴击几率", "暴击概率", 25, 34, 1.25f, "+3%") { "${8 + it * 3}%" },
        UpgradeDef("critDmg", InRunTab.MID, "❖", "暴击倍率", "暴击伤害", 40, 38, 1.24f, "+0.2×", supportsBreakpoint = true) {
            String.format("%.1f×", (1.5f + it * 0.2f) * (1f + 0.20f * (it / 10)))
        },
        UpgradeDef("armorPen", InRunTab.MID, "▲", "重甲破防", "对甲增伤", 25, 40, 1.26f, "+14%") { "+${it * 14}%" },
        // Base (6)
        UpgradeDef("maxHp", InRunTab.BASE, "♥", "核心强化", "生命上限", 100, 20, 1.20f, "+22", supportsBreakpoint = true) {
            formatCompact((120 + it * 22) * breakpointMult(it))
        },
        UpgradeDef("shield", InRunTab.BASE, "◈", "壁垒护盾", "护盾层数", 15, 36, 1.34f, "+1层") { "${it}层" },
        UpgradeDef("stasisR", InRunTab.BASE, "◎", "滞留范围", "减速半径", 14, 28, 1.27f, "+2格") { "${15 + it * 2}格" },
        UpgradeDef("stasisP", InRunTab.BASE, "❄", "力场减速", "敌军移速", 18, 32, 1.25f, "-3%") { "-${24 + it * 3}%" },
        UpgradeDef("repair", InRunTab.BASE, "✚", "战后抢修", "每波回血", 25, 28, 1.24f, "+10/波") { "+${it * 10}/波" },
        UpgradeDef("thorns", InRunTab.BASE, "⚡", "近塔反震", "受击反伤", 50, 40, 1.24f, "+20伤", supportsBreakpoint = true) {
            formatCompact((it * 20f) * breakpointMult(it))
        },
        // Econ (6)
        UpgradeDef("goldKill", InRunTab.ECON, "◉", "击杀赏金", "击杀金晶", 30, 24, 1.26f, "+15%") { "+${it * 15}%" },
        UpgradeDef("interest", InRunTab.ECON, "%", "波次利息", "存金生息", 15, 45, 1.30f, "+4%") { "${it * 4}%" },
        UpgradeDef("freeUp", InRunTab.ECON, "★", "免费升格", "免费升级率", 20, 42, 1.28f, "+3%") { "${it * 3}%/波" },
        UpgradeDef("partDrop", InRunTab.ECON, "❖", "零件提纯", "零件掉率", 25, 50, 1.30f, "+10%") { "+${it * 10}%" },
        UpgradeDef("charge", InRunTab.ECON, "⚡", "脉冲充能", "充能速度", 20, 32, 1.25f, "+12%") { "+${it * 12}%" },
        UpgradeDef("overclk", InRunTab.ECON, "✧", "超频增幅", "超频威力", 15, 55, 1.32f, "+16%") { "+${it * 16}%" },
    )

    val permStats: List<PermStatDef> = listOf(
        // Top (6)
        PermStatDef("p_elem", SegmentId.TOP, "元素共鸣", "元素总伤", 150, 22, 1.145f, "+10%", supportsBreakpoint = true) {
            formatPct((1f + it * 0.10f) * breakpointMult(it) - 1f)
        },
        PermStatDef("p_fireA", SegmentId.TOP, "火核溅射", "溅射伤害", 50, 26, 1.18f, "+8%") { "+${it * 8}%" },
        PermStatDef("p_iceD", SegmentId.TOP, "冰核碎裂", "碎冰伤害", 50, 26, 1.18f, "+12%") { "+${it * 12}%" },
        PermStatDef("p_arcJ", SegmentId.TOP, "雷核导流", "链雷伤害", 50, 28, 1.18f, "+10%") { "+${it * 10}%" },
        PermStatDef("p_status", SegmentId.TOP, "异常时长", "异常持续", 30, 24, 1.19f, "+0.3s") { String.format("+%.1fs", it * 0.3f) },
        PermStatDef("p_evoP", SegmentId.TOP, "超频倍率", "超频伤害", 50, 40, 1.22f, "+18%", supportsBreakpoint = true) {
            formatPct((1f + it * 0.18f) * breakpointMult(it) - 1f)
        },
        // Mid (6)
        PermStatDef("p_atk", SegmentId.MID, "永久火力", "全局攻击", 200, 18, 1.14f, "+12%", supportsBreakpoint = true) {
            formatPct((1f + it * 0.12f) * breakpointMult(it) - 1f)
        },
        PermStatDef("p_aspd", SegmentId.MID, "供弹基速", "基础攻速", 120, 22, 1.15f, "+6%", supportsBreakpoint = true) {
            formatPct((1f + it * 0.06f) * (1f + 0.20f * (it / 10)) - 1f)
        },
        PermStatDef("p_rng", SegmentId.MID, "光学射程", "初始射程", 30, 28, 1.22f, "+1.5格") { String.format("+%.1f格", it * 1.5f) },
        PermStatDef("p_crit", SegmentId.MID, "校准暴击", "基础暴击", 35, 26, 1.20f, "+2%") { "${6 + it * 2}%" },
        PermStatDef("p_cdmg", SegmentId.MID, "暴击增幅", "暴击伤害", 100, 30, 1.17f, "+15%", supportsBreakpoint = true) {
            formatPct((1f + it * 0.15f) * breakpointMult(it) - 1f)
        },
        PermStatDef("p_elite", SegmentId.MID, "精英专攻", "精英首领伤", 80, 32, 1.18f, "+12%", supportsBreakpoint = true) {
            formatPct((1f + it * 0.12f) * breakpointMult(it) - 1f)
        },
        // Base (6)
        PermStatDef("p_hp", SegmentId.BASE, "基础生命", "生命上限", 150, 18, 1.14f, "+18", supportsBreakpoint = true) {
            formatCompact((120 + it * 18) * breakpointMult(it))
        },
        PermStatDef("p_armor", SegmentId.BASE, "漏怪减伤", "承伤减免", 35, 22, 1.20f, "+2%") { "${10 + it * 2}%" },
        PermStatDef("p_stasis", SegmentId.BASE, "滞留强效", "力场减速", 30, 25, 1.20f, "-2%") { "-${20 + it * 2}%" },
        PermStatDef("p_regen", SegmentId.BASE, "波间回血", "每波回血", 60, 24, 1.18f, "+4") { "+${4 + it * 4}" },
        PermStatDef("p_shCap", SegmentId.BASE, "护盾上限", "初始护盾", 12, 40, 1.32f, "+1层") { "${it}层" },
        PermStatDef("p_thorns", SegmentId.BASE, "底座反伤", "受击反伤", 80, 28, 1.18f, "+14", supportsBreakpoint = true) {
            formatCompact((it * 14f) * breakpointMult(it))
        },
        // Hopper (6)
        PermStatDef("p_rate", SegmentId.HOPPER, "巡逻产率", "挂机产率", 80, 20, 1.17f, "+12%/h", supportsBreakpoint = true) {
            formatPct((1f + it * 0.12f) * (1f + 0.25f * (it / 10)) - 1f)
        },
        PermStatDef("p_cap", SegmentId.HOPPER, "仓储时长", "离线上限", 14, 34, 1.28f, "+1h") { "${8 + it}h" },
        PermStatDef("p_startG", SegmentId.HOPPER, "开局金晶", "起始金晶", 50, 22, 1.18f, "+25") { "${60 + it * 25}" },
        PermStatDef("p_clearP", SegmentId.HOPPER, "结算零件", "通关零件", 60, 28, 1.19f, "+10%") { "+${it * 10}%" },
        PermStatDef("p_disc", SegmentId.HOPPER, "局内折扣", "升级费用", 18, 38, 1.26f, "-2%") { "-${it * 2}%" },
        PermStatDef("p_lucky", SegmentId.HOPPER, "双倍掉块", "双倍掉率", 25, 34, 1.23f, "+4%") { "${it * 4}%" },
    )

    val structuralNodes: List<StructuralNodeDef> = listOf(
        StructuralNodeDef("st_evo_license", SegmentId.TOP, "跨段超频许可", "解锁波间金色超频蓝图出现资格", 70, null),
        StructuralNodeDef("st_sub_core", SegmentId.TOP, "副核侧挂插槽", "塔顶外挂副元素核，触发双元素反应", 120, "subCoreOrb"),
        StructuralNodeDef("st_nova_pulse", SegmentId.TOP, "轻拍塔顶脉冲", "满充能轻拍塔顶释放全屏体素爆散波并打断首领招式", 65, null),
        StructuralNodeDef("st_twin_barrel", SegmentId.MID, "双联体素炮管", "3D 机芯升级为双联炮管，基础射速 +18%", 55, "twinBarrel"),
        StructuralNodeDef("st_drone_pod", SegmentId.MID, "伴飞微型浮游炮", "塔身旁长出 1 枚自动补刀的 3D 体素浮游炮", 90, "dronePod"),
        StructuralNodeDef("st_boss_lock", SegmentId.MID, "首领弱点雷达", "对精英与首领伤害永久 +28%，自动破除铁幕减伤", 75, null),
        StructuralNodeDef("st_barrier_rig", SegmentId.BASE, "壁垒力场环", "底座外挂 3D 护盾光环，每波初始护盾 +1", 45, "shieldRing"),
        StructuralNodeDef("st_stasis_coil", SegmentId.BASE, "滞留波纹柱", "近塔减速圈强化 + 截停冲刺怪触发失稳易伤", 60, "stasisPillars"),
        StructuralNodeDef("st_auto_mend", SegmentId.BASE, "纳米修补臂", "清波后自动修复 15% 受损底座生命", 80, null),
        StructuralNodeDef("st_cap_12h", SegmentId.HOPPER, "晶体扩容舱", "3D 玻璃收集箱离线仓储上限扩至 12 小时", 50, null),
        StructuralNodeDef("st_mutator_bay", SegmentId.HOPPER, "台框异变芯片槽", "首通战区与每日无尽获得额外 +20% 零件与晶屑", 85, null),
        StructuralNodeDef("st_trophy_rack", SegmentId.HOPPER, "首领雕像角座", "沙盘角座展示战利品，巡逻产率 +15%", 75, null),
    )

    val skillTreeNodes: List<SkillTreeNodeDef> = listOf(
        SkillTreeNodeDef("root", null, TreeBranch.ROOT, "塔芯原典", "原典", 0.50f, 0.50f, 0,
            "三段构筑核心根节点 · 展开三大流派星枝",
            "已激活：局内波间选牌按底座 / 机芯 / 塔顶分池抽取"),
        SkillTreeNodeDef("el_1", "root", TreeBranch.ELEM, "元素进阶牌池", "元素池", 0.30f, 0.37f, 40,
            "向波间选牌注入 6 张高阶火 / 冰 / 雷改招",
            "解锁：余火蔓延 / 极寒穿透 / 电弧过载 进入抽牌池"),
        SkillTreeNodeDef("el_2", "el_1", TreeBranch.ELEM, "超频·熔岩焦土", "熔岩", 0.13f, 0.18f, 60,
            "解锁金色跨段超频配方（火核 + 滞留力场）",
            "滞留圈击杀触发范围岩浆殉爆，专克分裂母体"),
        SkillTreeNodeDef("el_3", "el_1", TreeBranch.ELEM, "超频·碎冰风暴", "碎冰", 0.13f, 0.54f, 60,
            "解锁金色跨段超频配方（冰核 + 高频供弹）",
            "三击碎裂的冰屑自动二次弹射，专克滑行快怪"),
        SkillTreeNodeDef("el_4", "el_2", TreeBranch.ELEM, "副核双元素挂槽", "双核槽", 0.36f, 0.15f, 110,
            "塔顶开放第二元素副核挂槽，启用双元素热震",
            "同时搭载双元素核，通吃双炉行者双态与 300% 热震"),
        SkillTreeNodeDef("tk_1", "root", TreeBranch.TACT, "首波保底改招", "首波保底", 0.70f, 0.37f, 40,
            "首次选牌必出 1 张立即可触发的核心改招",
            "消除开局卡手，前 2 分钟必成形首个流派特征"),
        SkillTreeNodeDef("tk_2", "tk_1", TreeBranch.TACT, "波间免费重抽", "重抽+1", 0.87f, 0.18f, 55,
            "每局波间选牌获得 1 次免费刷新牌面机会",
            "大幅提升凑齐金色跨段超频配方的可控性"),
        SkillTreeNodeDef("tk_3", "tk_1", TreeBranch.TACT, "超频·特斯拉网", "电震网", 0.87f, 0.54f, 65,
            "解锁金色跨段超频配方（雷核 + 壁垒护盾）",
            "护盾受击或充能满时向最近 5 敌劈落破盾紫电链"),
        SkillTreeNodeDef("tk_4", "tk_2", TreeBranch.TACT, "选牌扩充·四选一", "四选一", 0.64f, 0.15f, 110,
            "弧形浮空选牌由 3 枚石板扩展为 4 枚石板",
            "每波多 1 张跨段联动候选项，后期构筑自由度翻倍"),
        SkillTreeNodeDef("ec_1", "root", TreeBranch.IDLE, "巡逻满仓提速", "巡逻提速", 0.50f, 0.70f, 40,
            "全战区伴随与离线巡逻每小时零件产率 +20%",
            "加速长线零件周转，挂机一夜可点亮多个星枝"),
        SkillTreeNodeDef("ec_2", "ec_1", TreeBranch.IDLE, "离线仓储 12 小时", "12h仓", 0.24f, 0.84f, 50,
            "3D 玻璃收集箱离线累计上限由 8h 扩至 12h",
            "跨夜 / 工作日离线不溢出，满仓回流更从容"),
        SkillTreeNodeDef("ec_3", "ec_1", TreeBranch.IDLE, "开局战术启动金", "开局金晶", 0.76f, 0.84f, 55,
            "每局出战开局自带 +120 本局金晶",
            "开局即可在前缘战术盘连点多级稳渡前期"),
        SkillTreeNodeDef("ec_4", "ec_2", TreeBranch.IDLE, "沙盘异变芯片槽", "异变芯片", 0.50f, 0.90f, 95,
            "已首通战区与每日试炼开放高倍掉落与稀有晶屑",
            "过关后旧战区常玩常新，强化全盘收集经济"),
    )

    val evolutions: List<EvolutionDef> = listOf(
        EvolutionDef("evo_lava", "熔岩焦土", "火核 + 底座·滞留力场", "滞留圈内击杀引发持续岩浆环与分裂体殉爆", 0xFFFF7A3DL, "el_2", icon = "🌋", coreAffinity = CoreType.FIRE),
        EvolutionDef("evo_shatter", "碎冰风暴", "冰核 + 机芯·高频供弹", "三击碎裂的冰屑自动二次弹射，截停冰道敌群", 0xFF7FF2E2L, "el_3", icon = "❆", coreAffinity = CoreType.ICE),
        EvolutionDef("evo_tesla", "特斯拉反震网", "雷核 + 底座·壁垒护盾", "护盾受击或充能满时向周围 5 敌劈落破盾紫电链", 0xFFB589FFL, "tk_3", icon = "⚡", coreAffinity = CoreType.ARC),
        EvolutionDef("evo_thermal", "热震脆裂（双核）", "主核 + 副核挂槽", "先冻结再爆裂触发 300% 脆裂斩杀与双炉克制", 0xFFFFD059L, "el_4", icon = "✦", coreAffinity = null),
        EvolutionDef("evo_starlance", "星轨穿透光矛", "机芯·射速 + 光学射程", "每第 4 发主炮发射贯穿全线的金色星轨光矛，无视护甲造成 260% 直线伤害", 0xFFFFE07DL, "tk_2", icon = "☄", coreAffinity = null),
        EvolutionDef("evo_singularity", "奇点引力坍缩", "脉冲终极 + 战术经济", "每击杀 16 敌或释放脉冲时在敌群中心引爆引力奇点，聚拢敌群并造成 300% 震爆", 0xFFE29BFFL, "ec_2", icon = "◉", coreAffinity = null),
    )

    /** 44 distinct base/rare/epic/cursed cards + 6 golden evolutions = 50 total roguelike cards! */
    val draftCardsCatalog: List<DraftCardDef> = listOf(
        // --- 火力弹道系 Ballistics & Multi-Shot (10) ---
        DraftCardDef("d_rapid", SegmentId.MID, "机芯 · 射速", "高频供弹模块", "射击频率 Lv+2 · 光学射程 Lv+1", 0xFF5AE3DBL, "⚙", DraftRarity.COMMON),
        DraftCardDef("d_crit", SegmentId.MID, "机芯 · 暴击", "弱点聚焦校准", "暴击几率 Lv+3 · 暴击倍率 Lv+2", 0xFF5AE3DBL, "🎯", DraftRarity.COMMON),
        DraftCardDef("d_pierce", SegmentId.MID, "机芯 · 破甲", "重甲穿甲弹芯", "火力校准 Lv+2 · 重甲与首领破防 +28%", 0xFF5AE3DBL, "🗡", DraftRarity.COMMON),
        DraftCardDef("d_sniper_far", SegmentId.MID, "机芯 · 狙击", "远距狙击光学镜", "射程 +4 格 · 目标越远伤害越高（最高 +45%）", 0xFF5AE3DBL, "🔭", DraftRarity.COMMON, maxStacks = 3),
        DraftCardDef("d_split_shot", SegmentId.MID, "机芯 · 齐射", "双联追踪分裂弹", "每次主炮额外发射 +1 枚追踪副弹（70% 伤害）", 0xFF5CE8A7L, "⑂", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_ricochet", SegmentId.MID, "机芯 · 弹射", "高能跳弹弹芯", "炮弹命中后向 24 格内邻敌弹射 +1 次（65% 伤害）", 0xFF5CE8A7L, "⤮", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_execute", SegmentId.MID, "机芯 · 处决", "残血斩杀协议", "非首领敌怪血量低于 22%（叠加+6%）直接一击斩杀", 0xFF5CE8A7L, "☠", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_ramp_combo", SegmentId.MID, "机芯 · 连击", "锁敌升温连击", "连续命中同一目标每发增伤 +18%（最高 +120%）", 0xFF5CE8A7L, "🔥", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_knockback", SegmentId.MID, "机芯 · 冲击", "重炮震退膛", "主炮命中将非首领敌怪震退 3.8 格并短暂迟滞", 0xFF5CE8A7L, "💥", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_crit_nova", SegmentId.MID, "机芯 · 史诗", "暴击超新星", "每次暴击引爆 15 格金色星芒震波（55% 暴击溅射）", 0xFFD29BFFL, "✹", DraftRarity.EPIC, maxStacks = 2),

        // --- 元素异变系 Elemental Mastery (10) ---
        DraftCardDef("d_fire", SegmentId.TOP, "上段 · 火核", "余火蔓延", "火核溅射半径 +25% · 灼烧延长 · 引燃分裂体殉爆", 0xFFFF7A3DL, "🜂", DraftRarity.COMMON, coreAffinity = CoreType.FIRE),
        DraftCardDef("d_fire_inferno", SegmentId.TOP, "上段 · 火核", "烈焰殉爆核", "灼烧敌怪死亡必引发 16 格烈焰殉爆（110% 伤害）", 0xFFFF7A3DL, "🌋", DraftRarity.RARE, maxStacks = 3, coreAffinity = CoreType.FIRE),
        DraftCardDef("d_fire_scorch", SegmentId.TOP, "上段 · 史诗", "熔火增幅炉", "灼烧伤害 +90% · 对灼烧目标直击伤害额外 +25%", 0xFFFF7A3DL, "☀", DraftRarity.EPIC, maxStacks = 2, coreAffinity = CoreType.FIRE),
        DraftCardDef("d_ice", SegmentId.TOP, "上段 · 冰核", "极寒穿透", "冰屑碎裂范围扩大 · 冲刺失稳加深 · 火力 Lv+2", 0xFF7FF2E2L, "❄", DraftRarity.COMMON, coreAffinity = CoreType.ICE),
        DraftCardDef("d_ice_brittle", SegmentId.TOP, "上段 · 冰核", "零度脆化棱镜", "受减速/冰冻敌怪承受的全部伤害额外 +32%", 0xFF7FF2E2L, "💎", DraftRarity.RARE, maxStacks = 3, coreAffinity = CoreType.ICE),
        DraftCardDef("d_ice_nova", SegmentId.TOP, "上段 · 史诗", "寒潮冰环", "冰核三击碎裂释放 20 格深寒冰环并短冻结 0.8s", 0xFF7FF2E2L, "❆", DraftRarity.EPIC, maxStacks = 2, coreAffinity = CoreType.ICE),
        DraftCardDef("d_arc", SegmentId.TOP, "上段 · 雷核", "电弧过载", "连锁跳转 +2 目标 · 破盾过载效率提升", 0xFFB589FFL, "⚡", DraftRarity.COMMON, coreAffinity = CoreType.ARC),
        DraftCardDef("d_arc_stun", SegmentId.TOP, "上段 · 雷核", "高压麻痹线圈", "电弧命中 26% 概率麻痹眩晕 0.7s，打断敌方招式", 0xFFB589FFL, "🌩", DraftRarity.RARE, maxStacks = 3, coreAffinity = CoreType.ARC),
        DraftCardDef("d_arc_overload", SegmentId.TOP, "上段 · 史诗", "磁暴破盾芯", "击破敌方护盾触发 18 格雷暴震波（180% 伤害）", 0xFFB589FFL, "⚛", DraftRarity.EPIC, maxStacks = 2, coreAffinity = CoreType.ARC),
        DraftCardDef("d_elem_prism", SegmentId.TOP, "上段 · 史诗", "全频元素谐振", "全元素直击与异常伤害 +28% · 超频 Lv+2 · 异常 +1s", 0xFFD29BFFL, "🌈", DraftRarity.EPIC, maxStacks = 3),

        // --- 防线壁垒系 Defense & Control (8) ---
        DraftCardDef("d_stasis", SegmentId.BASE, "底座 · 滞留", "滞留力场扩张", "近塔减速区 +4 格 · 减速加深 · 截停滑行冲锋", 0xFFE8A555L, "🌀", DraftRarity.COMMON),
        DraftCardDef("d_barrier", SegmentId.BASE, "底座 · 壁垒", "壁垒护盾层", "立刻补充 +2 层护盾 · 核心生命 Lv+2", 0xFFE8A555L, "🛡", DraftRarity.COMMON),
        DraftCardDef("d_thorns", SegmentId.BASE, "底座 · 反震", "脉冲反震甲", "漏怪反震 Lv+2 · 战后抢修强化", 0xFFE8A555L, "✴", DraftRarity.COMMON),
        DraftCardDef("d_regen_hull", SegmentId.BASE, "底座 · 修复", "纳米自愈装甲", "战后回血 Lv+2 · 立即恢复 30% 最大生命", 0xFFE8A555L, "💚", DraftRarity.COMMON),
        DraftCardDef("d_chrono_freeze", SegmentId.BASE, "底座 · 控制", "近塔时空凝滞", "进入 14 格内的敌怪每 3.5s 被时空脉动震晕 0.65s", 0xFF5CE8A7L, "⏳", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_lifesteal", SegmentId.BASE, "底座 · 汲血", "汲血修复芯", "每击杀 5 名敌怪自动修复塔体 3% 最大生命", 0xFF5CE8A7L, "🩸", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_shield_burst", SegmentId.BASE, "底座 · 史诗", "护盾破防震波", "护盾每次格挡伤害释放 26 格震波，击退并重创敌群", 0xFFD29BFFL, "💠", DraftRarity.EPIC, maxStacks = 2),
        DraftCardDef("d_aegis_last", SegmentId.BASE, "底座 · 史诗", "绝境圣盾协议", "塔血跌破 35% 立刻生成 +3 护盾并击退近敌（每 5 波刷新）", 0xFFD29BFFL, "👑", DraftRarity.EPIC, maxStacks = 2),

        // --- 脉冲终极系 Nova Pulse & Active Power (6) ---
        DraftCardDef("d_pulse_charge", SegmentId.TOP, "脉冲 · 充能", "聚能加速电容", "大招充能速度 +35% · 立刻获得 +35% 脉冲能量", 0xFF5AE3DBL, "🔋", DraftRarity.COMMON),
        DraftCardDef("d_wave_surge", SegmentId.MID, "脉冲 · 涌能", "清波涌能潮", "清波回复 +25% 脉冲能量 · 新波前 4s 射速 +30%", 0xFF5AE3DBL, "🌊", DraftRarity.COMMON, maxStacks = 3),
        DraftCardDef("d_pulse_overdrive", SegmentId.TOP, "脉冲 · 过载", "超载脉冲波", "大招必杀名额 +4 · 释放附带全屏 180% 震荡波", 0xFF5CE8A7L, "☄", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_pulse_boss", SegmentId.TOP, "脉冲 · 破势", "破势首领震慑", "大招对首领额外削减 16% 最大生命并延长失稳", 0xFF5CE8A7L, "⚔", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_crit_charge", SegmentId.MID, "脉冲 · 回路", "暴击蓄能回路", "每次暴击额外回复 +3.5% 大招脉冲充能", 0xFF5CE8A7L, "✧", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_pulse_frenzy", SegmentId.TOP, "脉冲 · 史诗", "余波狂潮过载", "释放大招后 5.5s 内射速 +65% 且炮火必定暴击！", 0xFFD29BFFL, "⚡", DraftRarity.EPIC, maxStacks = 2),

        // --- 战术经济系 Economy & Utility (6) ---
        DraftCardDef("d_econ", SegmentId.HOPPER, "战术 · 经济", "战地熔炉", "立刻获得 +160 金晶 · 击杀赏金 +20%", 0xFFFFD059L, "◈", DraftRarity.COMMON),
        DraftCardDef("d_supply_crate", SegmentId.HOPPER, "战术 · 补给", "前线紧急补给", "立刻回满核心生命 · +1 层护盾 · +100 金晶", 0xFFFFD059L, "📦", DraftRarity.COMMON),
        DraftCardDef("d_vault_interest", SegmentId.HOPPER, "战术 · 复利", "复利金库芯", "波次利息 Lv+3 · 立刻获得 +120 金晶", 0xFF5CE8A7L, "💰", DraftRarity.RARE),
        DraftCardDef("d_blueprint_drop", SegmentId.HOPPER, "战术 · 蓝图", "天降蓝图箱", "免费升格 Lv+3 · 立刻随机免费提升 2 项局内等级", 0xFF5CE8A7L, "📐", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_parts_salvage", SegmentId.HOPPER, "战术 · 精炼", "战地零件精炼", "立刻获得 +18 永久零件 · 本局每清 3 波再获 +8 零件", 0xFF5CE8A7L, "❖", DraftRarity.RARE, maxStacks = 3),
        DraftCardDef("d_bounty_hunter", SegmentId.HOPPER, "战术 · 史诗", "精英猎金协议", "击杀重甲/精英/首领金晶赏金 +100% 且掉永久零件", 0xFFD29BFFL, "🏆", DraftRarity.EPIC, maxStacks = 2),

        // --- 高风险契约系 High-Risk Cursed Pacts (4) ---
        DraftCardDef("d_pact_glass", SegmentId.MID, "✦ 契约 · 狂暴", "玻璃大炮契约", "最终伤害 +55% · 代价：最大生命上限 -20%", 0xFFFF6B7AL, "🩸", DraftRarity.CURSED, maxStacks = 2),
        DraftCardDef("d_pact_berserk", SegmentId.MID, "✦ 契约 · 狂战", "狂战超频契约", "射速 +45% · 暴击率 +12% · 代价：射程 -4 格", 0xFFFF6B7AL, "⚔", DraftRarity.CURSED, maxStacks = 2),
        DraftCardDef("d_pact_greed", SegmentId.HOPPER, "✦ 契约 · 贪婪", "贪婪熔炉契约", "立刻 +280 金晶 · 赏金 +50% · 代价：敌速 +12%", 0xFFFF6B7AL, "💎", DraftRarity.CURSED, maxStacks = 2),
        DraftCardDef("d_pact_bloodcrit", SegmentId.TOP, "✦ 契约 · 绝命", "绝命暴伤契约", "暴击率 +20% · 暴伤 +0.9× · 代价：清空当前护盾", 0xFFFF6B7AL, "☠", DraftRarity.CURSED, maxStacks = 2),
    )

    /** 12 Collectible Global Relics (persist across Epoch Ascend & Singularity!). */
    val relics: List<RelicDef> = listOf(
        // Rare (4) — Day 3–6
        RelicDef("rel_furnace", "熔炉核心碎片", "🜂", RelicRarity.RARE, 50, 28, 10, "遗物展台开放即可合成",
            { "全局基础火力 +${it * 16}%" }, "Lv.5 溅射半径 +15%", { true }),
        RelicDef("rel_hourglass", "黄铜沙漏", "⏳", RelicRarity.RARE, 80, 32, 10, "遗物展台开放即可合成",
            { "全局巡逻产率 +${it * 12}%" }, "Lv.5 离线仓储上限 +2h", { true }),
        RelicDef("rel_monolith", "黑曜石界碑", "⬟", RelicRarity.RARE, 115, 34, 10, "遗物展台开放即可合成",
            { "全局核心生命 +${it * 18}%" }, "Lv.5 每 10 波自动补 1 层护盾", { true }),
        RelicDef("rel_tuning", "谐振音叉", "✧", RelicRarity.RARE, 160, 40, 10, "遗物展台开放即可合成",
            { "全局阶跃倍率额外 +${it * 4}%" }, "Lv.5 突破阶跃触发清屏脉冲", { true }),
        // Epic (4) — Day 7–18
        RelicDef("rel_prism_scope", "棱镜瞄准镜", "◈", RelicRarity.EPIC, 240, 52, 10, "需解锁 T2 或日挑达 W35",
            { "全局暴击倍率 +${it * 20}%" }, "Lv.5 暴击几率额外 +6%",
            { it.highestWorldTier >= 2 || it.bestDailyWaveEver >= 35 }),
        RelicDef("rel_frost_compass", "永冻罗盘", "❄", RelicRarity.EPIC, 340, 58, 10, "需完成 1 次纪元跃迁",
            { "异常时长 +${it * 10}% · 减速加深" }, "Lv.5 冰冻碎裂伤害 +35%",
            { it.epochCount >= 1 }),
        RelicDef("rel_star_funnel", "星尘漏斗", "☄", RelicRarity.EPIC, 460, 64, 10, "需完成 1 次纪元跃迁",
            { "纪元跃迁星核收益 +${it * 9}%" }, "Lv.5 跃迁开局零件翻倍",
            { it.epochCount >= 1 }),
        RelicDef("rel_abacus", "黄金算盘", "❖", RelicRarity.EPIC, 620, 72, 10, "需每日无尽达 W50",
            { "局内击杀赏金与利息 +${it * 15}%" }, "Lv.5 免费升格概率 +4%",
            { it.bestDailyWaveEver >= 50 || it.epochCount >= 2 }),
        // Ancient (4) — Day 19–38+
        RelicDef("rel_twin_gear", "双子精密齿轮", "⚙", RelicRarity.ANCIENT, 850, 95, 10, "需解锁 T3 且日挑达 W70",
            { "全局射速 +${it * 8}% · 免费升格增效" }, "Lv.5 概率触发双连升格",
            { it.highestWorldTier >= 3 && it.bestDailyWaveEver >= 70 }),
        RelicDef("rel_chronowatch", "时空怀表", "⏱", RelicRarity.ANCIENT, 1200, 110, 10, "需完成 1 次奇点重构",
            { "开局折跃跳波 +${it * 2} 波" }, "Lv.5 战斗倍速上限升至 ×3.5",
            { it.singularityCount >= 1 }),
        RelicDef("rel_resonance", "元素共鸣棱柱", "✦", RelicRarity.ANCIENT, 1650, 130, 10, "需完成 1 次奇点重构",
            { "跨段超频与双元素伤害 +${it * 25}%" }, "Lv.5 选牌高概率出现双金超频",
            { it.singularityCount >= 1 }),
        RelicDef("rel_void_crown", "虚空王冠", "♛", RelicRarity.ANCIENT, 2200, 160, 10, "需二次奇点或日挑达 W115",
            { "全维度最终战力与产率 +${it * 14}%" }, "Lv.5 解锁台框终极鎏金星辉",
            { it.singularityCount >= 2 || it.bestDailyWaveEver >= 115 }),
    )

    /** 12 Bestiary Entries: 8 Tactical Enemies + 4 Biome Bosses. */
    val bestiary: List<EnemyBestiaryDef> = listOf(
        EnemyBestiaryDef("scuttler", "苔原跃行蛛", "🕷", false, "01 苔原前哨", 0xFFE87A48L,
            "集群跃进", "成群结队加速逼近中央塔，近塔前移速略增。",
            "高频供弹或滞留减速圈即可成片拦截。", null, 40),
        EnemyBestiaryDef("armored", "重装铁甲龟", "🛡", false, "01 苔原前哨", 0xFF9EA8A0L,
            "重甲偏折 (-35%)", "背部暗铁甲板偏折非穿甲攻击，受击迸发灰白火花。",
            "中段切换「聚焦专精」或升级局内「重甲破防」直接无视减伤！", null, 40),
        EnemyBestiaryDef("brute", "裂岩攻城兽", "🪨", false, "01 苔原前哨", 0xFFA478D8L,
            "震地撞击 (2× 塔伤)", "高血重型巨傀，触塔造成双倍伤害（可被护盾完整吸收）。",
            "底座装配「壁垒护盾」吸收撞击，或提前聚焦集火点杀。", null, 40),
        EnemyBestiaryDef("skater", "霜刃滑行者", "❄", false, "02 霜脊堤", 0xFF7FF2E2L,
            "惯性急滑 / 失稳易伤", "每 3s 触发 1.6× 高速冰道冲刺；受减速或踏入滞留圈立刻急刹并陷入 200% 易伤！",
            "上段免费换装「冰核 · 深寒碎裂」并开启底座滞留圈，专克冲刺怪！", CoreType.ICE, 40),
        EnemyBestiaryDef("shielder", "棱镜护盾卫", "◈", false, "03 赤铜 / T2+", 0xFFB589FFL,
            "共生偏折罩", "自带旋转光盾减伤 45%，并庇护 14 格内友军减伤 25%。",
            "上段换装「雷核 · 连锁导流」，电弧造成 300% 过载破盾并麻痹周围敌群！", CoreType.ARC, 40),
        EnemyBestiaryDef("splitter", "赤铜分裂母体", "🜂", false, "03 赤铜 / T3+", 0xFFFF8844L,
            "核裂增殖 / 灼烧殉爆", "死亡时爆裂出 3 只高速裂变微体；若处于灼烧状态死亡则直接引燃子体连环殉爆！",
            "上段换装「火核 · 爆裂溅射」或凑出「熔岩焦土」，一炮连同子体瞬间清空！", CoreType.FIRE, 40),
        EnemyBestiaryDef("sniper", "电磁干扰炮", "⚡", false, "04 断电机库", 0xFF5AE3DBL,
            "蓄能远程激光", "停驻 32 格远端每 4.2s 发射可见青绿激光束远程消耗塔盾与生命。",
            "升级「光学射程」、装「伴飞浮游炮」或用满充能塔顶脉冲远程清边！", CoreType.ARC, 40),
        EnemyBestiaryDef("mite", "裂变微体", "✦", false, "母体/首领衍生", 0xFFFFB24AL,
            "极速蜂拥", "血量薄但速度极快的微型体素簇，易贴脸耗盾。",
            "火核溅射、冰屑碎裂或底座近塔反震甲均可瞬间清扫。", CoreType.FIRE, 40),
        // 4 Biome Bosses
        EnemyBestiaryDef("boss_vanguard", "重甲先驱", "👑", true, "01 苔原 W30 首领", 0xFFE8A555L,
            "铁幕举盾 & 重装号角", "每 6s 展开 3s 旋转铁盾减伤 55%（受穿甲/雷核可打断），周期召唤铁甲龟护航。",
            "中段切聚焦破甲，保留塔顶脉冲在举盾空窗期全力爆发！", CoreType.ARC, 1),
        EnemyBestiaryDef("boss_glacier", "苔原门卫", "👑", true, "02 霜脊 W30 首领", 0xFF7FF2E2L,
            "寒霜冲锋 & 冰棱干扰", "白光蓄力 1.5s 后高速冲塔，被冰核三击或滞留圈截停即陷入 250% 弱点失稳！",
            "务必换装「冰核」配滞留圈截停冲锋，失稳期间伤害翻倍！", CoreType.ICE, 1),
        EnemyBestiaryDef("boss_copper", "赤铜破阵者", "👑", true, "03 赤铜 W30 首领", 0xFFFF7A3DL,
            "矿脉抛射 & 过热熔核", "每 5s 抛出裂变微体；半血后周期生盾，受火核灼烧/热震会触发「炉心过载」额外扣 8% 血！",
            "火核爆裂清子体 + 持续灼烧触发炉心过载，有熔岩焦土更佳！", CoreType.FIRE, 1),
        EnemyBestiaryDef("boss_twin", "双炉行者", "👑", true, "04 机库 W30 终极首领", 0xFFD29BFFL,
            "热甲/电盾极性切换 & 轨道炮", "每 7s 在热能重甲（橙红·弱冰/穿甲）与电弧护盾（青紫·弱雷）间切换，蓄能 2s 射出双束轨道炮。",
            "装配「副核双元素挂槽」通吃双态，蓄能轨道炮时轻拍塔顶脉冲强行打断反噬！", CoreType.ARC, 1),
    )

    val dailyMutators: List<DailyMutatorDef> = listOf(
        DailyMutatorDef("dm_frost", "极速冰潮", 1, "敌怪移速 +25%，但全局暴击倍率额外 +0.6×", enemySpeedMul = 1.25f, critDmgBonus = 0.6f),
        DailyMutatorDef("dm_iron", "重甲铁幕", 0, "敌怪生命 +20% 且重甲居多，重甲破防效果额外 +35%", enemyHpMul = 1.20f, armorPenBonus = 0.35f),
        DailyMutatorDef("dm_gold", "金晶狂潮", 2, "每波敌群数量 +3，击杀赏金翻倍（2.0×）", goldMul = 2.0f, extraSwarm = 3),
        DailyMutatorDef("dm_volt", "高压电弧", 3, "敌怪生命 +15% · 移速 +15%，赏金 +50% · 破甲 +25%", enemyHpMul = 1.15f, enemySpeedMul = 1.15f, goldMul = 1.5f, armorPenBonus = 0.25f),
        DailyMutatorDef("dm_swarm", "裂变狂潮", 2, "每波敌群数量 +4，暴击伤害 +0.5× · 赏金 +40%", extraSwarm = 4, critDmgBonus = 0.5f, goldMul = 1.4f),
        DailyMutatorDef("dm_glacier", "寒渊试炼", 1, "敌速 +30% · 血量 +10%，暴击伤害 +0.8×", enemySpeedMul = 1.30f, enemyHpMul = 1.10f, critDmgBonus = 0.8f),
        DailyMutatorDef("dm_overdrive", "双炉超频", 3, "全敌混编（+20% 血），赏金 1.8× · 暴伤 +0.7×", enemyHpMul = 1.20f, goldMul = 1.8f, critDmgBonus = 0.7f),
    )

    fun todayKey(): String {
        val c = Calendar.getInstance()
        return "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun dailyMutatorFor(dayKey: String): DailyMutatorDef {
        val hash = dayKey.fold(0) { acc, ch -> (acc * 31 + ch.code) and 0x7fffffff }
        return dailyMutators[hash % dailyMutators.size]
    }

    const val MAX_SAFE_CURRENCY = 999_999_999
    private const val MAX_SINGLE_COST = 999_999_999L

    fun calcBatch(lvl: Int, maxLvl: Int, baseCost: Int, growth: Float, mult: BatchMult, currency: Int, discountPct: Float = 0f): BatchQuote {
        val remain = max(0, maxLvl - lvl)
        if (remain <= 0) return BatchQuote(0, 0)
        val disc = (1.0 - discountPct.coerceIn(0f, 0.45f).toDouble())
        fun costAt(lv: Int): Long {
            val raw = baseCost.toDouble() * growth.toDouble().pow(lv.toDouble()) * disc
            if (!raw.isFinite() || raw >= MAX_SINGLE_COST.toDouble()) return MAX_SINGLE_COST
            return max(1L, raw.roundToInt().toLong().coerceAtMost(MAX_SINGLE_COST))
        }
        val limit = if (mult == BatchMult.MAX) remain else min(mult.count, remain)
        val budget = currency.coerceAtLeast(0).toLong()
        var total = 0L
        var bought = 0
        for (i in 0 until limit) {
            val c = costAt(lvl + i)
            if (mult == BatchMult.MAX && bought > 0 && total + c > budget) break
            total = (total + c).coerceAtMost(MAX_SINGLE_COST)
            bought++
            if (total >= MAX_SINGLE_COST && mult == BatchMult.MAX) break
        }
        if (mult == BatchMult.MAX && total > budget) return BatchQuote(1, costAt(lvl).toInt())
        return BatchQuote(bought, total.toInt())
    }

    fun relicUpgradeCost(def: RelicDef, curLevel: Int): Int {
        if (curLevel <= 0) return def.unlockShards
        val raw = def.upgradeBaseCost.toDouble() * 1.42.pow((curLevel - 1).toDouble())
        if (!raw.isFinite()) return MAX_SAFE_CURRENCY
        return raw.roundToInt().coerceIn(1, MAX_SAFE_CURRENCY)
    }

    fun isTreeNodeVisible(node: SkillTreeNodeDef, unlocked: Set<String>): Boolean {
        val p = node.parentId ?: return true
        return p in unlocked
    }

    fun formatCompact(v: Float): String = when {
        v >= 1_000_000f -> String.format("%.2fM", v / 1_000_000f)
        v >= 10_000f -> String.format("%.1fK", v / 1_000f)
        v >= 1_000f -> String.format("%.2fK", v / 1_000f)
        else -> v.roundToInt().toString()
    }

    fun formatPct(ratio: Float): String {
        val pct = ratio * 100f
        return if (pct >= 1000f) "+${formatCompact(pct)}%" else "+${pct.roundToInt()}%"
    }

    fun buildDraftPool(
        core: CoreType,
        unlockedTree: Set<String>,
        activeEvolutions: Set<String>,
        count: Int,
        seed: Int,
        allowEvolutions: Boolean = true,
        pickedStacks: Map<String, Int> = emptyMap(),
        wave: Int = 3,
        dualCoreUnlocked: Boolean = false,
        doubleEvoChance: Boolean = false,
    ): List<DraftCardDef> {
        val subCore = when (core) {
            CoreType.FIRE -> CoreType.ICE
            CoreType.ICE -> CoreType.FIRE
            CoreType.ARC -> CoreType.FIRE
        }
        val eligibleCards = draftCardsCatalog.filter { card ->
            val stacks = pickedStacks[card.id] ?: 0
            val underCap = stacks < card.maxStacks
            val coreOk = card.coreAffinity == null || card.coreAffinity == core || (dualCoreUnlocked && card.coreAffinity == subCore)
            underCap && coreOk
        }

        val evoCards = if (!allowEvolutions) emptyList() else evolutions
            .filter { it.requiredTreeNode in unlockedTree && it.id !in activeEvolutions }
            .sortedByDescending { if (it.coreAffinity == core) 2 else if (it.coreAffinity == null) 1 else 0 }
            .map {
                DraftCardDef(
                    id = "d_${it.id}",
                    segment = SegmentId.TOP,
                    badge = "✦ 金色跨段超频",
                    title = it.name,
                    subtitle = "${it.comboText} · ${it.desc}",
                    accentHex = it.colorHex,
                    icon = it.icon,
                    rarity = DraftRarity.EVOLUTION,
                    maxStacks = 1,
                    coreAffinity = it.coreAffinity,
                    isEvolution = true,
                    evolutionId = it.id,
                )
            }

        var rngState = (seed.toLong() * 1_664_525L + 1_013_904_223L + wave * 97L) and 0x7fffffffL
        fun nextInt(bound: Int): Int {
            if (bound <= 1) return 0
            rngState = (rngState * 1_103_515_245L + 12_345L) and 0x7fffffffL
            return (rngState % bound.toLong()).toInt()
        }

        fun cardWeight(c: DraftCardDef, usedSegments: Set<SegmentId>): Int {
            var w = c.rarity.weight
            // Gently ramp Rare/Epic/Cursed odds as waves climb!
            if (c.rarity == DraftRarity.RARE) w += min(18, wave)
            if (c.rarity == DraftRarity.EPIC) w += min(16, wave / 2)
            if (c.rarity == DraftRarity.CURSED) w += if (wave >= 6) 8 else 0
            // Boost current core cards slightly so elemental build identity shines!
            if (c.coreAffinity == core) w = (w * 1.45f).roundToInt()
            // Favor segment diversity within one 3/4-card draw!
            if (c.segment !in usedSegments) w = (w * 1.65f).roundToInt()
            return w.coerceAtLeast(1)
        }

        val picked = ArrayList<DraftCardDef>(count)
        val pickedIds = HashSet<String>()
        val usedSegments = HashSet<SegmentId>()

        // 1. Inject 1 (or 2 with Lv.5 Resonance Relic) unlocked Golden Evolution!
        if (evoCards.isNotEmpty()) {
            val evoSlots = if (doubleEvoChance && evoCards.size >= 2 && count >= 4) 2 else 1
            for (k in 0 until evoSlots) {
                val chosenEvo = if (k == 0) {
                    // Strongly prioritize matching-core evolution if available, else cycle deterministically
                    if (evoCards[0].coreAffinity == core) evoCards[0] else evoCards[nextInt(evoCards.size)]
                } else {
                    evoCards.firstOrNull { it.id !in pickedIds } ?: break
                }
                picked.add(chosenEvo)
                pickedIds.add(chosenEvo.id)
                usedSegments.add(chosenEvo.segment)
            }
        }

        // 2. Weighted unique draws from the rich 44-card pool!
        val remaining = eligibleCards.filter { it.id !in pickedIds }.toMutableList()
        while (picked.size < count && remaining.isNotEmpty()) {
            var totalW = 0
            for (c in remaining) totalW += cardWeight(c, usedSegments)
            var roll = nextInt(totalW)
            var chosenIdx = 0
            for (i in remaining.indices) {
                roll -= cardWeight(remaining[i], usedSegments)
                if (roll < 0) {
                    chosenIdx = i
                    break
                }
            }
            val chosen = remaining.removeAt(chosenIdx)
            picked.add(chosen)
            pickedIds.add(chosen.id)
            usedSegments.add(chosen.segment)
        }

        // 3. Fallback safety if all capped
        if (picked.size < count) {
            for (c in draftCardsCatalog) {
                if (picked.size >= count) break
                if (c.id !in pickedIds) {
                    picked.add(c)
                    pickedIds.add(c.id)
                }
            }
        }

        // Place evolution nicely at center slot (index 1) for visual drama when 3+ cards!
        val evoIdx = picked.indexOfFirst { it.isEvolution }
        if (evoIdx >= 0 && picked.size >= 3 && evoIdx != 1) {
            val tmp = picked[1]
            picked[1] = picked[evoIdx]
            picked[evoIdx] = tmp
        }
        return picked.take(count)
    }
}

/** Persistent player meta state with Pressure -> Unlock -> Catharsis progressive disclosure,
 *  Relic Vault, Daily Endless incremental ledger, Bestiary, and Dual-Layer Prestige. */
data class MetaProfile(
    // Core economy & campaign
    var parts: Int = 0,
    var epochPartsEarned: Int = 0,
    var relicShards: Int = 0,
    var aetherCores: Int = 0,
    var lifetimeAetherCores: Int = 0,
    var singularityPrisms: Int = 0,
    var epochCount: Int = 0,
    var singularityCount: Int = 0,
    var worldTier: Int = 1,
    var highestWorldTier: Int = 1,
    var arenaId: Int = 0,
    var clearedStages: MutableSet<Int> = mutableSetOf(), // globalStageIndex values cleared!
    var claimedStageMilestones: MutableSet<String> = mutableSetOf(), // "s_w" e.g. "0_10"
    var battleSpeedIndex: Int = 0, // 0=1.0x, 1=1.5x, 2=2.0x, 3=3.0x
    var ambientAutoDraft: Boolean = false,
    var autoCastPulse: Boolean = false,
    var pinnedUpgradeIds: MutableList<String> = mutableListOf("dmg", "rate", "range"),

    // FTUE & progressive disclosure telemetry
    var tutorialStep: TutorialStep = TutorialStep.INTRO_HOME,
    var highestCampaignWave: Int = 0,
    var totalRuns: Int = 0,

    // Tower configuration
    var coreType: CoreType = CoreType.FIRE,
    var selectedSpecs: MutableMap<SegmentId, Int> = mutableMapOf(
        SegmentId.TOP to 0,
        SegmentId.MID to 0,
        SegmentId.BASE to 0,
        SegmentId.HOPPER to 0,
    ),
    var permLevels: MutableMap<String, Int> = mutableMapOf(),
    var unlockedStructs: MutableSet<String> = mutableSetOf(),
    var unlockedTree: MutableSet<String> = mutableSetOf("root"),

    // Global Collectible Relic Vault (persists across ALL prestiges!)
    var relicLevels: MutableMap<String, Int> = mutableMapOf(),

    // Daily Endless Trial (unlimited attempts, strictly incremental daily payouts!)
    var dailyDayKey: String = GameCatalog.todayKey(),
    var dailyBestWaveToday: Int = 0,
    var dailyBestKillsToday: Int = 0,
    var dailyClaimedWaveIdx: Int = -1,
    var dailyClaimedKillIdx: Int = -1,
    var dailyAttemptsToday: Int = 0,
    var bestDailyWaveEver: Int = 0,

    // Spatial Bestiary
    var discoveredEnemies: MutableSet<String> = mutableSetOf(),
    var claimedBestiaryBounties: MutableSet<String> = mutableSetOf(),
    var enemyKills: MutableMap<String, Int> = mutableMapOf(),

    // Offline patrol ledger
    var hasSavedRun: Boolean = false,
    var savedWave: Int = 1,
    var offlinePendingParts: Int = 0,
    var offlineElapsedMinutes: Int = 0,
    var lastActiveEpochMs: Long = 0L,
    var hopperParts: Int = 0,
) {
    // --- Progressive Disclosure Gates (Pressure -> Unlock -> Catharsis) ---
    val isWorkshopUnlocked: Boolean
        get() = tutorialStep.index >= TutorialStep.OPEN_WORKSHOP.index || totalRuns >= 1

    val isExpandedDeckUnlocked: Boolean
        get() = tutorialStep == TutorialStep.COMPLETE && (highestCampaignWave >= 10 || totalRuns >= 2 || clearedStages.isNotEmpty())

    val isHopperUnlocked: Boolean
        get() = isExpandedDeckUnlocked

    val isTopCoreUnlocked: Boolean
        get() = tutorialStep == TutorialStep.COMPLETE && (0 in clearedStages || highestCampaignWave >= 20 || epochCount >= 1)

    val isSkillTreeUnlocked: Boolean
        get() = tutorialStep == TutorialStep.COMPLETE && (clearedStages.size >= 2 || highestCampaignWave >= 28 || epochCount >= 1)

    val isRelicVaultUnlocked: Boolean
        get() = tutorialStep == TutorialStep.COMPLETE && (clearedStages.size >= 3 || epochCount >= 1 || relicLevels.isNotEmpty())

    val isDailyEndlessUnlocked: Boolean
        get() = isRelicVaultUnlocked

    val isBestiaryUnlocked: Boolean
        get() = tutorialStep == TutorialStep.COMPLETE && discoveredEnemies.isNotEmpty()

    val isEpochUnlocked: Boolean
        get() = highestWorldTier >= 2 || clearedStages.size >= 4 || epochCount >= 1 || epochPartsEarned >= 650

    val isSingularityUnlocked: Boolean
        get() = lifetimeAetherCores >= 140 || singularityCount >= 1

    /** Returns the single next locked Horizon Goal (Curiosity anchor — never overwhelms!). */
    fun nextHorizonHint(): String = when {
        tutorialStep != TutorialStep.COMPLETE -> "完成首战拆塔引导 · 解锁完整指挥台"
        !isExpandedDeckUnlocked -> "推进至 W10 · 解锁 18 项战术盘与 3D 收集箱"
        !isTopCoreUnlocked -> "突破 W20 或首通 01 苔原 · 解锁上段三尊元素核"
        !isSkillTreeUnlocked -> "攻克 02 霜脊堤 · 解锁构筑星图与金色跨段超频"
        !isRelicVaultUnlocked -> "攻克 03 赤铜矿场 · 解锁遗物展台与每日无尽试炼"
        !isEpochUnlocked -> "首通 T1-4 断电机库 · 解锁一级轮回「纪元跃迁」"
        !isSingularityUnlocked -> "累计 140 跃迁星核（${lifetimeAetherCores}/140）· 解锁「奇点重构」"
        else -> "终局全开 · 冲刺更高世界阶、满级遗物与每日无尽新高"
    }

    fun isArenaUnlocked(arenaIdx: Int): Boolean {
        if (arenaIdx == 0) return true
        val prevStage = GameCatalog.globalStageIndex(worldTier, arenaIdx - 1)
        return prevStage in clearedStages || worldTier > 1 || epochCount >= 1
    }

    fun isArenaClearedInCurrentTier(arenaIdx: Int): Boolean =
        GameCatalog.globalStageIndex(worldTier, arenaIdx) in clearedStages

    fun permLevel(id: String): Int = permLevels[id] ?: 0
    fun relicLevel(id: String): Int = relicLevels[id] ?: 0
    fun ownedRelicCount(): Int = relicLevels.count { it.value > 0 }

    /** 3 / 6 / 9 / 12 Relic Set Resonance global multiplier! */
    fun relicSetMultiplier(): Float = 1f + 0.20f * (ownedRelicCount() / 3)

    fun relicGlobalDamageMultiplier(): Float {
        val furnace = 1f + relicLevel("rel_furnace") * 0.16f
        val crown = 1f + relicLevel("rel_void_crown") * 0.14f
        return furnace * crown * relicSetMultiplier()
    }

    fun relicPatrolMultiplier(): Float {
        val sand = 1f + relicLevel("rel_hourglass") * 0.12f
        val crown = 1f + relicLevel("rel_void_crown") * 0.14f
        val setBonus = 1f + 0.07f * ownedRelicCount()
        return sand * crown * setBonus
    }

    fun aetherPowerMultiplier(): Float =
        if (aetherCores <= 0) 1f else (1f + 0.22f * aetherCores.toFloat().pow(0.90f))

    fun aetherEconomyMultiplier(): Float =
        if (aetherCores <= 0) 1f else (1f + 0.16f * aetherCores.toFloat().pow(0.75f))

    fun prismPowerMultiplier(): Float =
        if (singularityPrisms <= 0) 1f else (1f + 0.95f * singularityPrisms.toFloat().pow(1.05f))

    fun prismEconomyMultiplier(): Float =
        if (singularityPrisms <= 0) 1f else (1f + 0.45f * singularityPrisms.toFloat().pow(0.85f))

    fun totalGlobalDamageMultiplier(): Float =
        aetherPowerMultiplier() * prismPowerMultiplier() * relicGlobalDamageMultiplier()

    fun maxBattleSpeed(): Float {
        var top = when {
            epochCount >= 3 -> 3.0f
            epochCount >= 2 -> 2.0f
            epochCount >= 1 -> 1.5f
            else -> 1.0f
        }
        if (relicLevel("rel_chronowatch") >= 5) top = 3.5f
        return top
    }

    fun availableSpeedSteps(): List<Float> {
        val cap = maxBattleSpeed()
        return listOf(1.0f, 1.5f, 2.0f, 3.0f, 3.5f).filter { it <= cap + 0.01f }
    }

    fun currentBattleSpeed(): Float {
        val steps = availableSpeedSteps()
        return steps[battleSpeedIndex.coerceIn(0, steps.lastIndex)]
    }

    /** Jump-skip starting waves earned via Epoch Ascend & Chronowatch Relic (prevents tedious early re-grinding!). */
    fun warpSkipWaves(): Int {
        val fromEpoch = min(10, epochCount * 2)
        val fromRelic = relicLevel("rel_chronowatch") * 2
        return min(15, fromEpoch + fromRelic)
    }

    fun highestPatrolRate(): Int {
        val maxStage = clearedStages.maxOrNull() ?: 0
        val tier = maxStage / GameCatalog.arenas.size + 1
        val arena = maxStage % GameCatalog.arenas.size
        val base = GameCatalog.stageBasePatrolRate(tier, arena)
        val rateLv = permLevel("p_rate")
        var mul = (1f + rateLv * 0.12f) * (1f + 0.25f * (rateLv / 10))
        if ("ec_1" in unlockedTree) mul *= 1.20f
        if ("st_trophy_rack" in unlockedStructs) mul *= 1.15f
        if ((selectedSpecs[SegmentId.HOPPER] ?: 0) == 1) mul *= 1.35f // Risk Patrol stance!
        mul *= aetherEconomyMultiplier() * prismEconomyMultiplier() * relicPatrolMultiplier()
        return max(12, (base * mul).roundToInt())
    }

    fun storageCapHours(): Int {
        var hours = 8 + permLevel("p_cap")
        if ("ec_2" in unlockedTree || "st_cap_12h" in unlockedStructs) hours = max(hours, 12)
        if (relicLevel("rel_hourglass") >= 5) hours += 2
        return hours
    }

    fun hopperCapParts(): Int = highestPatrolRate() * storageCapHours()

    fun hasAddon(key: String): Boolean {
        if (key == "subCoreOrb" && "el_4" in unlockedTree) return true
        return GameCatalog.structuralNodes.any { it.addonKey == key && it.id in unlockedStructs }
    }

    fun hasBestiaryMastery(enemyId: String): Boolean {
        val def = GameCatalog.bestiary.firstOrNull { it.id == enemyId } ?: return false
        return (enemyKills[enemyId] ?: 0) >= def.masteryKills
    }

    fun unclaimedBestiaryCount(): Int = discoveredEnemies.count { it !in claimedBestiaryBounties }

    fun addParts(amount: Int) {
        if (amount <= 0) return
        parts = (parts.toLong() + amount.toLong()).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY.toLong()).toInt()
        epochPartsEarned = (epochPartsEarned.toLong() + amount.toLong()).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY.toLong()).toInt()
    }

    fun addRelicShards(amount: Int) {
        if (amount <= 0) return
        relicShards = (relicShards.toLong() + amount.toLong()).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY.toLong()).toInt()
    }

    /**
     * Accrues offline patrol earnings safely from [lastActiveEpochMs] to [nowMs].
     * Guards against negative clock skew, Long->Int overflow, sub-minute churn, and storage cap overflow.
     * Returns the newly added minutes (>= 0).
     */
    fun accrueOfflineEarnings(nowMs: Long): Int {
        if (!isHopperUnlocked) {
            offlineElapsedMinutes = 0
            offlinePendingParts = 0
            hopperParts = 0
            lastActiveEpochMs = nowMs
            return 0
        }
        if (lastActiveEpochMs <= 0L || nowMs <= lastActiveEpochMs) {
            // Protect against uninitialized timestamp or backwards device RTC clock jump
            lastActiveEpochMs = nowMs
            return 0
        }
        val maxSpanMs = 30L * 24L * 60L * 60_000L
        val elapsedMs = (nowMs - lastActiveEpochMs).coerceIn(0L, maxSpanMs)
        val deltaMin = (elapsedMs / 60_000L).toInt()
        if (deltaMin <= 0) return 0

        val capMin = storageCapHours() * 60
        val capParts = hopperCapParts()
        val prevMin = offlineElapsedMinutes.coerceIn(0, capMin)
        val totalMin = min(capMin, prevMin + deltaMin)
        val earnedForDelta = ((deltaMin / 60.0) * highestPatrolRate().toDouble()).roundToInt().coerceAtLeast(0)
        val floorForTotal = ((totalMin / 60.0) * highestPatrolRate().toDouble()).roundToInt().coerceAtLeast(0)
        offlineElapsedMinutes = totalMin
        offlinePendingParts = min(capParts, max(offlinePendingParts + earnedForDelta, floorForTotal))
        hopperParts = min(capParts, max(hopperParts, offlinePendingParts))
        // Advance lastActiveEpochMs by full accounted minutes so remainder seconds aren't lost on frequent checks!
        lastActiveEpochMs = min(nowMs, lastActiveEpochMs + deltaMin.toLong() * 60_000L)
        return deltaMin
    }

    /** Unified claim that NEVER loses Ambient Desk hopper parts when hopperParts > offlinePendingParts! */
    fun claimAllPatrolParts(nowMs: Long = System.currentTimeMillis()): Int {
        val gain = max(offlinePendingParts, hopperParts).coerceAtLeast(0)
        if (gain > 0) addParts(gain)
        offlinePendingParts = 0
        offlineElapsedMinutes = 0
        hopperParts = 0
        lastActiveEpochMs = nowMs
        return gain
    }

    // --- Prestige Calculations ---
    fun pendingEpochCores(): Int {
        if (epochPartsEarned < 650 && clearedStages.size < 4) return 0
        val eff = max(epochPartsEarned, 650).toFloat()
        val funnelBonus = 1f + relicLevel("rel_star_funnel") * 0.09f
        val raw = ((eff / 340f).pow(0.50f)) * (1f + 0.24f * clearedStages.size) * funnelBonus
        return floor(raw).toInt().coerceAtLeast(if (clearedStages.size >= 4) 6 else 0)
    }

    fun performEpochAscend(): Int {
        val gained = pendingEpochCores()
        if (gained <= 0) return 0
        aetherCores += gained
        lifetimeAetherCores += gained
        epochCount++
        // Reset ONLY workshop numerical levels; preserve 3D structs, Skill Tree, Relics, Bestiary!
        permLevels.clear()
        val restartTier = max(1, highestWorldTier - 1)
        worldTier = restartTier
        arenaId = 0
        val starterMul = if (relicLevel("rel_star_funnel") >= 5) 20f else 10f
        val starterParts = (GameCatalog.stageBasePatrolRate(restartTier, 0) * starterMul).roundToInt()
        parts = starterParts
        epochPartsEarned = starterParts
        hasSavedRun = false
        savedWave = 1
        return gained
    }

    fun pendingSingularityPrisms(): Int {
        if (lifetimeAetherCores < 140) return 0
        val total = floor(3f * (lifetimeAetherCores / 70f).pow(0.48f)).toInt()
        return max(0, total - singularityPrisms)
    }

    fun performSingularity(): Int {
        val gained = pendingSingularityPrisms()
        if (gained <= 0) return 0
        singularityPrisms += gained
        singularityCount++
        aetherCores = (aetherCores * 0.25f).roundToInt() // Retain 25% resonance!
        permLevels.clear()
        worldTier = 1
        arenaId = 0
        parts = 500
        epochPartsEarned = 500
        ambientAutoDraft = true
        hasSavedRun = false
        savedWave = 1
        return gained
    }

    // --- Daily Endless Incremental Reward Ledger (Unlimited attempts, zero double-claim!) ---
    fun ensureDailyFresh(today: String = GameCatalog.todayKey()) {
        if (dailyDayKey != today) {
            dailyDayKey = today
            dailyBestWaveToday = 0
            dailyBestKillsToday = 0
            dailyClaimedWaveIdx = -1
            dailyClaimedKillIdx = -1
            dailyAttemptsToday = 0
        }
    }

    fun settleDailyRun(waveReached: Int, killsCount: Int, today: String = GameCatalog.todayKey()): DailySettleDelta {
        ensureDailyFresh(today)
        dailyAttemptsToday++
        val isNewRec = waveReached > dailyBestWaveToday
        if (waveReached > dailyBestWaveToday) dailyBestWaveToday = waveReached
        if (killsCount > dailyBestKillsToday) dailyBestKillsToday = killsCount
        if (waveReached > bestDailyWaveEver) bestDailyWaveEver = waveReached

        val newWaves = ArrayList<Int>()
        val newKills = ArrayList<Int>()
        var shards = 0
        var bonusParts = 0

        for ((idx, wt) in GameCatalog.dailyWaveMilestones.withIndex()) {
            if (idx > dailyClaimedWaveIdx && waveReached >= wt) {
                dailyClaimedWaveIdx = idx
                newWaves.add(wt)
                shards += 10 + idx * 6
                bonusParts += 14 + idx * 8
            }
        }
        for ((idx, pair) in GameCatalog.dailyKillMilestones.withIndex()) {
            val (kt, rewardShards) = pair
            if (idx > dailyClaimedKillIdx && killsCount >= kt) {
                dailyClaimedKillIdx = idx
                newKills.add(kt)
                shards += rewardShards
                bonusParts += 10 + idx * 6
            }
        }
        if ("st_mutator_bay" in unlockedStructs) {
            shards = (shards * 1.20f).roundToInt()
            bonusParts = (bonusParts * 1.20f).roundToInt()
        }
        relicShards += shards
        addParts(bonusParts)
        return DailySettleDelta(newWaves, newKills, shards, bonusParts, isNewRec)
    }

    companion object {
        /** Factory for brand-new player (used by default in Release builds!). */
        fun freshNewPlayer(): MetaProfile = MetaProfile(
            parts = 0,
            epochPartsEarned = 0,
            tutorialStep = TutorialStep.INTRO_HOME,
            coreType = CoreType.FIRE,
            hasSavedRun = false,
            lastActiveEpochMs = System.currentTimeMillis(),
        )

        /** Debug-only presets for instant testing across every lifecycle stage. */
        fun fromDevPreset(preset: DevPreset): MetaProfile = when (preset) {
            DevPreset.NEW_PLAYER -> freshNewPlayer()
            DevPreset.DAY2_CORES -> MetaProfile(
                parts = 240,
                epochPartsEarned = 480,
                relicShards = 45,
                tutorialStep = TutorialStep.COMPLETE,
                highestCampaignWave = 30,
                totalRuns = 6,
                arenaId = 1,
                clearedStages = mutableSetOf(0, 1),
                coreType = CoreType.ICE,
                selectedSpecs = mutableMapOf(SegmentId.TOP to 1, SegmentId.MID to 0, SegmentId.BASE to 1, SegmentId.HOPPER to 0),
                permLevels = mutableMapOf("p_atk" to 8, "p_aspd" to 6, "p_hp" to 6, "p_elem" to 4, "p_rate" to 4),
                unlockedStructs = mutableSetOf("st_barrier_rig", "st_twin_barrel", "st_evo_license"),
                unlockedTree = mutableSetOf("root", "el_1", "tk_1", "ec_1"),
                discoveredEnemies = mutableSetOf("scuttler", "armored", "brute", "skater", "boss_vanguard", "boss_glacier"),
                enemyKills = mutableMapOf("scuttler" to 64, "armored" to 42, "skater" to 28, "boss_vanguard" to 1),
                hasSavedRun = true,
                offlinePendingParts = 42,
                offlineElapsedMinutes = 140,
                hopperParts = 42,
                lastActiveEpochMs = System.currentTimeMillis(),
            )
            DevPreset.DAY4_RELICS -> MetaProfile(
                parts = 480,
                epochPartsEarned = 1450,
                relicShards = 220,
                tutorialStep = TutorialStep.COMPLETE,
                highestCampaignWave = 30,
                totalRuns = 14,
                arenaId = 3,
                clearedStages = mutableSetOf(0, 1, 2),
                coreType = CoreType.FIRE,
                selectedSpecs = mutableMapOf(SegmentId.TOP to 0, SegmentId.MID to 1, SegmentId.BASE to 0, SegmentId.HOPPER to 0),
                permLevels = mutableMapOf("p_atk" to 12, "p_aspd" to 10, "p_hp" to 10, "p_elem" to 8, "p_rate" to 8, "p_startG" to 5),
                unlockedStructs = mutableSetOf("st_barrier_rig", "st_twin_barrel", "st_evo_license", "st_drone_pod", "st_stasis_coil"),
                unlockedTree = mutableSetOf("root", "el_1", "el_2", "el_3", "tk_1", "tk_2", "ec_1", "ec_2"),
                relicLevels = mutableMapOf("rel_furnace" to 2, "rel_hourglass" to 2, "rel_monolith" to 1),
                discoveredEnemies = mutableSetOf("scuttler", "armored", "brute", "skater", "shielder", "splitter", "mite", "boss_vanguard", "boss_glacier", "boss_copper"),
                claimedBestiaryBounties = mutableSetOf("scuttler", "armored", "brute"),
                enemyKills = mutableMapOf("scuttler" to 120, "armored" to 75, "brute" to 45, "skater" to 55, "splitter" to 30, "boss_vanguard" to 2, "boss_glacier" to 1, "boss_copper" to 1),
                bestDailyWaveEver = 38,
                hasSavedRun = true,
                offlinePendingParts = 115,
                offlineElapsedMinutes = 240,
                hopperParts = 115,
                lastActiveEpochMs = System.currentTimeMillis(),
            )
            DevPreset.DAY6_EPOCH -> MetaProfile(
                parts = 980,
                epochPartsEarned = 2600,
                relicShards = 390,
                aetherCores = 8,
                lifetimeAetherCores = 8,
                epochCount = 1,
                worldTier = 2,
                highestWorldTier = 2,
                tutorialStep = TutorialStep.COMPLETE,
                highestCampaignWave = 30,
                totalRuns = 24,
                arenaId = 0,
                clearedStages = mutableSetOf(0, 1, 2, 3, 4),
                coreType = CoreType.ARC,
                selectedSpecs = mutableMapOf(SegmentId.TOP to 2, SegmentId.MID to 1, SegmentId.BASE to 0, SegmentId.HOPPER to 1),
                permLevels = mutableMapOf("p_atk" to 18, "p_aspd" to 14, "p_hp" to 15, "p_elem" to 12, "p_rate" to 12, "p_startG" to 8),
                unlockedStructs = mutableSetOf("st_barrier_rig", "st_twin_barrel", "st_evo_license", "st_drone_pod", "st_stasis_coil", "st_boss_lock", "st_nova_pulse", "st_cap_12h"),
                unlockedTree = mutableSetOf("root", "el_1", "el_2", "el_3", "el_4", "tk_1", "tk_2", "tk_3", "ec_1", "ec_2", "ec_3"),
                relicLevels = mutableMapOf("rel_furnace" to 3, "rel_hourglass" to 2, "rel_monolith" to 2, "rel_tuning" to 2, "rel_prism_scope" to 1),
                discoveredEnemies = GameCatalog.bestiary.map { it.id }.toMutableSet(),
                claimedBestiaryBounties = mutableSetOf("scuttler", "armored", "brute", "skater", "shielder", "splitter"),
                enemyKills = GameCatalog.bestiary.associate { it.id to (if (it.isBoss) 2 else 60) }.toMutableMap(),
                bestDailyWaveEver = 52,
                hasSavedRun = true,
                offlinePendingParts = 260,
                offlineElapsedMinutes = 310,
                hopperParts = 260,
                lastActiveEpochMs = System.currentTimeMillis(),
            )
            DevPreset.DAY20_SINGULARITY -> MetaProfile(
                parts = 6800,
                epochPartsEarned = 18000,
                relicShards = 1850,
                aetherCores = 165,
                lifetimeAetherCores = 240,
                singularityPrisms = 4,
                epochCount = 5,
                singularityCount = 1,
                worldTier = 3,
                highestWorldTier = 4,
                tutorialStep = TutorialStep.COMPLETE,
                highestCampaignWave = 30,
                totalRuns = 85,
                arenaId = 3,
                clearedStages = (0..11).toMutableSet(),
                coreType = CoreType.ICE,
                ambientAutoDraft = true,
                battleSpeedIndex = 2,
                selectedSpecs = mutableMapOf(SegmentId.TOP to 1, SegmentId.MID to 0, SegmentId.BASE to 1, SegmentId.HOPPER to 1),
                permLevels = mutableMapOf("p_atk" to 49, "p_aspd" to 38, "p_hp" to 42, "p_elem" to 35, "p_rate" to 28, "p_startG" to 20),
                unlockedStructs = GameCatalog.structuralNodes.map { it.id }.toMutableSet(),
                unlockedTree = GameCatalog.skillTreeNodes.map { it.id }.toMutableSet(),
                relicLevels = mutableMapOf(
                    "rel_furnace" to 5, "rel_hourglass" to 5, "rel_monolith" to 4, "rel_tuning" to 4,
                    "rel_prism_scope" to 4, "rel_frost_compass" to 3, "rel_star_funnel" to 3, "rel_abacus" to 3,
                    "rel_twin_gear" to 2, "rel_chronowatch" to 2,
                ),
                discoveredEnemies = GameCatalog.bestiary.map { it.id }.toMutableSet(),
                claimedBestiaryBounties = GameCatalog.bestiary.map { it.id }.toMutableSet(),
                enemyKills = GameCatalog.bestiary.associate { it.id to (if (it.isBoss) 8 else 240) }.toMutableMap(),
                bestDailyWaveEver = 98,
                hasSavedRun = true,
                offlinePendingParts = 1620,
                offlineElapsedMinutes = 420,
                hopperParts = 1620,
                lastActiveEpochMs = System.currentTimeMillis(),
            )
        }
    }
}

class MetaSaveStore(context: Context) {
    private val prefs = context.getSharedPreferences("voxel_field_idle_v3", Context.MODE_PRIVATE)

    fun load(): MetaProfile {
        if (!prefs.contains("initialized")) {
            val fresh = MetaProfile.freshNewPlayer()
            save(fresh)
            return fresh
        }
        val p = MetaProfile.freshNewPlayer()
        p.parts = prefs.getInt("parts", 0)
        p.epochPartsEarned = prefs.getInt("epochPartsEarned", p.parts)
        p.relicShards = prefs.getInt("relicShards", 0)
        p.aetherCores = prefs.getInt("aetherCores", 0)
        p.lifetimeAetherCores = prefs.getInt("lifetimeAetherCores", p.aetherCores)
        p.singularityPrisms = prefs.getInt("singularityPrisms", 0)
        p.epochCount = prefs.getInt("epochCount", 0)
        p.singularityCount = prefs.getInt("singularityCount", 0)
        p.worldTier = prefs.getInt("worldTier", 1).coerceAtLeast(1)
        p.highestWorldTier = prefs.getInt("highestWorldTier", p.worldTier).coerceAtLeast(p.worldTier)
        p.arenaId = prefs.getInt("arenaId", 0).coerceIn(0, GameCatalog.arenas.lastIndex)
        p.clearedStages = prefs.getStringSet("clearedStages", emptySet())
            ?.mapNotNull { it.toIntOrNull() }?.toMutableSet() ?: mutableSetOf()
        p.claimedStageMilestones = prefs.getStringSet("claimedStageMilestones", emptySet())?.toMutableSet() ?: mutableSetOf()
        p.battleSpeedIndex = prefs.getInt("battleSpeedIndex", 0).coerceAtLeast(0)
        p.ambientAutoDraft = prefs.getBoolean("ambientAutoDraft", false)
        p.autoCastPulse = prefs.getBoolean("autoCastPulse", false)

        if (prefs.contains("pinnedUpgradeIds")) {
            val raw = prefs.getString("pinnedUpgradeIds", "") ?: ""
            val validIds = GameCatalog.inRunUpgrades.map { it.id }.toSet()
            p.pinnedUpgradeIds = if (raw.isEmpty()) {
                mutableListOf()
            } else {
                raw.split(",").filter { it in validIds }.distinct().take(3).toMutableList()
            }
        }

        val stepName = prefs.getString("tutorialStepName", null)
        p.tutorialStep = if (stepName != null) {
            TutorialStep.entries.firstOrNull { it.name == stepName } ?: TutorialStep.fromIndex(prefs.getInt("tutorialStep", 0))
        } else {
            TutorialStep.fromIndex(prefs.getInt("tutorialStep", 0))
        }
        p.highestCampaignWave = prefs.getInt("highestCampaignWave", 0).coerceAtLeast(0)
        p.totalRuns = prefs.getInt("totalRuns", 0).coerceAtLeast(0)
        // Safe migration for v5->v6 saves where index 5 was COMPLETE before RETURN_BATTLE was inserted!
        if (stepName == null && p.tutorialStep == TutorialStep.RETURN_BATTLE &&
            (p.highestCampaignWave >= 5 || p.clearedStages.isNotEmpty() || p.totalRuns >= 1)
        ) {
            p.tutorialStep = TutorialStep.COMPLETE
        }

        p.coreType = CoreType.fromId(prefs.getString("coreType", "fire"))
        SegmentId.entries.forEach { seg ->
            p.selectedSpecs[seg] = prefs.getInt("spec_${seg.id}", 0)
        }
        GameCatalog.permStats.forEach { st ->
            val v = prefs.getInt("perm_${st.id}", 0)
            if (v > 0) p.permLevels[st.id] = v
        }
        p.unlockedStructs = prefs.getStringSet("unlockedStructs", emptySet())?.toMutableSet() ?: mutableSetOf()
        p.unlockedTree = prefs.getStringSet("unlockedTree", setOf("root"))?.toMutableSet() ?: mutableSetOf("root")
        p.unlockedTree.add("root")

        GameCatalog.relics.forEach { rel ->
            val lv = prefs.getInt("relic_${rel.id}", 0)
            if (lv > 0) p.relicLevels[rel.id] = lv
        }

        p.dailyDayKey = prefs.getString("dailyDayKey", GameCatalog.todayKey()) ?: GameCatalog.todayKey()
        p.dailyBestWaveToday = prefs.getInt("dailyBestWaveToday", 0)
        p.dailyBestKillsToday = prefs.getInt("dailyBestKillsToday", 0)
        p.dailyClaimedWaveIdx = prefs.getInt("dailyClaimedWaveIdx", -1)
        p.dailyClaimedKillIdx = prefs.getInt("dailyClaimedKillIdx", -1)
        p.dailyAttemptsToday = prefs.getInt("dailyAttemptsToday", 0)
        p.bestDailyWaveEver = prefs.getInt("bestDailyWaveEver", 0)
        p.ensureDailyFresh()

        p.discoveredEnemies = prefs.getStringSet("discoveredEnemies", emptySet())?.toMutableSet() ?: mutableSetOf()
        p.claimedBestiaryBounties = prefs.getStringSet("claimedBestiaryBounties", emptySet())?.toMutableSet() ?: mutableSetOf()
        GameCatalog.bestiary.forEach { b ->
            val k = prefs.getInt("kills_${b.id}", 0)
            if (k > 0) p.enemyKills[b.id] = k
        }

        p.hasSavedRun = prefs.getBoolean("hasSavedRun", false)
        p.savedWave = prefs.getInt("savedWave", 1).coerceAtLeast(1)
        p.hopperParts = prefs.getInt("hopperParts", 0).coerceAtLeast(0)
        p.offlinePendingParts = prefs.getInt("offlinePendingParts", 0).coerceAtLeast(0)
        p.offlineElapsedMinutes = prefs.getInt("offlineElapsedMinutes", 0).coerceAtLeast(0)

        val now = System.currentTimeMillis()
        p.lastActiveEpochMs = prefs.getLong("lastActiveEpochMs", now)
        p.accrueOfflineEarnings(now)
        return p
    }

    fun save(p: MetaProfile, sync: Boolean = false) {
        val now = System.currentTimeMillis()
        p.lastActiveEpochMs = now
        val e = prefs.edit()
        e.putBoolean("initialized", true)
        e.putInt("parts", p.parts.coerceIn(0, GameCatalog.MAX_SAFE_CURRENCY))
        e.putInt("epochPartsEarned", p.epochPartsEarned.coerceIn(0, GameCatalog.MAX_SAFE_CURRENCY))
        e.putInt("relicShards", p.relicShards.coerceIn(0, GameCatalog.MAX_SAFE_CURRENCY))
        e.putInt("aetherCores", p.aetherCores.coerceIn(0, GameCatalog.MAX_SAFE_CURRENCY))
        e.putInt("lifetimeAetherCores", p.lifetimeAetherCores.coerceIn(0, GameCatalog.MAX_SAFE_CURRENCY))
        e.putInt("singularityPrisms", p.singularityPrisms.coerceIn(0, GameCatalog.MAX_SAFE_CURRENCY))
        e.putInt("epochCount", p.epochCount.coerceAtLeast(0))
        e.putInt("singularityCount", p.singularityCount.coerceAtLeast(0))
        e.putInt("worldTier", p.worldTier.coerceAtLeast(1))
        e.putInt("highestWorldTier", p.highestWorldTier.coerceAtLeast(p.worldTier))
        e.putInt("arenaId", p.arenaId.coerceIn(0, GameCatalog.arenas.lastIndex))
        e.putStringSet("clearedStages", HashSet(p.clearedStages.map { it.toString() }))
        e.putStringSet("claimedStageMilestones", HashSet(p.claimedStageMilestones))
        e.putInt("battleSpeedIndex", p.battleSpeedIndex.coerceAtLeast(0))
        e.putBoolean("ambientAutoDraft", p.ambientAutoDraft)
        e.putBoolean("autoCastPulse", p.autoCastPulse)
        e.putString("pinnedUpgradeIds", p.pinnedUpgradeIds.joinToString(","))
        e.putInt("tutorialStep", p.tutorialStep.index)
        e.putString("tutorialStepName", p.tutorialStep.name)
        e.putInt("highestCampaignWave", p.highestCampaignWave.coerceAtLeast(0))
        e.putInt("totalRuns", p.totalRuns.coerceAtLeast(0))
        e.putString("coreType", p.coreType.id)
        SegmentId.entries.forEach { seg -> e.putInt("spec_${seg.id}", p.selectedSpecs[seg] ?: 0) }
        GameCatalog.permStats.forEach { st -> e.putInt("perm_${st.id}", p.permLevel(st.id)) }
        e.putStringSet("unlockedStructs", HashSet(p.unlockedStructs))
        e.putStringSet("unlockedTree", HashSet(p.unlockedTree))
        GameCatalog.relics.forEach { rel -> e.putInt("relic_${rel.id}", p.relicLevel(rel.id)) }
        e.putString("dailyDayKey", p.dailyDayKey)
        e.putInt("dailyBestWaveToday", p.dailyBestWaveToday)
        e.putInt("dailyBestKillsToday", p.dailyBestKillsToday)
        e.putInt("dailyClaimedWaveIdx", p.dailyClaimedWaveIdx)
        e.putInt("dailyClaimedKillIdx", p.dailyClaimedKillIdx)
        e.putInt("dailyAttemptsToday", p.dailyAttemptsToday)
        e.putInt("bestDailyWaveEver", p.bestDailyWaveEver)
        e.putStringSet("discoveredEnemies", HashSet(p.discoveredEnemies))
        e.putStringSet("claimedBestiaryBounties", HashSet(p.claimedBestiaryBounties))
        GameCatalog.bestiary.forEach { b -> e.putInt("kills_${b.id}", p.enemyKills[b.id] ?: 0) }
        e.putBoolean("hasSavedRun", p.hasSavedRun)
        e.putInt("savedWave", p.savedWave)
        e.putInt("hopperParts", p.hopperParts.coerceAtLeast(0))
        e.putInt("offlinePendingParts", p.offlinePendingParts.coerceAtLeast(0))
        e.putInt("offlineElapsedMinutes", p.offlineElapsedMinutes.coerceAtLeast(0))
        e.putLong("lastActiveEpochMs", now)
        if (sync) e.commit() else e.apply()
    }
}
