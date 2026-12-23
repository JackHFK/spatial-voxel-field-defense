package com.voxelfield.defense

import com.voxelfield.defense.content.AmbientDeskWindow
import com.voxelfield.defense.content.HomeWindow
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.resize.CaptionBarType
import com.pico.spatial.ui.platform.resize.VolumeBasePanelType

const val AMBIENT_DESK_CONTAINER_ID = "AmbientDesk"

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                HomeWindow()
            }
        }
        WindowContainer(
            id = AMBIENT_DESK_CONTAINER_ID,
            form = Form.Volumetric,
            defaultSize = WindowContainerSize(0.42f, 0.24f, 0.24f, LengthUnit.Meters),
            enableMaterialBackground = false,
            defaultVolumeBasePanelType = VolumeBasePanelType.None,
            defaultCaptionBarType = CaptionBarType.AutomaticHide,
            worldScale = WorldScale.Fixed,
        ) {
            PicoTheme {
                AmbientDeskWindow()
            }
        }
    }
