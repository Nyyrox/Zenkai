@file:Suppress("unused")

package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.mapper
import com.lagradost.nicehttp.ResponseParser
import kotlin.reflect.KClass

object AppUtils : ResponseParser {
    fun toJson(obj: Any): String {
        return when (obj) {
            is String -> obj
            else -> mapper.writeValueAsString(obj)
        }
    }

    inline fun <reified T> parseJson(value: String): T {
        return mapper.readValue(value, T::class.java)
    }

    inline fun <reified T> tryParseJson(value: String?): T? {
        if (value.isNullOrBlank()) return null
        return runCatching { mapper.readValue(value, T::class.java) }.getOrNull()
    }

    override fun <T : Any> parse(text: String, kClass: KClass<T>): T {
        return mapper.readValue(text, kClass.java)
    }

    override fun <T : Any> parseSafe(text: String, kClass: KClass<T>): T? {
        if (text.isBlank()) return null
        return runCatching { mapper.readValue(text, kClass.java) }
            .onFailure { com.lagradost.api.Log.w("AppUtils", "parseSafe(${kClass.simpleName}): ${it.message}") }
            .getOrNull()
    }

    override fun writeValueAsString(obj: Any): String = toJson(obj)
}
