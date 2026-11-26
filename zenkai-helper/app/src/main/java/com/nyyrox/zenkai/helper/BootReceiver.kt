package com.nyyrox.zenkai.helper

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            HelperLogBuffer.info("Boot", "Auto-starting Zenkai Helper on $action")
            HelperServerService.start(context)
        }
    }
}
