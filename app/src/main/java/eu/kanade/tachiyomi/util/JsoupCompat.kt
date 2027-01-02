@file:Suppress("unused")
@file:JvmName("JsoupExtensionsKt")

package eu.kanade.tachiyomi.util

import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

fun Response.asJsoup(html: String? = null): Document {
    use { resp ->
        val bodyStr = html ?: resp.body.string()
        return Jsoup.parse(bodyStr, resp.request.url.toString())
    }
}
