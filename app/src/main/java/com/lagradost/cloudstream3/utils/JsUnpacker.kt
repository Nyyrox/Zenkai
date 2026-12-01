@file:Suppress("unused")

package com.lagradost.cloudstream3.utils

import org.mozilla.javascript.Context as RhinoContext

class JsUnpacker(private val packedJS: String?) {
    private var symtab: List<String> = emptyList()
    private var radix: Int = 36
    private var count: Int = 0

    fun detect(): Boolean {
        val js = packedJS?.replace(" ", "") ?: return false
        return js.contains("eval(function(p,a,c,k,e,")
    }

    fun unpack(): String? {
        val src = packedJS ?: return null
        val nativeUnpacked = unpackViaRegex(src)
        if (!nativeUnpacked.isNullOrBlank()) return nativeUnpacked
        return unpackViaRhino(src)
    }

    private fun unpackViaRegex(script: String): String? {
        val pattern = Regex(
            """eval\(function\(p,a,c,k,e,[dr]\)\{.*?\}\('(.*?)',\s*(\d+),\s*(\d+),\s*'([^']*)'\.split\('\|'\)""",
            setOf(RegexOption.DOT_MATCHES_ALL)
        )
        val match = pattern.find(script) ?: return null
        var payload = match.groupValues[1]
            .replace("\\'", "'")
            .replace("\\\\", "\\")
        radix = match.groupValues[2].toIntOrNull()?.coerceIn(2, 62) ?: 36
        count = match.groupValues[3].toIntOrNull() ?: 0
        symtab = match.groupValues[4].split("|")
        if (symtab.size < count) return null

        val wordRegex = Regex("""\b\w+\b""")
        payload = wordRegex.replace(payload) { mr ->
            val word = mr.value
            val idx = unbase(word, radix)
            val replacement = symtab.getOrNull(idx)
            if (!replacement.isNullOrEmpty()) replacement else word
        }
        return payload
    }

    private fun unpackViaRhino(script: String): String? {
        val trimmed = script.trim()
        val evalIdx = trimmed.indexOf("eval(")
        if (evalIdx < 0) return null
        return runCatching {
            val rhino = RhinoContext.enter()
            rhino.optimizationLevel = -1
            try {
                val scope = rhino.initStandardObjects()
                val expr = trimmed.substring(evalIdx + 4).trim().removeSuffix(";")
                val result = rhino.evaluateString(scope, expr, "JsUnpacker", 1, null)
                RhinoContext.toString(result)
            } finally {
                RhinoContext.exit()
            }
        }.getOrNull()
    }

    private fun unbase(value: String, base: Int): Int {
        if (base <= 36) return value.toIntOrNull(base) ?: -1
        val dict = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        var acc = 0
        for (ch in value) {
            val digit = dict.indexOf(ch)
            if (digit < 0 || digit >= base) return -1
            acc = acc * base + digit
        }
        return acc
    }
}
