package com.tulia.app

import android.app.Application
import com.tulia.app.data.BlockedAppsRepository
import com.tulia.app.overlay.OverlayManager

class TuliaApplication : Application() {

    lateinit var blockedAppsRepository: BlockedAppsRepository
        private set

    lateinit var overlayManager: OverlayManager
        private set

    override fun onCreate() {
        super.onCreate()
        blockedAppsRepository = BlockedAppsRepository(this)
        blockedAppsRepository.loadIntoAppRules()
        overlayManager = OverlayManager(this)
    }
}
