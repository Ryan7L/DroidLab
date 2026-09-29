package com.ryan.dev.utils

import android.content.Context
import android.content.SharedPreferences
import com.ryan.dev.common.utils.AppManager
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import androidx.core.content.edit


/**
 * SharedPreferences 工具类
 *
 * 用法：
 *   // 默认 SP
 *   Prefs.default.put("key", "value")
 *   val v = Prefs.default.getString("key")
 *
 *
 *   // 自定义名字的 SP
 *   val sp = Prefs.named("my_config")
 *   sp.put("key", 100)
 *   val n = sp.getInt("key")
 *
 *
 *   // 对象存取（需 @Serializable）
 *   Prefs.default.putObject("user", User("Ryan", 25))
 *   val user = Prefs.default.getObject<User>("user")
 *   val orNull = Prefs.default.getObjectOrNull<User>("user")
 */
class Prefs private constructor(private val sp: SharedPreferences) {

    companion object {

        private val context: Context
            get() = AppManager.app

        private const val DEFAULT_SUFFIX = "_preferences"

        @PublishedApi
        internal val json : Json by lazy { Json { ignoreUnknownKeys = true } }

        private val defaultPrefs: SharedPreferences by lazy {
            context.getSharedPreferences(context.packageName + DEFAULT_SUFFIX, Context.MODE_PRIVATE)
        }

        /** 默认 SharedPreferences */
        @JvmStatic
        val default: Prefs by lazy { Prefs(defaultPrefs) }

        /** 自定义名字的 SharedPreferences */
        @JvmStatic
        fun named(name: String): Prefs =
            Prefs(context.getSharedPreferences(name, Context.MODE_PRIVATE))
    }

    // ==================== 添加 / 修改 ====================

    fun put(key: String, value: String): Prefs = apply { sp.edit { putString(key, value) } }

    fun put(key: String, value: Int): Prefs = apply { sp.edit {putInt(key, value)} }

    fun put(key: String, value: Long): Prefs = apply { sp.edit {putLong(key, value)} }

    fun put(key: String, value: Float): Prefs = apply { sp.edit { putFloat(key, value)} }

    fun put(key: String, value: Boolean): Prefs = apply { sp.edit { putBoolean(key, value)} }

    /** 批量写入 */
    fun putAll(vararg pairs: Pair<String, Any?>): Prefs = apply {
        sp.edit {
            for ((key, value) in pairs) {
                when (value) {
                    null -> remove(key)
                    is String -> putString(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is Boolean -> putBoolean(key, value)
                    else -> throw IllegalArgumentException("Unsupported type: ${value::class.java.name}")
                }
            }
        }
    }

    // ==================== 获取 ====================

    fun getString(key: String, default: String = ""): String =
        sp.getString(key, default) ?: default

    fun getInt(key: String, default: Int = 0): Int = sp.getInt(key, default)

    fun getLong(key: String, default: Long = 0L): Long = sp.getLong(key, default)

    fun getFloat(key: String, default: Float = 0f): Float = sp.getFloat(key, default)

    fun getBoolean(key: String, default: Boolean = false): Boolean = sp.getBoolean(key, default)

    // ==================== 对象存取（Kotlinx Serialization） ====================

    /** 保存对象（需 @Serializable） */
    inline fun <reified T> putObject(key: String, value: T): Prefs =
        putObject(key, value, json.serializersModule.serializer())

    fun <T> putObject(key: String, value: T, serializer: KSerializer<T>): Prefs =
        put(key, json.encodeToString(serializer, value))

    /**
     * 获取对象，未找到或解析失败时返回 [default]
     */
    inline fun <reified T> getObject(key: String, default: T): T =
        getObject(key, default, json.serializersModule.serializer())

    fun <T> getObject(key: String, default: T, serializer: KSerializer<T>): T {
        val raw = sp.getString(key, null) ?: return default
        return runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(default)
    }

    /**
     * 获取对象，未找到或解析失败时返回 null
     */
    inline fun <reified T> getObjectOrNull(key: String): T? =
        getObjectOrNull(key, json.serializersModule.serializer())

    fun <T> getObjectOrNull(key: String, serializer: KSerializer<T>): T? {
        val raw = sp.getString(key, null) ?: return null
        return runCatching { json.decodeFromString(serializer, raw) }.getOrNull()
    }

    // ==================== 删除 / 清空 ====================

    fun remove(key: String): Prefs = apply { sp.edit { remove(key) } }

    fun clear(): Prefs = apply { sp.edit { clear() } }

    // ==================== 其他 ====================

    fun contains(key: String): Boolean = sp.contains(key)

    fun getAll(): Map<String, *> = sp.all
}
