package com.voxelfield.defense.platform

import android.os.Bundle
import android.util.Log
import com.pico.spatial.ui.platform.stub.SpatialLaunchActivity

class LaunchActivity : SpatialLaunchActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.attributes = window.attributes.apply { preferredRefreshRate = 90f }
    }

    override fun onResume() {
        super.onResume()
        SpatialApplication.instance?.onAppResumed()
        val current = display
        Log.i("VoxelDefense", "FRAME_RATE_REQUEST target=90 display=${current?.refreshRate} modes=${current?.supportedModes?.map { it.refreshRate }}")
    }

    override fun onPause() {
        SpatialApplication.instance?.onAppBackgrounded(sync = false)
        super.onPause()
    }

    override fun onStop() {
        SpatialApplication.instance?.onAppBackgrounded(sync = true)
        super.onStop()
    }
}
