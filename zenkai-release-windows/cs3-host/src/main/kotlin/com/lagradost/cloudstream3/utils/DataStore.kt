package com.lagradost.cloudstream3.utils

import android.content.Context
import android.content.SharedPreferences
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.utils.AppUtils
import com.lagradost.cloudstream3.utils.AppUtils.tryParseJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class AtomicList<T>(initial: Collection<T> = emptyList()) : ArrayList<T>(initial) {
    val lock = ReentrantLock()
    inline fun <R> withLock(block: () -> R): R = lock.withLock(block)
}

class AtomicMutableList<T>(initial: Collection<T> = emptyList()) : CopyOnWriteArrayList<T>(initial) {
    val lock = ReentrantLock()
    inline fun <R> withLock(block: () -> R): R = lock.withLock(block)
}

object DataStore {
    const val PREFERENCES_NAME = "rebuild_preference"
    private const val PREFS_NAME = "cloudstream_cs3_prefs"

    fun getSharedPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getDefaultSharedPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getFolderName(folder: String, path: String): String =
        if (folder.isBlank()) path else "$folder/$path"

    fun <T> setKey(context: Context, key: String, value: T) {
        val editor = getSharedPrefs(context).edit()
        when (value) {
            null -> editor.remove(key)
            is String -> editor.putString(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            else -> editor.putString(key, AppUtils.toJson(value))
        }
        editor.apply()
    }

    fun <T> setKey(context: Context, folder: String, path: String, value: T) {
        setKey(context, getFolderName(folder, path), value)
    }

    inline fun <reified T : Any> getKey(context: Context, path: String, defVal: T? = null): T? {
        val prefs = getSharedPrefs(context)
        if (!prefs.contains(path)) return defVal
        val all = prefs.all
        val raw = all[path] ?: return defVal
        if (raw is T) return raw
        if (raw is String) {
            return when (T::class) {
                String::class -> raw as T
                Boolean::class -> (raw.toBooleanStrictOrNull() ?: defVal) as? T
                Int::class -> (raw.toIntOrNull() ?: defVal) as? T
                Long::class -> (raw.toLongOrNull() ?: defVal) as? T
                Float::class -> (raw.toFloatOrNull() ?: defVal) as? T
                else -> tryParseJson<T>(raw) ?: defVal
            }
        }
        return defVal
    }

    inline fun <reified T : Any> getKey(
        context: Context,
        folder: String,
        path: String,
        defVal: T? = null
    ): T? = getKey(context, getFolderName(folder, path), defVal)

    fun removeKey(context: Context, path: String) {
        getSharedPrefs(context).edit().remove(path).apply()
    }

    fun removeKey(context: Context, folder: String, path: String) {
        removeKey(context, getFolderName(folder, path))
    }

    fun removeKeys(context: Context, folder: String): Int {
        val prefs = getSharedPrefs(context)
        val prefix = "$folder/"
        val editor = prefs.edit()
        var count = 0
        prefs.all.keys.filter { it.startsWith(prefix) || it == folder }.forEach {
            editor.remove(it)
            count++
        }
        editor.apply()
        return count
    }

    fun containsKey(context: Context, folder: String, path: String): Boolean =
        getSharedPrefs(context).contains(getFolderName(folder, path))

    fun getKeys(context: Context, folder: String): List<String> {
        val prefix = "$folder/"
        return getSharedPrefs(context).all.keys.filter { it.startsWith(prefix) }
    }
}

object DataStoreHelper {
    data class Account(
        val keyIndex: Int = 0,
        val name: String = "Default",
        val customImage: String? = null,
        val defaultImageIndex: Int = 0,
        val lockPin: String? = null
    )

    data class ResumeWatchingResult(
        val name: String = "",
        val url: String = "",
        val apiName: String = "",
        val id: Int? = null,
        val season: Int? = null,
        val episode: Int? = null,
        val parentId: Int? = null,
        val watchPos: Long? = null
    )

    var currentAccount: String = "0"

    fun getSelectedKeyIndex(): Int =
        CloudStreamApp.getKey<Int>("current_account_key", 0) ?: 0

    fun setSelectedKeyIndex(index: Int) {
        currentAccount = index.toString()
        CloudStreamApp.setKey("current_account_key", index)
    }

    fun getAccounts(): Array<Account> {
        val stored = CloudStreamApp.getKey<Array<Account>>("accounts_list")
        return if (stored != null && stored.isNotEmpty()) stored else arrayOf(Account())
    }

    fun setAccounts(accounts: Array<Account>) {
        CloudStreamApp.setKey("accounts_list", accounts)
    }
}

class UiText(private val literal: String = "", private val resId: Int = 0) {
    fun asString(context: Context): String {
        if (literal.isNotEmpty()) return literal
        if (resId != 0) {
            return runCatching { context.getString(resId) }.getOrDefault("")
        }
        return ""
    }

    fun asStringNull(context: Context?): String? {
        if (literal.isNotEmpty()) return literal
        if (resId != 0 && context != null) {
            return runCatching { context.getString(resId) }.getOrNull()
        }
        return null
    }

    companion object {
        fun txt(value: String): UiText = UiText(literal = value)
    }
}

fun txt(value: String): UiText = UiText(literal = value)
fun txt(resId: Int): UiText = UiText(resId = resId)

class Event<T> {
    private val subscribers = CopyOnWriteArrayList<(T) -> Unit>()

    operator fun invoke(value: T) {
        for (subscriber in subscribers) {
            runCatching { subscriber(value) }
        }
    }

    operator fun plusAssign(listener: (T) -> Unit) {
        subscribers.add(listener)
    }

    operator fun minusAssign(listener: (T) -> Unit) {
        subscribers.remove(listener)
    }

    fun clear() {
        subscribers.clear()
    }
}

object Coroutines {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun ioSafe(work: suspend () -> Unit) {
        ioScope.launch {
            runCatching { work() }
        }
    }

    fun <T> ioSafe(arg: T, work: suspend CoroutineScope.(T) -> Unit): Job {
        return ioScope.launch {
            runCatching { work(arg) }
        }
    }

    fun ioWork(work: suspend () -> Unit) = ioScope.launch { work() }

    fun <T> ioWork(arg: T, work: suspend CoroutineScope.(T) -> Unit): Job = ioScope.launch { work(arg) }

    fun ioWorkSafe(work: suspend () -> Unit) = ioSafe(work)

    fun <T> ioWorkSafe(arg: T, work: suspend CoroutineScope.(T) -> Unit): Job = ioSafe(arg, work)

    fun main(work: suspend () -> Unit) {
        mainScope.launch {
            runCatching { work() }
        }
    }

    fun mainWork(work: suspend () -> Unit) = mainScope.launch { work() }

    fun <T> atomicListOf(vararg initial: T): AtomicMutableList<T> = AtomicMutableList(initial.toList())
}
