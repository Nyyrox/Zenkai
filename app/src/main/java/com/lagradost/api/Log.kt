@file:Suppress("unused")

package com.lagradost.api

object Log {
    fun d(tag: String, message: String) {
        runCatching { android.util.Log.d(tag, message) }
    }

    fun i(tag: String, message: String) {
        runCatching { android.util.Log.i(tag, message) }
    }

    fun w(tag: String, message: String) {
        runCatching { android.util.Log.w(tag, message) }
    }

    fun e(tag: String, message: String) {
        runCatching { android.util.Log.e(tag, message) }
    }

    fun e(tag: String, message: String, tr: Throwable?) {
        runCatching { android.util.Log.e(tag, message, tr) }
    }
}
