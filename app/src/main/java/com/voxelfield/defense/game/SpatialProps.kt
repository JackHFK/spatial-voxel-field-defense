package com.voxelfield.defense.game

import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.*

/**
 * Low-poly physical 3D voxel-aligned diorama props & direct-manipulation hit targets attached to [arena].
 * All visible geometry uses stepped square/bevel voxel styling (zero jarring smooth spheres!).
 * Workshop Floating Elemental Cores are rendered natively inside the voxel RawMesh engine ([Field.kt])
 * while this class maintains their invisible 3D direct-tap hit volumes.
 */
class SpatialProps(arena: Entity) {
    companion object {
        const val HIT_TOWER_TOP = "hit-tower-top"
        const val HIT_TOWER_MID = "hit-tower-mid"
        const val HIT_TOWER_BASE = "hit-tower-base"
        const val HIT_HOPPER = "hit-hopper"
        const val HIT_CORE_FIRE = "hit-core-fire"
        const val HIT_CORE_ICE = "hit-core-ice"
        const val HIT_CORE_ARC = "hit-core-arc"

        // Relocated outer right-front plinth corner pedestal (completely clear of enemy spawn turf!)
        const val HOPPER_X = 101f
        const val HOPPER_Z = 48f
        private const val HP_BAR_POOL = 34
        private const val VFX_RING_POOL = 18
        private const val VFX_BEAM_POOL = 18
        private const val VFX_SPIRE_POOL = 10
        private const val BOSS_TELEGRAPH_POOL = 3
    }

    private data class EnemyHpBarRig(
        val root: Entity,
        val bg: Entity,
        val trail: Entity,
        val fill: Entity,
        val shield: Entity,
    )

    private class RingVfxRig(
        val entity: Entity,
        val mat: PhysicallyBasedMaterial,
        var lastColorHex: Long = -1L,
        var lastOpacity: Float = -1f,
    )

    private class BeamVfxRig(
        val yawRoot: Entity,
        val beam: Entity,
        val mat: PhysicallyBasedMaterial,
        var lastColorHex: Long = -1L,
        var lastOpacity: Float = -1f,
    )

    private class SpireVfxRig(
        val root: Entity,
        val vBar: Entity,
        val hBar: Entity,
        val mat: PhysicallyBasedMaterial,
        var lastColorHex: Long = -1L,
        var lastOpacity: Float = -1f,
    )

    private val meshes = ArrayList<MeshResource>()
    private val materials = ArrayList<PhysicallyBasedMaterial>()
    private val shapes = ArrayList<ShapeResource>()
    private val physMat = PhysicsMaterialResource().apply { toGlobal() }

    private val propsRoot = Entity().apply { setName("diorama-props-root") }
    private val deployedGroup = Entity().apply { setName("diorama-deployed-props") }
    private val draftConeEntity = Entity().apply { setName("draft-projection-cone") }
    private val deployedModels = ArrayList<Entity>()
    private var lastDeployed = false

    // Threat edge LED strips: 0=North, 1=East, 2=South, 3=West
    private val ledMats = arrayOfNulls<PhysicallyBasedMaterial>(4)
    private val lastLedState = IntArray(4) { -1 }

    // Diegetic shield & workshop focus rings (crisp sleek rings)
    private val shieldRingEntity: Entity
    private val focusRingEntity: Entity
    private val focusRingMat: PhysicallyBasedMaterial
    private var lastFocusColorHex = -1L

    // Voxel-styled 3D Square Glass Parts Hopper & stackable glowing golden voxel cubes (up to 18)
    private val hopperGoldCubes = ArrayList<Entity>()
    private val hopperGlassMat: PhysicallyBasedMaterial
    private val cornerBrassMat: PhysicallyBasedMaterial
    private var lastCubeCount = -1
    private var lastHopperUnlocked: Boolean? = null
    private var lastRelicSetTier = -1

    // Draft hologram cone material
    private val draftConeMat: PhysicallyBasedMaterial

    // Pooled 3D overhead enemy HP bars (background + smoothly easing damage trail + HP fill + shield strip)
    private val hpBarPool = ArrayList<EnemyHpBarRig>(HP_BAR_POOL)

    // High-impact 90Hz 3D Combat & Ability VFX Pools (zero per-frame allocations!)
    private val activeVfx = ArrayList<VfxEvent>(64)
    private val ringPool = ArrayList<RingVfxRig>(VFX_RING_POOL)
    private val beamPool = ArrayList<BeamVfxRig>(VFX_BEAM_POOL)
    private val spirePool = ArrayList<SpireVfxRig>(VFX_SPIRE_POOL)
    private val bossTelegraphPool = ArrayList<Entity>(BOSS_TELEGRAPH_POOL)
    private val bossTelegraphMat: PhysicallyBasedMaterial
    private val muzzleRoot: Entity
    private val muzzleA: Entity
    private val muzzleB: Entity
    private val muzzleMat: PhysicallyBasedMaterial
    private var lastMuzzleColorHex = -1L
    private val novaPillarEntity: Entity
    private val novaPillarMat: PhysicallyBasedMaterial
    private var lastNovaPillarOp = -1f

    init {
        arena.addChild(propsRoot)
        propsRoot.addChild(deployedGroup)

        val slateMat = makeMat("0x1D292FFF", roughness = 0.72f, metallic = 0.25f)
        val brassMat = makeMat("0xC89143FF", roughness = 0.34f, metallic = 0.72f)
        cornerBrassMat = makeMat("0xC89143FF", roughness = 0.30f, metallic = 0.76f)
        hopperGlassMat = makeMat("0x8CF2E655", transparent = true, opacity = 0.28f, roughness = 0.14f, metallic = 0.12f)
        val goldMat = makeMat("0xFFD059FF", roughness = 0.22f, metallic = 0.65f, emissiveHex = "0xB87A14FF")
        val shieldMat = makeMat("0x66F0E455", transparent = true, opacity = 0.42f, roughness = 0.2f, emissiveHex = "0x38C8BEFF")
        focusRingMat = makeMat("0x5AE3DBCC", transparent = true, opacity = 0.76f, roughness = 0.2f, emissiveHex = "0x5AE3DBFF")
        draftConeMat = makeMat("0x5AE3DB33", transparent = true, opacity = 0.18f, roughness = 0.2f, emissiveHex = "0x5AE3DBFF")

        for (i in 0..3) {
            ledMats[i] = makeMat("0xF0A63AFF", roughness = 0.3f, emissiveHex = "0xE89020FF")
        }

        // 1. Physical Stone & Brass Plinth Frame around the 200x100 board
        val railH = 5.4f
        val railT = 5.0f
        val railY = -1.9f
        val horizRailMesh = regMesh(MeshResource.createBox(Vector3(Grid.W + railT * 2f, railH, railT)))
        val vertRailMesh = regMesh(MeshResource.createBox(Vector3(railT, railH, Grid.D.toFloat())))
        addStaticModel(propsRoot, horizRailMesh, slateMat, Vector3(0f, railY, -(Grid.D / 2f + railT / 2f)))
        addStaticModel(propsRoot, horizRailMesh, slateMat, Vector3(0f, railY, (Grid.D / 2f + railT / 2f)))
        addStaticModel(propsRoot, vertRailMesh, slateMat, Vector3(-(Grid.W / 2f + railT / 2f), railY, 0f))
        addStaticModel(propsRoot, vertRailMesh, slateMat, Vector3((Grid.W / 2f + railT / 2f), railY, 0f))

        // 4 Brushed Brass Corner Brackets (gleam brighter as 3/6/9/12 Relic Set Resonance activates!)
        val cornerMesh = regMesh(MeshResource.createBox(Vector3(8.5f, railH + 1.4f, 8.5f)))
        for (sx in listOf(-1f, 1f)) for (sz in listOf(-1f, 1f)) {
            addStaticModel(propsRoot, cornerMesh, cornerBrassMat, Vector3(sx * (Grid.W / 2f + 2.4f), railY + 0.4f, sz * (Grid.D / 2f + 2.4f)))
        }

        // 4 Directional Threat LED Strips embedded into the plinth rim
        val ledHMesh = regMesh(MeshResource.createBox(Vector3(74f, 1.0f, 1.4f)))
        val ledVMesh = regMesh(MeshResource.createBox(Vector3(1.4f, 1.0f, 44f)))
        addStaticModel(propsRoot, ledHMesh, ledMats[0]!!, Vector3(0f, 1.15f, -(Grid.D / 2f + 1.2f)))
        addStaticModel(propsRoot, ledVMesh, ledMats[1]!!, Vector3((Grid.W / 2f + 1.2f), 1.15f, 0f))
        addStaticModel(propsRoot, ledHMesh, ledMats[2]!!, Vector3(0f, 1.15f, (Grid.D / 2f + 1.2f)))
        addStaticModel(propsRoot, ledVMesh, ledMats[3]!!, Vector3(-(Grid.W / 2f + 1.2f), 1.15f, 0f))

        // 2. Diegetic Tower Base Shield Halo & Workshop Focus Ring
        val shieldTorus = regMesh(MeshResource.createTorus(12.2f, 11.4f))
        shieldRingEntity = addStaticModel(deployedGroup, shieldTorus, shieldMat, Vector3(0f, 5.5f, 0f))
        val focusTorus = regMesh(MeshResource.createTorus(13.6f, 12.9f))
        focusRingEntity = addStaticModel(deployedGroup, focusTorus, focusRingMat, Vector3(0f, 24f, 0f))

        // 3. Outer Right-Front Corner Voxel-Styled Square Glass Parts Hopper (cantilevered outside spawn turf!)
        val hopperRoot = Entity().apply {
            setName("parts-hopper-root")
            components[TransformComponent::class.java]?.setPosition(Vector3(HOPPER_X, 1.0f, HOPPER_Z))
        }
        deployedGroup.addChild(hopperRoot)
        // Cantilevered dark slate & brass pedestal bracket anchoring the hopper to the outer plinth corner
        val hopBracket = regMesh(MeshResource.createBox(Vector3(15.2f, 3.6f, 15.2f)))
        deployedModels.add(addStaticModel(hopperRoot, hopBracket, slateMat, Vector3(0f, -1.6f, 0f)))
        val hopBase = regMesh(MeshResource.createBox(Vector3(14.0f, 2.0f, 14.0f)))
        deployedModels.add(addStaticModel(hopperRoot, hopBase, brassMat, Vector3(0f, 1.0f, 0f)))
        val hopStep = regMesh(MeshResource.createBox(Vector3(12.0f, 1.3f, 12.0f)))
        deployedModels.add(addStaticModel(hopperRoot, hopStep, slateMat, Vector3(0f, 2.4f, 0f)))
        val hopGlass = regMesh(MeshResource.createBox(Vector3(11.0f, 13.8f, 11.0f)))
        deployedModels.add(addStaticModel(hopperRoot, hopGlass, hopperGlassMat, Vector3(0f, 10.0f, 0f)))
        // 4 slender brass corner pillars + top rim rails framing the glass voxel chamber
        val postMesh = regMesh(MeshResource.createBox(Vector3(1.0f, 14.4f, 1.0f)))
        for (px in listOf(-5.6f, 5.6f)) for (pz in listOf(-5.6f, 5.6f)) {
            deployedModels.add(addStaticModel(hopperRoot, postMesh, brassMat, Vector3(px, 10.0f, pz)))
        }
        val topRimH = regMesh(MeshResource.createBox(Vector3(12.4f, 1.0f, 1.0f)))
        val topRimV = regMesh(MeshResource.createBox(Vector3(1.0f, 1.0f, 12.4f)))
        deployedModels.add(addStaticModel(hopperRoot, topRimH, brassMat, Vector3(0f, 17.2f, -5.6f)))
        deployedModels.add(addStaticModel(hopperRoot, topRimH, brassMat, Vector3(0f, 17.2f, 5.6f)))
        deployedModels.add(addStaticModel(hopperRoot, topRimV, brassMat, Vector3(-5.6f, 17.2f, 0f)))
        deployedModels.add(addStaticModel(hopperRoot, topRimV, brassMat, Vector3(5.6f, 17.2f, 0f)))

        // 18 physical golden voxel cubes neatly stacked in 2×3×3 voxel layers inside the square glass chamber!
        val cubeMesh = regMesh(MeshResource.createBox(Vector3(2.6f, 2.4f, 2.6f)))
        for (i in 0 until 18) {
            val layer = i / 6
            val col = (i % 6) % 3
            val row = (i % 6) / 3
            val cx = (col - 1) * 3.0f
            val cz = (row - 0.5f) * 3.1f
            val cy = 4.4f + layer * 2.8f
            val e = addStaticModel(hopperRoot, cubeMesh, goldMat, Vector3(cx, cy, cz))
            hopperGoldCubes.add(e)
        }

        // Direct-tap hit collider on Hopper
        makeTapTarget(hopperRoot, HIT_HOPPER, Vector3(16f, 19f, 16f), Vector3(0f, 9.5f, 0f))

        // 4. Direct-tap hit colliders on the 3 Tower Segments (Top / Mid / Base)
        makeTapTarget(deployedGroup, HIT_TOWER_BASE, Vector3(18f, 14f, 18f), Vector3(0f, 7f, 0f))
        makeTapTarget(deployedGroup, HIT_TOWER_MID,  Vector3(16f, 22f, 16f), Vector3(0f, 25f, 0f))
        makeTapTarget(deployedGroup, HIT_TOWER_TOP,  Vector3(18f, 15f, 18f), Vector3(0f, 41f, 0f))

        // 5. Direct-tap invisible hit colliders matching the 3 Native Voxel Core Relics in Field.kt!
        makeTapTarget(deployedGroup, HIT_CORE_FIRE, Vector3(14f, 14f, 14f), Vector3(-22f, 39.2f, 4f))
        makeTapTarget(deployedGroup, HIT_CORE_ICE,  Vector3(14f, 14f, 14f), Vector3(0f, 44.5f, 2f))
        makeTapTarget(deployedGroup, HIT_CORE_ARC,  Vector3(14f, 14f, 14f), Vector3(22f, 39.2f, 4f))

        // 6. Draft Holographic Floor Projection Cone: createCone(height, radius)
        val coneMesh = regMesh(MeshResource.createCone(42f, 22f))
        draftConeEntity.components.set(ModelComponent(coneMesh, draftConeMat).apply { isVisible = false })
        draftConeEntity.components[TransformComponent::class.java]?.setPosition(Vector3(0f, 21f, 0f))
        deployedGroup.addChild(draftConeEntity)

        // 7. Pooled 3D Overhead Enemy HP Bars (zero per-frame allocations!)
        val unitBox = regMesh(MeshResource.createBox(Vector3(1f, 1f, 1f)))
        val hpBgMat = makeMat("0x101A20FF", roughness = 0.85f, metallic = 0.05f)
        val hpTrailMat = makeMat("0xFFE07DFF", roughness = 0.3f, emissiveHex = "0xD9A228FF")
        val hpFillMat = makeMat("0xFF4F46FF", roughness = 0.3f, emissiveHex = "0xD92B22FF")
        val hpShieldMat = makeMat("0x6CEEE4FF", roughness = 0.25f, emissiveHex = "0x38CFC5FF")
        for (i in 0 until HP_BAR_POOL) {
            val root = Entity().apply {
                setName("enemy-hpbar-$i")
                components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(-16f, 0f, 0f))
            }
            deployedGroup.addChild(root)
            val bg = addStaticModel(root, unitBox, hpBgMat, Vector3(0f, 0f, -0.18f)).apply {
                components[ModelComponent::class.java]?.isVisible = false
            }
            val trail = addStaticModel(root, unitBox, hpTrailMat, Vector3(0f, 0f, 0f)).apply {
                components[ModelComponent::class.java]?.isVisible = false
            }
            val fill = addStaticModel(root, unitBox, hpFillMat, Vector3(0f, 0f, 0.14f)).apply {
                components[ModelComponent::class.java]?.isVisible = false
            }
            val shield = addStaticModel(root, unitBox, hpShieldMat, Vector3(0f, 1.05f, 0.14f)).apply {
                components[ModelComponent::class.java]?.isVisible = false
            }
            hpBarPool.add(EnemyHpBarRig(root, bg, trail, fill, shield))
        }

        // 8. High-Impact 3D Combat & Ability VFX Pools — Vivid Opaque Emissive Neon Geometry!
        // Bold torus band (outer=1.0, inner=0.66) + crisp thickness-eased fade for punchy visibility in bright MR!
        val vfxUnitTorus = regMesh(MeshResource.createTorus(1.0f, 0.66f))
        for (i in 0 until VFX_RING_POOL) {
            val mat = makeMat("0xFFD059FF", transparent = false, roughness = 0.14f, metallic = 0.05f, emissiveHex = "0xFFD059FF")
            val e = addStaticModel(deployedGroup, vfxUnitTorus, mat, Vector3.ZERO).apply {
                setName("vfx-ring-$i")
                components[ModelComponent::class.java]?.isVisible = false
            }
            ringPool.add(RingVfxRig(e, mat))
        }

        for (i in 0 until VFX_BEAM_POOL) {
            val yawRoot = Entity().apply { setName("vfx-beam-root-$i") }
            deployedGroup.addChild(yawRoot)
            val mat = makeMat("0xFF7A3DFF", transparent = false, roughness = 0.10f, metallic = 0.05f, emissiveHex = "0xFF7A3DFF")
            val beam = addStaticModel(yawRoot, unitBox, mat, Vector3.ZERO).apply {
                components[ModelComponent::class.java]?.isVisible = false
            }
            beamPool.add(BeamVfxRig(yawRoot, beam, mat))
        }

        for (i in 0 until VFX_SPIRE_POOL) {
            val root = Entity().apply { setName("vfx-spire-$i") }
            deployedGroup.addChild(root)
            val mat = makeMat("0xFFE07DFF", transparent = false, roughness = 0.10f, metallic = 0.05f, emissiveHex = "0xFFD059FF")
            val vBar = addStaticModel(root, unitBox, mat, Vector3.ZERO).apply {
                components[ModelComponent::class.java]?.isVisible = false
            }
            val hBar = addStaticModel(root, unitBox, mat, Vector3.ZERO).apply {
                components[ModelComponent::class.java]?.isVisible = false
            }
            spirePool.add(SpireVfxRig(root, vBar, hBar, mat))
        }

        // Bright Twin-Cube Rotated Starburst Muzzle Flash (Opaque glowing neon flare!)
        muzzleMat = makeMat("0xFFF6D6FF", transparent = false, roughness = 0.08f, metallic = 0.05f, emissiveHex = "0xFFA040FF")
        muzzleRoot = Entity().apply { setName("vfx-muzzle-root") }
        deployedGroup.addChild(muzzleRoot)
        muzzleA = addStaticModel(muzzleRoot, unitBox, muzzleMat, Vector3.ZERO).apply {
            components[ModelComponent::class.java]?.isVisible = false
        }
        muzzleB = addStaticModel(muzzleRoot, unitBox, muzzleMat, Vector3.ZERO).apply {
            components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(45f, 45f, 45f))
            components[ModelComponent::class.java]?.isVisible = false
        }

        // Towering Vertical Glowing Energy Pillar for Nova Pulse Ultimate!
        novaPillarMat = makeMat("0x66F5EBFF", transparent = false, roughness = 0.08f, metallic = 0.05f, emissiveHex = "0x5AE3DBFF")
        novaPillarEntity = addStaticModel(deployedGroup, unitBox, novaPillarMat, Vector3(0f, 34f, 0f)).apply {
            setName("vfx-nova-pillar")
            components[ModelComponent::class.java]?.isVisible = false
        }

        // Live Pulsing Crimson Boss Telegraph Danger Rings
        bossTelegraphMat = makeMat("0xFF3E30FF", transparent = false, roughness = 0.16f, metallic = 0.05f, emissiveHex = "0xFF281EFF")
        for (i in 0 until BOSS_TELEGRAPH_POOL) {
            val e = addStaticModel(deployedGroup, vfxUnitTorus, bossTelegraphMat, Vector3.ZERO).apply {
                setName("vfx-boss-telegraph-$i")
                components[ModelComponent::class.java]?.isVisible = false
            }
            bossTelegraphPool.add(e)
        }

        setDeployedVisible(false)
    }

    fun update(
        dt: Float,
        time: Float,
        deployed: Boolean,
        mode: GameMode,
        arena: ArenaSpec,
        shieldCount: Int,
        waveUrgent: Boolean,
        hopperUnlocked: Boolean,
        hopperParts: Int,
        hopperCap: Int,
        relicSetTier: Int,
        tutorialBeacon: Boolean,
        workshopVis: Float,
        focusSegment: SegmentId,
        focusY: Float,
        draftVis: Float,
        draftHighlightHex: Long?,
        enemies: List<EnemyRenderSnapshot>,
        pendingVfx: ConcurrentLinkedQueue<VfxEvent>,
    ) {
        setDeployedVisible(deployed)

        if (relicSetTier != lastRelicSetTier) {
            lastRelicSetTier = relicSetTier
            val em = when {
                relicSetTier >= 4 -> "0xFFD059FF"
                relicSetTier >= 3 -> "0xD49A2AFF"
                relicSetTier >= 2 -> "0x9C6B1AFF"
                relicSetTier >= 1 -> "0x5A3D10FF"
                else -> "0x000000FF"
            }
            cornerBrassMat.setEmissiveColor(Color4.fromSRGBHex(em))
        }

        if (lastHopperUnlocked != hopperUnlocked) {
            lastHopperUnlocked = hopperUnlocked
            hopperGlassMat.setOpacity(if (hopperUnlocked) 0.28f else 0.08f)
            hopperGlassMat.setBaseColor(Color4.fromSRGBHex(if (hopperUnlocked) "0x8CF2E655" else "0x38484D33"))
        }

        // Update 4-edge threat LED strips (even on upright Home map!)
        val pulseRed = deployed && mode == GameMode.BATTLE && waveUrgent && ((time * 5f).toInt() % 2 == 0)
        for (dir in 0..3) {
            val active = dir in arena.threatDirs
            val nextState = when {
                !active -> 0
                pulseRed -> 2
                else -> 1
            }
            if (lastLedState[dir] != nextState) {
                lastLedState[dir] = nextState
                val m = ledMats[dir] ?: continue
                when (nextState) {
                    0 -> {
                        m.setBaseColor(Color4.fromSRGBHex("0x2C3E44FF"))
                        m.setEmissiveColor(Color4.fromSRGBHex("0x000000FF"))
                    }
                    1 -> {
                        m.setBaseColor(Color4.fromSRGBHex("0xF0A63AFF"))
                        m.setEmissiveColor(Color4.fromSRGBHex("0xE89020FF"))
                    }
                    else -> {
                        m.setBaseColor(Color4.fromSRGBHex("0xFF4C3BFF"))
                        m.setEmissiveColor(Color4.fromSRGBHex("0xFF3626FF"))
                    }
                }
            }
        }

        if (!deployed) return

        // Diegetic shield ring
        shieldRingEntity.components[ModelComponent::class.java]?.isVisible =
            (mode == GameMode.BATTLE || mode == GameMode.AMBIENT) && shieldCount > 0

        // Workshop focus halo smoothly glides vertically (or pulses as FTUE Tower Beacon!)
        val showFocus = (workshopVis > 0.02f && focusSegment != SegmentId.HOPPER) || (tutorialBeacon && mode == GameMode.BATTLE)
        focusRingEntity.components[ModelComponent::class.java]?.isVisible = showFocus
        if (showFocus) {
            val isBeacon = tutorialBeacon && workshopVis <= 0.02f
            val ringScale = if (isBeacon) (1.0f + 0.14f * kotlin.math.sin(time * 5f)) else MotionCadence.lerp(0.65f, 1.0f, workshopVis)
            val ry = if (isBeacon) 22f else focusY
            focusRingEntity.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(0f, ry, 0f))
                setScaleVector(Vector3(ringScale, ringScale, ringScale))
            }
            val colorTarget = if (isBeacon) 0xFFD059L else focusSegment.colorHex
            if (lastFocusColorHex != colorTarget) {
                lastFocusColorHex = colorTarget
                val segHex = String.format("0x%06XCC", (colorTarget and 0xFFFFFFL))
                focusRingMat.setBaseColor(Color4.fromSRGBHex(segHex))
                focusRingMat.setEmissiveColor(Color4.fromSRGBHex(segHex))
            }
        }

        // Draft projection cone smoothly fades & grows with draftVis!
        val showDraftCone = draftVis > 0.02f && draftHighlightHex != null
        draftConeEntity.components[ModelComponent::class.java]?.isVisible = showDraftCone
        if (draftVis > 0.02f && draftHighlightHex != null) {
            val s = MotionCadence.lerp(0.55f, 1.0f, draftVis)
            draftConeEntity.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(0f, 21f * s, 0f))
                setScaleVector(Vector3(s, s, s))
            }
            val hex = String.format("0x%06X38", (draftHighlightHex and 0xFFFFFFL))
            draftConeMat.setBaseColor(Color4.fromSRGBHex(hex))
            draftConeMat.setEmissiveColor(Color4.fromSRGBHex(hex))
            draftConeMat.setOpacity(0.18f * draftVis)
        }

        // Stackable 3D golden voxel cubes inside the corner square glass hopper (only once unlocked!)
        val ratio = if (hopperUnlocked && hopperCap > 0) (hopperParts.toFloat() / hopperCap).coerceIn(0f, 1f) else 0f
        val count = if (hopperUnlocked && hopperParts > 0) min(18, (ratio * 18f).toInt().coerceAtLeast(1)) else 0
        if (count != lastCubeCount) {
            lastCubeCount = count
            for (i in hopperGoldCubes.indices) {
                hopperGoldCubes[i].components[ModelComponent::class.java]?.isVisible = i < count
            }
        }

        // Update pooled 3D overhead enemy HP bars with smooth trailing damage drain!
        val showBars = deployed && (mode == GameMode.BATTLE || mode == GameMode.AMBIENT || mode == GameMode.DRAFT)
        var used = 0
        if (showBars) {
            for (e in enemies) {
                if (used >= hpBarPool.size) break
                if (e.hp <= 0f || e.maxHp <= 0f) continue
                val rig = hpBarPool[used++]
                val barW = when {
                    e.isBoss -> 13.6f
                    e.typeId == "mite" -> 4.6f
                    e.typeId == "brute" || e.typeId == "armored" -> 8.0f
                    else -> 6.8f
                }
                val barH = if (e.isBoss) 1.55f else 1.05f
                val barY = when {
                    e.isBoss -> 14.8f
                    e.typeId == "mite" -> 6.4f
                    e.typeId == "brute" || e.typeId == "armored" || e.typeId == "splitter" || e.typeId == "sniper" || e.typeId == "shielder" -> 10.6f
                    else -> 9.2f
                }
                val hpRatio = (e.hp / e.maxHp).coerceIn(0f, 1f)
                val trailRatio = (e.displayHp / e.maxHp).coerceIn(hpRatio, 1f)
                val innerW = barW - 0.55f

                rig.root.components[TransformComponent::class.java]?.setPosition(Vector3(e.x, barY, e.z))

                rig.bg.components[ModelComponent::class.java]?.isVisible = true
                rig.bg.components[TransformComponent::class.java]?.setScaleVector(Vector3(barW, barH + 0.45f, 0.25f))

                val showTrail = trailRatio > hpRatio + 0.008f
                rig.trail.components[ModelComponent::class.java]?.isVisible = showTrail
                if (showTrail) {
                    val tw = (innerW * trailRatio).coerceAtLeast(0.12f)
                    rig.trail.components[TransformComponent::class.java]?.apply {
                        setPosition(Vector3(-(innerW - tw) * 0.5f, 0f, 0.02f))
                        setScaleVector(Vector3(tw, barH, 0.24f))
                    }
                }

                val showFill = hpRatio > 0.005f
                rig.fill.components[ModelComponent::class.java]?.isVisible = showFill
                if (showFill) {
                    val fw = (innerW * hpRatio).coerceAtLeast(0.12f)
                    rig.fill.components[TransformComponent::class.java]?.apply {
                        setPosition(Vector3(-(innerW - fw) * 0.5f, 0f, 0.16f))
                        setScaleVector(Vector3(fw, barH, 0.24f))
                    }
                }

                val showShield = e.maxShieldHp > 0f && e.shieldHp > 0.01f
                rig.shield.components[ModelComponent::class.java]?.isVisible = showShield
                if (showShield) {
                    val sr = (e.shieldHp / e.maxShieldHp).coerceIn(0f, 1f)
                    val sw = (innerW * sr).coerceAtLeast(0.12f)
                    rig.shield.components[TransformComponent::class.java]?.apply {
                        setPosition(Vector3(-(innerW - sw) * 0.5f, barH * 0.85f + 0.35f, 0.16f))
                        setScaleVector(Vector3(sw, barH * 0.52f, 0.24f))
                    }
                }
            }
        }
        while (used < hpBarPool.size) {
            val rig = hpBarPool[used++]
            rig.bg.components[ModelComponent::class.java]?.isVisible = false
            rig.trail.components[ModelComponent::class.java]?.isVisible = false
            rig.fill.components[ModelComponent::class.java]?.isVisible = false
            rig.shield.components[ModelComponent::class.java]?.isVisible = false
        }

        // --- High-Impact 90Hz 3D Combat & Ability VFX Update ---
        val safeDt = dt.coerceIn(0f, 0.08f)
        while (true) {
            val next = pendingVfx.poll() ?: break
            if (activeVfx.size >= 64) activeVfx.removeAt(0)
            activeVfx.add(next)
        }
        val vfxIt = activeVfx.iterator()
        while (vfxIt.hasNext()) {
            val ev = vfxIt.next()
            ev.age += safeDt
            if (ev.age >= ev.duration) vfxIt.remove()
        }

        val showVfx = deployed && (mode == GameMode.BATTLE || mode == GameMode.AMBIENT || mode == GameMode.DRAFT || mode == GameMode.WORKSHOP)
        var ringUsed = 0
        var beamUsed = 0
        var spireUsed = 0
        var activeMuzzle: VfxEvent? = null
        var activeNova: VfxEvent? = null

        fun applyMatColor(mat: PhysicallyBasedMaterial, hex: Long, lastHex: Long): Long {
            if (lastHex != hex) {
                val rgb = hex and 0xFFFFFFL
                val colorStr = String.format("0x%06XFF", rgb)
                mat.setBaseColor(Color4.fromSRGBHex(colorStr))
                mat.setEmissiveColor(Color4.fromSRGBHex(colorStr))
                return hex
            }
            return lastHex
        }

        if (showVfx) {
            for (ev in activeVfx) {
                val p = (ev.age / max(0.01f, ev.duration)).coerceIn(0f, 1f)
                val eased = MotionCadence.easeOutCubic(p)
                val fade = (1f - p * p).coerceIn(0f, 1f)
                when (ev.kind) {
                    VfxKind.MUZZLE_FLASH -> {
                        if (activeMuzzle == null || ev.age < activeMuzzle!!.age) activeMuzzle = ev
                    }
                    VfxKind.IMPACT_RING, VfxKind.BLACK_HOLE -> {
                        if (ringUsed < ringPool.size) {
                            val rig = ringPool[ringUsed++]
                            val isBh = ev.kind == VfxKind.BLACK_HOLE
                            val rScale = if (isBh) {
                                ev.radius * (1.20f - 0.62f * eased)
                            } else {
                                max(2.8f, ev.radius * (0.28f + 0.95f * eased))
                            }
                            val hScale = max(0.35f, (if (isBh) 5.5f else 4.2f) * fade)
                            rig.entity.components[ModelComponent::class.java]?.isVisible = true
                            rig.entity.components[TransformComponent::class.java]?.apply {
                                setPosition(Vector3(ev.x, ev.y + eased * (if (isBh) 3.5f else 4.2f), ev.z))
                                setScaleVector(Vector3(rScale, hScale, rScale))
                            }
                            rig.lastColorHex = applyMatColor(rig.mat, ev.colorHex, rig.lastColorHex)
                        }
                    }
                    VfxKind.TOWER_AURA -> {
                        if (ringUsed < ringPool.size) {
                            val rig = ringPool[ringUsed++]
                            val rScale = ev.radius * (0.72f + 0.62f * eased)
                            val ySweep = 6f + eased * 44f
                            rig.entity.components[ModelComponent::class.java]?.isVisible = true
                            rig.entity.components[TransformComponent::class.java]?.apply {
                                setPosition(Vector3(ev.x, ySweep, ev.z))
                                setScaleVector(Vector3(rScale, max(0.5f, 5.2f * fade), rScale))
                            }
                            rig.lastColorHex = applyMatColor(rig.mat, ev.colorHex, rig.lastColorHex)
                        }
                    }
                    VfxKind.NOVA_WAVE -> {
                        activeNova = ev
                        // Twin staggered massive full-arena vivid neon 3D shockwave rings!
                        for (ringIdx in 0..1) {
                            val subP = ((p - ringIdx * 0.16f) / 0.84f).coerceIn(0f, 1f)
                            if (subP <= 0.001f || ringUsed >= ringPool.size) continue
                            val subEased = MotionCadence.easeOutCubic(subP)
                            val subFade = (1f - subP * subP).coerceIn(0f, 1f)
                            val rig = ringPool[ringUsed++]
                            val rScale = max(8f, ev.radius * (0.16f + 0.98f * subEased))
                            val ringColor = if (ringIdx == 0) 0xFF5AE3DBL else 0xFFFFD059L
                            rig.entity.components[ModelComponent::class.java]?.isVisible = true
                            rig.entity.components[TransformComponent::class.java]?.apply {
                                setPosition(Vector3(0f, 5.5f + subEased * 6.0f, 0f))
                                setScaleVector(Vector3(rScale, max(0.8f, 8.5f * subFade), rScale))
                            }
                            rig.lastColorHex = applyMatColor(rig.mat, ringColor, rig.lastColorHex)
                        }
                    }
                    VfxKind.BEAM_BOLT -> {
                        if (beamUsed < beamPool.size) {
                            val dx = ev.toX - ev.x
                            val dy = ev.toY - ev.y
                            val dz = ev.toZ - ev.z
                            val len = sqrt(dx * dx + dy * dy + dz * dz)
                            if (len > 0.5f) {
                                val rig = beamPool[beamUsed++]
                                val horiz = hypot(dx, dz)
                                val yawDeg = atan2(dx, dz) * (180f / PI.toFloat())
                                val pitchDeg = -atan2(dy, horiz) * (180f / PI.toFloat())
                                val thick = max(0.35f, ev.radius * (0.25f + 1.15f * fade))
                                rig.yawRoot.components[TransformComponent::class.java]?.apply {
                                    setPosition(Vector3((ev.x + ev.toX) * 0.5f, (ev.y + ev.toY) * 0.5f, (ev.z + ev.toZ) * 0.5f))
                                    setEulerAngles(EulerAngles(0f, yawDeg, 0f))
                                }
                                rig.beam.components[ModelComponent::class.java]?.isVisible = true
                                rig.beam.components[TransformComponent::class.java]?.apply {
                                    setEulerAngles(EulerAngles(pitchDeg, 0f, 0f))
                                    setScaleVector(Vector3(thick, thick, len))
                                }
                                rig.lastColorHex = applyMatColor(rig.mat, ev.colorHex, rig.lastColorHex)
                            }
                        }
                    }
                    VfxKind.CRIT_SPIKE -> {
                        if (spireUsed < spirePool.size) {
                            val rig = spirePool[spireUsed++]
                            val h = ev.radius * (0.65f + 1.10f * eased)
                            val w = max(0.45f, (ev.radius * 0.24f) * fade)
                            val crossW = ev.radius * (0.50f + 0.72f * eased)
                            rig.root.components[TransformComponent::class.java]?.apply {
                                setPosition(Vector3(ev.x, ev.y + eased * 7.5f, ev.z))
                                setEulerAngles(EulerAngles(0f, time * 160f + spireUsed * 35f, 0f))
                            }
                            rig.vBar.components[ModelComponent::class.java]?.isVisible = true
                            rig.vBar.components[TransformComponent::class.java]?.setScaleVector(Vector3(w, h, w))
                            rig.hBar.components[ModelComponent::class.java]?.isVisible = true
                            rig.hBar.components[TransformComponent::class.java]?.setScaleVector(Vector3(crossW, w * 1.25f, w * 1.25f))
                            rig.lastColorHex = applyMatColor(rig.mat, ev.colorHex, rig.lastColorHex)
                        }
                    }
                }
            }
        }

        // Hide unused pooled rings / beams / spires
        while (ringUsed < ringPool.size) {
            ringPool[ringUsed++].entity.components[ModelComponent::class.java]?.isVisible = false
        }
        while (beamUsed < beamPool.size) {
            beamPool[beamUsed++].beam.components[ModelComponent::class.java]?.isVisible = false
        }
        while (spireUsed < spirePool.size) {
            val rig = spirePool[spireUsed++]
            rig.vBar.components[ModelComponent::class.java]?.isVisible = false
            rig.hBar.components[ModelComponent::class.java]?.isVisible = false
        }

        // Muzzle Flash Burst (bold bright glowing starburst!)
        val mf = if (showVfx) activeMuzzle else null
        if (mf != null) {
            val mp = (mf.age / max(0.01f, mf.duration)).coerceIn(0f, 1f)
            val ms = max(0.5f, mf.radius * (1.45f - 1.15f * mp))
            muzzleRoot.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(mf.x, mf.y, mf.z))
                setEulerAngles(EulerAngles(0f, time * 260f, 0f))
            }
            muzzleA.components[ModelComponent::class.java]?.isVisible = true
            muzzleA.components[TransformComponent::class.java]?.setScaleVector(Vector3(ms, ms, ms))
            muzzleB.components[ModelComponent::class.java]?.isVisible = true
            muzzleB.components[TransformComponent::class.java]?.setScaleVector(Vector3(ms * 0.90f, ms * 0.90f, ms * 0.90f))
            if (lastMuzzleColorHex != mf.colorHex) {
                lastMuzzleColorHex = mf.colorHex
                val rgb = mf.colorHex and 0xFFFFFFL
                muzzleMat.setEmissiveColor(Color4.fromSRGBHex(String.format("0x%06XFF", rgb)))
            }
        } else {
            muzzleA.components[ModelComponent::class.java]?.isVisible = false
            muzzleB.components[ModelComponent::class.java]?.isVisible = false
        }

        // Nova Pulse Vertical Tower Energy Pillar (vivid neon cyan-gold beacon!)
        val nv = if (showVfx) activeNova else null
        if (nv != null) {
            val np = (nv.age / max(0.01f, nv.duration)).coerceIn(0f, 1f)
            val width = max(0.6f, (1f - np) * 11.5f)
            val height = 34f + MotionCadence.easeOutCubic(np) * 56f
            novaPillarEntity.components[ModelComponent::class.java]?.isVisible = true
            novaPillarEntity.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(0f, height * 0.5f + 6f, 0f))
                setScaleVector(Vector3(width, height, width))
                setEulerAngles(EulerAngles(0f, time * 220f, 0f))
            }
            lastNovaPillarOp = 1f
        } else {
            novaPillarEntity.components[ModelComponent::class.java]?.isVisible = false
        }

        // Boss Telegraph Live Pulsing Crimson Warning Rings!
        var teleUsed = 0
        if (showBars) {
            val pulse = 0.5f + 0.5f * sin(time * 14f)
            for (e in enemies) {
                if (!e.telegraphing || teleUsed >= bossTelegraphPool.size) continue
                val ring = bossTelegraphPool[teleUsed++]
                val r = 13.5f + pulse * 4.5f
                ring.components[ModelComponent::class.java]?.isVisible = true
                ring.components[TransformComponent::class.java]?.apply {
                    setPosition(Vector3(e.x, 4.2f, e.z))
                    setScaleVector(Vector3(r, 3.6f + pulse * 2.2f, r))
                }
            }
        }
        while (teleUsed < bossTelegraphPool.size) {
            bossTelegraphPool[teleUsed++].components[ModelComponent::class.java]?.isVisible = false
        }
    }

    private fun setDeployedVisible(visible: Boolean) {
        if (lastDeployed == visible && lastCubeCount >= 0) return
        lastDeployed = visible
        deployedModels.forEach { it.components[ModelComponent::class.java]?.isVisible = visible }
        if (!visible) {
            shieldRingEntity.components[ModelComponent::class.java]?.isVisible = false
            focusRingEntity.components[ModelComponent::class.java]?.isVisible = false
            draftConeEntity.components[ModelComponent::class.java]?.isVisible = false
            hopperGoldCubes.forEach { it.components[ModelComponent::class.java]?.isVisible = false }
            hpBarPool.forEach { rig ->
                rig.bg.components[ModelComponent::class.java]?.isVisible = false
                rig.trail.components[ModelComponent::class.java]?.isVisible = false
                rig.fill.components[ModelComponent::class.java]?.isVisible = false
                rig.shield.components[ModelComponent::class.java]?.isVisible = false
            }
            ringPool.forEach { it.entity.components[ModelComponent::class.java]?.isVisible = false }
            beamPool.forEach { it.beam.components[ModelComponent::class.java]?.isVisible = false }
            spirePool.forEach { it.vBar.components[ModelComponent::class.java]?.isVisible = false; it.hBar.components[ModelComponent::class.java]?.isVisible = false }
            muzzleA.components[ModelComponent::class.java]?.isVisible = false
            muzzleB.components[ModelComponent::class.java]?.isVisible = false
            novaPillarEntity.components[ModelComponent::class.java]?.isVisible = false
            bossTelegraphPool.forEach { it.components[ModelComponent::class.java]?.isVisible = false }
            activeVfx.clear()
            lastCubeCount = -1
        }
    }

    private fun regMesh(mesh: MeshResource): MeshResource {
        mesh.toGlobal()
        meshes.add(mesh)
        return mesh
    }

    private fun makeMat(
        srgbHex: String,
        transparent: Boolean = false,
        opacity: Float = 1f,
        roughness: Float = 0.5f,
        metallic: Float = 0.1f,
        emissiveHex: String? = null,
    ): PhysicallyBasedMaterial {
        val m = PhysicallyBasedMaterial.create(if (transparent) BlendingMode.TRANSPARENT else BlendingMode.OPAQUE).apply {
            setBaseColor(Color4.fromSRGBHex(srgbHex))
            setRoughness(roughness)
            setMetallic(metallic)
            if (transparent) setOpacity(opacity)
            if (emissiveHex != null) setEmissiveColor(Color4.fromSRGBHex(emissiveHex))
            toGlobal()
        }
        materials.add(m)
        return m
    }

    private fun addStaticModel(parent: Entity, mesh: MeshResource, mat: PhysicallyBasedMaterial, pos: Vector3): Entity {
        val e = Entity()
        e.components.set(ModelComponent(mesh, mat))
        e.components[TransformComponent::class.java]?.setPosition(pos)
        parent.addChild(e)
        return e
    }

    private fun makeTapTarget(parent: Entity, name: String, boxSize: Vector3, pos: Vector3): Entity {
        val shape = ShapeResource.createBox(boxSize).apply { toGlobal() }
        shapes.add(shape)
        val e = Entity().apply {
            setName(name)
            components[TransformComponent::class.java]?.setPosition(pos)
            components.set(InteractableComponent())
            components.set(CollisionComponent(listOf(shape), physMat))
        }
        parent.addChild(e)
        return e
    }

    fun close() {
        propsRoot.destroy()
        meshes.forEach { it.close() }
        materials.forEach { it.close() }
        shapes.forEach { it.close() }
        physMat.close()
    }
}
