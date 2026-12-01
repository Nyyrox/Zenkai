package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.mvvm.logError
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.supervisorScope

suspend fun <A, B> Collection<A>.cmap(f: suspend (A) -> B): List<B> = coroutineScope {
    map { async { f(it) } }.awaitAll()
}

suspend fun <A, B> List<A>.amap(f: suspend (A) -> B): List<B> = coroutineScope {
    map { async { f(it) } }.awaitAll()
}

suspend fun <A, B> Iterable<A>.amap(f: suspend (A) -> B): List<B> = coroutineScope {
    map { async { f(it) } }.awaitAll()
}

suspend fun <A, B> Array<out A>.amap(f: suspend (A) -> B): List<B> = coroutineScope {
    map { async { f(it) } }.awaitAll()
}

suspend fun <K, V, R> Map<out K, V>.amap(f: suspend (Map.Entry<K, V>) -> R): List<R> = coroutineScope {
    map { async { f(it) } }.awaitAll()
}

suspend fun <A, B> List<A>.amapIndexed(f: suspend (Int, A) -> B): List<B> = coroutineScope {
    mapIndexed { index, item -> async { f(index, item) } }.awaitAll()
}

suspend fun <A, B> Iterable<A>.amapIndexed(f: suspend (Int, A) -> B): List<B> = coroutineScope {
    mapIndexed { index, item -> async { f(index, item) } }.awaitAll()
}

suspend fun <A, B> List<A>.apmap(f: suspend (A) -> B): List<B> = amap(f)

suspend fun <A, B> Iterable<A>.apmap(f: suspend (A) -> B): List<B> = amap(f)

suspend fun <K, V, R> Map<out K, V>.apmap(f: suspend (Map.Entry<K, V>) -> R): List<R> = amap(f)

suspend fun <A, B> List<A>.apmapIndexed(f: suspend (Int, A) -> B): List<B> = amapIndexed(f)

suspend fun <A, B> Iterable<A>.apmapIndexed(f: suspend (Int, A) -> B): List<B> = amapIndexed(f)

suspend fun <R> runAllAsync(vararg transforms: suspend () -> R): List<R?> = supervisorScope {
    transforms.map { fn ->
        async {
            try {
                fn()
            } catch (t: Throwable) {
                logError(t)
                null
            }
        }
    }.awaitAll()
}

suspend fun <R> argamap(vararg transforms: suspend () -> R) {
    runAllAsync(*transforms)
}
