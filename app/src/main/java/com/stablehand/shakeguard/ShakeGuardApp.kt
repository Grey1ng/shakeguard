package com.stablehand.shakeguard

import android.app.Application
import com.stablehand.shakeguard.config.ConfigRepository
import com.stablehand.shakeguard.data.HitLog

class ShakeGuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ConfigRepository.get(this)
        HitLog.init(this)
    }
}
