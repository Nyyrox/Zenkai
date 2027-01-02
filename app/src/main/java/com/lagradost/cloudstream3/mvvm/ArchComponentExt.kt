package com.lagradost.cloudstream3.mvvm

import android.util.Log

sealed class Resource<out T> {
    data class Success<out T>(val value: T) : Resource<T>()
    data class Failure(
        val isNetworkError: Boolean,
        val errorCode: Int?,
        val errorResponse: Any?,
        val errorString: String
    ) : Resource<Nothing>()
    data class Loading(val url: String? = null) : Resource<Nothing>()
}

fun logError(throwable: Throwable) {
    Log.e("CS3Runtime", throwable.message ?: throwable.javaClass.simpleName, throwable)
}

inline fun <T> safe(apiCall: () -> T): T? {
    return try {
        apiCall()
    } catch (t: Throwable) {
        logError(t)
        null
    }
}

fun debugWarning(message: () -> String) {
    Log.w("CS3Runtime", message())
}

fun debugPrint(message: () -> String) {
    Log.d("CS3Runtime", message())
}

inline fun debugAssert(assert: () -> Boolean, noinline message: () -> String = { "Assertion failed" }) {
    if (!assert()) {
        debugWarning(message)
    }
}

fun <T> normalSafeApiCall(apiCall: () -> T): T? {
    return try {
        apiCall()
    } catch (e: Throwable) {
        logError(e)
        null
    }
}

suspend fun <T> suspendSafeApiCall(apiCall: suspend () -> T): T? {
    return try {
        apiCall()
    } catch (e: Throwable) {
        logError(e)
        null
    }
}

suspend fun <T> safeApiCall(apiCall: suspend () -> T): Resource<T> {
    return try {
        Resource.Success(apiCall())
    } catch (e: Throwable) {
        logError(e)
        Resource.Failure(
            isNetworkError = true,
            errorCode = null,
            errorResponse = null,
            errorString = e.message ?: e.javaClass.simpleName
        )
    }
}

suspend fun <T> safeAsync(apiCall: suspend () -> T): Resource<T> = safeApiCall(apiCall)
