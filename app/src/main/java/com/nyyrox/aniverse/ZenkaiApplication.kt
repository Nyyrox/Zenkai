package com.nyyrox.aniverse

import android.app.Application
import android.content.Context

class ZenkaiApplication : Application() {
    companion object {
        @Volatile
        var appContext: Context? = null
            private set
    }

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        ZenkaiCrashHandler.install(this)
        runCatching { com.nyyrox.aniverse.data.music.MusicRepository.init(this) }
    }
}
