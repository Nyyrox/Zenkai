package com.nyyrox.aniverse.ui.components

/** One spoiler format for publish, edit and playback. Older "[Spoiler]" captions still parse. */
object MomentCaption {
    const val MAX = 200
    const val MAX_TEXT = MAX - 4 // room for the spoiler markers

    data class Parsed(val text: String, val isSpoiler: Boolean)

    fun parse(raw: String): Parsed {
        val spoiler = raw.contains("||") || raw.contains("[Spoiler]", ignoreCase = true)
        val text = raw.replace("||", "")
            .replace("[Spoiler]", "", ignoreCase = true)
            .trim()
        return Parsed(text, spoiler)
    }

    fun build(text: String, spoiler: Boolean): String {
        val clean = parse(text).text
        return if (spoiler) "||${clean.take(MAX_TEXT).ifBlank { "Spoiler" }}||" else clean.take(MAX)
    }
}
