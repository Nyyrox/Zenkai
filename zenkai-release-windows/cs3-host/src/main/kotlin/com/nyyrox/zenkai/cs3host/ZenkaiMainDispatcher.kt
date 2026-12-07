package com.nyyrox.zenkai.cs3host

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.MainCoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.internal.MainDispatcherFactory
import kotlin.coroutines.CoroutineContext

object ZenkaiMainCoroutineDispatcher : MainCoroutineDispatcher() {
    override val immediate: MainCoroutineDispatcher
        get() = this

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        Dispatchers.Default.dispatch(context, block)
    }

    override fun toString(): String = "Dispatchers.Main[ZenkaiDesktop]"
}

@OptIn(InternalCoroutinesApi::class)
class ZenkaiMainDispatcherFactory : MainDispatcherFactory {
    override val loadPriority: Int
        get() = 100

    override fun hintOnError(): String? = null

    override fun createDispatcher(allFactories: List<MainDispatcherFactory>): MainCoroutineDispatcher {
        return ZenkaiMainCoroutineDispatcher
    }
}
