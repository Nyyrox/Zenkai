@file:Suppress("unused")
@file:JvmName("InjektKt")

package uy.kohesive.injekt

import uy.kohesive.injekt.api.FullTypeReference
import uy.kohesive.injekt.api.InjektScope
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.util.concurrent.ConcurrentHashMap

private class DefaultInjektScope : InjektScope() {
    private val factories = ConcurrentHashMap<Type, () -> Any>()

    override fun <T : Any> registerFactory(forType: Type, factory: () -> T) {
        factories[forType] = factory
    }

    @Suppress("UNCHECKED_CAST")
    override fun <R : Any> getInstance(forType: Type): R {
        val direct = factories[forType]
        if (direct != null) return direct() as R
        val raw = (forType as? ParameterizedType)?.rawType
        if (raw != null) {
            val rawFactory = factories[raw]
            if (rawFactory != null) return rawFactory() as R
        }
        throw IllegalStateException("Injekt: no binding for $forType")
    }
}

var Injekt: InjektScope = DefaultInjektScope()

inline fun <reified T : Any> InjektScope.register(noinline factory: () -> T) {
    registerFactory(object : FullTypeReference<T>() {}.type, factory)
}

inline fun <reified T : Any> InjektScope.get(): T {
    return getInstance(object : FullTypeReference<T>() {}.type)
}

inline fun <reified T : Any> InjektScope.getOrNull(): T? = runCatching { get<T>() }.getOrNull()

inline fun <reified T : Any> injectLazy(): Lazy<T> = lazy { Injekt.get<T>() }
