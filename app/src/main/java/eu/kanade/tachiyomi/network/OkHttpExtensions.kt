@file:Suppress("unused")
@file:JvmName("OkHttpExtensionsKt")

package eu.kanade.tachiyomi.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Response
import rx.Observable

fun Call.asObservable(): Observable<Response> {
    return Observable.fromCallable { execute() }
}

fun Call.asObservableSuccess(): Observable<Response> {
    return Observable.fromCallable {
        val resp = execute()
        if (!resp.isSuccessful) {
            resp.close()
            throw HttpException(resp.code)
        }
        resp
    }
}

suspend fun Call.await(): Response = withContext(Dispatchers.IO) { execute() }

suspend fun Call.awaitSuccess(): Response = withContext(Dispatchers.IO) {
    val resp = execute()
    if (!resp.isSuccessful) {
        resp.close()
        throw HttpException(resp.code)
    }
    resp
}

val compatJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
}

inline fun <reified T> Response.parseAs(): T {
    use { resp ->
        val bodyStr = resp.body.string()
        return compatJson.decodeFromString(bodyStr)
    }
}
