package com.nyyrox.aniverse

import android.app.Application

class ZenkaiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ZenkaiCrashHandler.install(this)
    }
}
