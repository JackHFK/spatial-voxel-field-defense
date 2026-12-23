package com.voxelfield.defense.platform

import android.app.Application
import com.voxelfield.defense.game.MetaProfile
import com.voxelfield.defense.game.MetaSaveStore
import com.voxelfield.defense.mainApp
import com.pico.spatial.ui.foundation.dsl.launch
import java.util.concurrent.CopyOnWriteArrayList

class SpatialApplication : Application() {
    lateinit var saveStore: MetaSaveStore
        private set
    lateinit var profile: MetaProfile
        private set

    private val resumeListeners = CopyOnWriteArrayList<(Int) -> Unit>()
    @Volatile private var wasBackgrounded = false

    override fun onCreate() {
        super.onCreate()
        instance = this
        saveStore = MetaSaveStore(this)
        profile = saveStore.load()
        launch(::mainApp)
    }

    fun addResumeListener(listener: (addedOfflineMinutes: Int) -> Unit) {
        resumeListeners.addIfAbsent(listener)
    }

    fun removeResumeListener(listener: (addedOfflineMinutes: Int) -> Unit) {
        resumeListeners.remove(listener)
    }

    fun onAppBackgrounded(sync: Boolean = false) {
        wasBackgrounded = true
        persistProfile(sync = sync)
    }

    fun onAppResumed() {
        if (!wasBackgrounded) return
        wasBackgrounded = false
        val addedMin = profile.accrueOfflineEarnings(System.currentTimeMillis())
        if (addedMin > 0) {
            saveStore.save(profile)
        }
        resumeListeners.forEach { it(addedMin) }
    }

    fun persistProfile(sync: Boolean = false) {
        if (::saveStore.isInitialized && ::profile.isInitialized) {
            saveStore.save(profile, sync = sync)
        }
    }

    fun replaceProfile(next: MetaProfile) {
        profile = next
        saveStore.save(profile, sync = true)
    }

    companion object {
        @Volatile
        var instance: SpatialApplication? = null
            private set
    }
}
