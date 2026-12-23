package com.voxelfield.defense.game

import android.util.Log
import com.voxelfield.defense.BuildConfig
import com.voxelfield.defense.platform.SpatialApplication
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.System as EcsSystem
import com.pico.spatial.core.math.*
import com.pico.spatial.ui.foundation.content.SpatialViewAttachments
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.*

private const val TAG = "VoxelDefense"

internal object SpatialPanelSpec {
    const val OPENING_ID = "opening-map-foreground"
    const val OPENING_W = 1120
    const val OPENING_H = 560
    const val GAP_METERS = .003f

    const val FRONT_RAIL_ID = "battle-front-rail"
    const val FRONT_RAIL_W = 1100
    const val FRONT_RAIL_H = 122

    const val EXPANDED_DECK_ID = "battle-expanded-deck"
    const val EXPANDED_DECK_W = 1120
    const val EXPANDED_DECK_H = 264

    const val HOPPER_BADGE_ID = "hopper-badge"
    const val HOPPER_BADGE_W = 112
    const val HOPPER_BADGE_H = 44

    const val OFFLINE_POPUP_ID = "offline-popup"
    const val OFFLINE_POPUP_W = 680
    const val OFFLINE_POPUP_H = 448

    const val WS_NAV_ID = "workshop-seg-nav"
    const val WS_NAV_W = 290
    const val WS_NAV_H = 448

    const val WS_SUBWINDOW_ID = "workshop-subwindow"
    const val WS_SUBWINDOW_W = 620
    const val WS_SUBWINDOW_H = 480

    const val DRAFT_HEADER_ID = "draft-header"
    const val DRAFT_HEADER_W = 580
    const val DRAFT_HEADER_H = 80

    const val DRAFT_CARD_PREFIX = "draft-card-"
    const val DRAFT_CARD_W = 250
    const val DRAFT_CARD_H = 330

    const val AMBIENT_PILL_ID = "ambient-pill"
    const val AMBIENT_PILL_W = 420
    const val AMBIENT_PILL_H = 68

    const val RESULT_POPUP_ID = "result-popup"
    const val RESULT_POPUP_W = 620
    const val RESULT_POPUP_H = 400

    const val TUTORIAL_CHECKLIST_ID = "tutorial-checklist"
    const val TUTORIAL_CHECKLIST_W = 316
    const val TUTORIAL_CHECKLIST_H = 256

    const val ALERT_BANNER_ID = "alert-banner"
    const val ALERT_BANNER_W = 540
    const val ALERT_BANNER_H = 44

    const val DRAFT_BUFF_BAR_ID = "draft-buff-bar"
    const val DRAFT_BUFF_BAR_W = 408
    const val DRAFT_BUFF_BAR_H = 54

    const val DRAFT_SUMMARY_MODAL_ID = "draft-summary-modal"
    const val DRAFT_SUMMARY_MODAL_W = 736
    const val DRAFT_SUMMARY_MODAL_H = 456
}

/** Snapshot exposed to Compose SpatialUI panels (throttled cleanly to prevent over-recomposition). */
data class SpatialUiState(
    val mode: GameMode = GameMode.HOME,
    val deployed: Boolean = false,
    val introReady: Boolean = false,
    val worldTier: Int = 1,
    val highestWorldTier: Int = 1,
    val arenaId: Int = 0,
    val clearedStages: Set<Int> = emptySet(),
    val coreType: CoreType = CoreType.FIRE,
    val hasSavedRun: Boolean = false,
    val offlinePopupOpen: Boolean = false,
    val offlinePendingParts: Int = 0,
    val offlineElapsedMinutes: Int = 0,
    val patrolRatePerHour: Int = 12,
    val storageCapHours: Int = 8,
    val hopperParts: Int = 0,
    val hopperCap: Int = 96,

    // FTUE & Progressive Disclosure Gates (Pressure -> Unlock -> Catharsis)
    val tutorialStep: TutorialStep = TutorialStep.INTRO_HOME,
    val isWorkshopUnlocked: Boolean = false,
    val isExpandedDeckUnlocked: Boolean = false,
    val isHopperUnlocked: Boolean = false,
    val isTopCoreUnlocked: Boolean = false,
    val isSkillTreeUnlocked: Boolean = false,
    val isRelicVaultUnlocked: Boolean = false,
    val isDailyEndlessUnlocked: Boolean = false,
    val isBestiaryUnlocked: Boolean = false,
    val isEpochUnlocked: Boolean = false,
    val isSingularityUnlocked: Boolean = false,
    val nextHorizonHint: String = "",

    // Battle live state
    val runMode: RunMode = RunMode.CAMPAIGN,
    val health: Int = 120,
    val maxHealth: Int = 120,
    val shield: Int = 1,
    val gold: Int = 60,
    val parts: Int = 0,
    val relicShards: Int = 0,
    val aetherCores: Int = 0,
    val lifetimeAetherCores: Int = 0,
    val singularityPrisms: Int = 0,
    val epochCount: Int = 0,
    val singularityCount: Int = 0,
    val pendingEpochCores: Int = 0,
    val pendingSingularityPrisms: Int = 0,
    val epochModalOpen: Boolean = false,
    val ambientAutoDraft: Boolean = false,
    val wave: Int = 1,
    val maxWaves: Int = Battle.MAX_WAVES,
    val endlessMode: Boolean = false,
    val waveRemainingSec: Float = 10f,
    val enemies: Int = 10,
    val kills: Int = 0,
    val battleSpeed: Float = 1.0f,
    val maxBattleSpeed: Float = 1.0f,
    val paused: Boolean = false,
    val pulseCharge: Float = 0.35f,
    val autoCastPulse: Boolean = false,
    val runOutcome: String? = null,
    val runPartsEarned: Int = 0,
    val runShardsEarned: Int = 0,
    val lastDailyDelta: DailySettleDelta? = null,

    // Daily Endless Trial state
    val dailyMutator: DailyMutatorDef = GameCatalog.dailyMutators.first(),
    val dailyBestWaveToday: Int = 0,
    val dailyBestKillsToday: Int = 0,
    val dailyClaimedWaveIdx: Int = -1,
    val dailyClaimedKillIdx: Int = -1,
    val dailyAttemptsToday: Int = 0,
    val bestDailyWaveEver: Int = 0,

    // Global Collectible Relic Vault
    val relicLevels: Map<String, Int> = emptyMap(),
    val selectedRelicId: String = "rel_furnace",
    val ownedRelicCount: Int = 0,
    val relicSetMult: Float = 1f,

    // Spatial Bestiary
    val discoveredEnemies: Set<String> = emptySet(),
    val claimedBestiaryBounties: Set<String> = emptySet(),
    val enemyKills: Map<String, Int> = emptyMap(),
    val selectedBestiaryId: String = "scuttler",

    // In-Run 18-Upgrade Deck
    val deckExpanded: Boolean = false,
    val deckTab: InRunTab = InRunTab.MID,
    val deckMult: BatchMult = BatchMult.X1,
    val pinnedIds: List<String> = listOf("dmg", "rate", "range"),
    val inRunLevels: Map<String, Int> = emptyMap(),

    // Workshop (Hardware: 3D Exploded Forge & 24 Permanent Stats)
    val focusSegment: SegmentId = SegmentId.MID,
    val workshopSubTab: Int = 0,
    val permMult: BatchMult = BatchMult.X1,
    val permLevels: Map<String, Int> = emptyMap(),
    val selectedSpecs: Map<SegmentId, Int> = emptyMap(),
    val unlockedStructs: Set<String> = emptySet(),

    // Skill Tree Constellation
    val unlockedTree: Set<String> = setOf("root"),
    val selectedTreeNodeId: String = "el_1",

    // Between-Wave Spatial Relic Draft
    val draftCards: List<DraftCardDef> = emptyList(),
    val highlightedDraftIdx: Int = 1,
    val rerollsLeft: Int = 0,
    val activeEvolutions: Set<String> = emptySet(),
    val pickedDrafts: List<PickedDraftSnapshot> = emptyList(),
    val draftSummaryOpen: Boolean = false,

    // Feedback & telemetry
    val toast: String = "",
    val bossAlertText: String = "",
    val milestoneToast: String = "",
    val pinWarningText: String = "",
    val frameHz: Float = 0f,
    val gameHz: Float = 0f,
)

sealed interface GameAction {
    data class SelectHomeStage(val arenaId: Int) : GameAction
    data class SelectWorldTier(val delta: Int) : GameAction
    data class OpenMode(val mode: GameMode) : GameAction
    data class DeployToBattle(val showOffline: Boolean) : GameAction
    data object DeployDailyEndless : GameAction
    data object DeployToWorkshop : GameAction
    data object DeployToAmbient : GameAction
    data class ClaimOffline(val goWorkshop: Boolean) : GameAction
    data object ReturnToHome : GameAction
    data object TogglePause : GameAction
    data object ToggleSpeed : GameAction
    data object ToggleDeckExpanded : GameAction
    data class SelectDeckTab(val tab: InRunTab) : GameAction
    data class SelectDeckMult(val mult: BatchMult) : GameAction
    data class BuyInRun(val id: String) : GameAction
    data class PinInRun(val id: String) : GameAction
    data object TriggerNovaPulse : GameAction
    data object ToggleAutoCastPulse : GameAction
    data object HarvestHopper : GameAction
    data class FocusWorkshopSegment(val seg: SegmentId) : GameAction
    data class SelectWorkshopSubTab(val tab: Int) : GameAction
    data class SelectPermMult(val mult: BatchMult) : GameAction
    data class SelectSpec(val seg: SegmentId, val idx: Int) : GameAction
    data class BuyPermStat(val id: String) : GameAction
    data class UnlockStructNode(val id: String) : GameAction
    data class SwapCore(val core: CoreType) : GameAction
    data class SelectTreeNode(val id: String) : GameAction
    data class UnlockTreeNode(val id: String) : GameAction
    data class SelectRelic(val id: String) : GameAction
    data class BuyOrUpgradeRelic(val id: String) : GameAction
    data class SelectBestiary(val id: String) : GameAction
    data class ClaimBestiaryBounty(val id: String) : GameAction
    data class ToggleEpochModal(val open: Boolean) : GameAction
    data object ConfirmEpochAscend : GameAction
    data object ConfirmSingularity : GameAction
    data object ToggleAmbientAutoDraft : GameAction
    data class HighlightDraft(val idx: Int) : GameAction
    data class PickDraftCard(val idx: Int) : GameAction
    data object RerollDraft : GameAction
    data class ToggleDraftSummary(val open: Boolean) : GameAction
    data class SyncAfterAppResume(val addedOfflineMinutes: Int) : GameAction
    data object RestartRun : GameAction
    data object ContinueEndless : GameAction
    data object SkipTutorial : GameAction
    data class ApplyDevPreset(val preset: DevPreset) : GameAction
    data class DirectTapEntity(val entityName: String) : GameAction
}

class GameComponent(val controller: GameScene) : Component()

class GameSystem : EcsSystem() {
    private val condition = EntityQueryCondition.hasComponent(GameComponent::class.java)
    override fun update(context: SceneUpdateContext) {
        context.scene.queryEntity(condition).forEach { e ->
            e.components[GameComponent::class.java]?.controller?.tick(context.deltaTime)
        }
    }
}

class GameScene(private val ambientOnlyWindow: Boolean = false) {
    private var profile: MetaProfile = SpatialApplication.instance?.profile ?: MetaProfile.freshNewPlayer()
    val ui = MutableStateFlow(SpatialUiState())
    val motion = MutableStateFlow(PanelMotionState())
    val introElapsed = MutableStateFlow(if (ambientOnlyWindow) ArenaOpening.COMPLETE_SECONDS else -1f)
    val introReady = MutableStateFlow(false)
    val settling = MutableStateFlow(false)
    val actions = ConcurrentLinkedQueue<GameAction>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val atlas = Atlas()
    private val battle = Battle(atlas, profile)
    private val field = Field()

    val owner = Entity()
    private val arena = Entity()
    private val root = Entity()
    private var props: SpatialProps? = null
    private var chunks: ChunkMeshes? = null
    private var uploads = emptyList<ChunkMeshes.Upload>()

    private var ready = false
    private var disposed = false
    private var clock = 0f
    private var ambientSimAccum = 0f
    private var workshopAnimAccum = 0f
    private var uiPublishedAt = 0L
    private var motionPublishedAt = 0L

    private var safeHalf = Vector3.ZERO
    @Volatile private var measuredHalf = Vector3.ZERO
    private var fitScale = 0f

    // Panel sizing cache (dp IntSize -> meters from SpatialViewContent.convertSize)
    private val panelMeterSizes = HashMap<String, Vector3>()
    private val attachedPanels = HashMap<String, Entity>()

    // Opening / Replay / Biome smooth cross-fade transition state
    private var introStart = 0L
    private var replayStart = 0L
    private var replayPending = false
    private var lastReplaySeconds = -1f
    private var activeBlend: ReplayBlend? = null
    private var blendStart = 0L
    private var blendElapsed = 0f
    private var biomeBlendRequested = false

    // Scope-calibrated MotionChannels (Large -> Medium -> Small -> Micro)
    private val frontRailCh = MotionChannel(MotionCadence.SMALL_SEC, 0.18f)
    private val expandedDeckCh = MotionChannel(MotionCadence.MEDIUM_IN_SEC, MotionCadence.MEDIUM_OUT_SEC)
    private val offlinePopupCh = MotionChannel(MotionCadence.MEDIUM_IN_SEC, MotionCadence.MEDIUM_OUT_SEC)
    private val workshopCh = MotionChannel(MotionCadence.LARGE_IN_SEC, MotionCadence.LARGE_OUT_SEC)
    private val topCoresCh = MotionChannel(0.34f, 0.22f)
    private val topFocusCh = MotionChannel(0.30f, 0.26f)
    private val draftCh = MotionChannel(0.40f, 0.26f)
    private val draftCardPopCh = Array(4) { MotionChannel(MotionCadence.MICRO_SEC, MotionCadence.MICRO_SEC) }
    private val ambientCh = MotionChannel(MotionCadence.LARGE_IN_SEC, MotionCadence.LARGE_OUT_SEC, initial = if (ambientOnlyWindow) 1f else 0f)
    private val hopperBadgeCh = MotionChannel(MotionCadence.SMALL_SEC, 0.18f)
    private val resultPopupCh = MotionChannel(MotionCadence.MEDIUM_IN_SEC, MotionCadence.MEDIUM_OUT_SEC)
    private val tutorialChecklistCh = MotionChannel(MotionCadence.SMALL_SEC, 0.22f)
    private val alertBannerCh = MotionChannel(0.20f, 0.20f)
    private val draftBuffBarCh = MotionChannel(MotionCadence.SMALL_SEC, 0.18f)
    private val draftSummaryCh = MotionChannel(MotionCadence.MEDIUM_IN_SEC, MotionCadence.MEDIUM_OUT_SEC)
    private val focusYTween = ScalarTween(0.28f, 24.8f)

    // Mode & UI controller fields
    private var mode: GameMode = if (ambientOnlyWindow) GameMode.AMBIENT else GameMode.HOME
    private var pendingPostDeployMode: GameMode = GameMode.BATTLE
    private var pendingRunMode: RunMode = RunMode.CAMPAIGN
    private var offlinePopupOpen = false
    private var draftSummaryOpen = false
    private var epochModalOpen = false
    private var paused = false
    private var deckExpanded = false
    private var deckTab = InRunTab.MID
    private var deckMult = BatchMult.X1
    private var pinnedIds = profile.pinnedUpgradeIds.toMutableList()
    private var focusSegment = SegmentId.MID
    private var workshopSubTab = 0
    private var permMult = BatchMult.X1
    private var selectedTreeNodeId = "el_1"
    private var selectedRelicId = "rel_furnace"
    private var selectedBestiaryId = "scuttler"
    private var draftCards: List<DraftCardDef> = emptyList()
    private var highlightedDraftIdx = 1
    private var draftSeed = 11
    private var toast = ""
    private var pinWarningText = ""
    private var pinWarningUntil = 0f
    private var autosaveAccumSec = 0f
    @Volatile private var enemiesSnapshot: List<EnemyRenderSnapshot> = emptyList()
    private val resumeListener: (Int) -> Unit = { addedMin ->
        dispatch(GameAction.SyncAfterAppResume(addedMin))
    }

    // Worker pipeline flags
    private var computing = false
    @Volatile private var computed = false
    private var sampleMs = 0f
    private var packMs = 0f
    private val perf = PerfMeter()
    private var started = false
    private var lastGroundKey = ""
    private var lastPanelTickHadMotion = true

    init {
        syncGroundBiome(forceNow = true)
    }

    fun dispatch(action: GameAction) {
        actions.add(action)
    }

    fun attach(content: SpatialViewContent) {
        if (ready || disposed) return
        owner.setName("voxel-placement-owner")
        arena.setName("voxel-arena-floor-pivot")
        root.setName("voxel-arena-grid")
        owner.addChild(arena)
        arena.addChild(root)
        content.addEntity(owner)
        owner.components.set(GameComponent(this))

        chunks = ChunkMeshes(root)
        props = SpatialProps(arena)

        val light = Entity()
        light.components.set(DirectionalLightComponent(Color4.WHITE, 1850f, castsShadowEnabled = false))
        light.components[TransformComponent::class.java]?.setEulerAngles(EulerAngles(-52f, -34f, 0f))
        owner.addChild(light)

        ready = true
        enemiesSnapshot = battle.snapshotEnemies()
        SpatialApplication.instance?.addResumeListener(resumeListener)
        Log.i(TAG, "READY_V2 sdk=6.3.4 ambientOnly=$ambientOnlyWindow grid=${Grid.W}x${Grid.H}x${Grid.D}")
        publishUi(force = true)
        publishMotion(force = true)
    }

    fun measureAndPlace(content: SpatialViewContent, attachments: SpatialViewAttachments, density: Float) {
        if (!ready || disposed) return
        val corner = content.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
        val half = Vector3(abs(corner.x), abs(corner.y), abs(corner.z))
        if (half.x <= 0f || half.y <= 0f || half.z <= 0f) return
        measuredHalf = half

        fun cacheAndBind(id: String, wDp: Int, hDp: Int) {
            if (!panelMeterSizes.containsKey(id)) {
                val wPx = (wDp * density).roundToInt().toFloat()
                val hPx = (hDp * density).roundToInt().toFloat()
                panelMeterSizes[id] = content.convertSize(
                    Vector3(wPx, hPx, 0f),
                    ViewCoordinateSpace.Local,
                    content.localSpatialCoordinateSpace,
                )
            }
            val panel = attachments.entity(id)
            if (panel != null && attachedPanels[id] !== panel) {
                attachedPanels[id]?.let { owner.removeChild(it) }
                owner.addChild(panel)
                attachedPanels[id] = panel
                lastPanelTickHadMotion = true
            }
        }
        if (ambientOnlyWindow) {
            cacheAndBind(SpatialPanelSpec.AMBIENT_PILL_ID, SpatialPanelSpec.AMBIENT_PILL_W, SpatialPanelSpec.AMBIENT_PILL_H)
            cacheAndBind(SpatialPanelSpec.HOPPER_BADGE_ID, SpatialPanelSpec.HOPPER_BADGE_W, SpatialPanelSpec.HOPPER_BADGE_H)
        } else {
            cacheAndBind(SpatialPanelSpec.OPENING_ID, SpatialPanelSpec.OPENING_W, SpatialPanelSpec.OPENING_H)
            cacheAndBind(SpatialPanelSpec.FRONT_RAIL_ID, SpatialPanelSpec.FRONT_RAIL_W, SpatialPanelSpec.FRONT_RAIL_H)
            cacheAndBind(SpatialPanelSpec.EXPANDED_DECK_ID, SpatialPanelSpec.EXPANDED_DECK_W, SpatialPanelSpec.EXPANDED_DECK_H)
            cacheAndBind(SpatialPanelSpec.HOPPER_BADGE_ID, SpatialPanelSpec.HOPPER_BADGE_W, SpatialPanelSpec.HOPPER_BADGE_H)
            cacheAndBind(SpatialPanelSpec.OFFLINE_POPUP_ID, SpatialPanelSpec.OFFLINE_POPUP_W, SpatialPanelSpec.OFFLINE_POPUP_H)
            cacheAndBind(SpatialPanelSpec.WS_NAV_ID, SpatialPanelSpec.WS_NAV_W, SpatialPanelSpec.WS_NAV_H)
            cacheAndBind(SpatialPanelSpec.WS_SUBWINDOW_ID, SpatialPanelSpec.WS_SUBWINDOW_W, SpatialPanelSpec.WS_SUBWINDOW_H)
            cacheAndBind(SpatialPanelSpec.DRAFT_HEADER_ID, SpatialPanelSpec.DRAFT_HEADER_W, SpatialPanelSpec.DRAFT_HEADER_H)
            for (i in 0..3) cacheAndBind("${SpatialPanelSpec.DRAFT_CARD_PREFIX}$i", SpatialPanelSpec.DRAFT_CARD_W, SpatialPanelSpec.DRAFT_CARD_H)
            cacheAndBind(SpatialPanelSpec.AMBIENT_PILL_ID, SpatialPanelSpec.AMBIENT_PILL_W, SpatialPanelSpec.AMBIENT_PILL_H)
            cacheAndBind(SpatialPanelSpec.RESULT_POPUP_ID, SpatialPanelSpec.RESULT_POPUP_W, SpatialPanelSpec.RESULT_POPUP_H)
            cacheAndBind(SpatialPanelSpec.TUTORIAL_CHECKLIST_ID, SpatialPanelSpec.TUTORIAL_CHECKLIST_W, SpatialPanelSpec.TUTORIAL_CHECKLIST_H)
            cacheAndBind(SpatialPanelSpec.ALERT_BANNER_ID, SpatialPanelSpec.ALERT_BANNER_W, SpatialPanelSpec.ALERT_BANNER_H)
            cacheAndBind(SpatialPanelSpec.DRAFT_BUFF_BAR_ID, SpatialPanelSpec.DRAFT_BUFF_BAR_W, SpatialPanelSpec.DRAFT_BUFF_BAR_H)
            cacheAndBind(SpatialPanelSpec.DRAFT_SUMMARY_MODAL_ID, SpatialPanelSpec.DRAFT_SUMMARY_MODAL_W, SpatialPanelSpec.DRAFT_SUMMARY_MODAL_H)
        }

        updateAttachedPanelTransforms(half)
    }

    private fun placePanel(
        id: String,
        pos: Vector3,
        targetW: Float,
        targetH: Float,
        euler: EulerAngles = EulerAngles(0f, 0f, 0f),
        vis: Float,
    ) {
        val panel = attachedPanels[id] ?: return
        val base = panelMeterSizes[id] ?: return
        if (base.x <= 0f || base.y <= 0f) return
        panel.components[TransformComponent::class.java]?.apply {
            if (vis <= 0.005f) {
                setPosition(Vector3(0f, -4f, -4f))
                setScaleVector(Vector3(0.0001f, 0.0001f, 0.0001f))
            } else {
                setPosition(pos)
                setEulerAngles(euler)
                setScaleVector(Vector3(targetW / base.x, targetH / base.y, 1f))
            }
        }
    }

    private fun updateAttachedPanelTransforms(half: Vector3) {
        if (half.x <= 0f || attachedPanels.isEmpty()) return

        val baseFit = if (ambientOnlyWindow) {
            min(half.x / 120f, half.z / 72f)
        } else {
            ArenaOpening.fitScale(half.x, half.y, half.z)
        }
        if (baseFit <= 0f) return

        val originZ = if (ambientOnlyWindow) 0f else ArenaOpening.ORIGIN_INSET_METERS - half.z
        val landingY = ArenaOpening.landingFloorY(half.y, baseFit)
        val playPose = ArenaOpening.pose(ArenaOpening.COMPLETE_SECONDS, landingY)
        val y0 = if (ambientOnlyWindow) -16f * baseFit else playPose.y * baseFit
        val z0 = if (ambientOnlyWindow) 0f else originZ + playPose.depthMeters
        val bw = Grid.W * baseFit
        val s = baseFit

        val isUprightUi = !ambientOnlyWindow && !settling.value && introElapsed.value < ArenaOpening.UI_SECONDS
        val shrinkVal = if (ambientOnlyWindow) 1f else ambientCh.smooth
        val curScaleMul = if (ambientOnlyWindow) 1f else (1f - 0.48f * shrinkVal)

        if (!ambientOnlyWindow) {
            // 1. Opening Map-Bounded Surface (exact W x H of upright 90° map; smoothly slides/fades via ArenaOpening.uiProgress!)
            val openPose = ArenaOpening.pose(0f)
            val openScale = baseFit * openPose.scale
            val openZ = originZ + openPose.depthMeters + openPose.height * openScale + SpatialPanelSpec.GAP_METERS
            placePanel(
                SpatialPanelSpec.OPENING_ID,
                pos = Vector3(0f, 0f, openZ),
                targetW = Grid.W * openScale,
                targetH = Grid.D * openScale,
                vis = if (isUprightUi) 1f else 0f,
            )

            // 2. Front-Rim Compact Command Rail (Sleek low-profile height & gentle -6° upright angle!)
            val fr = frontRailCh.eased
            val railScale = MotionCadence.lerp(0.92f, 1.0f, fr)
            val railW = min(bw * 1.04f, half.x * 1.92f) * railScale
            val railH = railW * (SpatialPanelSpec.FRONT_RAIL_H.toFloat() / SpatialPanelSpec.FRONT_RAIL_W)
            val frontZ = min(z0 + 62f * s, half.z - 0.04f)
            placePanel(
                SpatialPanelSpec.FRONT_RAIL_ID,
                pos = Vector3(0f, y0 + MotionCadence.lerp(-8f, -3f, fr) * s, frontZ),
                targetW = railW, targetH = railH,
                euler = EulerAngles(MotionCadence.lerp(-14f, -6f, fr), 0f, 0f),
                vis = fr,
            )

            // 3. Front-Rim Expanded 18-Upgrade Tactical Deck (Low-profile height & crisp -7° gentle tilt!)
            val ed = expandedDeckCh.eased
            val deckScale = MotionCadence.lerp(0.90f, 1.0f, ed)
            val deckW = min(bw * 1.00f, half.x * 1.86f) * deckScale
            val deckH = deckW * (SpatialPanelSpec.EXPANDED_DECK_H.toFloat() / SpatialPanelSpec.EXPANDED_DECK_W)
            placePanel(
                SpatialPanelSpec.EXPANDED_DECK_ID,
                pos = Vector3(0f, y0 + MotionCadence.lerp(4f, 11f, ed) * s, min(z0 + MotionCadence.lerp(56f, 65f, ed) * s, half.z - 0.03f)),
                targetW = deckW, targetH = deckH,
                euler = EulerAngles(MotionCadence.lerp(-14f, -7f, ed), 0f, 0f),
                vis = ed,
            )

            // 4. Spatial Offline Patrol Earnings Popup (Floats gently upward & scales in over 0.36s!)
            val op = offlinePopupCh.eased
            val offScale = MotionCadence.lerp(0.88f, 1.0f, op)
            val offW = min(bw * 0.66f, half.x * 1.32f) * offScale
            val offH = offW * (SpatialPanelSpec.OFFLINE_POPUP_H.toFloat() / SpatialPanelSpec.OFFLINE_POPUP_W)
            placePanel(
                SpatialPanelSpec.OFFLINE_POPUP_ID,
                pos = Vector3(0f, y0 + MotionCadence.lerp(36f, 50f, op) * s, min(z0 + MotionCadence.lerp(24f, 34f, op) * s, half.z - 0.04f)),
                targetW = offW, targetH = offH,
                vis = op,
            )

            // 5. Workshop Left Segment Selector & Right Subwindow (Glide smoothly in from outer flanks with yaw!)
            val ws = workshopCh.eased
            val wsScale = MotionCadence.lerp(0.88f, 1.0f, ws)
            val navW = min(bw * 0.28f, half.x * 0.52f) * wsScale
            val navH = navW * (SpatialPanelSpec.WS_NAV_H.toFloat() / SpatialPanelSpec.WS_NAV_W)
            val navTargetX = -(min(bw * 0.44f, half.x - (navW / max(0.01f, wsScale)) * 0.52f))
            placePanel(
                SpatialPanelSpec.WS_NAV_ID,
                pos = Vector3(MotionCadence.lerp(navTargetX - 18f * s, navTargetX, ws), y0 + 58f * s, z0 + MotionCadence.lerp(18f, 30f, ws) * s),
                targetW = navW, targetH = navH,
                euler = EulerAngles(0f, MotionCadence.lerp(28f, 16f, ws), 0f),
                vis = ws,
            )

            val subW = min(bw * 0.48f, half.x * 0.90f) * wsScale
            val subH = subW * (SpatialPanelSpec.WS_SUBWINDOW_H.toFloat() / SpatialPanelSpec.WS_SUBWINDOW_W)
            val subTargetX = min(bw * 0.37f, half.x - (subW / max(0.01f, wsScale)) * 0.52f)
            placePanel(
                SpatialPanelSpec.WS_SUBWINDOW_ID,
                pos = Vector3(MotionCadence.lerp(subTargetX + 18f * s, subTargetX, ws), y0 + 58f * s, z0 + MotionCadence.lerp(18f, 30f, ws) * s),
                targetW = subW, targetH = subH,
                euler = EulerAngles(0f, MotionCadence.lerp(-28f, -16f, ws), 0f),
                vis = ws,
            )

            // 6. Between-Wave Curved 3D Spatial Relic Draft (Staggered cubic cascade + smooth micro +Z focus pop!)
            val dr = draftCh.eased
            val hdrScale = MotionCadence.lerp(0.88f, 1.0f, dr)
            val hdrW = min(bw * 0.58f, half.x * 1.15f) * hdrScale
            val hdrH = hdrW * (SpatialPanelSpec.DRAFT_HEADER_H.toFloat() / SpatialPanelSpec.DRAFT_HEADER_W)
            placePanel(
                SpatialPanelSpec.DRAFT_HEADER_ID,
                pos = Vector3(0f, y0 + MotionCadence.lerp(106f, 94f, dr) * s, z0 + 24f * s),
                targetW = hdrW, targetH = hdrH,
                vis = dr,
            )
            val count = draftCards.size.coerceIn(0, 4)
            val baseCardW = min(bw * (if (count >= 4) 0.21f else 0.24f), half.x * 0.42f)
            val arcR = bw * 1.06f
            for (i in 0..3) {
                val activeCard = i < count && draftCh.isVisible
                val stag = if (activeCard) MotionCadence.staggered(draftCh.raw, i, count, spread = 0.26f) else 0f
                val pop = draftCardPopCh[i].eased
                val cScale = MotionCadence.lerp(0.80f, 1.0f, stag) * MotionCadence.lerp(1.0f, 1.045f, pop)
                val cardW = baseCardW * cScale
                val cardH = cardW * (SpatialPanelSpec.DRAFT_CARD_H.toFloat() / SpatialPanelSpec.DRAFT_CARD_W)

                val offsetIdx = i - (count - 1) / 2f
                val deg = offsetIdx * (if (count >= 4) 15f else 19f)
                val rad = deg * (PI.toFloat() / 180f)
                val cx = sin(rad) * arcR * MotionCadence.lerp(0.86f, 1.0f, stag)
                val cy = y0 + MotionCadence.lerp(30f, 48f, stag) * s + pop * 2.8f * s
                val cz = z0 + MotionCadence.lerp(14f, 26f, stag) * s + (cos(rad) - 1f) * arcR + pop * 10f * s
                placePanel(
                    "${SpatialPanelSpec.DRAFT_CARD_PREFIX}$i",
                    pos = Vector3(cx, cy, min(cz, half.z - 0.04f)),
                    targetW = cardW, targetH = cardH,
                    euler = EulerAngles(MotionCadence.lerp(10f, 0f, stag), -deg, 0f),
                    vis = stag,
                )
            }

            // 7. Victory / Defeat Spatial Result Slate (Smooth rise & scale)
            val rs = resultPopupCh.eased
            val resScale = MotionCadence.lerp(0.88f, 1.0f, rs)
            val resW = min(bw * 0.60f, half.x * 1.20f) * resScale
            val resH = resW * (SpatialPanelSpec.RESULT_POPUP_H.toFloat() / SpatialPanelSpec.RESULT_POPUP_W)
            placePanel(
                SpatialPanelSpec.RESULT_POPUP_ID,
                pos = Vector3(0f, y0 + MotionCadence.lerp(36f, 50f, rs) * s, z0 + 30f * s),
                targetW = resW, targetH = resH,
                vis = rs,
            )

            // 7b. Progressive Interactive Tutorial Checklist Card (zero-overlap placement across Battle / Draft / Workshop!)
            val tc = tutorialChecklistCh.eased
            val tcScale = MotionCadence.lerp(0.90f, 1.0f, tc)
            val tcW = min(bw * 0.28f, half.x * 0.56f) * tcScale
            val tcH = tcW * (SpatialPanelSpec.TUTORIAL_CHECKLIST_H.toFloat() / SpatialPanelSpec.TUTORIAL_CHECKLIST_W)
            val tcX = when (mode) {
                GameMode.WORKSHOP -> -bw * 0.10f
                GameMode.DRAFT -> -(min(bw * 0.44f, half.x - tcW * 0.52f))
                else -> -(min(bw * 0.35f, half.x - tcW * 0.54f))
            }
            val tcY = y0 + when (mode) {
                GameMode.WORKSHOP -> 84f
                GameMode.DRAFT -> 86f
                else -> 64f
            } * s
            val tcZ = min(z0 + (if (mode == GameMode.WORKSHOP) 24f else 34f) * s, half.z - 0.04f)
            val tcYaw = when (mode) {
                GameMode.WORKSHOP -> 0f
                GameMode.DRAFT -> 14f
                else -> 10f
            }
            placePanel(
                SpatialPanelSpec.TUTORIAL_CHECKLIST_ID,
                pos = Vector3(tcX, tcY, tcZ),
                targetW = tcW, targetH = tcH,
                euler = EulerAngles(0f, tcYaw, 0f),
                vis = tc,
            )

            // 7c. Dedicated Floating Alert / Warning Banner (100% decoupled from Nova Pulse bar!)
            val ab = alertBannerCh.eased
            val abScale = MotionCadence.lerp(0.92f, 1.0f, ab)
            val abW = min(bw * 0.50f, half.x * 1.00f) * abScale
            val abH = abW * (SpatialPanelSpec.ALERT_BANNER_H.toFloat() / SpatialPanelSpec.ALERT_BANNER_W)
            placePanel(
                SpatialPanelSpec.ALERT_BANNER_ID,
                pos = Vector3(0f, y0 + MotionCadence.lerp(82f, 88f, ab) * s, min(z0 + 30f * s, half.z - 0.04f)),
                targetW = abW, targetH = abH,
                vis = ab,
            )

            // 7d. Bottom-Left Acquired Roguelike Buff Icon Strip (flush left right above HP/Gold capsule!)
            val dbb = draftBuffBarCh.eased
            val dbbScale = MotionCadence.lerp(0.90f, 1.0f, dbb)
            val railBaseW = min(bw * 1.04f, half.x * 1.92f)
            val dbbW = min(bw * 0.38f, half.x * 0.74f) * dbbScale
            val dbbH = dbbW * (SpatialPanelSpec.DRAFT_BUFF_BAR_H.toFloat() / SpatialPanelSpec.DRAFT_BUFF_BAR_W)
            val dbbX = -railBaseW * 0.50f + dbbW * 0.50f
            placePanel(
                SpatialPanelSpec.DRAFT_BUFF_BAR_ID,
                pos = Vector3(dbbX, y0 + MotionCadence.lerp(11f, 16.5f, dbb) * s, min(frontZ - 1.5f * s, half.z - 0.04f)),
                targetW = dbbW, targetH = dbbH,
                euler = EulerAngles(MotionCadence.lerp(-12f, -6f, dbb), 0f, 0f),
                vis = dbb,
            )

            // 7e. Full Acquired Roguelike Draft Summary Modal (centered smooth rise & fade!)
            val dsm = draftSummaryCh.eased
            val dsmScale = MotionCadence.lerp(0.90f, 1.0f, dsm)
            val dsmW = min(bw * 0.72f, half.x * 1.42f) * dsmScale
            val dsmH = dsmW * (SpatialPanelSpec.DRAFT_SUMMARY_MODAL_H.toFloat() / SpatialPanelSpec.DRAFT_SUMMARY_MODAL_W)
            placePanel(
                SpatialPanelSpec.DRAFT_SUMMARY_MODAL_ID,
                pos = Vector3(0f, y0 + MotionCadence.lerp(36f, 48f, dsm) * s, min(z0 + MotionCadence.lerp(24f, 34f, dsm) * s, half.z - 0.04f)),
                targetW = dsmW, targetH = dsmH,
                vis = dsm,
            )
        }

        // 8. Corner 3D Glass Hopper Floating Icon+Number Badge (breathing hover!)
        updateHopperBadgeTransform(half, baseFit, originZ, y0, z0, bw, curScaleMul)

        // 9. Ambient Desk Expand Pill (Crisp -5° subtle angle tucked cleanly under front plinth rim!)
        val am = ambientCh.eased
        val ambScale = MotionCadence.lerp(0.88f, 1.0f, am)
        val ambW = min(bw * 0.36f, half.x * 0.84f) * ambScale
        val ambH = ambW * (SpatialPanelSpec.AMBIENT_PILL_H.toFloat() / SpatialPanelSpec.AMBIENT_PILL_W)
        placePanel(
            SpatialPanelSpec.AMBIENT_PILL_ID,
            pos = Vector3(0f, y0 + MotionCadence.lerp(-20f, -12f, am) * s, min(z0 + 44f * s * curScaleMul, half.z - 0.04f)),
            targetW = ambW, targetH = ambH,
            euler = EulerAngles(MotionCadence.lerp(-14f, -5f, am), 0f, 0f),
            vis = am,
        )
    }

    private fun updateHopperBadgeTransform(
        half: Vector3,
        baseFit: Float,
        originZ: Float,
        y0: Float,
        z0: Float,
        bw: Float,
        curScaleMul: Float,
    ) {
        val hb = hopperBadgeCh.eased
        val breath = sin(battle.visualClock * 2.4f)
        val hopScale = MotionCadence.lerp(0.84f, 1.0f, hb) * (1f + breath * 0.025f * hb)
        val hopW = min(bw * 0.135f, half.x * 0.32f) * hopScale
        val hopH = hopW * (SpatialPanelSpec.HOPPER_BADGE_H.toFloat() / SpatialPanelSpec.HOPPER_BADGE_W)
        val bobVx = breath * 2.4f * hb
        placePanel(
            SpatialPanelSpec.HOPPER_BADGE_ID,
            pos = Vector3(
                SpatialProps.HOPPER_X * baseFit * curScaleMul,
                y0 + (MotionCadence.lerp(20f, 25f, hb) + bobVx) * baseFit * curScaleMul,
                min(z0 + SpatialProps.HOPPER_Z * baseFit * curScaleMul, half.z - 0.04f),
            ),
            targetW = hopW, targetH = hopH,
            vis = hb,
        )
    }

    private fun focusTargetY(seg: SegmentId): Float = when (seg) {
        SegmentId.TOP -> 31.6f
        SegmentId.MID -> 24.8f
        SegmentId.BASE -> 5.6f
        SegmentId.HOPPER -> 5.6f
    }

    private val originZ get() = if (ambientOnlyWindow) 0f else ArenaOpening.ORIGIN_INSET_METERS - safeHalf.z
    private val landingY get() = ArenaOpening.landingFloorY(safeHalf.y, fitScale)

    private fun applyArenaPose(pose: ArenaOpening.Pose) {
        val shrinkScale = if (ambientOnlyWindow) 1f else (1f - 0.48f * ambientCh.smooth)
        val scale = fitScale * pose.scale * shrinkScale
        val yOffset = if (ambientOnlyWindow) -16f * fitScale else pose.y * fitScale * pose.scale
        val zPos = if (ambientOnlyWindow) 0f else originZ + pose.depthMeters
        arena.components[TransformComponent::class.java]?.apply {
            setPosition(Vector3(0f, yOffset, zPos))
            setScaleVector(Vector3(scale))
            setEulerAngles(EulerAngles(pose.xDegrees, 0f, 0f))
        }
        root.components[TransformComponent::class.java]?.apply {
            setPosition(Vector3(0f, pose.height / 2f, 0f))
            setScaleVector(Vector3(1f, pose.height / Grid.H, 1f))
        }
    }

    private fun syncGroundBiome(forceNow: Boolean = false) {
        val arenaSpec = battle.currentArena()
        val key = "${arenaSpec.id}_${battle.effectiveStasisRadius().toInt()}_${battle.effectiveRange().toInt()}"
        if (!forceNow && key == lastGroundKey) return
        lastGroundKey = key
        field.paintBiome(arenaSpec, battle.effectiveStasisRadius(), battle.effectiveRange())
    }

    private fun startDeploy(targetMode: GameMode, showOffline: Boolean, runMode: RunMode = RunMode.CAMPAIGN) {
        pendingPostDeployMode = targetMode
        pendingRunMode = runMode
        offlinePopupOpen = showOffline && profile.isHopperUnlocked && max(profile.offlinePendingParts, profile.hopperParts) > 0 && runMode == RunMode.CAMPAIGN
        draftSummaryOpen = false
        epochModalOpen = false
        if (profile.tutorialStep == TutorialStep.INTRO_HOME) {
            profile.tutorialStep = TutorialStep.FIRST_UPGRADE
            persist()
        }
        battle.reset(keepEndless = false, mode = runMode)
        enemiesSnapshot = battle.snapshotEnemies()
        syncGroundBiome(forceNow = true)
        if (introElapsed.value >= ArenaOpening.COMPLETE_SECONDS) {
            mode = targetMode
            if (targetMode == GameMode.WORKSHOP) {
                battle.focusSegment = focusSegment
                focusYTween.animateTo(focusTargetY(focusSegment))
            }
            publishUi(force = true)
            return
        }
        mode = targetMode
        introReady.value = false
        introElapsed.value = 0f
        introStart = java.lang.System.nanoTime()
        Log.i(TAG, "DEPLOY_BEGIN target=$targetMode runMode=$runMode showOffline=$offlinePopupOpen")
        publishUi(force = true)
    }

    private fun beginReturnHome() {
        settling.value = true
        introReady.value = false
        offlinePopupOpen = false
        draftSummaryOpen = false
        deckExpanded = false
        ambientCh.snap(0f)
        workshopCh.snap(0f)
        topCoresCh.snap(0f)
        topFocusCh.snap(0f)
        draftCh.snap(0f)
        frontRailCh.snap(0f)
        expandedDeckCh.snap(0f)
        offlinePopupCh.snap(0f)
        resultPopupCh.snap(0f)
        hopperBadgeCh.snap(0f)
        tutorialChecklistCh.snap(0f)
        alertBannerCh.snap(0f)
        draftBuffBarCh.snap(0f)
        draftSummaryCh.snap(0f)
        battle.explodedFactor = 0f
        battle.workshopCoresFactor = 0f
        battle.topFocusFactor = 0f
        clock = 0f
        lastReplaySeconds = 0f
        replayStart = java.lang.System.nanoTime()
        lastPanelTickHadMotion = true
        updateAttachedPanelTransforms(safeHalf)
        publishMotion(force = true)
        Log.i(TAG, "RETURN_HOME_BEGIN")
    }

    private fun advanceReplay() {
        val elapsed = (java.lang.System.nanoTime() - replayStart) / 1e9f
        applyArenaPose(ArenaOpening.replayPose(elapsed, landingY))
        lastReplaySeconds = elapsed
        if (elapsed >= ArenaOpening.REPLAY_SECONDS) {
            replayStart = 0L
            battle.reset()
            syncGroundBiome(forceNow = true)
            paused = false
            mode = GameMode.HOME
            replayPending = true
        }
    }

    private fun finishBlendIfDone(): Boolean {
        if (blendStart == 0L) {
            blendStart = java.lang.System.nanoTime()
            return false
        }
        if (!chunks!!.submittedAll) return false
        if (blendElapsed < ReplayBlend.SECONDS) return false
        activeBlend = null
        blendStart = 0L
        if (replayPending) {
            replayPending = false
            introElapsed.value = -1f
            applyArenaPose(ArenaOpening.pose(0f))
            settling.value = false
            introReady.value = true
            lastReplaySeconds = -1f
            clock = 0f
            // Immediately restore OPENING_ID transform, openingVis = 1f & enabled Home UI!
            lastPanelTickHadMotion = true
            updateAttachedPanelTransforms(safeHalf)
            publishMotion(force = true)
            publishUi(force = true)
        }
        return true
    }

    private fun isActionAllowedDuringTutorial(act: GameAction): Boolean {
        val step = profile.tutorialStep
        if (step == TutorialStep.COMPLETE) return true
        if (act is GameAction.SkipTutorial || act is GameAction.ApplyDevPreset || act is GameAction.SyncAfterAppResume) return true
        if (act is GameAction.ToggleDraftSummary) return true
        return when (step) {
            TutorialStep.INTRO_HOME -> act is GameAction.DeployToBattle
            TutorialStep.FIRST_UPGRADE -> act is GameAction.BuyInRun && act.id == "dmg"
            TutorialStep.FIRST_DRAFT -> act is GameAction.HighlightDraft || act is GameAction.PickDraftCard
            TutorialStep.OPEN_WORKSHOP -> (act is GameAction.OpenMode && act.mode == GameMode.WORKSHOP) ||
                (act is GameAction.DirectTapEntity && (act.entityName == SpatialProps.HIT_TOWER_TOP || act.entityName == SpatialProps.HIT_TOWER_MID || act.entityName == SpatialProps.HIT_TOWER_BASE))
            TutorialStep.FIRST_PERM_UPGRADE -> act is GameAction.BuyPermStat && act.id == "p_atk"
            TutorialStep.RETURN_BATTLE -> (act is GameAction.OpenMode && act.mode == GameMode.BATTLE) ||
                (mode == GameMode.HOME && act is GameAction.DeployToBattle)
            TutorialStep.COMPLETE -> true
        }
    }

    private fun handleActions(): Boolean {
        var forceRefresh = false
        while (true) {
            val act = actions.poll() ?: break
            if (!isActionAllowedDuringTutorial(act)) continue
            when (act) {
                is GameAction.SelectHomeStage -> {
                    val next = ((act.arenaId % GameCatalog.arenas.size) + GameCatalog.arenas.size) % GameCatalog.arenas.size
                    if (!profile.isArenaUnlocked(next)) {
                        toast = "需先首通前一战区（W30）方可解锁【${GameCatalog.arenas[next].name}】"
                    } else if (next != profile.arenaId) {
                        profile.arenaId = next
                        battle.reset()
                        syncGroundBiome(forceNow = true)
                        if (started && activeBlend == null && !replayPending) {
                            biomeBlendRequested = true
                        }
                        toast = "已切换至 T${profile.worldTier}-${GameCatalog.arenas[next].code}【${GameCatalog.arenas[next].name}】"
                        persist()
                        forceRefresh = true
                    }
                }
                is GameAction.SelectWorldTier -> {
                    val nextT = (profile.worldTier + act.delta).coerceIn(1, profile.highestWorldTier)
                    if (nextT != profile.worldTier) {
                        profile.worldTier = nextT
                        profile.arenaId = 0
                        battle.reset()
                        syncGroundBiome(forceNow = true)
                        if (started && activeBlend == null && !replayPending) biomeBlendRequested = true
                        toast = "世界阶切换至 ${GameCatalog.worldTierName(nextT)}"
                        persist()
                        forceRefresh = true
                    }
                }
                is GameAction.OpenMode -> {
                    mode = act.mode
                    epochModalOpen = false
                    if (act.mode == GameMode.BATTLE && profile.tutorialStep == TutorialStep.RETURN_BATTLE) {
                        profile.tutorialStep = TutorialStep.COMPLETE
                        persist()
                        lastPanelTickHadMotion = true
                        toast = "✦ 全部新手指引已完成 · 自由指挥已解锁！"
                    }
                    if (act.mode == GameMode.WORKSHOP) {
                        if (profile.tutorialStep == TutorialStep.OPEN_WORKSHOP) {
                            focusSegment = SegmentId.MID
                            workshopSubTab = 0
                            permMult = BatchMult.X1
                            profile.tutorialStep = TutorialStep.FIRST_PERM_UPGRADE
                            persist()
                        } else if (!profile.isTopCoreUnlocked && focusSegment == SegmentId.TOP) {
                            focusSegment = SegmentId.MID
                        }
                        battle.focusSegment = focusSegment
                        focusYTween.animateTo(focusTargetY(focusSegment))
                    }
                    forceRefresh = true
                }
                is GameAction.DeployToBattle -> {
                    profile.hasSavedRun = true
                    persist()
                    startDeploy(GameMode.BATTLE, act.showOffline, RunMode.CAMPAIGN)
                    forceRefresh = true
                }
                GameAction.DeployDailyEndless -> {
                    if (profile.isDailyEndlessUnlocked) {
                        profile.ensureDailyFresh()
                        startDeploy(GameMode.BATTLE, false, RunMode.DAILY_ENDLESS)
                        val dm = GameCatalog.dailyMutatorFor(profile.dailyDayKey)
                        toast = "每日无尽试炼【${dm.name}】启动！无限次挑战 · 增量发奖"
                        forceRefresh = true
                    }
                }
                GameAction.DeployToWorkshop -> {
                    if (!profile.isTopCoreUnlocked && focusSegment == SegmentId.TOP) focusSegment = SegmentId.MID
                    startDeploy(GameMode.WORKSHOP, false, RunMode.CAMPAIGN)
                    forceRefresh = true
                }
                GameAction.DeployToAmbient -> {
                    startDeploy(GameMode.AMBIENT, false, RunMode.CAMPAIGN)
                    forceRefresh = true
                }
                is GameAction.ClaimOffline -> {
                    val gain = profile.claimAllPatrolParts()
                    offlinePopupOpen = false
                    toast = if (act.goWorkshop) "已收取离线收益 +$gain 零件，进入三段塔拆解工坊" else "已收取离线收益 +$gain 零件，继续防守！"
                    if (act.goWorkshop) {
                        if (!profile.isTopCoreUnlocked && focusSegment == SegmentId.TOP) focusSegment = SegmentId.MID
                        mode = GameMode.WORKSHOP
                        battle.focusSegment = focusSegment
                        focusYTween.animateTo(focusTargetY(focusSegment))
                    }
                    persist()
                    forceRefresh = true
                }
                GameAction.ReturnToHome -> {
                    persist()
                    epochModalOpen = false
                    if (!ambientOnlyWindow && introElapsed.value >= ArenaOpening.COMPLETE_SECONDS) {
                        beginReturnHome()
                        return true
                    } else {
                        mode = GameMode.HOME
                        forceRefresh = true
                    }
                }
                GameAction.TogglePause -> {
                    paused = !paused
                    toast = if (paused) "已暂停战斗" else "继续防守"
                }
                GameAction.ToggleSpeed -> {
                    val steps = profile.availableSpeedSteps()
                    if (steps.size <= 1) {
                        toast = "完成首次「纪元跃迁」解锁 ×1.5 / ×2.0 / ×3.0 战斗倍速"
                    } else {
                        profile.battleSpeedIndex = (profile.battleSpeedIndex + 1) % steps.size
                        persist()
                        toast = "战斗速度切换为 ${profile.currentBattleSpeed()}×"
                    }
                }
                GameAction.ToggleDeckExpanded -> {
                    if (profile.isExpandedDeckUnlocked) {
                        deckExpanded = !deckExpanded
                    } else {
                        toast = "推进至 W10 后解锁完整 18 项前缘战术盘"
                    }
                }
                is GameAction.SelectDeckTab -> deckTab = act.tab
                is GameAction.SelectDeckMult -> deckMult = act.mult
                is GameAction.BuyInRun -> {
                    val def = GameCatalog.inRunUpgrades.firstOrNull { it.id == act.id }
                    if (def != null) {
                        val cur = battle.inRunLevel(def.id)
                        val disc = profile.permLevel("p_disc") * 0.02f
                        val effectiveMult = if (profile.tutorialStep != TutorialStep.COMPLETE) BatchMult.X1 else deckMult
                        val quote = GameCatalog.calcBatch(cur, def.maxLevel, def.baseCost, def.growth, effectiveMult, battle.gold, disc)
                        if (quote.count > 0 && battle.gold >= quote.cost) {
                            battle.gold -= quote.cost
                            val nextLv = cur + quote.count
                            battle.inRunLevels[def.id] = nextLv
                            if (def.id == "maxHp") battle.syncMaxHpFromMeta()
                            if (def.id == "shield") battle.shield += quote.count
                            val prevBp = GameCatalog.breakpointMult(cur, profile.relicLevel("rel_tuning"))
                            val nextBp = GameCatalog.breakpointMult(nextLv, profile.relicLevel("rel_tuning"))
                            if (def.supportsBreakpoint && nextBp > prevBp + 0.01f) {
                                battle.triggerBreakpointPulse()
                                toast = "✧ 谐振阶跃 Lv.$nextLv！【${def.name}】倍率跃升至 ${String.format("%.2f×", nextBp)}"
                            } else {
                                battle.towerFlash = 1f
                                toast = "【${def.name}】+${quote.count} → Lv.$nextLv"
                            }
                            if (profile.tutorialStep == TutorialStep.FIRST_UPGRADE && def.id == "dmg") {
                                profile.tutorialStep = TutorialStep.FIRST_DRAFT
                                persist()
                                toast = "✓ 已完成火力强化！清完首波即可选择构筑石板"
                            }
                            syncGroundBiome()
                            forceRefresh = true
                        } else {
                            toast = if (quote.count == 0) "【${def.name}】已满级" else "金晶不足（需 ${quote.cost}）"
                        }
                    }
                }
                is GameAction.PinInRun -> {
                    val name = GameCatalog.inRunUpgrades.firstOrNull { it.id == act.id }?.name ?: act.id
                    if (act.id in pinnedIds) {
                        pinnedIds.remove(act.id)
                        profile.pinnedUpgradeIds = pinnedIds.toMutableList()
                        persist()
                        pinWarningText = ""
                        pinWarningUntil = 0f
                        toast = "已取消钉选【$name】（前排 ${pinnedIds.size}/3）"
                        forceRefresh = true
                    } else if (pinnedIds.size < 3) {
                        pinnedIds.add(act.id)
                        profile.pinnedUpgradeIds = pinnedIds.toMutableList()
                        persist()
                        pinWarningText = ""
                        pinWarningUntil = 0f
                        toast = "已钉选【$name】至前排快捷槽（${pinnedIds.size}/3）"
                        forceRefresh = true
                    } else {
                        pinWarningText = "⚠ 前排快捷槽已满 (3/3)，请先取消一个 ★ 再选择其他项"
                        pinWarningUntil = battle.visualClock + 3.4f
                        toast = pinWarningText
                        forceRefresh = true
                    }
                }
                GameAction.TriggerNovaPulse -> {
                    if (battle.pulseCharge >= 0.99f && battle.triggerNovaPulse()) {
                        toast = "✦ 塔顶体素爆散脉冲释放！"
                        forceRefresh = true
                    } else {
                        toast = "脉冲充能 ${(battle.pulseCharge * 100).toInt()}%"
                    }
                }
                GameAction.ToggleAutoCastPulse -> {
                    profile.autoCastPulse = !profile.autoCastPulse
                    persist()
                    toast = if (profile.autoCastPulse) "已开启大招自动释放" else "已关闭大招自动释放"
                    forceRefresh = true
                }
                GameAction.HarvestHopper -> {
                    if (!profile.isHopperUnlocked) {
                        toast = "收集箱待通电 · 推进至 W10 解锁离线与伴随巡逻"
                    } else {
                        val gain = profile.claimAllPatrolParts()
                        if (gain > 0) {
                            toast = "❖ 收集箱收取 +$gain 永久零件！"
                            persist()
                            forceRefresh = true
                        } else {
                            toast = "收集箱巡逻攒块中（${profile.highestPatrolRate()} 零件/时）"
                        }
                    }
                }
                is GameAction.FocusWorkshopSegment -> {
                    if (act.seg == SegmentId.TOP && !profile.isTopCoreUnlocked) {
                        toast = "突破 W20 或首通 01 苔原后解锁上段三尊元素核"
                    } else if (act.seg == SegmentId.HOPPER && !profile.isHopperUnlocked) {
                        toast = "推进至 W10 后解锁角落玻璃收集箱"
                    } else {
                        focusSegment = act.seg
                        battle.focusSegment = act.seg
                        focusYTween.animateTo(focusTargetY(act.seg))
                        toast = "聚焦【${act.seg.label}】"
                        forceRefresh = true
                    }
                }
                is GameAction.SelectWorkshopSubTab -> workshopSubTab = act.tab.coerceIn(0, 2)
                is GameAction.SelectPermMult -> permMult = act.mult
                is GameAction.SelectSpec -> {
                    profile.selectedSpecs[act.seg] = act.idx
                    if (act.seg == SegmentId.TOP) {
                        profile.coreType = CoreType.entries[act.idx.coerceIn(0, CoreType.entries.lastIndex)]
                        battle.towerFlash = 1f
                    }
                    toast = "已免费切换【${act.seg.label}】为 ${act.seg.specs.getOrElse(act.idx) { "" }}"
                    persist()
                    forceRefresh = true
                }
                is GameAction.SwapCore -> {
                    if (profile.isTopCoreUnlocked) {
                        profile.coreType = act.core
                        profile.selectedSpecs[SegmentId.TOP] = act.core.ordinal
                        battle.towerFlash = 1f
                        toast = "塔顶磁吸换装【${act.core.label}】· ${act.core.shortTag}"
                        persist()
                        forceRefresh = true
                    }
                }
                is GameAction.BuyPermStat -> {
                    val def = GameCatalog.permStats.firstOrNull { it.id == act.id }
                    if (def != null) {
                        val cur = profile.permLevel(def.id)
                        val quote = GameCatalog.calcBatch(cur, def.maxLevel, def.baseCost, def.growth, permMult, profile.parts)
                        if (quote.count > 0 && profile.parts >= quote.cost) {
                            profile.parts -= quote.cost
                            val nextLv = cur + quote.count
                            profile.permLevels[def.id] = nextLv
                            battle.syncMaxHpFromMeta()
                            val prevBp = GameCatalog.breakpointMult(cur, profile.relicLevel("rel_tuning"))
                            val nextBp = GameCatalog.breakpointMult(nextLv, profile.relicLevel("rel_tuning"))
                            if (def.supportsBreakpoint && nextBp > prevBp + 0.01f) {
                                battle.triggerBreakpointPulse()
                                toast = "✧ 永久谐振阶跃 Lv.$nextLv！【${def.name}】倍率跃升至 ${String.format("%.2f×", nextBp)}"
                            } else {
                                battle.towerFlash = 1f
                                toast = "永久【${def.name}】+${quote.count} → Lv.$nextLv"
                            }
                            if (profile.tutorialStep == TutorialStep.OPEN_WORKSHOP) {
                                profile.tutorialStep = TutorialStep.COMPLETE
                                toast = "✦ 新手引导完成！返回战场立刻击碎重甲先驱！"
                            }
                            if (profile.tutorialStep == TutorialStep.FIRST_PERM_UPGRADE && def.id == "p_atk") {
                                profile.tutorialStep = TutorialStep.RETURN_BATTLE
                                lastPanelTickHadMotion = true
                                toast = "✓ 永久火力已强化！点击左侧高亮「← 返回指挥战场」完成引导"
                            }
                            syncGroundBiome()
                            persist()
                            forceRefresh = true
                        } else {
                            toast = if (quote.count == 0) "【${def.name}】已达满级" else "零件不足（需 ❖ ${quote.cost}）"
                        }
                    }
                }
                is GameAction.UnlockStructNode -> {
                    val node = GameCatalog.structuralNodes.firstOrNull { it.id == act.id }
                    if (node != null && node.id !in profile.unlockedStructs) {
                        if (profile.parts >= node.cost) {
                            profile.parts -= node.cost
                            profile.unlockedStructs.add(node.id)
                            battle.towerFlash = 1f
                            toast = "✦ 已装配 3D 结构件【${node.name}】！"
                            persist()
                            forceRefresh = true
                        } else {
                            toast = "零件不足（需要 ❖ ${node.cost}）"
                        }
                    }
                }
                is GameAction.SelectTreeNode -> {
                    selectedTreeNodeId = act.id
                    val node = GameCatalog.skillTreeNodes.firstOrNull { it.id == act.id }
                    if (node != null) toast = "【${node.name}】${node.ruleSummary}"
                }
                is GameAction.UnlockTreeNode -> {
                    val node = GameCatalog.skillTreeNodes.firstOrNull { it.id == act.id }
                    if (node != null && node.id !in profile.unlockedTree && GameCatalog.isTreeNodeVisible(node, profile.unlockedTree)) {
                        if (profile.parts >= node.cost) {
                            profile.parts -= node.cost
                            profile.unlockedTree.add(node.id)
                            val kids = GameCatalog.skillTreeNodes.count { it.parentId == node.id }
                            toast = if (kids > 0) "✦ 已点亮【${node.name}】！星图生长出 $kids 枚后继节点" else "✦ 已达成终极星枝【${node.name}】！"
                            persist()
                            forceRefresh = true
                        } else {
                            toast = "零件不足（需 ❖ ${node.cost}）"
                        }
                    }
                }
                is GameAction.SelectRelic -> {
                    selectedRelicId = act.id
                }
                is GameAction.BuyOrUpgradeRelic -> {
                    val def = GameCatalog.relics.firstOrNull { it.id == act.id }
                    if (def != null) {
                        val cur = profile.relicLevel(def.id)
                        if (cur >= def.maxLevel) {
                            toast = "遗物【${def.name}】已臻满级！"
                        } else if (cur == 0 && !def.isGateMet(profile)) {
                            toast = "未达解封条件：${def.gateLabel}"
                        } else {
                            val cost = GameCatalog.relicUpgradeCost(def, cur)
                            if (profile.relicShards >= cost) {
                                profile.relicShards -= cost
                                val next = cur + 1
                                profile.relicLevels[def.id] = next
                                battle.syncMaxHpFromMeta()
                                battle.towerFlash = 1f
                                toast = if (cur == 0) {
                                    "✦ 已收集全局遗物【${def.name}】（跨轮回永久生效）！"
                                } else if (next == 5) {
                                    "✧ 遗物突破 Lv.5【${def.name}】激活：${def.lv5Breakthrough}"
                                } else {
                                    "遗物【${def.name}】升至 Lv.$next！"
                                }
                                persist()
                                forceRefresh = true
                            } else {
                                toast = "秘境晶屑不足（需 ✦ $cost · 可刷每日无尽增量获取）"
                            }
                        }
                    }
                }
                is GameAction.SelectBestiary -> {
                    selectedBestiaryId = act.id
                }
                is GameAction.ClaimBestiaryBounty -> {
                    if (act.id in profile.discoveredEnemies && act.id !in profile.claimedBestiaryBounties) {
                        profile.claimedBestiaryBounties.add(act.id)
                        profile.relicShards += 15
                        toast = "📖 领取首次发现赏金 +15 秘境晶屑！"
                        persist()
                        forceRefresh = true
                    }
                }
                is GameAction.ToggleEpochModal -> {
                    epochModalOpen = act.open
                    forceRefresh = true
                }
                GameAction.ConfirmEpochAscend -> {
                    val gained = profile.performEpochAscend()
                    if (gained > 0) {
                        epochModalOpen = false
                        battle.reset()
                        syncGroundBiome(forceNow = true)
                        if (started && activeBlend == null && !replayPending) biomeBlendRequested = true
                        toast = "★ 纪元跃迁 #${profile.epochCount} 完成！获得 +$gained 跃迁星核，倍速与跳波提升！"
                        persist()
                        forceRefresh = true
                    } else {
                        toast = "需首通 T1-4 或本纪元累计 ≥ 650 零件后方可跃迁"
                    }
                }
                GameAction.ConfirmSingularity -> {
                    val gained = profile.performSingularity()
                    if (gained > 0) {
                        epochModalOpen = false
                        battle.reset()
                        syncGroundBiome(forceNow = true)
                        if (started && activeBlend == null && !replayPending) biomeBlendRequested = true
                        toast = "✦✦ 奇点重构 #${profile.singularityCount} 完成！获 +$gained 晶魄，解锁 AI 自动选牌与双星环塔体！"
                        persist()
                        forceRefresh = true
                    }
                }
                GameAction.ToggleAmbientAutoDraft -> {
                    if (profile.singularityCount >= 1) {
                        profile.ambientAutoDraft = !profile.ambientAutoDraft
                        toast = if (profile.ambientAutoDraft) "已开启桌角 AI 自动选牌冲层" else "已暂停桌角 AI 自动选牌"
                        persist()
                    }
                }
                is GameAction.HighlightDraft -> highlightedDraftIdx = act.idx.coerceIn(0, max(0, draftCards.lastIndex))
                is GameAction.PickDraftCard -> {
                    val card = draftCards.getOrNull(act.idx)
                    if (card != null && mode == GameMode.DRAFT) {
                        battle.applyDraftCard(card)
                        syncGroundBiome()
                        toast = "已装填【${card.title}】！"
                        if (profile.tutorialStep == TutorialStep.FIRST_DRAFT) {
                            if (profile.parts < 45) profile.addParts(45 - profile.parts)
                            profile.tutorialStep = TutorialStep.OPEN_WORKSHOP
                            persist()
                            toast = "✓ 构筑完成！获赠 +45 零件，点击高亮「⚙ 工坊」拆塔"
                        }
                        mode = GameMode.BATTLE
                        battle.spawn(8 + min(12, battle.wave / 2))
                        forceRefresh = true
                    }
                }
                GameAction.RerollDraft -> {
                    if (battle.rerollsLeft > 0) {
                        battle.rerollsLeft--
                        openDraftForCurrentWave()
                        toast = "已免费刷新本波选牌（剩余 ${battle.rerollsLeft} 次）"
                    }
                }
                is GameAction.ToggleDraftSummary -> {
                    draftSummaryOpen = act.open && battle.pickedDraftCounts.isNotEmpty()
                    if (draftSummaryOpen) deckExpanded = false
                    forceRefresh = true
                }
                is GameAction.SyncAfterAppResume -> {
                    if (act.addedOfflineMinutes >= 5 && profile.isHopperUnlocked && profile.offlinePendingParts > 0 &&
                        mode == GameMode.BATTLE && battle.runMode == RunMode.CAMPAIGN
                    ) {
                        offlinePopupOpen = true
                    }
                    if (act.addedOfflineMinutes > 0) {
                        toast = "离线巡逻已自动结算（+${act.addedOfflineMinutes} 分 · 待收 ❖ ${max(profile.offlinePendingParts, profile.hopperParts)}）"
                    }
                    forceRefresh = true
                }
                GameAction.RestartRun -> {
                    draftSummaryOpen = false
                    battle.reset(keepEndless = false, mode = battle.runMode)
                    enemiesSnapshot = battle.snapshotEnemies()
                    syncGroundBiome(forceNow = true)
                    mode = GameMode.BATTLE
                    toast = if (battle.runMode == RunMode.DAILY_ENDLESS) "重新挑战今日无尽试炼（增量发奖）！"
                    else "重新部署 T${profile.worldTier}-${battle.currentArena().code}！"
                    forceRefresh = true
                }
                GameAction.ContinueEndless -> {
                    battle.endlessMode = true
                    battle.runOutcome = null
                    battle.spawn(14)
                    mode = GameMode.BATTLE
                    toast = "已进入无尽冲层模式！每 10 波迎战强化首领"
                    forceRefresh = true
                }
                GameAction.SkipTutorial -> {
                    if (profile.tutorialStep != TutorialStep.COMPLETE) {
                        if (profile.parts < 45 && profile.totalRuns == 0) {
                            profile.addParts(45 - profile.parts)
                        }
                        profile.tutorialStep = TutorialStep.COMPLETE
                        persist()
                        lastPanelTickHadMotion = true
                        toast = "已跳过新手教程 · 自由操作已解锁"
                        forceRefresh = true
                    }
                }
                is GameAction.ApplyDevPreset -> {
                    if (BuildConfig.ENABLE_DEV_PRESETS) {
                        val next = MetaProfile.fromDevPreset(act.preset)
                        profile = next
                        SpatialApplication.instance?.replaceProfile(next)
                        battle.meta = next
                        battle.reset(keepEndless = false, mode = RunMode.CAMPAIGN)
                        enemiesSnapshot = battle.snapshotEnemies()
                        focusSegment = if (next.isTopCoreUnlocked) SegmentId.TOP else SegmentId.MID
                        pinnedIds = next.pinnedUpgradeIds.toMutableList()
                        epochModalOpen = false
                        offlinePopupOpen = false
                        draftSummaryOpen = false
                        syncGroundBiome(forceNow = true)
                        if (started && activeBlend == null && !replayPending) biomeBlendRequested = true
                        toast = "[DEV] 已切换预设：${act.preset.label}"
                        forceRefresh = true
                    }
                }
                is GameAction.DirectTapEntity -> {
                    handleDirectTap(act.entityName)
                    forceRefresh = true
                }
            }
        }
        return forceRefresh
    }

    private fun handleDirectTap(name: String) {
        when (name) {
            SpatialProps.HIT_HOPPER -> {
                if (!profile.isHopperUnlocked) {
                    toast = "收集箱待通电 · 推进至 W10 后正式开启离线巡逻"
                    return
                }
                if (mode == GameMode.WORKSHOP) {
                    focusSegment = SegmentId.HOPPER
                    battle.focusSegment = SegmentId.HOPPER
                    toast = "已直触聚焦【角落 · 收集箱】"
                } else {
                    dispatch(GameAction.HarvestHopper)
                }
            }
            SpatialProps.HIT_TOWER_TOP, SpatialProps.HIT_TOWER_MID, SpatialProps.HIT_TOWER_BASE -> {
                val targetSeg = when (name) {
                    SpatialProps.HIT_TOWER_TOP -> if (profile.isTopCoreUnlocked) SegmentId.TOP else SegmentId.MID
                    SpatialProps.HIT_TOWER_MID -> SegmentId.MID
                    else -> SegmentId.BASE
                }
                if (mode == GameMode.WORKSHOP) {
                    focusSegment = targetSeg; battle.focusSegment = targetSeg; focusYTween.animateTo(focusTargetY(targetSeg))
                } else if (mode == GameMode.BATTLE && name == SpatialProps.HIT_TOWER_TOP && battle.pulseCharge >= 0.99f && profile.tutorialStep == TutorialStep.COMPLETE) {
                    dispatch(GameAction.TriggerNovaPulse)
                } else if (mode == GameMode.BATTLE && profile.isWorkshopUnlocked) {
                    mode = GameMode.WORKSHOP
                    if (profile.tutorialStep == TutorialStep.OPEN_WORKSHOP) {
                        focusSegment = SegmentId.MID
                        workshopSubTab = 0
                        permMult = BatchMult.X1
                        profile.tutorialStep = TutorialStep.FIRST_PERM_UPGRADE
                        persist()
                    } else {
                        focusSegment = targetSeg
                    }
                    battle.focusSegment = focusSegment
                    focusYTween.animateTo(focusTargetY(focusSegment))
                    toast = "直触中央塔：三段垂直拆解，聚焦【${focusSegment.label}】"
                }
            }
            SpatialProps.HIT_CORE_FIRE -> if (mode == GameMode.WORKSHOP && focusSegment == SegmentId.TOP && profile.isTopCoreUnlocked) dispatch(GameAction.SwapCore(CoreType.FIRE))
            SpatialProps.HIT_CORE_ICE  -> if (mode == GameMode.WORKSHOP && focusSegment == SegmentId.TOP && profile.isTopCoreUnlocked) dispatch(GameAction.SwapCore(CoreType.ICE))
            SpatialProps.HIT_CORE_ARC  -> if (mode == GameMode.WORKSHOP && focusSegment == SegmentId.TOP && profile.isTopCoreUnlocked) dispatch(GameAction.SwapCore(CoreType.ARC))
        }
    }

    private fun openDraftForCurrentWave() {
        draftSeed += 13
        val cardCount = if ("tk_4" in profile.unlockedTree) 4 else 3
        draftCards = GameCatalog.buildDraftPool(
            core = profile.coreType,
            unlockedTree = profile.unlockedTree,
            activeEvolutions = battle.activeEvolutions,
            count = cardCount,
            seed = draftSeed + battle.wave * 17,
            allowEvolutions = profile.isSkillTreeUnlocked,
            pickedStacks = battle.pickedDraftCounts,
            wave = battle.wave,
            dualCoreUnlocked = profile.hasAddon("subCoreOrb"),
            doubleEvoChance = profile.relicLevel("rel_resonance") >= 5,
        )
        // Singularity AI Auto-Draft in Ambient Desk mode!
        if (mode == GameMode.AMBIENT && profile.ambientAutoDraft && draftCards.isNotEmpty()) {
            val pick = draftCards.firstOrNull { it.isEvolution } ?: draftCards.first()
            battle.applyDraftCard(pick)
            battle.spawn(8 + min(12, battle.wave / 2))
            return
        }
        highlightedDraftIdx = min(1, draftCards.lastIndex).coerceAtLeast(0)
        draftCh.snap(0f)
        for (i in 0..3) draftCardPopCh[i].snap(if (i == highlightedDraftIdx) 1f else 0f)
        draftSummaryOpen = false
        mode = GameMode.DRAFT
    }

    private fun persist(sync: Boolean = false) {
        SpatialApplication.instance?.persistProfile(sync = sync)
    }

    private fun stepMotionChannels(dt: Float, deployed: Boolean): Boolean {
        frontRailCh.setTarget(deployed && mode == GameMode.BATTLE && !offlinePopupOpen && !draftSummaryOpen && !deckExpanded)
        expandedDeckCh.setTarget(deployed && mode == GameMode.BATTLE && !offlinePopupOpen && !draftSummaryOpen && deckExpanded)
        offlinePopupCh.setTarget(deployed && mode == GameMode.BATTLE && offlinePopupOpen)
        workshopCh.setTarget(deployed && mode == GameMode.WORKSHOP)
        topCoresCh.setTarget(deployed && mode == GameMode.WORKSHOP && focusSegment == SegmentId.TOP && profile.isTopCoreUnlocked)
        topFocusCh.setTarget(deployed && mode == GameMode.WORKSHOP && focusSegment == SegmentId.TOP && profile.isTopCoreUnlocked)
        draftCh.setTarget(deployed && mode == GameMode.DRAFT)
        ambientCh.setTarget(deployed && mode == GameMode.AMBIENT)
        resultPopupCh.setTarget(deployed && mode == GameMode.RESULT)
        hopperBadgeCh.setTarget(
            deployed && !offlinePopupOpen && !draftSummaryOpen && profile.isHopperUnlocked &&
                (mode == GameMode.BATTLE || mode == GameMode.AMBIENT) &&
                profile.hopperParts > 0,
        )
        tutorialChecklistCh.setTarget(
            deployed && profile.tutorialStep != TutorialStep.COMPLETE &&
                (mode == GameMode.BATTLE || mode == GameMode.DRAFT || mode == GameMode.WORKSHOP),
        )
        val hasAlertBanner = deployed && mode == GameMode.BATTLE && !offlinePopupOpen && !draftSummaryOpen && (
            battle.time < battle.bossAlertUntil ||
                battle.time < battle.milestoneToastUntil ||
                battle.visualClock < pinWarningUntil
            )
        alertBannerCh.setTarget(hasAlertBanner)
        draftBuffBarCh.setTarget(
            deployed && mode == GameMode.BATTLE && !offlinePopupOpen && !draftSummaryOpen && !deckExpanded &&
                battle.pickedDraftCounts.isNotEmpty(),
        )
        draftSummaryCh.setTarget(deployed && mode == GameMode.BATTLE && draftSummaryOpen && !offlinePopupOpen)
        for (i in 0..3) {
            draftCardPopCh[i].setTarget(mode == GameMode.DRAFT && i == highlightedDraftIdx)
        }

        var moved = false
        moved = frontRailCh.step(dt) || moved
        moved = expandedDeckCh.step(dt) || moved
        moved = offlinePopupCh.step(dt) || moved
        moved = workshopCh.step(dt) || moved
        moved = topCoresCh.step(dt) || moved
        moved = topFocusCh.step(dt) || moved
        moved = draftCh.step(dt) || moved
        moved = ambientCh.step(dt) || moved
        moved = resultPopupCh.step(dt) || moved
        moved = hopperBadgeCh.step(dt) || moved
        moved = tutorialChecklistCh.step(dt) || moved
        moved = alertBannerCh.step(dt) || moved
        moved = draftBuffBarCh.step(dt) || moved
        moved = draftSummaryCh.step(dt) || moved
        moved = focusYTween.step(dt) || moved
        for (i in 0..3) moved = draftCardPopCh[i].step(dt) || moved
        return moved
    }

    fun tick(dt: Float) {
        if (!ready || disposed) return
        val measured = measuredHalf
        if (measured.x <= 0f) return
        if (safeHalf != measured) {
            safeHalf = measured
            fitScale = if (ambientOnlyWindow) {
                min(measured.x / 120f, measured.z / 72f)
            } else {
                ArenaOpening.fitScale(measured.x, measured.y, measured.z)
            }
            if (fitScale <= 0f) return
            if (ambientOnlyWindow) {
                applyArenaPose(ArenaOpening.pose(ArenaOpening.COMPLETE_SECONDS, landingY))
            } else if (settling.value && lastReplaySeconds >= 0f) {
                applyArenaPose(ArenaOpening.replayPose(lastReplaySeconds, landingY))
            } else {
                applyArenaPose(ArenaOpening.pose(introElapsed.value, landingY))
            }
            lastPanelTickHadMotion = true
        }
        if (fitScale <= 0f) return

        if (settling.value && !replayPending) {
            advanceReplay()
            return
        }

        // Smooth 90° -> 0° deployment animation (exact ArenaOpening rhythm!)
        if (!ambientOnlyWindow && introStart != 0L) {
            val elapsed = (java.lang.System.nanoTime() - introStart) / 1e9f
            introElapsed.value = elapsed.coerceAtMost(ArenaOpening.COMPLETE_SECONDS)
            applyArenaPose(ArenaOpening.pose(elapsed, landingY))
            if (elapsed >= ArenaOpening.UI_SECONDS) {
                updateAttachedPanelTransforms(safeHalf)
                publishMotion(force = false)
            }
            if (elapsed < ArenaOpening.COMPLETE_SECONDS) return
            introStart = 0L
            mode = pendingPostDeployMode
            if (mode == GameMode.WORKSHOP) {
                battle.focusSegment = focusSegment
                focusYTween.snap(focusTargetY(focusSegment))
            }
            lastPanelTickHadMotion = true
            Log.i(TAG, "DEPLOY_COMPLETE mode=$mode offlinePopup=$offlinePopupOpen")
            publishUi(force = true)
        }

        val actionTriggered = handleActions()
        val deployed = ambientOnlyWindow || (!settling.value && introElapsed.value >= ArenaOpening.COMPLETE_SECONDS)

        // Step ALL scope-calibrated 3D MotionChannels at full ECS frame rate!
        val prevAmbient = ambientCh.smooth
        val prevExplode = battle.explodedFactor
        val prevCores = battle.workshopCoresFactor
        val prevTopF = battle.topFocusFactor
        val channelsMoved = stepMotionChannels(dt, deployed)

        battle.explodedFactor = workshopCh.smooth
        battle.workshopCoresFactor = topCoresCh.raw
        battle.topFocusFactor = topFocusCh.smooth
        battle.visualClock += dt.coerceIn(0f, 0.08f)

        val voxelMotion = abs(battle.explodedFactor - prevExplode) > 0.0005f ||
            abs(battle.workshopCoresFactor - prevCores) > 0.0005f ||
            abs(battle.topFocusFactor - prevTopF) > 0.0005f

        // Smoothly scale diorama during Ambient Desk transition!
        if (deployed && abs(ambientCh.smooth - prevAmbient) > 0.0005f) {
            applyArenaPose(ArenaOpening.pose(ArenaOpening.COMPLETE_SECONDS, landingY))
        }

        // Update 3D AttachmentPanel transforms & publish motion alphas smoothly while animating!
        if (channelsMoved || actionTriggered || lastPanelTickHadMotion) {
            updateAttachedPanelTransforms(safeHalf)
            publishMotion(force = !channelsMoved)
            lastPanelTickHadMotion = channelsMoved
        } else if (hopperBadgeCh.isVisible && profile.hopperParts > 0 && fitScale > 0f) {
            // Smooth 90 Hz breathing float on the compact hopper icon+number badge (zero Compose churn!)
            val oZ = originZ
            val pPose = ArenaOpening.pose(ArenaOpening.COMPLETE_SECONDS, landingY)
            val curY0 = if (ambientOnlyWindow) -16f * fitScale else pPose.y * fitScale
            val curZ0 = if (ambientOnlyWindow) 0f else oZ + pPose.depthMeters
            val curMul = if (ambientOnlyWindow) 1f else (1f - 0.48f * ambientCh.smooth)
            updateHopperBadgeTransform(safeHalf, fitScale, oZ, curY0, curZ0, Grid.W * fitScale, curMul)
        }

        // Update 3D Diorama Props & 90Hz 3D Combat VFX Engine (100% thread-safe via enemiesSnapshot & pendingVfx!)
        val draftHex = if (draftCh.isVisible) draftCards.getOrNull(highlightedDraftIdx)?.accentHex else null
        props?.update(
            dt = dt,
            time = battle.visualClock,
            deployed = deployed,
            mode = mode,
            arena = battle.currentArena(),
            shieldCount = battle.shield,
            waveUrgent = (battle.nextWave - battle.time) <= 3.2f,
            hopperUnlocked = profile.isHopperUnlocked,
            hopperParts = profile.hopperParts,
            hopperCap = profile.hopperCapParts(),
            relicSetTier = profile.ownedRelicCount() / 3,
            tutorialBeacon = profile.tutorialStep == TutorialStep.OPEN_WORKSHOP,
            workshopVis = workshopCh.eased,
            focusSegment = focusSegment,
            focusY = focusYTween.value,
            draftVis = draftCh.eased,
            draftHighlightHex = draftHex,
            enemies = enemiesSnapshot,
            pendingVfx = battle.pendingVfx,
        )

        val simActive = deployed && !offlinePopupOpen && !draftSummaryOpen && !paused &&
            (mode == GameMode.BATTLE || mode == GameMode.AMBIENT)
        perf.frame(simActive && mode == GameMode.BATTLE, "battle")

        // Periodic 15-second autosave during active Battle / Ambient Desk so kills, hopper parts & progress are never lost!
        if (simActive) {
            autosaveAccumSec += dt.coerceIn(0f, 0.1f)
            if (autosaveAccumSec >= 15f) {
                autosaveAccumSec = 0f
                persist()
            }
        }

        // Gentle 30 Hz voxel refresh while spinning native voxel core relics in Workshop Top!
        var workshopCoreSpinTick = false
        if (deployed && topCoresCh.isVisible && !simActive) {
            workshopAnimAccum += dt.coerceIn(0f, 0.08f)
            if (workshopAnimAccum >= 0.033f) {
                workshopAnimAccum = 0f
                workshopCoreSpinTick = true
            }
        }

        // Power-friendly 20 Hz throttling in Ambient Desk mode
        if (mode == GameMode.AMBIENT) {
            ambientSimAccum += dt.coerceIn(0f, 0.12f)
            if (ambientSimAccum < 0.05f && !actionTriggered && !channelsMoved && !computing && !computed) {
                publishUi(force = false)
                return
            }
            clock += ambientSimAccum
            ambientSimAccum = 0f
        } else if (simActive) {
            clock += dt.coerceIn(0f, 0.12f) * profile.currentBattleSpeed()
        }

        if (computing && !computed) return
        if (computed) {
            val start = java.lang.System.nanoTime()
            chunks!!.submit(uploads)
            val submitMs = (java.lang.System.nanoTime() - start) / 1e6f
            if (chunks!!.submittedAll) perf.commit(sampleMs, packMs, submitMs)
            if (!started) clock = 0f
            started = true

            val blendFinished = if (activeBlend != null) finishBlendIfDone() else false
            val openingReady = if (replayPending) blendFinished else !deployed && chunks!!.submittedAll
            if (openingReady && !introReady.value) {
                introReady.value = true
                Log.i(TAG, "INTRO_READY_V2")
            }

            if (deployed && mode == GameMode.BATTLE) {
                if (battle.runOutcome != null) {
                    mode = GameMode.RESULT
                    persist(sync = false)
                } else if (battle.pendingDraftWave > 0) {
                    openDraftForCurrentWave()
                }
            }

            enemiesSnapshot = battle.snapshotEnemies()
            publishUi(force = actionTriggered || mode == GameMode.DRAFT || mode == GameMode.RESULT)
            computed = false
            computing = false
        }

        val step = clock.coerceAtMost(0.25f)
        clock = 0f
        val needVoxelWork = simActive || actionTriggered || voxelMotion || workshopCoreSpinTick ||
            replayPending || biomeBlendRequested || activeBlend != null || !started || field.force
        if (!needVoxelWork) {
            publishUi(force = false)
            return
        }

        computing = true
        val startNewBlend = (replayPending || biomeBlendRequested) && activeBlend == null
        biomeBlendRequested = false
        val curBlend = activeBlend
        blendElapsed = if (blendStart == 0L) 0f else (java.lang.System.nanoTime() - blendStart) / 1e9f
        scope.launch {
            try {
                val start = java.lang.System.nanoTime()
                val frozen = if (startNewBlend) field.state.copyOf() else null
                if (curBlend == null) {
                    if (simActive) {
                        if (mode == GameMode.AMBIENT) battle.stepAmbient(step) else battle.step(step)
                    }
                    field.update(battle.sources(), battle.effects, battle.time, full = false)
                }
                sampleMs = (java.lang.System.nanoTime() - start) / 1e6f
                val packStart = java.lang.System.nanoTime()
                uploads = if (frozen != null) {
                    activeBlend = ReplayBlend(frozen, field)
                    blendStart = 0L
                    emptyList()
                } else {
                    chunks!!.prepare(field.changed, curBlend?.sample(blendElapsed) ?: field.state) { ensureActive() }
                }
                packMs = (java.lang.System.nanoTime() - packStart) / 1e6f
                ensureActive()
                computed = true
            } catch (e: CancellationException) {
                uploads.forEach { it.preparedMesh?.close() }
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "VOXEL_WORKER_ERROR", t)
                computed = false
                computing = false
            }
        }
    }

    private fun publishMotion(force: Boolean) {
        val now = java.lang.System.nanoTime()
        if (!force && now - motionPublishedAt < 16_000_000L) return
        motionPublishedAt = now
        val count = draftCards.size.coerceIn(0, 4)
        val isUpright = !ambientOnlyWindow && !settling.value && introElapsed.value < ArenaOpening.UI_SECONDS
        val openVis = if (!isUpright) 0f else if (introElapsed.value < 0f) 1f else (1f - ArenaOpening.uiProgress(introElapsed.value))
        motion.value = PanelMotionState(
            openingVis = openVis,
            frontRailVis = frontRailCh.eased,
            expandedDeckVis = expandedDeckCh.eased,
            hopperBadgeVis = hopperBadgeCh.eased,
            offlinePopupVis = offlinePopupCh.eased,
            workshopVis = workshopCh.eased,
            draftVis = draftCh.eased,
            draftCardVis0 = if (0 < count && draftCh.isVisible) MotionCadence.staggered(draftCh.raw, 0, count, 0.26f) else 0f,
            draftCardVis1 = if (1 < count && draftCh.isVisible) MotionCadence.staggered(draftCh.raw, 1, count, 0.26f) else 0f,
            draftCardVis2 = if (2 < count && draftCh.isVisible) MotionCadence.staggered(draftCh.raw, 2, count, 0.26f) else 0f,
            draftCardVis3 = if (3 < count && draftCh.isVisible) MotionCadence.staggered(draftCh.raw, 3, count, 0.26f) else 0f,
            ambientVis = ambientCh.eased,
            resultPopupVis = resultPopupCh.eased,
            tutorialChecklistVis = tutorialChecklistCh.eased,
            alertBannerVis = alertBannerCh.eased,
            draftBuffBarVis = draftBuffBarCh.eased,
            draftSummaryVis = draftSummaryCh.eased,
        )
    }

    private fun publishUi(force: Boolean) {
        val now = java.lang.System.nanoTime()
        if (!force && now - uiPublishedAt < 180_000_000L) return
        uiPublishedAt = now
        val deployed = ambientOnlyWindow || (!settling.value && introElapsed.value >= ArenaOpening.COMPLETE_SECONDS)
        val activeBossAlert = if (battle.time < battle.bossAlertUntil) battle.bossAlertText else ""
        val activeMilestone = if (battle.time < battle.milestoneToastUntil) battle.milestoneToast else ""
        val activePinWarn = if (battle.visualClock < pinWarningUntil) pinWarningText else ""
        ui.value = SpatialUiState(
            mode = mode,
            deployed = deployed,
            introReady = introReady.value,
            worldTier = profile.worldTier,
            highestWorldTier = profile.highestWorldTier,
            arenaId = profile.arenaId,
            clearedStages = profile.clearedStages.toSet(),
            coreType = profile.coreType,
            hasSavedRun = profile.hasSavedRun,
            offlinePopupOpen = offlinePopupOpen,
            offlinePendingParts = profile.offlinePendingParts,
            offlineElapsedMinutes = profile.offlineElapsedMinutes,
            patrolRatePerHour = profile.highestPatrolRate(),
            storageCapHours = profile.storageCapHours(),
            hopperParts = profile.hopperParts,
            hopperCap = profile.hopperCapParts(),
            tutorialStep = profile.tutorialStep,
            isWorkshopUnlocked = profile.isWorkshopUnlocked,
            isExpandedDeckUnlocked = profile.isExpandedDeckUnlocked,
            isHopperUnlocked = profile.isHopperUnlocked,
            isTopCoreUnlocked = profile.isTopCoreUnlocked,
            isSkillTreeUnlocked = profile.isSkillTreeUnlocked,
            isRelicVaultUnlocked = profile.isRelicVaultUnlocked,
            isDailyEndlessUnlocked = profile.isDailyEndlessUnlocked,
            isBestiaryUnlocked = profile.isBestiaryUnlocked,
            isEpochUnlocked = profile.isEpochUnlocked,
            isSingularityUnlocked = profile.isSingularityUnlocked,
            nextHorizonHint = profile.nextHorizonHint(),
            runMode = battle.runMode,
            health = battle.health,
            maxHealth = battle.maxHealth,
            shield = battle.shield,
            gold = battle.gold,
            parts = profile.parts,
            relicShards = profile.relicShards,
            aetherCores = profile.aetherCores,
            lifetimeAetherCores = profile.lifetimeAetherCores,
            singularityPrisms = profile.singularityPrisms,
            epochCount = profile.epochCount,
            singularityCount = profile.singularityCount,
            pendingEpochCores = profile.pendingEpochCores(),
            pendingSingularityPrisms = profile.pendingSingularityPrisms(),
            epochModalOpen = epochModalOpen,
            ambientAutoDraft = profile.ambientAutoDraft,
            wave = battle.wave,
            maxWaves = Battle.MAX_WAVES,
            endlessMode = battle.endlessMode,
            waveRemainingSec = max(0f, battle.nextWave - battle.time),
            enemies = battle.enemies.size,
            kills = battle.kills,
            battleSpeed = profile.currentBattleSpeed(),
            maxBattleSpeed = profile.maxBattleSpeed(),
            paused = paused,
            pulseCharge = battle.pulseCharge,
            autoCastPulse = profile.autoCastPulse,
            runOutcome = battle.runOutcome,
            runPartsEarned = battle.runPartsEarned,
            runShardsEarned = battle.runShardsEarned,
            lastDailyDelta = battle.lastDailyDelta,
            dailyMutator = GameCatalog.dailyMutatorFor(profile.dailyDayKey),
            dailyBestWaveToday = profile.dailyBestWaveToday,
            dailyBestKillsToday = profile.dailyBestKillsToday,
            dailyClaimedWaveIdx = profile.dailyClaimedWaveIdx,
            dailyClaimedKillIdx = profile.dailyClaimedKillIdx,
            dailyAttemptsToday = profile.dailyAttemptsToday,
            bestDailyWaveEver = profile.bestDailyWaveEver,
            relicLevels = profile.relicLevels.toMap(),
            selectedRelicId = selectedRelicId,
            ownedRelicCount = profile.ownedRelicCount(),
            relicSetMult = profile.relicSetMultiplier(),
            discoveredEnemies = profile.discoveredEnemies.toSet(),
            claimedBestiaryBounties = profile.claimedBestiaryBounties.toSet(),
            enemyKills = profile.enemyKills.toMap(),
            selectedBestiaryId = selectedBestiaryId,
            deckExpanded = deckExpanded,
            deckTab = deckTab,
            deckMult = deckMult,
            pinnedIds = pinnedIds.toList(),
            inRunLevels = battle.inRunLevels.toMap(),
            focusSegment = focusSegment,
            workshopSubTab = workshopSubTab,
            permMult = permMult,
            permLevels = profile.permLevels.toMap(),
            selectedSpecs = profile.selectedSpecs.toMap(),
            unlockedStructs = profile.unlockedStructs.toSet(),
            unlockedTree = profile.unlockedTree.toSet(),
            selectedTreeNodeId = selectedTreeNodeId,
            draftCards = draftCards,
            highlightedDraftIdx = highlightedDraftIdx,
            rerollsLeft = battle.rerollsLeft,
            activeEvolutions = battle.activeEvolutions.toSet(),
            pickedDrafts = battle.pickedDraftSnapshots(),
            draftSummaryOpen = draftSummaryOpen,
            toast = toast,
            bossAlertText = activeBossAlert,
            milestoneToast = activeMilestone,
            pinWarningText = activePinWarn,
            frameHz = perf.report.frameHz,
            gameHz = perf.report.gameHz,
        )
    }

    fun dispose() {
        SpatialApplication.instance?.removeResumeListener(resumeListener)
        persist(sync = true)
        disposed = true
        scope.cancel()
        attachedPanels.values.forEach { owner.removeChild(it) }
        attachedPanels.clear()
        props?.close()
        owner.destroy()
        chunks?.close()
        Log.i(TAG, "DISPOSE_V2 resources closed")
    }
}
