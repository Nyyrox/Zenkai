@file:Suppress("unused")

package com.lagradost.cloudstream3.utils

import java.net.URLEncoder

object StringUtils {
    fun encodeUrl(url: String): String {
        return runCatching { URLEncoder.encode(url, "UTF-8") }.getOrDefault(url)
    }
}

object SubtitleHelper {
    private val TAG_MAP = mapOf(
        "en" to "English",
        "eng" to "English",
        "hi" to "Hindi",
        "hin" to "Hindi",
        "ja" to "Japanese",
        "jpn" to "Japanese",
        "es" to "Spanish",
        "spa" to "Spanish",
        "fr" to "French",
        "fre" to "French",
        "de" to "German",
        "ger" to "German",
        "it" to "Italian",
        "pt" to "Portuguese",
        "ru" to "Russian",
        "ko" to "Korean",
        "kor" to "Korean",
        "zh" to "Chinese",
        "ar" to "Arabic",
        "tr" to "Turkish",
        "id" to "Indonesian"
    )

    fun fromTagToEnglishLanguageName(tag: String?): String {
        val clean = tag?.trim()?.lowercase()?.substringBefore("-")?.substringBefore("_").orEmpty()
        return TAG_MAP[clean] ?: tag?.trim().orEmpty()
    }
}
