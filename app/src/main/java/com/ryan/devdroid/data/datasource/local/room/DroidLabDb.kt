package com.ryan.devdroid.data.datasource.local.room

import android.annotation.SuppressLint
import android.content.Context
import androidx.room.Room
import com.ryan.devdroid.data.datasource.local.room.DroidLabDb._instance
import com.ryan.devdroid.data.datasource.local.room.DroidLabDb.init
import com.ryan.devdroid.data.datasource.local.room.DroidLabDb.instance

/**
 * Room 数据库全局单例管理类
 *
 * 使用 [@Volatile] + 双重检查锁定（Double-Checked Locking）确保多线程环境下单例安全。
 *
 * 使用方式：
 * 1. 在 Application.onCreate() 中调用 [init] 完成初始化
 * 2. 在业务层（Repository）通过 [instance] 获取数据库实例，进而访问各 DAO
 *
 * 注意：调用 [instance] 前必须先调用 [init]，否则抛出 [IllegalStateException]。
 */
@SuppressLint("StaticFieldLeak")
object DroidLabDb {

    /**
     * [@Volatile] 确保 [_instance] 的写操作对所有线程立即可见，
     * 防止指令重排序导致的半初始化问题。
     */
    @Volatile
    private var _instance: DroidLabRoom? = null

    private lateinit var appContext: Context

    /**
     * 初始化数据库，应在 Application.onCreate() 中调用且仅调用一次。
     * 使用 [applicationContext] 防止 Activity/Fragment 造成内存泄漏。
     *
     * @param context 任意 Context，内部自动转换为 ApplicationContext
     */
    @JvmStatic
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * 获取 Room 数据库单例实例。
     *
     * 使用双重检查锁定：
     * - 第一次检查（无锁）：若已初始化则直接返回，避免每次都进入同步块，提升性能
     * - 第二次检查（加锁）：防止多线程同时通过第一次检查后重复创建实例
     *
     * @throws IllegalStateException 若 [init] 未被调用则抛出此异常
     */
    @JvmStatic
    val instance: DroidLabRoom
        get() {
            check(::appContext.isInitialized) {
                "WanDb 未初始化，请在 Application.onCreate() 中调用 WanDb.init(context)"
            }
            // 第一次检查：无锁快速返回
            return _instance ?: synchronized(this) {
                // 第二次检查：加锁后再次确认，防止重复创建
                _instance ?: buildDatabase().also { _instance = it }
            }
        }

    /**
     * 构建 Room 数据库实例，仅在首次访问时执行一次。
     * 注册所有历史版本的 Migration，确保用户数据不丢失。
     */
    private fun buildDatabase(): DroidLabRoom {
        return Room.databaseBuilder(
            appContext,
            DroidLabRoom::class.java,
            DroidLabRoom.NAME
        )
//            .addMigrations(Migration_1_2())
            .build()
    }
}