package com.voxelfield.defense.content

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.voxelfield.defense.AMBIENT_DESK_CONTAINER_ID
import com.voxelfield.defense.game.*
import com.pico.spatial.core.ecs.System as EcsSystem
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.layout.offset
import com.pico.spatial.ui.foundation.layout.requiredDepth
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import kotlin.math.roundToInt

/**
 * Primary Shared-Space WindowContainer ("Home"):
 * Every 3D AttachmentPanel stays mounted while its eased MotionChannel > 0.005f,
 * combining smooth 90 Hz 3D transform interpolation (position, angle, scale) with GPU alpha fades —
 * ensuring ZERO hard cuts across ALL mode transitions!
 */
@Composable
fun HomeWindow() {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val navigator = LocalSpatialNavigator.current
    fun dpIntSize(wDp: Int, hDp: Int) = IntSize((wDp * density).roundToInt(), (hDp * density).roundToInt())
    val scene = remember { GameScene(ambientOnlyWindow = false) }
    DisposableEffect(scene) {
        EcsSystem.register(GameSystem::class.java)
        onDispose {
            EcsSystem.unregister(GameSystem::class.java)
            scene.dispose()
        }
    }

    val ui by scene.ui.collectAsState()
    val motion by scene.motion.collectAsState()
    val introElapsed = scene.introElapsed.collectAsState()
    val onAction: (GameAction) -> Unit = remember(scene) { { act -> scene.dispatch(act) } }

    Box(Modifier.fillMaxSize()) {
        SpatialView(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 14.dp)
                .offset(z = (-27).dp)
                .requiredDepth(1200.dp)
                .pointerInput(scene) {
                    detectSpatialTapGesture(context, TargetEntity.any()) { tap ->
                        val name = tap.targetEntity?.getName()
                        if (!name.isNullOrEmpty()) {
                            scene.dispatch(GameAction.DirectTapEntity(name))
                        }
                    }
                },
            initial = { content, _ -> scene.attach(content) },
            update = { content, attachments ->
                val _trigger = ui.mode.ordinal + (if (ui.deployed) 100 else 0) +
                    (if (ui.offlinePopupOpen) 200 else 0) + (if (ui.deckExpanded) 400 else 0) +
                    (if (ui.introReady) 800 else 0) + (if (ui.draftSummaryOpen) 1600 else 0) +
                    ui.pickedDrafts.size * 17
                if (_trigger >= 0) scene.measureAndPlace(content, attachments, density)
            },
            attachments = {
                // 1. Upright Map-Bounded Home Slate <-> Skill Tree Constellation
                AttachmentPanel(
                    SpatialPanelSpec.OPENING_ID,
                    dpIntSize(SpatialPanelSpec.OPENING_W, SpatialPanelSpec.OPENING_H),
                ) {
                    if (motion.openingVis > 0.005f) {
                        Box(Modifier.fillMaxSize()) {
                            OpeningRootSurface(ui, introElapsed, onAction)
                        }
                    }
                }

                // 2. Front-Rim -22° Compact Command Rail
                AttachmentPanel(
                    SpatialPanelSpec.FRONT_RAIL_ID,
                    dpIntSize(SpatialPanelSpec.FRONT_RAIL_W, SpatialPanelSpec.FRONT_RAIL_H),
                ) {
                    if (motion.frontRailVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.frontRailVis }) {
                            BattleFrontRailPanel(ui, onAction)
                        }
                    }
                }

                // 3. Front-Rim Gentle -18° Expanded 18-Upgrade Tactical Deck
                AttachmentPanel(
                    SpatialPanelSpec.EXPANDED_DECK_ID,
                    dpIntSize(SpatialPanelSpec.EXPANDED_DECK_W, SpatialPanelSpec.EXPANDED_DECK_H),
                ) {
                    if (motion.expandedDeckVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.expandedDeckVis }) {
                            BattleExpandedDeckPanel(ui, onAction)
                        }
                    }
                }

                // 4. Corner 3D Voxel Parts Hopper Floating Claim Badge
                AttachmentPanel(
                    SpatialPanelSpec.HOPPER_BADGE_ID,
                    dpIntSize(SpatialPanelSpec.HOPPER_BADGE_W, SpatialPanelSpec.HOPPER_BADGE_H),
                ) {
                    if (motion.hopperBadgeVis > 0.005f && ui.hopperParts > 0) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.hopperBadgeVis }) {
                            HopperClaimBadge(ui, onAction)
                        }
                    }
                }

                // 5. Spatial Offline Patrol Earnings Popup
                AttachmentPanel(
                    SpatialPanelSpec.OFFLINE_POPUP_ID,
                    dpIntSize(SpatialPanelSpec.OFFLINE_POPUP_W, SpatialPanelSpec.OFFLINE_POPUP_H),
                ) {
                    if (motion.offlinePopupVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.offlinePopupVis }) {
                            OfflineEarningsPopupPanel(ui, onAction)
                        }
                    }
                }

                // 6. Workshop Left Segment Selector (Top -> Mid -> Base -> Hopper)
                AttachmentPanel(
                    SpatialPanelSpec.WS_NAV_ID,
                    dpIntSize(SpatialPanelSpec.WS_NAV_W, SpatialPanelSpec.WS_NAV_H),
                ) {
                    if (motion.workshopVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.workshopVis }) {
                            WorkshopSegmentNavPanel(ui, onAction)
                        }
                    }
                }

                // 7. Workshop Right Spatial Subwindow
                AttachmentPanel(
                    SpatialPanelSpec.WS_SUBWINDOW_ID,
                    dpIntSize(SpatialPanelSpec.WS_SUBWINDOW_W, SpatialPanelSpec.WS_SUBWINDOW_H),
                ) {
                    if (motion.workshopVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.workshopVis }) {
                            WorkshopSubwindowPanel(ui, onAction)
                        }
                    }
                }

                // 8. Between-Wave Curved 3D Spatial Relic Draft (Staggered cubic cascade enter & smooth exit!)
                AttachmentPanel(
                    SpatialPanelSpec.DRAFT_HEADER_ID,
                    dpIntSize(SpatialPanelSpec.DRAFT_HEADER_W, SpatialPanelSpec.DRAFT_HEADER_H),
                ) {
                    if (motion.draftVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.draftVis }) {
                            DraftHeaderPanel(ui, onAction)
                        }
                    }
                }
                for (i in 0..3) {
                    AttachmentPanel(
                        "${SpatialPanelSpec.DRAFT_CARD_PREFIX}$i",
                        dpIntSize(SpatialPanelSpec.DRAFT_CARD_W, SpatialPanelSpec.DRAFT_CARD_H),
                    ) {
                        val card = ui.draftCards.getOrNull(i)
                        val cardVis = motion.draftCardVis(i)
                        if (cardVis > 0.005f && card != null) {
                            val ownedStacks = ui.pickedDrafts.firstOrNull { it.card.id == card.id }?.stacks ?: 0
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = cardVis }) {
                                DraftCardPanel(
                                    card = card,
                                    highlighted = ui.highlightedDraftIdx == i,
                                    ownedStacks = ownedStacks,
                                    tutorialSpotlight = ui.tutorialStep == TutorialStep.FIRST_DRAFT,
                                    onHighlight = { onAction(GameAction.HighlightDraft(i)) },
                                    onPick = { onAction(GameAction.PickDraftCard(i)) },
                                )
                            }
                        }
                    }
                }

                // 9. Ambient Desk Expand Pill
                AttachmentPanel(
                    SpatialPanelSpec.AMBIENT_PILL_ID,
                    dpIntSize(SpatialPanelSpec.AMBIENT_PILL_W, SpatialPanelSpec.AMBIENT_PILL_H),
                ) {
                    if (motion.ambientVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.ambientVis }) {
                            AmbientExpandPill(
                                isDedicatedVolumetric = false,
                                showAutoDraftToggle = ui.singularityCount >= 1,
                                autoDraftEnabled = ui.ambientAutoDraft,
                                onToggleAutoDraft = { onAction(GameAction.ToggleAmbientAutoDraft) },
                                onExpand = { onAction(GameAction.OpenMode(GameMode.BATTLE)) },
                                onOpenStandaloneVolumetric = {
                                    navigator.openWindowContainer(AMBIENT_DESK_CONTAINER_ID)
                                    navigator.minimizeWindowContainer("Home")
                                },
                            )
                        }
                    }
                }

                // 10. Victory / Defeat / Endless Spatial Result Slate
                AttachmentPanel(
                    SpatialPanelSpec.RESULT_POPUP_ID,
                    dpIntSize(SpatialPanelSpec.RESULT_POPUP_W, SpatialPanelSpec.RESULT_POPUP_H),
                ) {
                    if (motion.resultPopupVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.resultPopupVis }) {
                            ResultPopupPanel(ui, onAction)
                        }
                    }
                }

                // 11. Progressive Interactive Tutorial Checklist Card
                AttachmentPanel(
                    SpatialPanelSpec.TUTORIAL_CHECKLIST_ID,
                    dpIntSize(SpatialPanelSpec.TUTORIAL_CHECKLIST_W, SpatialPanelSpec.TUTORIAL_CHECKLIST_H),
                ) {
                    if (motion.tutorialChecklistVis > 0.005f && ui.tutorialStep != TutorialStep.COMPLETE) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.tutorialChecklistVis }) {
                            TutorialChecklistPanel(ui, onAction)
                        }
                    }
                }

                // 12. Dedicated Floating Boss / Milestone / Warning Alert Pill (decoupled from Nova Pulse!)
                AttachmentPanel(
                    SpatialPanelSpec.ALERT_BANNER_ID,
                    dpIntSize(SpatialPanelSpec.ALERT_BANNER_W, SpatialPanelSpec.ALERT_BANNER_H),
                ) {
                    if (motion.alertBannerVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.alertBannerVis }) {
                            FloatingAlertBannerPanel(ui)
                        }
                    }
                }

                // 13. Bottom-Left Acquired Roguelike Draft Status Icon Strip (click to view ALL picked cards!)
                AttachmentPanel(
                    SpatialPanelSpec.DRAFT_BUFF_BAR_ID,
                    dpIntSize(SpatialPanelSpec.DRAFT_BUFF_BAR_W, SpatialPanelSpec.DRAFT_BUFF_BAR_H),
                ) {
                    if (motion.draftBuffBarVis > 0.005f && ui.pickedDrafts.isNotEmpty()) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.draftBuffBarVis }) {
                            DraftBuffStripPanel(ui, onAction)
                        }
                    }
                }

                // 14. Full Acquired Roguelike Draft Inventory Modal (scrollable list of all active cards & stacks!)
                AttachmentPanel(
                    SpatialPanelSpec.DRAFT_SUMMARY_MODAL_ID,
                    dpIntSize(SpatialPanelSpec.DRAFT_SUMMARY_MODAL_W, SpatialPanelSpec.DRAFT_SUMMARY_MODAL_H),
                ) {
                    if (motion.draftSummaryVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.draftSummaryVis }) {
                            DraftSummaryModalPanel(ui, onAction)
                        }
                    }
                }
            },
        )
    }
}

/**
 * Independent 42cm Shared-Space Volumetric Companion Window ("AmbientDesk").
 */
@Composable
fun AmbientDeskWindow() {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val navigator = LocalSpatialNavigator.current
    fun dpIntSize(wDp: Int, hDp: Int) = IntSize((wDp * density).roundToInt(), (hDp * density).roundToInt())
    val scene = remember { GameScene(ambientOnlyWindow = true) }
    DisposableEffect(scene) {
        EcsSystem.register(GameSystem::class.java)
        onDispose {
            scene.dispose()
        }
    }

    val ui by scene.ui.collectAsState()
    val motion by scene.motion.collectAsState()
    val onAction: (GameAction) -> Unit = remember(scene) { { act -> scene.dispatch(act) } }

    Box(Modifier.fillMaxSize()) {
        SpatialView(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(scene) {
                    detectSpatialTapGesture(context, TargetEntity.any()) { tap ->
                        val name = tap.targetEntity?.getName()
                        if (!name.isNullOrEmpty()) {
                            scene.dispatch(GameAction.DirectTapEntity(name))
                        }
                    }
                },
            initial = { content, _ -> scene.attach(content) },
            update = { content, attachments ->
                val _trigger = ui.mode.ordinal + (if (ui.hopperParts > 0) 10 else 0)
                if (_trigger >= 0) scene.measureAndPlace(content, attachments, density)
            },
            attachments = {
                AttachmentPanel(
                    SpatialPanelSpec.HOPPER_BADGE_ID,
                    dpIntSize(SpatialPanelSpec.HOPPER_BADGE_W, SpatialPanelSpec.HOPPER_BADGE_H),
                ) {
                    if (motion.hopperBadgeVis > 0.005f && ui.hopperParts > 0) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.hopperBadgeVis }) {
                            HopperClaimBadge(ui, onAction)
                        }
                    }
                }
                AttachmentPanel(
                    SpatialPanelSpec.AMBIENT_PILL_ID,
                    dpIntSize(SpatialPanelSpec.AMBIENT_PILL_W, SpatialPanelSpec.AMBIENT_PILL_H),
                ) {
                    if (motion.ambientVis > 0.005f) {
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = motion.ambientVis }) {
                            AmbientExpandPill(
                                isDedicatedVolumetric = true,
                                onExpand = {
                                    navigator.restoreWindowContainer("Home")
                                    navigator.closeWindowContainer(AMBIENT_DESK_CONTAINER_ID)
                                },
                                onOpenStandaloneVolumetric = {},
                            )
                        }
                    }
                }
            },
        )
    }
}
