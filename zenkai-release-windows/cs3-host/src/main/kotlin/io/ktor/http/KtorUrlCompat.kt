@file:Suppress("unused", "FunctionName")

package io.ktor.http

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class Parameters(
    private val map: Map<String, List<String>> = emptyMap()
) {
    operator fun get(name: String): String? = map[name]?.firstOrNull()
    fun getAll(name: String): List<String>? = map[name]
    fun names(): Set<String> = map.keys
    fun entries(): Set<Map.Entry<String, List<String>>> = map.entries
    fun isEmpty(): Boolean = map.isEmpty()

    companion object {
        val Empty: Parameters = Parameters(emptyMap())
    }
}

data class URLProtocol(
    val name: String,
    val defaultPort: Int
) {
    companion object {
        val HTTP: URLProtocol = URLProtocol("http", 80)
        val HTTPS: URLProtocol = URLProtocol("https", 443)
        val WS: URLProtocol = URLProtocol("ws", 80)
        val WSS: URLProtocol = URLProtocol("wss", 443)

        fun createOrDefault(name: String): URLProtocol = when (name.lowercase()) {
            "http" -> HTTP
            "https" -> HTTPS
            "ws" -> WS
            "wss" -> WSS
            else -> URLProtocol(name.lowercase(), 80)
        }
    }
}

class Url(
    val protocol: URLProtocol,
    val host: String,
    val encodedPath: String,
    val parameters: Parameters,
    val port: Int = protocol.defaultPort,
    val specifiedPort: Int = 0,
    val encodedQuery: String = "",
    private val raw: String = ""
) {
    val fullPath: String
        get() = if (encodedQuery.isEmpty()) encodedPath else "$encodedPath?$encodedQuery"

    val protocolWithAuthority: String
        get() = if (specifiedPort == 0 || specifiedPort == protocol.defaultPort) {
            "${protocol.name}://$host"
        } else {
            "${protocol.name}://$host:$specifiedPort"
        }

    override fun toString(): String = raw
}

object URLUtilsKt {
    @JvmStatic
    fun parseUrl(urlString: String): Url? {
        return runCatching { Url(urlString) }.getOrNull()
    }

    @JvmStatic
    fun Url(urlString: String): Url {
        val trimmed = urlString.trim()
        val uri = runCatching { URI(trimmed) }.getOrNull()
        val host = uri?.host.orEmpty()
        val rawPath = uri?.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val rawQuery = uri?.rawQuery.orEmpty()
        val paramsMap = linkedMapOf<String, MutableList<String>>()
        if (rawQuery.isNotEmpty()) {
            for (pair in rawQuery.split("&")) {
                if (pair.isEmpty()) continue
                val idx = pair.indexOf('=')
                val k = URLDecoder.decode(if (idx >= 0) pair.substring(0, idx) else pair, StandardCharsets.UTF_8)
                val v = URLDecoder.decode(if (idx >= 0) pair.substring(idx + 1) else "", StandardCharsets.UTF_8)
                paramsMap.getOrPut(k) { mutableListOf() }.add(v)
            }
        }
        val scheme = uri?.scheme?.takeIf { it.isNotBlank() }
            ?: if (trimmed.startsWith("http://", ignoreCase = true)) "http" else "https"
        val protocol = URLProtocol.createOrDefault(scheme)
        val port = when {
            (uri?.port ?: -1) > 0 -> uri!!.port
            else -> protocol.defaultPort
        }
        return Url(
            protocol = protocol,
            host = host,
            encodedPath = rawPath,
            parameters = Parameters(paramsMap),
            port = port,
            specifiedPort = if ((uri?.port ?: -1) > 0) uri!!.port else 0,
            encodedQuery = rawQuery,
            raw = trimmed
        )
    }
}

object HttpUrlEncodedKt {
    @JvmStatic
    fun formUrlEncode(params: Parameters): String {
        val parts = mutableListOf<String>()
        for ((k, values) in params.entries()) {
            val ek = URLEncoder.encode(k, StandardCharsets.UTF_8)
            if (values.isEmpty()) {
                parts.add(ek)
            } else {
                for (v in values) {
                    val ev = URLEncoder.encode(v, StandardCharsets.UTF_8)
                    parts.add("$ek=$ev")
                }
            }
        }
        return parts.joinToString("&")
    }
}
