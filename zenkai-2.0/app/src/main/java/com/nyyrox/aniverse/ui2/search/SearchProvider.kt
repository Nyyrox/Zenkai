package com.nyyrox.aniverse.ui2.search

import androidx.compose.runtime.Immutable
import com.nyyrox.aniverse.ui2.home.Media
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@Immutable
data class SearchItem(
    val id: String,
    val media: Media,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
)

interface SearchProvider {
    val media: Media
    suspend fun search(q: String): List<SearchItem>
}

sealed interface SourceState {
    data object Loading : SourceState
    data class Data(val items: List<SearchItem>) : SourceState
    data object Error : SourceState
}

internal object SearchHttp {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun getJson(url: String): String {
        val req = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/json")
            .addHeader("User-Agent", "Zenkai/2.0 (Android; Mobile)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body.string()
        }
    }

    fun postGraphQl(url: String, query: String, variables: JSONObject): String {
        val payload = JSONObject().apply {
            put("query", query)
            put("variables", variables)
        }.toString()
        val req = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(jsonMediaType))
            .addHeader("Accept", "application/json")
            .addHeader("Content-Type", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body.string()
        }
    }
}
