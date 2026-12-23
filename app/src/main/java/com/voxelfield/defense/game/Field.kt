package com.voxelfield.defense.game

import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.*

object Grid {
    const val W = 200
    const val H = 50
    const val D = 100
    const val SIZE = W * H * D
    const val CHUNK = 16
    const val CX = (W + 15) / 16
    const val CY = (H + 15) / 16
    const val CZ = (D + 15) / 16
    const val BLOCKS = CX * CY * CZ
    private val emptyBlocks = IntArray(0)
    fun blocks(b: FloatArray): IntArray {
        if (b[3] < -W / 2f || b[0] > W / 2f || b[4] < 0f || b[1] > H ||
            b[5] < -D / 2f || b[2] > D / 2f) return emptyBlocks
        val x0 = floor((b[0] + W / 2f) / CHUNK).toInt().coerceIn(0, CX - 1)
        val x1 = floor((b[3] + W / 2f) / CHUNK).toInt().coerceIn(0, CX - 1)
        val y0 = floor(b[1] / CHUNK).toInt().coerceIn(0, CY - 1)
        val y1 = floor(b[4] / CHUNK).toInt().coerceIn(0, CY - 1)
        val z0 = floor((b[2] + D / 2f) / CHUNK).toInt().coerceIn(0, CZ - 1)
        val z1 = floor((b[5] + D / 2f) / CHUNK).toInt().coerceIn(0, CZ - 1)
        if (x1 < x0 || y1 < y0 || z1 < z0) return emptyBlocks
        val result = IntArray((x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1))
        var index = 0
        for (z in z0..z1) for (y in y0..y1) for (x in x0..x1)
            result[index++] = x + y * CX + z * CX * CY
        return result
    }
}

class Template(val w: Int, val h: Int, val d: Int, paint: (Float, Float, Float) -> FloatArray?) {
    val voxels = FloatArray(w * h * d * 4)
    init {
        for (z in 0 until d) for (y in 0 until h) for (x in 0 until w) {
            paint(x - (w - 1) / 2f, y - (h - 1) / 2f, z - (d - 1) / 2f)?.copyInto(voxels, (x + y * w + z * w * h) * 4)
        }
    }
}

class Atlas {
    companion object {
        const val TURRET_Y = 34.5f
        const val BASE_H = 14
        const val MID_H = 24
        const val CROWN_H = 12
    }
    val models = HashMap<String, Template>()
    init {
        val brass = floatArrayOf(.72f, .48f, .18f, 1f)
        val dark = floatArrayOf(.055f, .095f, .083f, 1f)
        val stone = floatArrayOf(.34f, .40f, .34f, 1f)
        val ribs = floatArrayOf(.19f, .29f, .24f, 1f)
        val light = floatArrayOf(.96f, .73f, .33f, 1f)

        fun towerColor(row: Int, x: Float, z: Float, coreGlow: FloatArray): FloatArray? {
            val a = max(abs(x), abs(z)); val b = min(abs(x), abs(z))
            val edge = a + b * .42f
            val radius = when (row) {
                in 0..3 -> 8.2f
                in 4..7 -> 7f
                in 8..13 -> 5.9f
                in 14..31 -> 4.8f
                in 32..37 -> 4.4f
                in 38..41 -> 5.8f
                in 42..46 -> 6.4f
                47 -> 5.5f
                else -> 3.6f
            }
            return when {
                edge > radius -> null
                row >= 48 -> coreGlow
                row == 4 || row == 12 || row == 32 || row == 40 || row == 47 -> brass
                row < 4 || row == 41 -> dark
                row in 15..30 && b <= 1f && a == 4f -> if (row % 5 == 0) coreGlow else dark
                row in 42..46 && b <= 1.2f && a >= 5f -> coreGlow
                b >= a - 1f -> ribs
                else -> stone
            }
        }

        // Full monolithic tower retained for compatibility / parity validation
        models["tower"] = Template(15, Grid.H, 15) { x, y, z ->
            val row = (y + (Grid.H - 1) / 2f).toInt()
            towerColor(row, x, z, light)
        }

        // 3-Segment Voxel Tower Split for physical vertical Workshop explosion!
        models["tower_base"] = Template(15, BASE_H, 15) { x, y, z ->
            val row = (y + (BASE_H - 1) / 2f).toInt()
            towerColor(row, x, z, light)
        }
        models["tower_mid"] = Template(15, MID_H, 15) { x, y, z ->
            val row = BASE_H + (y + (MID_H - 1) / 2f).toInt()
            towerColor(row, x, z, floatArrayOf(0.35f, 0.89f, 0.86f, 1f))
        }
        for (core in CoreType.entries) {
            val glow = floatArrayOf(core.r, core.g, core.b, 1f)
            val bright = floatArrayOf(
                min(1f, core.r + 0.28f),
                min(1f, core.g + 0.28f),
                min(1f, core.b + 0.28f),
                1f,
            )
            models["crown_${core.id}"] = Template(15, CROWN_H, 15) { x, y, z ->
                val row = BASE_H + MID_H + (y + (CROWN_H - 1) / 2f).toInt()
                towerColor(row, x, z, glow)
            }
            models["spark_${core.id}"] = Template(1, 1, 1) { _, _, _ -> glow }
            models["sub_core_${core.id}"] = Template(4, 4, 4) { x, y, z ->
                if (abs(x) + abs(y) + abs(z) > 2.8f) null else glow
            }
            // Genuine handcrafted 9x9x9 multi-voxel Elemental Core Relics for Workshop Top!
            // Stepped slate-and-brass cradle base + distinctive sculpted voxel crystal above.
            models["core_relic_${core.id}"] = Template(9, 9, 9) { x, y, z ->
                val row = (y + 4f).toInt() // 0..8
                val ax = abs(x); val az = abs(z)
                val oct = max(ax, az) + min(ax, az) * 0.45f
                when {
                    // Stepped dark slate & brass voxel cradle pedestal (rows 0..1)
                    row == 0 -> if (oct <= 4.1f) dark else null
                    row == 1 -> if (oct <= 3.3f) brass else null
                    // Distinct voxel crystal silhouettes per element (rows 2..8)
                    core == CoreType.FIRE -> {
                        val fy = y - 1.2f
                        val r = when (row) {
                            2 -> 1.8f; 3 -> 3.0f; 4 -> 3.3f; 5 -> 2.7f; 6 -> 2.1f; 7 -> 1.4f; else -> 0.8f
                        }
                        val flameDist = ax + az * 0.85f + abs(fy) * 0.15f
                        when {
                            flameDist <= r * 0.52f && row in 3..6 -> bright
                            flameDist <= r -> glow
                            row == 3 && ax >= 2.2f && az <= 1.2f -> floatArrayOf(0.95f, 0.30f, 0.08f, 1f)
                            else -> null
                        }
                    }
                    core == CoreType.ICE -> {
                        // Tall faceted voxel ice octahedron spire
                        val dy = abs(y - 1.3f)
                        val manhattan = ax + az + dy * 0.92f
                        when {
                            manhattan <= 1.9f -> bright
                            manhattan <= 3.5f -> glow
                            row in 3..6 && (ax == 0f || az == 0f) && max(ax, az) <= 3.1f -> bright
                            else -> null
                        }
                    }
                    else -> {
                        // ARC: Glowing violet voxel core + outer floating tesla corner nodes
                        val dy = abs(y - 1.2f)
                        val coreD = max(max(ax, az), dy)
                        val ringCorner = row in 4..5 && ax in 2.4f..3.6f && az in 2.4f..3.6f
                        when {
                            coreD <= 1.3f -> bright
                            ax + az + dy <= 3.2f -> glow
                            ringCorner -> bright
                            row == 2 && oct <= 2.1f -> ribs
                            else -> null
                        }
                    }
                }
            }
        }

        models["turret"] = Template(9, 4, 7) { x, y, z ->
            if (abs(x) + abs(z) * .5f >= 5.2f) null else if (y > .8f) brass else floatArrayOf(.21f, .29f, .24f, 1f)
        }
        models["barrel"] = Template(3, 3, 10) { _, _, z -> if (z < -3) dark else brass }
        models["drone"] = Template(5, 4, 5) { x, y, z ->
            val r = abs(x) + abs(z)
            when {
                r > 3.2f -> null
                y > 0.5f -> floatArrayOf(0.45f, 0.94f, 0.88f, 1f)
                r > 2.0f -> brass
                else -> dark
            }
        }
        // --- 8 Tactical Voxel Enemies ---
        val scuttlerModel = Template(9, 5, 7) { x, y, z ->
            when {
                x * x / 21 + y * y / 7 + z * z / 11 > 1.25f -> null
                x < -2 && y > -.2f -> floatArrayOf(.95f, .55f, .15f, 1f)
                abs(z) < .7f && y > 1 -> floatArrayOf(.16f, .17f, .12f, 1f)
                else -> floatArrayOf(if (y > 0) .74f else .40f, if (y > 0) .20f else .11f, .07f, 1f)
            }
        }
        models["enemy"] = scuttlerModel
        models["scuttler"] = scuttlerModel
        models["armored"] = Template(10, 6, 9) { x, y, z ->
            when {
                x * x / 25 + y * y / 11 + z * z / 22 > 1.28f -> null
                x < -2.8f && y > 0 -> floatArrayOf(1f, .62f, .22f, 1f)
                y > 1.2f || abs(z) > 2.6f -> floatArrayOf(.58f, .56f, .48f, 1f)
                else -> floatArrayOf(.24f, .25f, .27f, 1f)
            }
        }
        models["brute"] = Template(11, 7, 9) { x, y, z ->
            when {
                x < -3 && y in 0.5f..2.8f && abs(z) < 2.2f -> floatArrayOf(1f, .56f, .18f, 1f)
                x * x / 29 + y * y / 13 + z * z / 20 > 1.22f -> null
                y > 1 -> floatArrayOf(.44f, .26f, .58f, 1f)
                else -> floatArrayOf(.20f, .12f, .28f, 1f)
            }
        }
        models["skater"] = Template(11, 4, 6) { x, y, z ->
            val wedge = abs(z) * (1.2f + max(0f, -x) * 0.12f)
            when {
                abs(x) > 5f || wedge > 2.8f -> null
                y > 0.5f && abs(z) < 1.1f -> floatArrayOf(0.55f, 0.96f, 0.96f, 1f)
                x > 2.5f -> floatArrayOf(0.35f, 0.80f, 0.92f, 1f)
                else -> floatArrayOf(0.84f, 0.92f, 0.96f, 1f)
            }
        }
        models["shielder"] = Template(8, 7, 8) { x, y, z ->
            val d = abs(x) + abs(y) + abs(z)
            when {
                d > 5.2f -> null
                d <= 2.3f -> floatArrayOf(0.74f, 0.54f, 1f, 1f)
                abs(y) < 1.2f -> floatArrayOf(0.32f, 0.72f, 0.98f, 1f)
                else -> floatArrayOf(0.18f, 0.22f, 0.36f, 1f)
            }
        }
        models["splitter"] = Template(9, 7, 9) { x, y, z ->
            val r = x * x / 20 + y * y / 13 + z * z / 20
            val crack = abs(x - z) < 0.9f || abs(x + z) < 0.9f
            when {
                r > 1.18f -> null
                crack && y > -1f -> floatArrayOf(1f, 0.62f, 0.18f, 1f)
                else -> floatArrayOf(0.68f, 0.30f, 0.16f, 1f)
            }
        }
        models["sniper"] = Template(11, 7, 6) { x, y, z ->
            val barrel = x < -1.5f && abs(y - 1.5f) < 1.1f && abs(z) < 1.0f
            val body = x in -2f..4f && abs(y) < 2.5f && abs(z) < 2.2f
            when {
                barrel -> if (x < -4.2f) floatArrayOf(0.35f, 0.98f, 0.85f, 1f) else dark
                body -> if (y > 1f) floatArrayOf(0.18f, 0.52f, 0.42f, 1f) else floatArrayOf(0.10f, 0.22f, 0.20f, 1f)
                else -> null
            }
        }
        models["mite"] = Template(5, 4, 5) { x, y, z ->
            if (abs(x) + abs(y) + abs(z) > 2.8f) null
            else if (y > 0.3f) floatArrayOf(1f, 0.72f, 0.22f, 1f)
            else floatArrayOf(0.76f, 0.26f, 0.10f, 1f)
        }

        // --- 4 Biome Signature Bosses ---
        val vanguardBoss = Template(15, 10, 13) { x, y, z ->
            val coreWeak = abs(x) < 2.2f && y in 1.2f..4.0f && x < -2.5f
            val cannons = abs(z) > 4.2f && y > 2.0f && x < 2f
            when {
                cannons -> brass
                x * x / 48 + y * y / 26 + z * z / 38 > 1.25f -> null
                coreWeak -> floatArrayOf(1f, 0.74f, 0.18f, 1f)
                y > 2.5f -> floatArrayOf(0.64f, 0.56f, 0.44f, 1f)
                abs(z) > 4f -> brass
                else -> floatArrayOf(0.20f, 0.21f, 0.24f, 1f)
            }
        }
        models["boss"] = vanguardBoss
        models["boss_vanguard"] = vanguardBoss
        models["boss_glacier"] = Template(15, 11, 13) { x, y, z ->
            val oct = abs(x) * 0.7f + abs(y) * 0.8f + abs(z) * 0.75f
            when {
                oct > 8.4f -> null
                oct <= 3.8f -> floatArrayOf(0.86f, 0.99f, 1f, 1f)
                y > 2.2f -> floatArrayOf(0.45f, 0.90f, 0.96f, 1f)
                else -> floatArrayOf(0.22f, 0.44f, 0.56f, 1f)
            }
        }
        models["boss_copper"] = Template(15, 10, 15) { x, y, z ->
            val r = x * x / 52 + y * y / 24 + z * z / 52
            val oreSpire = y > 2.5f && abs(x) < 3f && abs(z) < 3f
            when {
                oreSpire -> floatArrayOf(1f, 0.54f, 0.14f, 1f)
                r > 1.22f -> null
                abs(x - z) < 1.2f -> floatArrayOf(0.95f, 0.40f, 0.12f, 1f)
                else -> floatArrayOf(0.56f, 0.26f, 0.15f, 1f)
            }
        }
        models["boss_twin"] = Template(15, 11, 15) { x, y, z ->
            val leftReactor = z < -2.4f && abs(x) < 3.5f && abs(y) < 3.5f
            val rightReactor = z > 2.4f && abs(x) < 3.5f && abs(y) < 3.5f
            val chassis = abs(x) < 5.2f && abs(y) < 4.0f && abs(z) < 6.4f
            when {
                leftReactor -> floatArrayOf(1f, 0.48f, 0.16f, 1f)
                rightReactor -> floatArrayOf(0.70f, 0.44f, 1f, 1f)
                chassis && y > 2.5f -> brass
                chassis -> floatArrayOf(0.14f, 0.16f, 0.22f, 1f)
                else -> null
            }
        }

        // --- Tactical VFX Voxel Templates ---
        models["vfx_shield_orb"] = Template(3, 3, 3) { x, y, z ->
            if (abs(x) + abs(y) + abs(z) > 2.2f) null else floatArrayOf(0.60f, 0.72f, 1f, 1f)
        }
        models["vfx_boss_iron"] = Template(3, 8, 11) { _, y, z ->
            if (abs(z) > 4.6f && abs(y) > 2.5f) null
            else if (abs(y) < 1.2f || abs(z) < 1.2f) brass
            else floatArrayOf(0.54f, 0.58f, 0.62f, 1f)
        }
        models["vfx_laser"] = Template(1, 1, 1) { _, _, _ -> floatArrayOf(0.30f, 1f, 0.80f, 1f) }
        models["vfx_railgun"] = Template(2, 2, 2) { _, _, _ -> floatArrayOf(1f, 0.30f, 0.78f, 1f) }
        models["vfx_ring_gold"] = Template(3, 2, 3) { _, _, _ -> floatArrayOf(1f, 0.84f, 0.34f, 1f) }

        models["leg"] = Template(3, 4, 3) { _, y, _ -> if (y < -.5f) dark else floatArrayOf(.46f, .31f, .14f, 1f) }
        models["spark"] = Template(1, 1, 1) { _, _, _ -> floatArrayOf(1f, .55f, .09f, 1f) }
        models["debris"] = Template(2, 2, 2) { x, y, z -> floatArrayOf(if (x + y + z > 0) .75f else .30f, .19f, .06f, 1f) }
    }
}

data class Source(val id: String, val model: Template, val x: Float, val y: Float, val z: Float, val angle: Float = 0f, val scale: Float = 1f, val flash: Float = 0f) {
    val c = cos(angle)
    val s = sin(angle)
    val hx = (abs(c) * model.w + abs(s) * model.d) * scale / 2 + 1.5f
    val hy = model.h * scale / 2 + 1.5f
    val hz = (abs(s) * model.w + abs(c) * model.d) * scale / 2 + 1.5f
    val bounds = floatArrayOf(x - hx, y - hy, z - hz, x + hx, y + hy, z + hz)
    val blocks = Grid.blocks(bounds)
    fun same(other: Source) = x == other.x && y == other.y && z == other.z && angle == other.angle && scale == other.scale && flash == other.flash && model === other.model
}
enum class VfxKind {
    MUZZLE_FLASH,
    IMPACT_RING,
    CRIT_SPIKE,
    BEAM_BOLT,
    NOVA_WAVE,
    TOWER_AURA,
    BLACK_HOLE,
}

data class VfxEvent(
    val kind: VfxKind,
    val x: Float,
    val y: Float,
    val z: Float,
    val colorHex: Long,
    val duration: Float = 0.42f,
    val radius: Float = 12f,
    val toX: Float = 0f,
    val toY: Float = 0f,
    val toZ: Float = 0f,
    var age: Float = 0f,
)

data class EnemyRenderSnapshot(
    val id: Int,
    val typeId: String,
    val isBoss: Boolean,
    val x: Float,
    val z: Float,
    val hp: Float,
    val displayHp: Float,
    val maxHp: Float,
    val shieldHp: Float,
    val maxShieldHp: Float,
    val telegraphing: Boolean,
    val destabilized: Boolean,
)

data class Effect(
    val x: Float,
    val z: Float,
    val birth: Float,
    val radius: Float,
    val r: Float = 1f,
    val g: Float = .47f,
    val b: Float = .055f,
) {
    val blocks = Grid.blocks(floatArrayOf(x - radius * 1.9f - 2, 0f, z - radius * 1.9f - 2, x + radius * 1.9f + 2, 4f, z + radius * 1.9f + 2))
}
data class Enemy(
    val id: Int,
    val typeId: String,
    val isBoss: Boolean,
    var x: Float,
    var z: Float,
    var hp: Float,
    var maxHp: Float,
    val phase: Float,
    var displayHp: Float = hp,
    var shieldHp: Float = 0f,
    var maxShieldHp: Float = 0f,
    var hitUntil: Float = 0f,
    var slowUntil: Float = 0f,
    var burnUntil: Float = 0f,
    var iceHits: Int = 0,
    var abilityTimer: Float = 2.5f,
    var abilityActiveUntil: Float = 0f,
    var telegraphUntil: Float = 0f,
    var destabilizedUntil: Float = 0f,
    var stunnedUntil: Float = 0f,
    var polarityArc: Boolean = false,
    var overheatTriggered: Boolean = false,
) {
    val priorityRank: Int get() = when {
        isBoss -> 4
        typeId == "shielder" || typeId == "sniper" -> 3
        typeId == "armored" || typeId == "brute" || typeId == "splitter" -> 2
        else -> 1
    }
}
data class Debris(val id: Int, var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, var life: Float, var angle: Float)
data class Shot(val fromX: Float, val fromY: Float, val fromZ: Float, val toX: Float, val toZ: Float, val birth: Float, val sparkModel: String, val toY: Float = 4.0f)

class Battle(val atlas: Atlas, var meta: MetaProfile = MetaProfile()) {
    companion object {
        const val MAX_WAVES = GameCatalog.STAGE_MAX_WAVES
    }
    var runMode: RunMode = RunMode.CAMPAIGN
    var activeDailyMutator: DailyMutatorDef? = null
    var lastDailyDelta: DailySettleDelta? = null
    var milestoneToast: String = ""
    var milestoneToastUntil: Float = 0f
    var bossAlertText: String = ""
    var bossAlertUntil: Float = 0f

    var time = 0f
    var serial = 0
    var kills = 0
    var escaped = 0
    var wave = 0
    var maxHealth = 120
    var health = 120
    var shield = 1
    var gold = 60
    var runPartsEarned = 0
    var runShardsEarned = 0
    var nextWave = 11f
    var cooldown = .4f
    var droneCooldown = .9f
    var angle = 0f
    var pulseCharge = 0.25f
    var endlessMode = false
    var runOutcome: String? = null // null | "victory" | "defeat"
    var pendingDraftWave = 0
    var lastDraftedWave = 0
    var rerollsLeft = 0
    private var twinBarrelToggle = false
    var explodedFactor = 0f
    var workshopCoresFactor = 0f
    var topFocusFactor = 0f
    var focusSegment: SegmentId? = null
    var towerFlash = 0f
    var towerSlowUntil = 0f
    var visualClock = 0f

    val inRunLevels = HashMap<String, Int>()
    val activeEvolutions = HashSet<String>()
    val pickedDraftCounts = LinkedHashMap<String, Int>()
    val pendingVfx = ConcurrentLinkedQueue<VfxEvent>()
    val enemies = ArrayList<Enemy>()
    val debris = ArrayList<Debris>()
    val effects = ArrayList<Effect>()
    val shots = ArrayList<Shot>()

    val level get() = 1 + kills / 8

    private var patrolAccumSec = 0f
    private var burnTickAccum = 0f
    private var shotCount = 0
    private var lastTargetId = -1
    private var rampStacks = 0
    private var pulseFrenzyUntil = 0f
    private var waveSurgeUntil = 0f
    private var chronoPulseAccum = 0f
    private var aegisReadyWave = 0
    private var singularityKillCounter = 0
    private var lifestealKillCounter = 0

    init { reset() }

    fun inRunLevel(id: String): Int = inRunLevels[id] ?: 0
    fun draftStacks(id: String): Int = pickedDraftCounts[id] ?: 0

    fun emitVfx(event: VfxEvent) {
        if (pendingVfx.size < 96) pendingVfx.add(event)
    }

    fun snapshotEnemies(): List<EnemyRenderSnapshot> {
        val list = ArrayList<EnemyRenderSnapshot>(enemies.size)
        for (e in enemies) {
            list.add(
                EnemyRenderSnapshot(
                    id = e.id,
                    typeId = e.typeId,
                    isBoss = e.isBoss,
                    x = e.x,
                    z = e.z,
                    hp = e.hp,
                    displayHp = e.displayHp,
                    maxHp = e.maxHp,
                    shieldHp = e.shieldHp,
                    maxShieldHp = e.maxShieldHp,
                    telegraphing = e.isBoss && (time < e.telegraphUntil || time < e.abilityActiveUntil),
                    destabilized = time < e.destabilizedUntil,
                ),
            )
        }
        return list
    }

    fun pickedDraftSnapshots(): List<PickedDraftSnapshot> {
        if (pickedDraftCounts.isEmpty()) return emptyList()
        val evoMap = GameCatalog.evolutions.associateBy { "d_${it.id}" }
        val cardMap = GameCatalog.draftCardsCatalog.associateBy { it.id }
        val list = ArrayList<PickedDraftSnapshot>(pickedDraftCounts.size)
        for ((id, count) in pickedDraftCounts) {
            if (count <= 0) continue
            val card = cardMap[id] ?: evoMap[id]?.let {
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
            } ?: continue
            list.add(PickedDraftSnapshot(card, count))
        }
        return list.sortedWith(
            compareBy<PickedDraftSnapshot> {
                when (it.card.rarity) {
                    DraftRarity.EVOLUTION -> 0
                    DraftRarity.CURSED -> 1
                    DraftRarity.EPIC -> 2
                    DraftRarity.RARE -> 3
                    DraftRarity.COMMON -> 4
                }
            },
        )
    }

    fun currentArena(): ArenaSpec {
        val aid = if (runMode == RunMode.DAILY_ENDLESS) {
            activeDailyMutator?.arenaId ?: meta.arenaId
        } else meta.arenaId
        return GameCatalog.arenas[aid.coerceIn(0, GameCatalog.arenas.lastIndex)]
    }

    fun effectiveRange(): Float {
        val sniperBonus = draftStacks("d_sniper_far") * 4f
        val berserkPenalty = draftStacks("d_pact_berserk") * 4f
        return (34f + inRunLevel("range") * 2f + meta.permLevel("p_rng") * 1.5f + sniperBonus - berserkPenalty).coerceIn(22f, 80f)
    }

    fun effectiveStasisRadius(): Float = (15f + inRunLevel("stasisR") * 2f).coerceAtMost(34f)

    fun effectiveDamage(isHeavyOrBoss: Boolean, enemyId: String? = null): Float {
        val tuningLv = meta.relicLevel("rel_tuning")
        val dmgLv = inRunLevel("dmg")
        val base = (16f + dmgLv * 5f) * GameCatalog.breakpointMult(dmgLv, tuningLv)

        val pAtkLv = meta.permLevel("p_atk")
        val permMul = (1f + pAtkLv * 0.12f) * GameCatalog.breakpointMult(pAtkLv, tuningLv)

        val pElemLv = meta.permLevel("p_elem")
        val elemMul = (1f + pElemLv * 0.10f) * GameCatalog.breakpointMult(pElemLv, tuningLv)

        var dmg = base * permMul * (0.85f + elemMul * 0.15f) * meta.totalGlobalDamageMultiplier()
        val elemPrism = draftStacks("d_elem_prism")
        if (elemPrism > 0) dmg *= (1f + 0.28f * elemPrism)
        val glassStacks = draftStacks("d_pact_glass")
        if (glassStacks > 0) dmg *= (1f + 0.55f * glassStacks)
        if (isHeavyOrBoss) {
            val pEliteLv = meta.permLevel("p_elite")
            val eliteMul = (1f + pEliteLv * 0.12f) * GameCatalog.breakpointMult(pEliteLv, tuningLv)
            val dailyPen = activeDailyMutator?.armorPenBonus ?: 0f
            dmg *= (1f + inRunLevel("armorPen") * 0.14f + dailyPen) * eliteMul
            if ((meta.selectedSpecs[SegmentId.MID] ?: 0) == 1) dmg *= 1.24f
            if ("st_boss_lock" in meta.unlockedStructs) dmg *= 1.28f
        }
        if (enemyId != null && meta.hasBestiaryMastery(enemyId)) {
            dmg *= 1.12f
        }
        return dmg.coerceAtMost(1e12f)
    }

    fun effectiveFireInterval(): Float {
        val rateLv = inRunLevel("rate")
        val pAspdLv = meta.permLevel("p_aspd")
        var rate = (1.65f + rateLv * 0.20f) * (1f + 0.15f * (rateLv / 10))
        rate *= (1f + pAspdLv * 0.06f) * (1f + 0.20f * (pAspdLv / 10))
        rate *= 1f + meta.relicLevel("rel_twin_gear") * 0.08f
        if ((meta.selectedSpecs[SegmentId.MID] ?: 0) == 0) rate *= 1.12f
        if (meta.hasAddon("twinBarrel")) rate *= 1.18f
        val berserk = draftStacks("d_pact_berserk")
        if (berserk > 0) rate *= (1f + 0.45f * berserk)
        if (time < pulseFrenzyUntil) rate *= 1.65f
        if (time < waveSurgeUntil) rate *= 1.30f
        if (time < towerSlowUntil) rate *= 0.80f
        val minInterval = if (meta.relicLevel("rel_twin_gear") >= 1 || time < pulseFrenzyUntil) 0.09f else 0.12f
        return (1f / rate).coerceIn(minInterval, 0.85f)
    }

    fun triggerBreakpointPulse() {
        towerFlash = 1f
        emitVfx(VfxEvent(VfxKind.TOWER_AURA, 0f, 18f, 0f, 0xFFFFD059L, duration = 0.70f, radius = 18f))
        if (meta.relicLevel("rel_tuning") >= 5 && enemies.isNotEmpty()) {
            val blast = effectiveDamage(false) * 2.5f
            enemies.forEach { e -> e.hp -= blast; e.hitUntil = time + 0.22f }
            effects.add(Effect(0f, 0f, time, 18f, r = 1f, g = 0.84f, b = 0.30f))
            emitVfx(VfxEvent(VfxKind.IMPACT_RING, 0f, 4f, 0f, 0xFFFFD059L, duration = 0.55f, radius = 36f))
        }
    }

    fun reset(keepEndless: Boolean = false, mode: RunMode = RunMode.CAMPAIGN) {
        runMode = mode
        meta.ensureDailyFresh()
        activeDailyMutator = if (mode == RunMode.DAILY_ENDLESS) GameCatalog.dailyMutatorFor(meta.dailyDayKey) else null
        lastDailyDelta = null
        milestoneToast = ""
        milestoneToastUntil = 0f
        bossAlertText = ""
        bossAlertUntil = 0f

        time = 0f; serial = 0; kills = 0; escaped = 0; wave = 0
        endlessMode = keepEndless || mode == RunMode.DAILY_ENDLESS
        runOutcome = null
        pendingDraftWave = 0
        lastDraftedWave = 0
        twinBarrelToggle = false
        runPartsEarned = 0
        runShardsEarned = 0
        patrolAccumSec = 0f
        burnTickAccum = 0f
        shotCount = 0
        lastTargetId = -1
        rampStacks = 0
        pulseFrenzyUntil = 0f
        waveSurgeUntil = 0f
        chronoPulseAccum = 0f
        aegisReadyWave = 0
        singularityKillCounter = 0
        lifestealKillCounter = 0
        towerSlowUntil = 0f
        activeEvolutions.clear()
        pickedDraftCounts.clear()
        pendingVfx.clear()
        inRunLevels.clear()
        inRunLevels["dmg"] = 1
        inRunLevels["rate"] = 1
        inRunLevels["maxHp"] = 0
        inRunLevels["shield"] = 1
        inRunLevels["goldKill"] = 1
        inRunLevels["charge"] = 1

        syncMaxHpFromMeta(fullHeal = true)
        shield = 1 + meta.permLevel("p_shCap") + if ("st_barrier_rig" in meta.unlockedStructs) 1 else 0
        gold = 60 + meta.permLevel("p_startG") * 25 + if ("ec_3" in meta.unlockedTree) 120 else 0
        val setReroll = if (meta.ownedRelicCount() >= 6) 1 else 0
        rerollsLeft = (if ("tk_2" in meta.unlockedTree) 1 else 0) + setReroll
        pulseCharge = 0.35f
        nextWave = 11f
        cooldown = .4f
        droneCooldown = .8f
        angle = 0f
        enemies.clear(); debris.clear(); effects.clear(); shots.clear()

        val skip = if (meta.tutorialStep == TutorialStep.COMPLETE && mode == RunMode.CAMPAIGN && !keepEndless) {
            meta.warpSkipWaves()
        } else 0
        if (skip > 0) {
            wave = skip
            gold += skip * 42
            milestoneToast = "折跃跳波 · 直抵 W${skip + 1}（+${skip * 42} 金晶）"
            milestoneToastUntil = 3.5f
        }
        spawn(10, spread = true)
    }

    fun syncMaxHpFromMeta(fullHeal: Boolean = false) {
        val tuningLv = meta.relicLevel("rel_tuning")
        val pHpLv = meta.permLevel("p_hp")
        val rHpLv = inRunLevel("maxHp")
        val baseHp = (120f + pHpLv * 18f) * GameCatalog.breakpointMult(pHpLv, tuningLv)
        val runHp = (rHpLv * 22f) * GameCatalog.breakpointMult(rHpLv, tuningLv)
        val monolithMul = 1f + meta.relicLevel("rel_monolith") * 0.18f
        val glassPenalty = 0.80f.pow(draftStacks("d_pact_glass"))
        val rawMax = (baseHp + runHp) * monolithMul * glassPenalty
        val nextMax = if (!rawMax.isFinite()) GameCatalog.MAX_SAFE_CURRENCY else rawMax.roundToInt().coerceIn(80, GameCatalog.MAX_SAFE_CURRENCY)
        val diff = nextMax - maxHealth
        maxHealth = nextMax
        if (fullHeal) health = maxHealth else if (diff > 0) health = min(maxHealth, health + diff) else health = min(health, maxHealth)
    }

    private fun baseSpeedFor(typeId: String): Float = when (typeId) {
        "scuttler" -> 6.2f
        "armored" -> 3.6f
        "brute" -> 2.8f
        "skater" -> 6.8f
        "shielder" -> 3.9f
        "splitter" -> 4.1f
        "sniper" -> 4.2f
        "mite" -> 8.2f
        "boss_vanguard" -> 1.85f
        "boss_glacier" -> 2.15f
        "boss_copper" -> 2.0f
        "boss_twin" -> 1.95f
        else -> 4.0f
    }

    private fun baseHpFor(typeId: String): Float = when (typeId) {
        "scuttler" -> 24f
        "armored" -> 58f
        "brute" -> 98f
        "skater" -> 36f
        "shielder" -> 54f
        "splitter" -> 68f
        "sniper" -> 46f
        "mite" -> 14f
        "boss_vanguard", "boss_glacier", "boss_copper", "boss_twin" -> 24f * 6.2f
        else -> 32f
    }

    private fun sizeFor(typeId: String): Float = when (typeId) {
        "scuttler" -> 0.82f
        "armored" -> 1.0f
        "brute" -> 1.14f
        "skater" -> 0.96f
        "shielder" -> 0.96f
        "splitter" -> 1.02f
        "sniper" -> 0.98f
        "mite" -> 0.68f
        else -> 1.28f
    }

    private fun registerEncounter(typeId: String) {
        if (meta.discoveredEnemies.add(typeId) && meta.tutorialStep == TutorialStep.COMPLETE) {
            val def = GameCatalog.bestiary.firstOrNull { it.id == typeId }
            if (def != null) {
                milestoneToast = "新图鉴解锁：${def.name}（图鉴可领 +15 晶屑）"
                milestoneToastUntil = time + 3.8f
            }
        }
    }

    private fun pickEnemyTypeForWave(arena: ArenaSpec, i: Int): String {
        val tier = meta.worldTier
        if (runMode == RunMode.DAILY_ENDLESS) {
            return when {
                wave <= 3 -> if (i % 3 == 0) "armored" else "scuttler"
                wave <= 8 -> arrayOf("scuttler", "armored", "skater", "brute")[i % 4]
                wave <= 15 -> arrayOf("skater", "shielder", "splitter", "armored", "brute")[i % 5]
                else -> arrayOf("skater", "shielder", "splitter", "sniper", "armored", "brute")[i % 6]
            }
        }
        val pool = ArrayList<String>()
        pool.add("scuttler")
        if (wave >= 2) pool.add("armored")
        if (wave >= 4) pool.add("brute")
        when (arena.id) {
            1 -> if (wave >= 2) { pool.add("skater"); pool.add("skater") }
            2 -> if (wave >= 2) { pool.add("splitter"); pool.add("shielder") }
            3 -> if (wave >= 2) { pool.add("sniper"); pool.add("shielder"); pool.add("splitter") }
        }
        if (tier >= 2 && wave >= 3) pool.add("shielder")
        if (tier >= 3 && wave >= 3) pool.add("splitter")
        if (tier >= 4 && wave >= 4) pool.add("sniper")
        return pool[i % pool.size]
    }

    private fun waveHpScale(): Float {
        val raw = if (runMode == RunMode.DAILY_ENDLESS) {
            val dmHp = activeDailyMutator?.enemyHpMul ?: 1f
            1.35 * 1.165.pow((wave - 1).coerceAtMost(140).toDouble()) * dmHp.toDouble()
        } else {
            val stageMul = GameCatalog.stageHpMultiplier(meta.worldTier, meta.arenaId).toDouble()
            val wMul = 1.115.pow((wave - 1).coerceAtMost(140).toDouble()) * (1.0 + 0.08 * ((wave - 1) / 5))
            stageMul * wMul
        }
        return if (!raw.isFinite()) 1e12f else raw.toFloat().coerceAtMost(1e12f)
    }

    fun spawn(count: Int = 9, spread: Boolean = false) {
        if (health <= 0 || runOutcome != null) return
        wave++
        if (runMode == RunMode.CAMPAIGN && wave > meta.highestCampaignWave) {
            meta.highestCampaignWave = wave
        }
        val arena = currentArena()
        val dirs = arena.threatDirs
        val wScale = waveHpScale()
        val extraSwarm = activeDailyMutator?.extraSwarm ?: 0
        val totalCount = if (runMode == RunMode.CAMPAIGN && meta.tutorialStep.index <= TutorialStep.FIRST_DRAFT.index && wave == 1) {
            6
        } else {
            count + extraSwarm
        }

        val isFinalBossWave = (runMode == RunMode.CAMPAIGN && !endlessMode && wave == MAX_WAVES) ||
            (endlessMode && wave % 10 == 0)
        val isMiniBossWave = (runMode == RunMode.CAMPAIGN && !isFinalBossWave && (wave == 10 || wave == 20))

        for (i in 0 until totalCount) {
            if (enemies.size >= 30) break
            val dir = dirs[i % dirs.size]
            val baseAngle = when (dir) { 0 -> -PI / 2.0; 1 -> 0.0; 2 -> PI / 2.0; else -> PI }
            val jitter = ((i * 2.39996 + wave * 1.1) % 1.0 - 0.5) * 0.95
            val a = (baseAngle + jitter).toFloat()
            val edge = 1f / max(abs(cos(a)) / (Grid.W / 2 - 7), abs(sin(a)) / (Grid.D / 2 - 7))
            val radius = edge * if (spread) .74f + (i % 3) * .06f else 1f
            var sx = cos(a) * radius
            var sz = sin(a) * radius
            // Keep spawns clear of the relocated outer-corner 3D glass parts hopper!
            if (sx > 76f && sz > 28f) {
                sz = 24f - (i % 3) * 6f
            }
            val typeId = pickEnemyTypeForWave(arena, i)
            val hp = baseHpFor(typeId) * wScale
            val sh = if (typeId == "shielder") hp * 0.65f else 0f
            registerEncounter(typeId)
            enemies.add(Enemy(++serial, typeId, false, sx, sz, hp, hp, i * 1.7f, shieldHp = sh, maxShieldHp = sh, abilityTimer = 2.0f + (i % 3) * 0.7f))
        }

        if (isFinalBossWave || isMiniBossWave) {
            val dir = dirs[0]
            val a = when (dir) { 0 -> -PI.toFloat() / 2f; 1 -> 0f; 2 -> PI.toFloat() / 2f; else -> PI.toFloat() }
            val edge = 1f / max(abs(cos(a)) / (Grid.W / 2 - 10), abs(sin(a)) / (Grid.D / 2 - 10))
            val bossId = if (runMode == RunMode.DAILY_ENDLESS) {
                GameCatalog.arenas[(wave / 10 - 1).mod(GameCatalog.arenas.size)].bossId
            } else arena.bossId
            val hpMult = if (isMiniBossWave) 0.52f else 1.0f
            val bossHp = baseHpFor(bossId) * wScale * hpMult
            val sh = if (bossId == "boss_twin") bossHp * 0.30f else 0f
            registerEncounter(bossId)
            enemies.add(Enemy(++serial, bossId, true, cos(a) * edge, sin(a) * edge, bossHp, bossHp, 0f, shieldHp = sh, maxShieldHp = sh, abilityTimer = 3.2f))
            val bDef = GameCatalog.bestiary.firstOrNull { it.id == bossId }
            bossAlertText = "⚠ 首领警报 · ${bDef?.name ?: arena.bossName}：${bDef?.abilityTitle ?: ""}"
            bossAlertUntil = time + 4.5f
        }
    }

    private fun spawnChildMites(x: Float, z: Float, count: Int, targetList: MutableList<Enemy> = enemies) {
        val wScale = waveHpScale()
        registerEncounter("mite")
        for (i in 0 until count) {
            if (enemies.size + (if (targetList === enemies) 0 else targetList.size) >= 34) break
            val a = i * (2f * PI.toFloat() / count) + time
            val mx = (x + cos(a) * 5.5f).coerceIn(-Grid.W / 2f + 6f, Grid.W / 2f - 6f)
            val mz = (z + sin(a) * 5.5f).coerceIn(-Grid.D / 2f + 6f, Grid.D / 2f - 6f)
            val hp = baseHpFor("mite") * wScale
            targetList.add(Enemy(++serial, "mite", false, mx, mz, hp, hp, i * 2.1f))
        }
    }

    private fun triggerSingularityCollapse(cx: Float, cz: Float) {
        val blast = effectiveDamage(true) * 3.0f
        enemies.filter { hypot(it.x - cx, it.z - cz) < 28f }.forEach { n ->
            if (!n.isBoss) {
                n.x += (cx - n.x) * 0.48f
                n.z += (cz - n.z) * 0.48f
            }
            n.hp -= blast
            n.hitUntil = time + 0.25f
        }
        effects.add(Effect(cx, cz, time, 19f, r = 0.78f, g = 0.45f, b = 1f))
        emitVfx(VfxEvent(VfxKind.BLACK_HOLE, cx, 5f, cz, 0xFFE29BFFL, duration = 0.85f, radius = 26f))
        emitVfx(VfxEvent(VfxKind.CRIT_SPIKE, cx, 5f, cz, 0xFFFFD059L, duration = 0.50f, radius = 16f))
    }

    fun kill(e: Enemy, powerful: Boolean = false) {
        if (!enemies.remove(e)) return
        kills++
        meta.enemyKills[e.typeId] = (meta.enemyKills[e.typeId] ?: 0) + 1

        val abacusMul = 1f + meta.relicLevel("rel_abacus") * 0.15f
        val dmGold = activeDailyMutator?.goldMul ?: 1f
        val greedMul = 1f + draftStacks("d_pact_greed") * 0.50f
        val bountyStacks = draftStacks("d_bounty_hunter")
        val eliteBountyMul = if (bountyStacks > 0 && e.priorityRank >= 2) (1f + 1.0f * bountyStacks) else 1f
        val goldMul = (1f + inRunLevel("goldKill") * 0.15f) * abacusMul * dmGold * greedMul * eliteBountyMul
        val baseGold = when {
            e.isBoss -> 95
            e.typeId == "brute" || e.typeId == "splitter" || e.typeId == "shielder" -> 18
            e.typeId == "armored" || e.typeId == "sniper" || e.typeId == "skater" -> 14
            e.typeId == "mite" -> 4
            else -> 8
        }
        gold = (gold.toLong() + (baseGold * goldMul).roundToInt().toLong()).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY.toLong()).toInt()
        if (bountyStacks > 0 && (e.isBoss || (e.priorityRank >= 2 && kills % 4 == 0))) {
            val partBonus = if (e.isBoss) 12 * bountyStacks else 2 * bountyStacks
            meta.addParts(partBonus)
            runPartsEarned += partBonus
        }

        val lsStacks = draftStacks("d_lifesteal")
        if (lsStacks > 0) {
            lifestealKillCounter++
            if (lifestealKillCounter >= 5) {
                lifestealKillCounter = 0
                val healAmt = max(3, (maxHealth * 0.03f * lsStacks).roundToInt())
                health = min(maxHealth, health + healAmt)
                emitVfx(VfxEvent(VfxKind.TOWER_AURA, 0f, 10f, 0f, 0xFF5CE8A7L, duration = 0.42f, radius = 14f))
            }
        }

        val pulseCardMul = 1f + draftStacks("d_pulse_charge") * 0.35f
        val chargeGain = (if (e.isBoss) 0.55f else 0.065f) * (1f + inRunLevel("charge") * 0.12f) * pulseCardMul
        pulseCharge = (pulseCharge + chargeGain).coerceAtMost(1f)

        if (e.typeId == "splitter") {
            if (time < e.burnUntil || "evo_lava" in activeEvolutions) {
                val blast = effectiveDamage(false) * 1.35f
                enemies.filter { hypot(it.x - e.x, it.z - e.z) < 18f }.forEach { n ->
                    n.hp -= blast; n.burnUntil = time + 2.2f; n.hitUntil = time + 0.18f
                }
                effects.add(Effect(e.x, e.z, time, 14f, r = 1f, g = 0.42f, b = 0.12f))
                emitVfx(VfxEvent(VfxKind.IMPACT_RING, e.x, 4f, e.z, 0xFFFF7A3DL, duration = 0.48f, radius = 20f))
            } else {
                spawnChildMites(e.x, e.z, 3)
            }
        }

        val infernoStacks = draftStacks("d_fire_inferno")
        if (infernoStacks > 0 && time < e.burnUntil) {
            val blast = effectiveDamage(false) * (1.10f * infernoStacks)
            enemies.filter { hypot(it.x - e.x, it.z - e.z) < 16f }.forEach { n ->
                n.hp -= blast; n.burnUntil = time + 2.0f; n.hitUntil = time + 0.16f
            }
            effects.add(Effect(e.x, e.z, time, 14f, r = 1f, g = 0.38f, b = 0.10f))
            emitVfx(VfxEvent(VfxKind.IMPACT_RING, e.x, 4.5f, e.z, 0xFFFF6828L, duration = 0.46f, radius = 19f))
        }

        val dist = hypot(e.x, e.z)
        if ("evo_lava" in activeEvolutions && dist <= effectiveStasisRadius() + 4f) {
            val splash = effectiveDamage(false) * 0.90f
            enemies.filter { hypot(it.x - e.x, it.z - e.z) < 16f }.forEach { n -> n.hp -= splash; n.hitUntil = time + .16f }
            emitVfx(VfxEvent(VfxKind.IMPACT_RING, e.x, 3.5f, e.z, 0xFFFF7A3DL, duration = 0.44f, radius = 17f))
        }

        if ("evo_singularity" in activeEvolutions) {
            singularityKillCounter++
            if (singularityKillCounter >= 16) {
                singularityKillCounter = 0
                triggerSingularityCollapse(e.x, e.z)
            }
        }

        val deathColor = when {
            e.isBoss -> 0xFFFFD059L
            powerful -> 0xFF5AE3DBL
            else -> meta.coreType.colorHex
        }
        effects.add(Effect(e.x, e.z, time, if (powerful || e.isBoss) 13.5f else 7.2f, r = meta.coreType.r, g = meta.coreType.g, b = meta.coreType.b))
        emitVfx(VfxEvent(VfxKind.IMPACT_RING, e.x, 4.2f, e.z, deathColor, duration = if (e.isBoss || powerful) 0.56f else 0.36f, radius = if (e.isBoss) 26f else if (powerful) 16f else 10.5f))
        if (e.isBoss || powerful) {
            emitVfx(VfxEvent(VfxKind.CRIT_SPIKE, e.x, 5.5f, e.z, 0xFFFFD059L, duration = 0.52f, radius = if (e.isBoss) 20f else 12f))
        }

        val debrisCount = if (powerful || e.isBoss) 56 else 22
        for (i in 0 until debrisCount) {
            val a = i * 2.39996f
            val v = 3.2f + (i % 7) * 1.25f
            debris.add(Debris(++serial, e.x, 4.5f, e.z, cos(a) * v, 7.5f + i % 6, sin(a) * v, 2.2f, a))
        }
        while (effects.size > 22) effects.removeAt(0)
        while (debris.size > 150) debris.removeAt(0)
    }

    fun triggerNovaPulse(): Boolean {
        if (enemies.isEmpty()) return false
        pulseCharge = 0f
        towerFlash = 1f
        emitVfx(VfxEvent(VfxKind.NOVA_WAVE, 0f, 5f, 0f, 0xFF5AE3DBL, duration = 0.95f, radius = 86f))
        emitVfx(VfxEvent(VfxKind.TOWER_AURA, 0f, 22f, 0f, 0xFFFFD059L, duration = 0.85f, radius = 22f))

        val frenzyStacks = draftStacks("d_pulse_frenzy")
        if (frenzyStacks > 0) {
            pulseFrenzyUntil = time + 5.5f + (frenzyStacks - 1) * 2.0f
        }
        val bossBonusPct = 0.16f * draftStacks("d_pulse_boss")
        for (e in enemies) {
            if (e.isBoss) {
                if (time < e.abilityActiveUntil || time < e.telegraphUntil) {
                    e.abilityActiveUntil = 0f
                    e.telegraphUntil = 0f
                    e.shieldHp = 0f
                    e.stunnedUntil = time + 2.5f
                    e.destabilizedUntil = time + 3.5f + draftStacks("d_pulse_boss") * 1.2f
                    e.hp -= e.maxHp * (0.14f + bossBonusPct)
                    e.hitUntil = time + 0.35f
                    bossAlertText = "✦ 脉冲打断成功！首领陷入 250% 失稳反噬！"
                    bossAlertUntil = time + 3.0f
                    emitVfx(VfxEvent(VfxKind.CRIT_SPIKE, e.x, 7f, e.z, 0xFFFFD059L, duration = 0.65f, radius = 22f))
                } else if (bossBonusPct > 0f) {
                    e.hp -= e.maxHp * bossBonusPct
                    e.destabilizedUntil = max(e.destabilizedUntil, time + 2.4f)
                    e.hitUntil = time + 0.3f
                    emitVfx(VfxEvent(VfxKind.CRIT_SPIKE, e.x, 7f, e.z, 0xFFFFD059L, duration = 0.55f, radius = 18f))
                }
            }
        }
        val overdriveStacks = draftStacks("d_pulse_overdrive")
        if (overdriveStacks > 0) {
            val waveDmg = effectiveDamage(false) * (1.80f * overdriveStacks)
            enemies.forEach { n -> n.hp -= waveDmg; n.hitUntil = time + 0.25f }
        }
        val killCap = 7 + overdriveStacks * 4
        val victims = enemies.filter { !it.isBoss }.sortedBy { hypot(it.x, it.z) }.take(killCap)
        victims.forEach { kill(it, powerful = true) }
        if ("evo_singularity" in activeEvolutions) {
            val anchor = enemies.firstOrNull()
            if (anchor != null) triggerSingularityCollapse(anchor.x, anchor.z)
        }
        effects.add(Effect(0f, 0f, time, 26f, r = 0.36f, g = 0.90f, b = 0.88f))
        return true
    }

    fun explode(): Boolean {
        val e = enemies.minByOrNull { hypot(it.x, it.z) } ?: return false
        kill(e, true); return true
    }

    fun applyDraftCard(card: DraftCardDef) {
        pickedDraftCounts[card.id] = (pickedDraftCounts[card.id] ?: 0) + 1
        when (card.id) {
            "d_stasis" -> {
                inRunLevels["stasisR"] = (inRunLevel("stasisR") + 2).coerceAtMost(14)
                inRunLevels["stasisP"] = (inRunLevel("stasisP") + 2).coerceAtMost(18)
            }
            "d_barrier" -> {
                shield += 2
                inRunLevels["maxHp"] = (inRunLevel("maxHp") + 2).coerceAtMost(100)
                syncMaxHpFromMeta()
            }
            "d_thorns" -> {
                inRunLevels["thorns"] = (inRunLevel("thorns") + 2).coerceAtMost(50)
                inRunLevels["repair"] = (inRunLevel("repair") + 1).coerceAtMost(25)
            }
            "d_regen_hull" -> {
                inRunLevels["repair"] = (inRunLevel("repair") + 2).coerceAtMost(25)
                health = min(maxHealth, health + (maxHealth * 0.30f).roundToInt())
            }
            "d_rapid" -> {
                inRunLevels["rate"] = (inRunLevel("rate") + 2).coerceAtMost(60)
                inRunLevels["range"] = (inRunLevel("range") + 1).coerceAtMost(20)
            }
            "d_crit" -> {
                inRunLevels["crit"] = (inRunLevel("crit") + 3).coerceAtMost(25)
                inRunLevels["critDmg"] = (inRunLevel("critDmg") + 2).coerceAtMost(40)
            }
            "d_pierce" -> {
                inRunLevels["dmg"] = (inRunLevel("dmg") + 2).coerceAtMost(100)
                inRunLevels["armorPen"] = (inRunLevel("armorPen") + 2).coerceAtMost(25)
            }
            "d_fire", "d_ice", "d_arc" -> {
                inRunLevels["dmg"] = (inRunLevel("dmg") + 2).coerceAtMost(100)
                inRunLevels["overclk"] = (inRunLevel("overclk") + 1).coerceAtMost(15)
            }
            "d_elem_prism" -> {
                inRunLevels["overclk"] = (inRunLevel("overclk") + 2).coerceAtMost(15)
            }
            "d_pulse_charge" -> {
                inRunLevels["charge"] = (inRunLevel("charge") + 2).coerceAtMost(20)
                pulseCharge = (pulseCharge + 0.35f).coerceAtMost(1f)
            }
            "d_econ" -> {
                gold = (gold + 160).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY)
                inRunLevels["goldKill"] = (inRunLevel("goldKill") + 1).coerceAtMost(30)
            }
            "d_supply_crate" -> {
                health = maxHealth
                shield += 1
                gold = (gold + 100).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY)
            }
            "d_vault_interest" -> {
                inRunLevels["interest"] = (inRunLevel("interest") + 3).coerceAtMost(20)
                gold = (gold + 120).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY)
            }
            "d_blueprint_drop" -> {
                inRunLevels["freeUp"] = (inRunLevel("freeUp") + 3).coerceAtMost(25)
                val keys = arrayOf("dmg", "rate", "crit", "maxHp", "armorPen", "goldKill")
                repeat(2) { stepIdx ->
                    val key = keys[(wave + stepIdx * 3 + kills) % keys.size]
                    val def = GameCatalog.inRunUpgrades.first { it.id == key }
                    inRunLevels[key] = (inRunLevel(key) + 1).coerceAtMost(def.maxLevel)
                    if (key == "maxHp") syncMaxHpFromMeta()
                }
            }
            "d_parts_salvage" -> {
                meta.addParts(18)
                runPartsEarned += 18
            }
            "d_pact_glass" -> {
                syncMaxHpFromMeta()
            }
            "d_pact_greed" -> {
                gold = (gold + 280).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY)
            }
            "d_pact_bloodcrit" -> {
                shield = 0
            }
            else -> {
                if (card.evolutionId != null) {
                    activeEvolutions.add(card.evolutionId)
                    inRunLevels["dmg"] = (inRunLevel("dmg") + 3).coerceAtMost(100)
                }
            }
        }
        towerFlash = 1f
        emitVfx(VfxEvent(VfxKind.TOWER_AURA, 0f, 16f, 0f, card.accentHex, duration = 0.72f, radius = 20f))
        pendingDraftWave = 0
    }

    fun stepAmbient(dt: Float) {
        if (meta.isHopperUnlocked) {
            patrolAccumSec += dt
            if (patrolAccumSec >= 9f) {
                patrolAccumSec -= 9f
                val cap = meta.hopperCapParts()
                if (meta.hopperParts < cap) meta.hopperParts = min(cap, meta.hopperParts + 1)
            }
        }
        step(dt, ambientSafe = true)
    }

    private fun damageTower(rawDmg: Int, ambientSafe: Boolean) {
        if (ambientSafe) return
        if (shield > 0) {
            shield--
            emitVfx(VfxEvent(VfxKind.IMPACT_RING, 0f, 8f, 0f, 0xFF5AE3DBL, duration = 0.45f, radius = 22f))
            if ("evo_tesla" in activeEvolutions) {
                enemies.sortedBy { hypot(it.x, it.z) }.take(5).forEach { z ->
                    shots.add(Shot(0f, 18f, 0f, z.x, z.z, time, "spark_arc"))
                    emitVfx(VfxEvent(VfxKind.BEAM_BOLT, 0f, 18f, 0f, 0xFFB589FFL, duration = 0.28f, radius = 1.6f, toX = z.x, toY = 5f, toZ = z.z))
                    z.shieldHp = 0f
                    z.hp -= effectiveDamage(false) * 1.45f
                    z.hitUntil = time + .18f
                }
            }
            val sbStacks = draftStacks("d_shield_burst")
            if (sbStacks > 0) {
                val blast = effectiveDamage(false) * (1.35f * sbStacks)
                enemies.filter { hypot(it.x, it.z) < 26f }.forEach { n ->
                    n.hp -= blast; n.hitUntil = time + 0.2f
                    if (!n.isBoss) {
                        val dd = max(1f, hypot(n.x, n.z))
                        n.x = (n.x + n.x / dd * 8f).coerceIn(-Grid.W / 2f + 6f, Grid.W / 2f - 6f)
                        n.z = (n.z + n.z / dd * 8f).coerceIn(-Grid.D / 2f + 6f, Grid.D / 2f - 6f)
                    }
                }
                emitVfx(VfxEvent(VfxKind.IMPACT_RING, 0f, 5f, 0f, 0xFF7FF2E2L, duration = 0.52f, radius = 30f))
            }
        } else {
            val armorPct = ((10 + meta.permLevel("p_armor") * 2) +
                if ((meta.selectedSpecs[SegmentId.BASE] ?: 0) == 0) 15 else 0).coerceAtMost(60)
            val dmg = max(2, (rawDmg * (100 - armorPct) / 100f).roundToInt())
            health = max(0, health - dmg)
            emitVfx(VfxEvent(VfxKind.IMPACT_RING, 0f, 12f, 0f, 0xFFFF5C4DL, duration = 0.35f, radius = 16f))
            val aegisStacks = draftStacks("d_aegis_last")
            if (aegisStacks > 0 && health > 0 && health < (maxHealth * 0.35f) && wave >= aegisReadyWave) {
                aegisReadyWave = wave + 5
                shield += 3 + (aegisStacks - 1)
                enemies.filter { hypot(it.x, it.z) < 28f && !it.isBoss }.forEach { n ->
                    val dd = max(1f, hypot(n.x, n.z))
                    n.x = (n.x + n.x / dd * 14f).coerceIn(-Grid.W / 2f + 6f, Grid.W / 2f - 6f)
                    n.z = (n.z + n.z / dd * 14f).coerceIn(-Grid.D / 2f + 6f, Grid.D / 2f - 6f)
                    n.stunnedUntil = time + 1.2f
                }
                emitVfx(VfxEvent(VfxKind.TOWER_AURA, 0f, 14f, 0f, 0xFFFFD059L, duration = 0.72f, radius = 26f))
                milestoneToast = "👑 绝境圣盾触发！护盾 +${2 + aegisStacks} 并击退近敌！"
                milestoneToastUntil = time + 3.0f
            }
        }
    }

    private fun awardCampaignWaveMilestone(clearedWave: Int) {
        if (runMode != RunMode.CAMPAIGN || clearedWave !in GameCatalog.stageMilestoneWaves) return
        val sIdx = GameCatalog.globalStageIndex(meta.worldTier, meta.arenaId)
        val key = "${sIdx}_$clearedWave"
        if (!meta.claimedStageMilestones.add(key)) return
        val baseRate = GameCatalog.stageBasePatrolRate(meta.worldTier, meta.arenaId)
        val partsBonus = (baseRate * (0.8f + clearedWave * 0.08f)).roundToInt().coerceAtLeast(18)
        meta.addParts(partsBonus)
        runPartsEarned += partsBonus
        var msg = "★ W$clearedWave 里程碑首达：+$partsBonus 零件"
        if (meta.isRelicVaultUnlocked && clearedWave % 10 == 0) {
            val sh = 18 + meta.worldTier * 6
            meta.relicShards += sh
            runShardsEarned += sh
            msg += " · +$sh 晶屑"
        }
        milestoneToast = msg
        milestoneToastUntil = time + 4.0f
    }

    fun step(dt: Float, ambientSafe: Boolean = false) {
        if (health <= 0 || (!ambientSafe && runOutcome != null)) return
        time += dt
        if (towerFlash > 0f) towerFlash = max(0f, towerFlash - dt * 2.5f)
        val arena = currentArena()
        val dmSpeed = activeDailyMutator?.enemySpeedMul ?: 1f
        val stasisR = effectiveStasisRadius()
        val baseSpecStasis = (meta.selectedSpecs[SegmentId.BASE] ?: 0) == 1
        val frostCompassBonus = meta.relicLevel("rel_frost_compass") * 0.015f
        val stasisSlow = (0.24f + inRunLevel("stasisP") * 0.03f + meta.permLevel("p_stasis") * 0.02f +
            (if (baseSpecStasis) 0.14f else 0f) + frostCompassBonus).coerceAtMost(0.74f)

        val spawnedDuringStep = ArrayList<Enemy>()
        val iterator = enemies.iterator()
        while (iterator.hasNext()) {
            val e = iterator.next()
            // Smooth delayed trailing HP drain for 3D overhead HP bar!
            if (e.displayHp > e.hp) {
                if (time >= e.hitUntil - 0.05f) {
                    val ease = max(e.maxHp * 0.45f, (e.displayHp - e.hp) * 5.8f) * dt
                    e.displayHp = max(e.hp, e.displayHp - ease)
                }
            } else if (e.displayHp < e.hp) {
                e.displayHp = e.hp
            }
            val d = hypot(e.x, e.z)
            if (time < e.stunnedUntil) continue

            e.abilityTimer -= dt
            when (e.typeId) {
                "skater" -> {
                    if (e.abilityTimer <= 0f) {
                        e.abilityTimer = 3.2f
                        e.abilityActiveUntil = time + 1.4f
                    }
                    if (time < e.abilityActiveUntil && (time < e.slowUntil || d <= stasisR)) {
                        e.abilityActiveUntil = 0f
                        e.destabilizedUntil = time + 2.8f
                        e.hitUntil = time + 0.25f
                    }
                }
                "sniper" -> {
                    if (d <= 33f && e.abilityTimer <= 0f) {
                        e.abilityTimer = 4.2f
                        e.telegraphUntil = time + 0.45f
                        shots.add(Shot(e.x, 5.5f, e.z, 0f, 0f, time, "vfx_laser", toY = 22f))
                        emitVfx(VfxEvent(VfxKind.BEAM_BOLT, e.x, 5.5f, e.z, 0xFF5AE3DBL, duration = 0.28f, radius = 1.2f, toX = 0f, toY = 22f, toZ = 0f))
                        damageTower(8, ambientSafe)
                    }
                }
                "boss_vanguard" -> {
                    if (e.abilityTimer <= 0f) {
                        e.abilityTimer = 6.2f
                        e.abilityActiveUntil = time + 3.0f
                        if (enemies.size + spawnedDuringStep.size < 26) {
                            val hp = baseHpFor("armored") * waveHpScale() * 0.65f
                            spawnedDuringStep.add(Enemy(++serial, "armored", false, e.x + 6f, e.z + 4f, hp, hp, time))
                        }
                    }
                }
                "boss_glacier" -> {
                    if (e.abilityTimer <= 0f) {
                        e.abilityTimer = 6.5f
                        e.telegraphUntil = time + 1.4f
                        e.abilityActiveUntil = time + 3.0f
                        if (e.hp < e.maxHp * 0.55f) {
                            towerSlowUntil = time + 2.0f
                            shots.add(Shot(e.x, 7f, e.z, 0f, 0f, time, "spark_ice", toY = 26f))
                            emitVfx(VfxEvent(VfxKind.BEAM_BOLT, e.x, 7f, e.z, 0xFF7FF2E2L, duration = 0.30f, radius = 1.5f, toX = 0f, toY = 26f, toZ = 0f))
                        }
                    }
                    if (time >= e.telegraphUntil && time < e.abilityActiveUntil && (time < e.slowUntil || d <= stasisR)) {
                        e.abilityActiveUntil = 0f
                        e.stunnedUntil = time + 1.2f
                        e.destabilizedUntil = time + 4.0f
                        bossAlertText = "❄ 寒霜冲锋已截停！首领陷入 250% 弱点失稳！"
                        bossAlertUntil = time + 2.8f
                        emitVfx(VfxEvent(VfxKind.IMPACT_RING, e.x, 5f, e.z, 0xFF7FF2E2L, duration = 0.52f, radius = 22f))
                    }
                }
                "boss_copper" -> {
                    if (e.abilityTimer <= 0f) {
                        e.abilityTimer = 5.0f
                        // FIXED CME BUG: spawn into spawnedDuringStep instead of mutating enemies inside iterator!
                        spawnChildMites(e.x, e.z, 2, spawnedDuringStep)
                    }
                    if (!e.overheatTriggered && e.hp < e.maxHp * 0.5f) {
                        e.overheatTriggered = true
                        e.shieldHp = e.maxHp * 0.22f
                        e.maxShieldHp = e.shieldHp
                        bossAlertText = "🜂 赤铜破阵者过热！持续灼烧可引爆炉心！"
                        bossAlertUntil = time + 3.2f
                        emitVfx(VfxEvent(VfxKind.IMPACT_RING, e.x, 6f, e.z, 0xFFFF7A3DL, duration = 0.55f, radius = 24f))
                    }
                }
                "boss_twin" -> {
                    if (e.abilityTimer <= 0f) {
                        e.abilityTimer = 7.0f
                        e.polarityArc = !e.polarityArc
                        if (e.polarityArc) {
                            e.shieldHp = e.maxHp * 0.20f
                            e.maxShieldHp = e.shieldHp
                        }
                        e.telegraphUntil = time + 1.8f
                    }
                    if (e.telegraphUntil > 0f && time >= e.telegraphUntil) {
                        e.telegraphUntil = 0f
                        shots.add(Shot(e.x - 3f, 8f, e.z, 0f, 0f, time, "vfx_railgun", toY = 24f))
                        shots.add(Shot(e.x + 3f, 8f, e.z, 0f, 0f, time, "vfx_railgun", toY = 24f))
                        emitVfx(VfxEvent(VfxKind.BEAM_BOLT, e.x - 3f, 8f, e.z, 0xFFFF4CB2L, duration = 0.35f, radius = 2.0f, toX = 0f, toY = 24f, toZ = 0f))
                        emitVfx(VfxEvent(VfxKind.BEAM_BOLT, e.x + 3f, 8f, e.z, 0xFFFF4CB2L, duration = 0.35f, radius = 2.0f, toX = 0f, toY = 24f, toZ = 0f))
                        damageTower(18, ambientSafe)
                    }
                }
            }

            val stopDist = if (e.typeId == "sniper") 31.5f else 0f
            if (d > stopDist) {
                val greedSpd = 1f + draftStacks("d_pact_greed") * 0.12f
                var spd = baseSpeedFor(e.typeId) * arena.speedMul * dmSpeed * greedSpd
                if (e.typeId == "skater" && time < e.abilityActiveUntil) spd *= 1.60f
                if (e.typeId == "boss_glacier") {
                    spd = when {
                        time < e.telegraphUntil -> 0.15f
                        time < e.abilityActiveUntil -> spd * 2.35f
                        else -> spd
                    }
                }
                if (e.typeId == "boss_copper" && e.overheatTriggered) spd *= 1.25f
                if (d <= stasisR) spd *= (1f - stasisSlow)
                if (time < e.slowUntil) spd *= 0.58f
                val travel = min(dt * spd, d - stopDist)
                if (d > 0f) { e.x -= e.x / d * travel; e.z -= e.z / d * travel }
            }

            if (hypot(e.x, e.z) < 6.8f) {
                iterator.remove()
                escaped++
                val raw = when {
                    e.isBoss -> 42
                    e.typeId == "brute" -> 24
                    e.typeId == "armored" || e.typeId == "splitter" -> 12
                    else -> 7
                }
                damageTower(raw, ambientSafe)
                if (!ambientSafe) {
                    val tuningLv = meta.relicLevel("rel_tuning")
                    val thLv = inRunLevel("thorns")
                    val pThLv = meta.permLevel("p_thorns")
                    val thorns = (thLv * 20f * GameCatalog.breakpointMult(thLv, tuningLv)) +
                        (pThLv * 14f * GameCatalog.breakpointMult(pThLv, tuningLv))
                    if (thorns > 0f) {
                        enemies.filter { hypot(it.x, it.z) < 20f }.forEach { n -> n.hp -= thorns; n.hitUntil = time + .12f }
                    }
                }
            }
        }
        if (spawnedDuringStep.isNotEmpty()) enemies.addAll(spawnedDuringStep)

        // Chrono Stasis Pulse card (d_chrono_freeze): periodically stuns near-tower enemies!
        val chronoStacks = draftStacks("d_chrono_freeze")
        if (chronoStacks > 0) {
            chronoPulseAccum += dt
            if (chronoPulseAccum >= 3.5f) {
                chronoPulseAccum = 0f
                val nearEnemies = enemies.filter { hypot(it.x, it.z) < 14f + chronoStacks * 2.5f }
                if (nearEnemies.isNotEmpty()) {
                    nearEnemies.forEach { n -> n.stunnedUntil = max(n.stunnedUntil, time + 0.65f + (chronoStacks - 1) * 0.2f); n.hitUntil = time + 0.2f }
                    emitVfx(VfxEvent(VfxKind.IMPACT_RING, 0f, 4f, 0f, 0xFF7FF2E2L, duration = 0.50f, radius = 16f + chronoStacks * 3f))
                }
            }
        }

        burnTickAccum += dt
        if (burnTickAccum >= 0.4f) {
            burnTickAccum = 0f
            val scorchMul = 1f + draftStacks("d_fire_scorch") * 0.90f
            val burnDmg = effectiveDamage(false) * 0.28f * scorchMul
            val dead = ArrayList<Enemy>()
            for (e in enemies) {
                if (time < e.burnUntil) {
                    e.hp -= burnDmg
                    e.hitUntil = time + .08f
                    if (e.typeId == "boss_copper" && e.overheatTriggered) {
                        e.hp -= e.maxHp * 0.025f
                    }
                    if (e.hp <= 0f) dead.add(e)
                }
            }
            dead.forEach { kill(it) }
        }

        val range = effectiveRange()
        val focusHeavy = (meta.selectedSpecs[SegmentId.MID] ?: 0) == 1
        cooldown -= dt
        val inRange = enemies.filter { hypot(it.x, it.z) < range }
        val target = if (focusHeavy) {
            inRange.maxWithOrNull(compareBy<Enemy> { it.priorityRank }.thenBy { -hypot(it.x, it.z) })
        } else {
            inRange.minByOrNull { hypot(it.x, it.z) }
        }
        if (target != null) {
            angle = atan2(-target.x, -target.z)
            if (cooldown <= 0f) {
                cooldown = effectiveFireInterval()
                shotCount++
                val fx = -sin(angle)
                val fz = -cos(angle)
                val muzzleX: Float
                val muzzleZ: Float
                if (meta.hasAddon("twinBarrel")) {
                    twinBarrelToggle = !twinBarrelToggle
                    val side = if (twinBarrelToggle) 1f else -1f
                    muzzleX = fx * 9.8f + cos(angle) * 2.1f * side
                    muzzleZ = fz * 9.8f - sin(angle) * 2.1f * side
                } else {
                    muzzleX = fx * 10.2f
                    muzzleZ = fz * 10.2f
                }
                emitVfx(VfxEvent(VfxKind.MUZZLE_FLASH, muzzleX, Atlas.TURRET_Y, muzzleZ, meta.coreType.colorHex, duration = 0.18f, radius = 5.2f))
                fireCoreShot(target, meta.coreType, fromX = muzzleX, fromY = Atlas.TURRET_Y, fromZ = muzzleZ, isPrimary = true)

                // Split-Shot card (d_split_shot): fire extra homing side bolts at nearby targets!
                val splitCount = draftStacks("d_split_shot")
                if (splitCount > 0) {
                    val extras = inRange.filter { it !== target }.sortedBy { hypot(it.x, it.z) }.take(splitCount)
                    for (extraTgt in extras) {
                        fireCoreShot(extraTgt, meta.coreType, fromX = muzzleX, fromY = Atlas.TURRET_Y, fromZ = muzzleZ, dmgScale = 0.70f, isPrimary = false)
                    }
                }

                // Golden Evolution: Starlance Piercing Rail Beam every 4th shot!
                if ("evo_starlance" in activeEvolutions && shotCount % 4 == 0) {
                    val td = max(1f, hypot(target.x, target.z))
                    val dirX = target.x / td
                    val dirZ = target.z / td
                    val beamLen = 96f
                    val endX = dirX * beamLen
                    val endZ = dirZ * beamLen
                    val lanceDmg = effectiveDamage(true) * 2.60f
                    enemies.forEach { n ->
                        val proj = n.x * dirX + n.z * dirZ
                        if (proj > 0f && proj <= beamLen) {
                            val perp = abs(n.x * (-dirZ) + n.z * dirX)
                            if (perp <= 9.5f) {
                                n.hp -= lanceDmg
                                n.hitUntil = time + 0.22f
                            }
                        }
                    }
                    emitVfx(VfxEvent(VfxKind.BEAM_BOLT, muzzleX, Atlas.TURRET_Y, muzzleZ, 0xFFFFE07DL, duration = 0.36f, radius = 2.6f, toX = endX, toY = 5.5f, toZ = endZ))
                }

                if (meta.hasAddon("subCoreOrb")) {
                    val subCore = when (meta.coreType) {
                        CoreType.FIRE -> CoreType.ICE
                        CoreType.ICE -> CoreType.FIRE
                        CoreType.ARC -> CoreType.FIRE
                    }
                    fireCoreShot(target, subCore, fromX = cos(-time * 1.9f) * 9f, fromY = 42f, fromZ = sin(-time * 1.9f) * 9f, dmgScale = 0.42f, isPrimary = false)
                }
            }
        }

        // Auto-Cast Nova Pulse when toggled on and fully charged with active targets!
        if (!ambientSafe && meta.autoCastPulse && meta.tutorialStep == TutorialStep.COMPLETE && pulseCharge >= 0.99f && enemies.isNotEmpty()) {
            triggerNovaPulse()
        }

        if (meta.hasAddon("dronePod")) {
            droneCooldown -= dt
            if (droneCooldown <= 0f) {
                val dtgt = enemies.firstOrNull { it.typeId == "sniper" } ?: inRange.minByOrNull { it.hp }
                if (dtgt != null) {
                    droneCooldown = 0.72f
                    val da = time * 1.4f
                    fireCoreShot(dtgt, meta.coreType, fromX = cos(da) * 12f, fromY = 26f, fromZ = sin(da) * 12f, dmgScale = 0.58f)
                }
            }
        }

        val deadNow = enemies.filter { it.hp <= 0f }
        deadNow.forEach { kill(it) }

        for (p in debris) {
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt; p.vy -= 16 * dt; p.life -= dt; p.angle += dt * 3
            if (p.y < 1.4f) { p.y = 1.4f; p.vy = abs(p.vy) * .2f; p.vx *= .92f; p.vz *= .92f }
        }
        debris.removeAll { it.life <= 0 }
        effects.removeAll { time - it.birth >= 8 }
        shots.removeAll { time - it.birth >= .20f }

        if (!ambientSafe && health <= 0) {
            runOutcome = "defeat"
            meta.totalRuns++
            if (runMode == RunMode.DAILY_ENDLESS) {
                val delta = meta.settleDailyRun(wave, kills)
                lastDailyDelta = delta
                runPartsEarned += delta.partsAwarded
                runShardsEarned += delta.shardsAwarded
            } else {
                val clearMul = (1f + meta.permLevel("p_clearP") * 0.10f) * meta.aetherEconomyMultiplier()
                val baseP = max(12, ((wave * 4 + kills / 4) * clearMul).roundToInt())
                runPartsEarned += baseP
                meta.addParts(baseP)
            }
            return
        }

        if (enemies.isEmpty() || time >= nextWave) {
            if (ambientSafe) {
                if (enemies.size < 14) spawn(8, spread = false)
                nextWave = time + 9f
                return
            }
            if (enemies.isEmpty()) {
                awardCampaignWaveMilestone(wave)

                if (runMode == RunMode.CAMPAIGN && !endlessMode && wave >= MAX_WAVES) {
                    runOutcome = "victory"
                    meta.totalRuns++
                    val sIdx = GameCatalog.globalStageIndex(meta.worldTier, meta.arenaId)
                    val isFirst = meta.clearedStages.add(sIdx)
                    if (meta.arenaId == GameCatalog.arenas.lastIndex) {
                        meta.highestWorldTier = max(meta.highestWorldTier, meta.worldTier + 1)
                    }
                    val clearMul = (1f + meta.permLevel("p_clearP") * 0.10f) * meta.aetherEconomyMultiplier()
                    val stagePatrol = GameCatalog.stageBasePatrolRate(meta.worldTier, meta.arenaId)
                    val firstBounty = if (isFirst) (stagePatrol * 6.0f).roundToInt() else 0
                    val earned = ((stagePatrol * 2.2f + firstBounty) * clearMul).roundToInt().coerceAtLeast(35)
                    runPartsEarned += earned
                    meta.addParts(earned)
                    if (isFirst && meta.isRelicVaultUnlocked) {
                        val sh = 35 + meta.worldTier * 10
                        meta.relicShards += sh
                        runShardsEarned += sh
                    }
                    return
                }

                val abacusMul = 1f + meta.relicLevel("rel_abacus") * 0.15f
                val interest = (gold * inRunLevel("interest") * 0.04f * abacusMul).roundToInt().coerceAtMost(500_000)
                gold = (gold.toLong() + 26L + interest.toLong()).coerceAtMost(GameCatalog.MAX_SAFE_CURRENCY.toLong()).toInt()
                val heal = inRunLevel("repair") * 10 + meta.permLevel("p_regen") * 4 +
                    if ("st_auto_mend" in meta.unlockedStructs) (maxHealth * 0.15f).roundToInt() else 0
                health = min(maxHealth, health + heal)
                if ("st_barrier_rig" in meta.unlockedStructs && shield < 1 + meta.permLevel("p_shCap")) shield++
                if (meta.relicLevel("rel_monolith") >= 5 && wave % 10 == 0) shield++

                val waveSurge = draftStacks("d_wave_surge")
                if (waveSurge > 0) {
                    pulseCharge = (pulseCharge + 0.25f * waveSurge).coerceAtMost(1f)
                    waveSurgeUntil = time + 4.0f + (waveSurge - 1) * 1.5f
                }
                val salvage = draftStacks("d_parts_salvage")
                if (salvage > 0 && wave % 3 == 0) {
                    val pGain = 8 * salvage
                    meta.addParts(pGain)
                    runPartsEarned += pGain
                }

                val freePct = inRunLevel("freeUp") * 3 + (if (meta.relicLevel("rel_abacus") >= 5) 4 else 0)
                if (freePct > 0 && ((wave * 53 + kills * 17) and 0x7fffffff) % 100 < freePct) {
                    val key = arrayOf("dmg", "rate", "maxHp", "crit")[wave % 4]
                    val def = GameCatalog.inRunUpgrades.first { it.id == key }
                    inRunLevels[key] = (inRunLevel(key) + 1).coerceAtMost(def.maxLevel)
                    if (key == "maxHp") syncMaxHpFromMeta()
                }
            }

            // Reliable Roguelike 3-Choice Draft trigger (fires even if nextWave timer elapsed — NEVER skipped!):
            // Tutorial: W1/W2; Campaign & Endless & Daily: every 3 waves (W3, W6, W9, W12, W15, W18, W21, W24, W27...)
            val isTutorialDraft = meta.tutorialStep == TutorialStep.FIRST_DRAFT && (wave == 1 || wave == 2)
            val isCadenceDraft = meta.tutorialStep == TutorialStep.COMPLETE &&
                wave >= 3 && wave % 3 == 0 && (endlessMode || runMode == RunMode.DAILY_ENDLESS || wave < MAX_WAVES)
            if (wave > lastDraftedWave && (isTutorialDraft || isCadenceDraft)) {
                lastDraftedWave = wave
                pendingDraftWave = wave
                nextWave = time + 12f
                return
            }

            if (wave < MAX_WAVES || endlessMode || runMode == RunMode.DAILY_ENDLESS) {
                spawn(8 + min(12, wave / 2))
                nextWave = time + 12f
            }
        }
    }

    private fun fireCoreShot(
        target: Enemy,
        core: CoreType,
        fromX: Float,
        fromY: Float,
        fromZ: Float,
        dmgScale: Float = 1f,
        isPrimary: Boolean = true,
    ) {
        val sparkKey = "spark_${core.id}"
        shots.add(Shot(fromX, fromY, fromZ, target.x, target.z, time, sparkKey))
        emitVfx(VfxEvent(VfxKind.BEAM_BOLT, fromX, fromY, fromZ, core.colorHex, duration = 0.28f, radius = if (isPrimary) 2.2f else 1.4f, toX = target.x, toY = 4.8f, toZ = target.z))
        if (isPrimary) {
            emitVfx(VfxEvent(VfxKind.IMPACT_RING, target.x, 4.2f, target.z, core.colorHex, duration = 0.34f, radius = 8.5f))
        }
        var dmg = effectiveDamage(target.priorityRank >= 2, target.typeId) * dmgScale

        // Ramp Combo (d_ramp_combo): consecutive hits on same target stack damage!
        if (isPrimary) {
            val rampCards = draftStacks("d_ramp_combo")
            if (rampCards > 0) {
                if (target.id == lastTargetId) rampStacks = (rampStacks + 1).coerceAtMost(7) else { lastTargetId = target.id; rampStacks = 0 }
                dmg *= (1f + min(1.20f * rampCards, rampStacks * 0.18f * rampCards))
            }
        }

        // Far-Range Sniper Optics (d_sniper_far): up to +45% dmg per stack at max range!
        val sniperStacks = draftStacks("d_sniper_far")
        if (sniperStacks > 0) {
            val distRatio = (hypot(target.x, target.z) / max(24f, effectiveRange())).coerceIn(0f, 1f)
            dmg *= (1f + 0.45f * sniperStacks * distRatio)
        }

        // Scorch bonus against burning targets (d_fire_scorch) & Brittle bonus against slowed targets (d_ice_brittle)
        if (time < target.burnUntil && draftStacks("d_fire_scorch") > 0) {
            dmg *= (1f + 0.25f * draftStacks("d_fire_scorch"))
        }
        if (time < target.slowUntil && draftStacks("d_ice_brittle") > 0) {
            dmg *= (1f + 0.32f * draftStacks("d_ice_brittle"))
        }

        val relicCritBonus = if (meta.relicLevel("rel_prism_scope") >= 5) 6 else 0
        val cardCritChance = draftStacks("d_pact_berserk") * 12 + draftStacks("d_pact_bloodcrit") * 20
        val critChance = if (time < pulseFrenzyUntil) 100 else (8 + inRunLevel("crit") * 3 + meta.permLevel("p_crit") * 2 + relicCritBonus + cardCritChance).coerceAtMost(95)
        var isCrit = false
        if (critChance >= 100 || ((serial * 37 + kills * 13 + shotCount * 19 + (time * 100).toInt()) and 0x7fffffff) % 100 < critChance) {
            isCrit = true
            val tuningLv = meta.relicLevel("rel_tuning")
            val pCdmg = meta.permLevel("p_cdmg")
            val dmCrit = activeDailyMutator?.critDmgBonus ?: 0f
            val pactCritMul = draftStacks("d_pact_bloodcrit") * 0.9f
            val critMul = (1.5f + inRunLevel("critDmg") * 0.2f + dmCrit + pactCritMul + meta.relicLevel("rel_prism_scope") * 0.20f) *
                (1f + pCdmg * 0.15f) * GameCatalog.breakpointMult(pCdmg, tuningLv) * 0.35f + 1.0f
            dmg *= critMul.coerceAtLeast(1.5f)
            emitVfx(VfxEvent(VfxKind.CRIT_SPIKE, target.x, 6f, target.z, 0xFFFFD059L, duration = 0.36f, radius = 11f))

            val critCharge = draftStacks("d_crit_charge")
            if (critCharge > 0) pulseCharge = (pulseCharge + 0.035f * critCharge).coerceAtMost(1f)

            val critNova = draftStacks("d_crit_nova")
            if (critNova > 0) {
                val novaDmg = dmg * (0.55f * critNova)
                enemies.filter { it !== target && hypot(it.x - target.x, it.z - target.z) < 15f }.forEach { n ->
                    n.hp -= novaDmg; n.hitUntil = time + 0.16f
                }
                emitVfx(VfxEvent(VfxKind.IMPACT_RING, target.x, 4.5f, target.z, 0xFFFFD059L, duration = 0.42f, radius = 17f))
            }
        }

        val hasPierce = inRunLevel("armorPen") > 0 || (meta.selectedSpecs[SegmentId.MID] ?: 0) == 1 || "st_boss_lock" in meta.unlockedStructs
        if (target.typeId == "armored" && !hasPierce) dmg *= 0.65f
        if (target.typeId == "boss_vanguard" && time < target.abilityActiveUntil) {
            if (core == CoreType.ARC) {
                target.abilityActiveUntil = 0f
                target.stunnedUntil = time + 1.0f
            } else if (!hasPierce) {
                dmg *= 0.45f
            }
        }
        if (target.typeId == "boss_twin") {
            if (!target.polarityArc) {
                if (core == CoreType.ICE) dmg *= 1.45f else if (!hasPierce) dmg *= 0.60f
            } else if (core == CoreType.ARC) {
                dmg *= 1.55f
            }
        }
        if (core != CoreType.ARC && target.typeId != "shielder") {
            val shieldedByAlly = enemies.any { it.typeId == "shielder" && it.shieldHp > 0f && hypot(it.x - target.x, it.z - target.z) < 14f }
            if (shieldedByAlly) dmg *= 0.75f
        }
        if (time < target.destabilizedUntil) {
            dmg *= if (target.isBoss) 2.50f else 2.00f
        }
        val evoBonus = 1f + meta.relicLevel("rel_resonance") * 0.25f + inRunLevel("overclk") * 0.16f
        if ("evo_thermal" in activeEvolutions && core == CoreType.FIRE && time < target.slowUntil) {
            dmg *= 2.4f * (0.6f + evoBonus * 0.4f)
            target.slowUntil = 0f
            emitVfx(VfxEvent(VfxKind.IMPACT_RING, target.x, 5f, target.z, 0xFFFFD059L, duration = 0.46f, radius = 18f))
        }

        if (target.shieldHp > 0f) {
            val shDmg = if (core == CoreType.ARC) dmg * 3.0f else dmg * 0.55f
            target.shieldHp -= shDmg
            if (target.shieldHp <= 0f) {
                target.shieldHp = 0f
                emitVfx(VfxEvent(VfxKind.IMPACT_RING, target.x, 5f, target.z, 0xFFB589FFL, duration = 0.45f, radius = 18f))
                if (core == CoreType.ARC) {
                    enemies.filter { hypot(it.x - target.x, it.z - target.z) < 15f }.forEach {
                        it.stunnedUntil = time + 1.2f
                        it.hitUntil = time + 0.2f
                    }
                }
                val overload = draftStacks("d_arc_overload")
                if (overload > 0) {
                    val shockDmg = dmg * (1.80f * overload)
                    enemies.filter { hypot(it.x - target.x, it.z - target.z) < 18f }.forEach { n ->
                        n.hp -= shockDmg; n.stunnedUntil = max(n.stunnedUntil, time + 0.9f); n.hitUntil = time + 0.2f
                    }
                    emitVfx(VfxEvent(VfxKind.IMPACT_RING, target.x, 5f, target.z, 0xFFB589FFL, duration = 0.52f, radius = 22f))
                }
            }
        } else {
            target.hp -= dmg
        }
        target.hitUntil = time + .16f

        // Knockback Bore (d_knockback): pushes non-boss enemy backward!
        val kbStacks = draftStacks("d_knockback")
        if (isPrimary && kbStacks > 0 && !target.isBoss && target.hp > 0f) {
            val dd = max(1f, hypot(target.x, target.z))
            val push = 3.8f * kbStacks
            target.x = (target.x + target.x / dd * push).coerceIn(-Grid.W / 2f + 6f, Grid.W / 2f - 6f)
            target.z = (target.z + target.z / dd * push).coerceIn(-Grid.D / 2f + 6f, Grid.D / 2f - 6f)
            target.slowUntil = max(target.slowUntil, time + 0.5f)
        }

        // Execute Protocol (d_execute): instant execution below threshold on non-boss!
        val execStacks = draftStacks("d_execute")
        if (execStacks > 0 && !target.isBoss && target.hp > 0f && target.hp <= target.maxHp * (0.16f + 0.06f * execStacks)) {
            target.hp = 0f
            emitVfx(VfxEvent(VfxKind.CRIT_SPIKE, target.x, 5f, target.z, 0xFFFF6B7AL, duration = 0.42f, radius = 14f))
        }

        // Ricochet Rounds (d_ricochet): bounce to nearby enemies!
        val ricoStacks = draftStacks("d_ricochet")
        if (isPrimary && ricoStacks > 0) {
            val bounces = enemies.filter { it !== target && it.hp > 0f && hypot(it.x - target.x, it.z - target.z) < 24f }
                .sortedBy { hypot(it.x - target.x, it.z - target.z) }.take(ricoStacks)
            var prev = target
            for (b in bounces) {
                b.hp -= dmg * 0.65f
                b.hitUntil = time + 0.14f
                shots.add(Shot(prev.x, 4.5f, prev.z, b.x, b.z, time, sparkKey))
                emitVfx(VfxEvent(VfxKind.BEAM_BOLT, prev.x, 4.5f, prev.z, 0xFF5CE8A7L, duration = 0.22f, radius = 1.1f, toX = b.x, toY = 4.5f, toZ = b.z))
                prev = b
            }
        }

        val statusBonus = meta.permLevel("p_status") * 0.3f + meta.relicLevel("rel_frost_compass") * 0.25f + draftStacks("d_elem_prism") * 1.0f
        when (core) {
            CoreType.FIRE -> {
                val furnaceR = if (meta.relicLevel("rel_furnace") >= 5) 1.15f else 1f
                val fireCardMul = 1f + draftStacks("d_fire") * 0.25f
                val splashR = 11f * (1f + meta.permLevel("p_fireA") * 0.08f) * furnaceR * fireCardMul
                target.burnUntil = time + 2.4f + statusBonus
                val splashed = enemies.filter { it !== target && hypot(it.x - target.x, it.z - target.z) < splashR }
                splashed.forEach { n ->
                    n.hp -= dmg * 0.48f
                    n.burnUntil = time + 1.8f + statusBonus
                    n.hitUntil = time + .12f
                }
                if (isPrimary && (splashed.isNotEmpty() || isCrit)) {
                    emitVfx(VfxEvent(VfxKind.IMPACT_RING, target.x, 4.2f, target.z, 0xFFFF7A3DL, duration = 0.36f, radius = splashR * 1.15f))
                }
            }
            CoreType.ICE -> {
                target.slowUntil = time + 2.2f + statusBonus
                target.iceHits++
                if (target.iceHits >= 3) {
                    target.iceHits = 0
                    val compassShatter = if (meta.relicLevel("rel_frost_compass") >= 5) 1.35f else 1f
                    val shatterDmg = dmg * (1.25f + meta.permLevel("p_iceD") * 0.12f) * compassShatter
                    val iceNovaStacks = draftStacks("d_ice_nova")
                    val shatterR = (if ("evo_shatter" in activeEvolutions) 24f else 15f) + draftStacks("d_ice") * 3f + iceNovaStacks * 4f
                    val thermalMul = if ("evo_thermal" in activeEvolutions) 2.2f else 1f
                    emitVfx(VfxEvent(VfxKind.IMPACT_RING, target.x, 4.5f, target.z, 0xFF7FF2E2L, duration = 0.46f, radius = shatterR))
                    effects.add(Effect(target.x, target.z, time, 11f, r = 0.44f, g = 0.94f, b = 0.88f))
                    enemies.filter { it !== target && hypot(it.x - target.x, it.z - target.z) < shatterR }.take(if ("evo_shatter" in activeEvolutions) 6 else 4).forEach { n ->
                        n.hp -= shatterDmg * thermalMul
                        n.slowUntil = time + 1.8f + statusBonus * 0.5f
                        if (iceNovaStacks > 0) n.stunnedUntil = max(n.stunnedUntil, time + 0.8f)
                        n.hitUntil = time + .15f
                        shots.add(Shot(target.x, 5f, target.z, n.x, n.z, time, sparkKey))
                        emitVfx(VfxEvent(VfxKind.BEAM_BOLT, target.x, 5f, target.z, 0xFF7FF2E2L, duration = 0.22f, radius = 1.0f, toX = n.x, toY = 4.5f, toZ = n.z))
                    }
                }
            }
            CoreType.ARC -> {
                val jumps = 2 + meta.permLevel("p_arcJ") / 4 + draftStacks("d_arc") * 2
                val arcStunStacks = draftStacks("d_arc_stun")
                val neighbors = enemies
                    .filter { it !== target && hypot(it.x - target.x, it.z - target.z) < 26f }
                    .sortedBy { hypot(it.x - target.x, it.z - target.z) }
                    .take(jumps)
                if (neighbors.isEmpty()) {
                    target.hp -= dmg * (0.35f + meta.permLevel("p_arcJ") * 0.06f)
                } else {
                    var prev = target
                    for ((idx, n) in neighbors.withIndex()) {
                        if (n.shieldHp > 0f) n.shieldHp = max(0f, n.shieldHp - dmg * 2.2f) else n.hp -= dmg * 0.68f
                        n.hitUntil = time + .14f
                        if (arcStunStacks > 0 && ((serial + kills + idx * 7) and 0x7fffffff) % 100 < 26 * arcStunStacks) {
                            n.stunnedUntil = max(n.stunnedUntil, time + 0.7f)
                        }
                        shots.add(Shot(prev.x, 5f, prev.z, n.x, n.z, time, sparkKey))
                        emitVfx(VfxEvent(VfxKind.BEAM_BOLT, prev.x, 5f, prev.z, 0xFFB589FFL, duration = 0.30f, radius = 2.0f, toX = n.x, toY = 5f, toZ = n.z))
                        prev = n
                    }
                }
            }
        }
    }

    fun sources(): List<Source> {
        val result = ArrayList<Source>()
        fun put(id: String, model: String, x: Float, y: Float, z: Float, a: Float = 0f, scale: Float = 1f, flash: Float = 0f) {
            if (scale > .001f) result.add(Source(id, atlas.models.getValue(model), x, y, z, a, scale, flash))
        }

        val exp = explodedFactor.coerceIn(0f, 1f)
        val topF = topFocusFactor.coerceIn(0f, 1f) * exp
        val segScale = 1f - 0.20f * exp - 0.16f * topF
        val baseY = (Atlas.BASE_H / 2f) * (1f - exp) + (5.6f - 1.1f * topF) * exp
        val midY = (Atlas.BASE_H + Atlas.MID_H / 2f) * (1f - exp) + (24.8f - 6.6f * topF) * exp
        val crownY = (Atlas.BASE_H + Atlas.MID_H + Atlas.CROWN_H / 2f) * (1f - exp) + (43.6f - 12.0f * topF) * exp

        val tutorialTowerGlow = if (meta.tutorialStep == TutorialStep.OPEN_WORKSHOP && exp < 0.2f) 0.35f + 0.25f * sin(visualClock * 5f) else 0f
        val fBase = max(max(towerFlash, tutorialTowerGlow), if (exp > 0.2f && focusSegment == SegmentId.BASE) 0.25f else 0f)
        val fMid = max(max(towerFlash, tutorialTowerGlow), if (exp > 0.2f && focusSegment == SegmentId.MID) 0.25f else 0f)
        val fTop = max(max(towerFlash, tutorialTowerGlow), if (exp > 0.2f && focusSegment == SegmentId.TOP) 0.25f else 0f)

        put("tower-base", "tower_base", 0f, baseY, 0f, scale = segScale, flash = fBase)
        put("tower-mid", "tower_mid", 0f, midY, 0f, scale = segScale, flash = fMid)
        put("tower-crown", "crown_${meta.coreType.id}", 0f, crownY, 0f, scale = segScale, flash = fTop)

        val coresVis = workshopCoresFactor.coerceIn(0f, 1f)
        if (coresVis > 0.01f && meta.isTopCoreUnlocked) {
            val t = visualClock
            val relicSpecs = arrayOf(
                Triple(CoreType.FIRE, -22f, 39.2f),
                Triple(CoreType.ICE, 0f, 44.5f),
                Triple(CoreType.ARC, 22f, 39.2f),
            )
            for ((idx, spec) in relicSpecs.withIndex()) {
                val (core, rx, ry) = spec
                val equipped = core == meta.coreType
                val stag = MotionCadence.staggered(coresVis, idx, 3, spread = 0.24f)
                if (stag <= 0.01f) continue
                val bob = sin(t * 2.6f + idx * 2.1f) * 0.70f
                val zOff = if (idx == 1) 2f else 4f
                val riseY = MotionCadence.lerp(ry - 6.0f, ry + bob, stag)
                val relicScale = (if (equipped) 0.94f else 0.82f) * stag
                val spin = t * (if (equipped) 1.35f else 0.65f) + idx * 0.8f
                put(
                    "ws-core-${core.id}",
                    "core_relic_${core.id}",
                    rx * MotionCadence.lerp(0.65f, 1f, stag),
                    riseY.coerceIn(5f, 45.4f),
                    zOff,
                    a = spin,
                    scale = relicScale,
                    flash = if (equipped) max(towerFlash * 0.7f, 0.12f) else 0f,
                )
            }
        }

        val turretY = midY + 8.5f * segScale
        put("turret", "turret", 0f, turretY, 0f, angle, scale = segScale, flash = fMid)
        if (meta.hasAddon("twinBarrel")) {
            val ox = cos(angle) * 2.1f * segScale
            val oz = -sin(angle) * 2.1f * segScale
            put("barrel-l", "barrel", -sin(angle) * 5f * segScale + ox, turretY, -cos(angle) * 5f * segScale + oz, angle, scale = segScale * 0.88f)
            put("barrel-r", "barrel", -sin(angle) * 5f * segScale - ox, turretY, -cos(angle) * 5f * segScale - oz, angle, scale = segScale * 0.88f)
        } else {
            put("barrel", "barrel", -sin(angle) * 5f * segScale, turretY, -cos(angle) * 5f * segScale, angle, scale = segScale)
        }

        if (meta.hasAddon("dronePod")) {
            val da = time * 1.4f
            put("addon-drone", "drone", cos(da) * 13f, midY + 2f + sin(time * 3f) * 1.5f, sin(da) * 13f, -da)
        }
        if (meta.hasAddon("subCoreOrb")) {
            val subCore = when (meta.coreType) {
                CoreType.FIRE -> CoreType.ICE
                CoreType.ICE -> CoreType.FIRE
                CoreType.ARC -> CoreType.FIRE
            }
            val sa = -time * 1.9f
            put("addon-subcore", "sub_core_${subCore.id}", cos(sa) * 9.5f, crownY, sin(sa) * 9.5f, sa)
        }
        if (meta.singularityCount >= 1 && exp < 0.25f) {
            for (k in 0..3) {
                val ra = visualClock * 1.2f + k * (PI.toFloat() / 2f)
                put("sing-ring-$k", "vfx_ring_gold", cos(ra) * 11.5f, crownY + sin(visualClock * 2.5f + k) * 1.2f, sin(ra) * 11.5f, ra)
            }
        }

        for (e in enemies) {
            val a = atan2(-e.z, e.x); val scale = sizeFor(e.typeId); val c = cos(a); val s = sin(a)
            val yPos = when {
                e.isBoss -> 6.4f
                e.typeId == "mite" -> 2.4f
                else -> 4.2f
            }
            val hitF = max(0f, (e.hitUntil - time) / .16f)
            val teleF = if (time < e.telegraphUntil) (0.45f + 0.45f * sin(time * 22f)) else 0f
            val destF = if (time < e.destabilizedUntil) 0.35f else 0f
            val flash = max(hitF, max(teleF, destF))
            put("enemy-${e.id}", e.typeId, e.x, yPos + sin(time * 9 + e.phase) * .17f, e.z, a, scale, flash)

            if (e.shieldHp > 0f) {
                for (k in 0..1) {
                    val oa = time * 3.2f + e.phase + k * PI.toFloat()
                    val rad = if (e.isBoss) 10.5f else 6.2f
                    put("esh-${e.id}-$k", "vfx_shield_orb", e.x + cos(oa) * rad, yPos + 1.5f, e.z + sin(oa) * rad, oa, scale = if (e.isBoss) 1.25f else 0.9f)
                }
            }
            if (e.typeId == "boss_vanguard" && time < e.abilityActiveUntil) {
                put("biron-${e.id}", "vfx_boss_iron", e.x - c * 8.5f, yPos + 0.5f, e.z + s * 8.5f, a, scale = 1.0f)
            }

            if (e.typeId !in setOf("skater", "shielder", "mite", "boss_twin")) {
                val legSpread = if (e.isBoss) 4.4f else 2.5f
                for (j in 0..3) {
                    val phase = time * 10 + e.phase + j * PI.toFloat()
                    val lx = ((if (j < 2) -legSpread else legSpread) + sin(phase) * .8f) * scale
                    val lz = (if (j % 2 == 1) 3.1f else -3.1f) * scale
                    put("leg-${e.id}-$j", "leg", e.x + c * lx + s * lz, 1.9f + max(0f, cos(phase)) * .5f, e.z - s * lx + c * lz, a, .8f * scale)
                }
            }
        }
        for (p in debris) put("debris-${p.id}", "debris", p.x, p.y, p.z, p.angle, min(1f, p.life * 1.4f))
        for ((i, shot) in shots.withIndex()) {
            val steps = 18
            for (j in 0..steps) {
                val t = j / steps.toFloat()
                val sx = shot.fromX + (shot.toX - shot.fromX) * t
                val sy = shot.fromY + (shot.toY - shot.fromY) * t
                val sz = shot.fromZ + (shot.toZ - shot.fromZ) * t
                put("shot-$i-$j", shot.sparkModel, sx, sy, sz, scale = if (shot.sparkModel == "vfx_railgun") 1.5f else 1.25f)
            }
        }
        return result
    }
}

// Exact sampled RGB + scale. Ground density/colour is cached before dynamic composition.
class Field {
    val state = FloatArray(Grid.SIZE * 4)
    var previous = emptyMap<String, Source>()
    var previousEffects = emptyList<Effect>()
    var force = true
    var dirty = IntArray(0)
    var cells = 0
    var active = 0
    val changed = IntBag(32768)
    private val sample = FloatArray(4)
    // A 4-cell spatial index narrows the source loop without changing its order.
    private val microX = (Grid.W + 3) / 4
    private val microY = (Grid.H + 3) / 4
    private val microZ = (Grid.D + 3) / 4
    private val sourceIndex = arrayOfNulls<IntBag>(microX * microY * microZ)
    private val usedBuckets = IntBag()
    private val effectsByBlock = Array(Grid.BLOCKS) { ArrayList<Effect>() }
    private val ground = FloatArray(Grid.W * Grid.D * 8)

    init {
        paintBiome(GameCatalog.arenas[0], stasisRadius = 15f, rangeRadius = 34f)
    }

    /** Repaints cached biome ground (called on Home stage switch or range/stasis upgrade). */
    fun paintBiome(arena: ArenaSpec, stasisRadius: Float, rangeRadius: Float) {
        val data = ground
        data.fill(0f)
        for (z in 0 until Grid.D) for (x in 0 until Grid.W) {
            val px = x - Grid.W / 2f + .5f; val pz = z - Grid.D / 2f + .5f
            val k = (x + z * Grid.W) * 8
            val d = hypot(px, pz); val grain = hash(px, pz)
            var r = arena.groundR + grain * .045f
            var g = arena.groundG + grain * .055f
            var b = arena.groundB + grain * .025f

            // Arena-specific spatial biome cues!
            when (arena.id) {
                1 -> {
                    // 霜脊堤: East/West high-speed frost lanes
                    if (abs(pz) < 16f && abs(px) > 12f) {
                        r = .46f + grain * .04f; g = .68f + grain * .04f; b = .78f + grain * .04f
                    }
                }
                2 -> {
                    // 赤铜矿场: Glowing copper veins
                    if (hash(floor(px / 8f), floor(pz / 8f)) > 0.86f && d > 18f) {
                        r = .78f; g = .48f; b = .20f
                    }
                }
                3 -> {
                    // 断电机库: 4 corner energy beacon pads
                    val bx = abs(abs(px) - 56f); val bz = abs(abs(pz) - 26f)
                    if (bx < 5f && bz < 5f) {
                        r = .24f; g = .82f; b = .78f
                    }
                }
            }

            // Diegetic Stasis Ring (inner) & Firing Range Ring (outer)
            if (abs(d - stasisRadius) < .75f) {
                r = .34f; g = .78f; b = .76f
            } else if (abs(d - rangeRadius) < .65f) {
                r = arena.ringR; g = arena.ringG; b = arena.ringB
            }
            // Central stone pedestal under tower
            if (d < 8.5f) {
                r = .42f + grain * .025f; g = .37f + grain * .025f; b = .25f + grain * .025f
            }
            // Threat edge directional glow strips on outer 2 cells
            val nearNorth = pz < -(Grid.D / 2f - 2.2f) && 0 in arena.threatDirs
            val nearEast  = px >  (Grid.W / 2f - 2.2f) && 1 in arena.threatDirs
            val nearSouth = pz >  (Grid.D / 2f - 2.2f) && 2 in arena.threatDirs
            val nearWest  = px < -(Grid.W / 2f - 2.2f) && 3 in arena.threatDirs
            if ((nearNorth || nearSouth) && abs(px) < 42f || (nearEast || nearWest) && abs(pz) < 24f) {
                r = .92f; g = .62f; b = .24f
            }

            data[k] = r; data[k + 1] = g; data[k + 2] = b; data[k + 3] = 1f
            val edge = max(abs(px) / (Grid.W / 2), abs(pz) / (Grid.D / 2))
            if (edge > .90f && hash(floor(px / 3), floor(pz / 3)) > .93f) {
                data[k + 4] = arena.ringR * .78f; data[k + 5] = arena.ringG * .82f; data[k + 6] = arena.ringB * .78f; data[k + 7] = .65f
            }
        }
        force = true
    }

    fun update(sources: List<Source>, effects: List<Effect>, time: Float, full: Boolean = false, spatialIndex: Boolean = true) {
        val marked = BooleanArray(Grid.BLOCKS)
        val current = sources.associateBy { it.id }
        for (s in sources) {
            val old = previous[s.id]
            if (old == null || !s.same(old)) {
                for (b in s.blocks) marked[b] = true
                old?.blocks?.forEach { marked[it] = true }
            }
        }
        for ((id, old) in previous) if (!current.containsKey(id)) old.blocks.forEach { marked[it] = true }
        for (e in effects) e.blocks.forEach { marked[it] = true }
        for (e in previousEffects) e.blocks.forEach { marked[it] = true }
        if (force || full) marked.fill(true)
        previous = current; previousEffects = effects.toList(); force = false
        dirty = marked.indices.filter { marked[it] }.toIntArray()
        for (i in 0 until usedBuckets.size) sourceIndex[usedBuckets[i]]!!.clear()
        usedBuckets.clear()
        for (i in sources.indices) {
            val s = sources[i]
            if (s.blocks.isEmpty()) continue
            val bounds = s.bounds
            val xMin = floor((bounds[0] + Grid.W / 2f) / 4).toInt().coerceIn(0, microX - 1)
            val xMax = floor((bounds[3] + Grid.W / 2f) / 4).toInt().coerceIn(0, microX - 1)
            val yMin = floor(bounds[1] / 4).toInt().coerceIn(0, microY - 1)
            val yMax = floor(bounds[4] / 4).toInt().coerceIn(0, microY - 1)
            val zMin = floor((bounds[2] + Grid.D / 2f) / 4).toInt().coerceIn(0, microZ - 1)
            val zMax = floor((bounds[5] + Grid.D / 2f) / 4).toInt().coerceIn(0, microZ - 1)
            for (z in zMin..zMax) for (y in yMin..yMax) for (x in xMin..xMax) {
                val bucketId = x + y * microX + z * microX * microY
                val bucket = sourceIndex[bucketId] ?: IntBag(4).also { sourceIndex[bucketId] = it }
                if (bucket.size == 0) usedBuckets.add(bucketId)
                bucket.add(i)
            }
        }
        val referenceBuckets = if (spatialIndex) null else Array(Grid.BLOCKS) { IntBag(4) }.also { buckets ->
            for (i in sources.indices) for (b in sources[i].blocks) buckets[b].add(i)
        }
        val effectCandidates = effectsByBlock
        effectCandidates.forEach { it.clear() }
        for (e in effects) for (b in e.blocks) effectCandidates[b].add(e)
        changed.clear(); cells = 0
        for (b in dirty) {
            val x0 = b % Grid.CX * 16
            val y0 = b / Grid.CX % Grid.CY * 16
            val z0 = b / (Grid.CX * Grid.CY) * 16
            val hasYoungEffect = effectCandidates[b].any { time - it.birth < .65f }
            for (z in z0 until min(Grid.D, z0 + 16)) for (y in y0 until min(Grid.H, y0 + 16)) {
                val bucketRow = y / 4 * microX + z / 4 * microX * microY
                for (x in x0 until min(Grid.W, x0 + 16)) {
                    val id = x + y * Grid.W + z * Grid.W * Grid.H
                    val k = id * 4
                    cells++
                    val bucket = if (spatialIndex) sourceIndex[bucketRow + x / 4] else referenceBuckets!![b]
                    if (y > 1 && (bucket == null || bucket.size == 0) && (y >= 3 || !hasYoungEffect)) {
                        if (state[k] != 0f || state[k + 1] != 0f || state[k + 2] != 0f || state[k + 3] != 0f) {
                            if (state[k + 3] > .02f) active--
                            state[k] = 0f; state[k + 1] = 0f; state[k + 2] = 0f; state[k + 3] = 0f
                            changed.add(id)
                        }
                        continue
                    }
                    calculate(x - Grid.W / 2f + .5f, y + .5f, z - Grid.D / 2f + .5f, y, sources, bucket, effectCandidates[b], time, x + z * Grid.W)
                    if (state[k] != sample[0] || state[k + 1] != sample[1] || state[k + 2] != sample[2] || state[k + 3] != sample[3]) {
                        val wasActive = state[k + 3] > .02f
                        val isActive = sample[3] > .02f
                        if (wasActive != isActive) active += if (isActive) 1 else -1
                        state[k] = sample[0]; state[k + 1] = sample[1]; state[k + 2] = sample[2]; state[k + 3] = sample[3]
                        changed.add(id)
                    }
                }
            }
        }
    }
    private fun hash(x: Float, z: Float): Float {
        val n = sin(x * 12.9898f + z * 78.233f) * 43758.5453f
        return n - floor(n)
    }
    private fun calculate(px: Float, py: Float, pz: Float, cellY: Int, sources: List<Source>, bucket: IntBag?, effects: List<Effect>, time: Float, column: Int) {
        var r = 0f; var g = 0f; var b = 0f; var density = 0f
        if (cellY < 2) {
            val k = column * 8 + cellY * 4
            r = ground[k]; g = ground[k + 1]; b = ground[k + 2]; density = ground[k + 3]
        }
        for (effectIndex in 0 until if (cellY < 3) effects.size else 0) {
            val e = effects[effectIndex]
            val age = time - e.birth
            val young = age < .65f
            if (cellY > 0 && !young) continue
            val ringRadius = age * e.radius * 2.8f
            val reach = max(if (cellY == 0) e.radius else 0f, if (young) ringRadius + 1f else 0f)
            val dx = px - e.x; val dz = pz - e.z
            if (abs(dx) >= reach || abs(dz) >= reach) continue
            val d = hypot(dx, dz)
            if (cellY == 0 && d < e.radius) {
                val fade = ((8 - age) / 2).coerceIn(0f, 1f); val mix = fade * (1 - d / e.radius) * .86f
                r += (.08f - r) * mix; g += (.10f - g) * mix; b += (.06f - b) * mix
                density -= fade * (1 - d / e.radius) * .40f
            }
            if (young && abs(d - ringRadius) < 1.15f) {
                r = e.r; g = e.g; b = e.b; density = max(density, 1 - age / .65f)
            }
        }
        for (candidate in 0 until (bucket?.size ?: 0)) {
            val s = sources[bucket!![candidate]]
            if (abs(px - s.x) > s.hx || abs(py - s.y) > s.hy || abs(pz - s.z) > s.hz) continue
            val dx = (px - s.x) / s.scale; val dy = (py - s.y) / s.scale; val dz = (pz - s.z) / s.scale
            val m = s.model
            val lx = s.c * dx - s.s * dz + (m.w - 1) / 2f
            val ly = dy + (m.h - 1) / 2f
            val lz = s.s * dx + s.c * dz + (m.d - 1) / 2f
            val ox = floor(lx).toInt(); val oy = floor(ly).toInt(); val oz = floor(lz).toInt()
            if (ox < -1 || ox >= m.w || oy < -1 || oy >= m.h || oz < -1 || oz >= m.d) continue
            val fx = lx - ox; val fy = ly - oy; val fz = lz - oz
            var sr = 0f; var sg = 0f; var sb = 0f; var sd = 0f
            for (z in maxOf(0, -oz)..minOf(1, m.d - 1 - oz)) {
                val wz = if (z == 0) 1 - fz else fz
                for (y in maxOf(0, -oy)..minOf(1, m.h - 1 - oy)) {
                    val row = (ox + (oy + y + (oz + z) * m.h) * m.w) * 4
                    val wy = if (y == 0) 1 - fy else fy
                    for (x in maxOf(0, -ox)..minOf(1, m.w - 1 - ox)) {
                        val k = row + x * 4
                        val alpha = m.voxels[k + 3]
                        if (alpha == 0f) continue
                        val weight = (if (x == 0) 1 - fx else fx) * wy * wz
                        val a = alpha * weight
                        sr += m.voxels[k] * a; sg += m.voxels[k + 1] * a; sb += m.voxels[k + 2] * a; sd += a
                    }
                }
            }
            if (sd > density && sd > .035f) {
                val f = s.flash.coerceIn(0f, 1f)
                r = sr / sd * (1 - f) + f
                g = sg / sd * (1 - f) + .86f * f
                b = sb / sd * (1 - f) + .35f * f
                density = sd
            }
        }
        sample[0] = r; sample[1] = g; sample[2] = b
        sample[3] = when {
            density >= 1f -> .94f
            density > .035f -> density.pow(.48f) * .94f
            else -> 0f
        }
    }
}
