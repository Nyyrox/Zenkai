package uy.kohesive.injekt.api

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

interface TypeReference<T> {
    val type: Type
}

abstract class FullTypeReference<T> : TypeReference<T> {
    override val type: Type
        get() {
            val superClass = javaClass.genericSuperclass
            if (superClass is ParameterizedType) {
                return superClass.actualTypeArguments[0]
            }
            return Any::class.java
        }
}

interface InjektFactory {
    fun <R : Any> getInstance(forType: Type): R
}

abstract class InjektScope : InjektFactory {
    abstract fun <T : Any> registerFactory(forType: Type, factory: () -> T)
}
