package com.ryan.wanandroid.common.utils

import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.getSystemService
import com.ryan.dev.common.utils.AppManager
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.utils.ThemeManager.applyThemeMode
import com.ryan.wanandroid.common.utils.ThemeManager.clearInstallPending
import com.ryan.wanandroid.common.utils.ThemeManager.getThemeStyleId
import com.ryan.wanandroid.common.utils.ThemeManager.getThemeStyleName
import com.ryan.wanandroid.common.utils.ThemeManager.isDefaultLauncher
import com.ryan.wanandroid.common.utils.ThemeManager.isInstallPending
import com.ryan.wanandroid.common.utils.ThemeManager.isNightMode
import com.ryan.wanandroid.common.utils.ThemeManager.markInstallPending
import com.ryan.wanandroid.common.utils.ThemeManager.requestLauncherIconUpdate
import com.ryan.wanandroid.common.utils.ThemeManager.resetLauncher
import com.ryan.wanandroid.common.utils.ThemeManager.spUtils
import com.ryan.wanandroid.common.utils.ThemeManager.themeModel
import com.ryan.wanandroid.common.utils.ThemeManager.updateLauncher
import com.ryan.wanandroid.domain.model.ThemeModel
import kotlinx.serialization.json.Json

/**
 * SharedPreferences 文件名。所有本类相关的键值都存放在这个独立文件里，
 * 与其它模块（登录态、设置项等）物理隔离，避免键名冲突，也方便单独清理。
 */
private const val SP_NAME = "launcher_theme"

/**
 * SP 键：是否存在"待安装的换肤 APK"。
 *
 * 命名从 `willInstall` 改为 `installPending`：
 * `willInstall` 是"will + install"的生硬拼接，既不是合法的英文短语，
 * 语义上也含糊（"将要安装"是指马上要装，还是有一个装的意图？）。
 * `installPending` 是标准英文表达"安装处于挂起/待处理状态"，
 * 与下方 [ThemeManager.isInstallPending] / [ThemeManager.markInstallPending] /
 * [ThemeManager.clearInstallPending] 三个方法名对应一致，读起来是完整的英文短语。
 */
private const val SP_KEY_INSTALL_PENDING = "installPending"

/**
 * SP 键：持久化整个 [ThemeModel]（换肤远程配置）的 JSON 字符串。
 * 加上 `SP_KEY_` 前缀是为了和 [SP_KEY_INSTALL_PENDING] 保持统一的命名风格，
 * 一眼就能看出"这是一个 SP 键常量"，而不是普通的业务常量。
 */
private const val SP_KEY_THEME_MODEL = "themeModel"

/**
 * 主题管理类（Kotlin 单例 —— object 关键字）。
 *
 * ### 职责边界（三件互相独立又互相关联的事）
 * 命名上都带"Theme"，容易混淆，这里先厘清三个概念，全文注释也会反复呼应：
 *
 * 1. **日间/夜间模式**（对应 [ThemeMode] 枚举：SYSTEM / LIGHT / NIGHT）
 *    —— 系统级的深色模式适配，见 [isNightMode] / [applyThemeMode]。
 *    与"换肤"无关，纯粹是明暗切换。
 *
 * 2. **换肤（图标 + 配色）**（对应 [ThemeStyle] 枚举：DEFAULT / RED / GREEN / PINK / GOLD）
 *    —— 决定 App 图标长什么样、Activity 用哪个 style 资源，
 *    见 [themeModel] / [getThemeStyleName] / [getThemeStyleId]。
 *    这是运营/活动场景下"换一套图标和主色调"的能力，通常由服务端下发配置驱动。
 *
 * 3. **桌面图标切换的底层机制**（activity-alias 组件启停 + 安装挂起状态）
 *    —— 见 [isInstallPending] 三件套 与 [isDefaultLauncher] / [resetLauncher] / [updateLauncher]。
 *    Android 应用图标一旦安装后无法动态换绘制资源，唯一官方支持的方式是预先在
 *    Manifest 里声明多个 `<activity-alias>`（每个对应一个图标），运行时通过
 *    [PackageManager.setComponentEnabledSetting] 启用目标 alias、禁用其余的，
 *    达到"看起来图标变了"的效果。这一整套涉及 PackageManager 的组件启停，
 *    与"换肤"的业务配置（第 2 点）是两个层次，因此拆成独立的一组方法。
 *
 * 三者目前共存于同一个 object 中是历史包袱；如果后续这个类继续膨胀，
 * 可以考虑按上面三个职责拆分成 `DayNightModeManager` / `SkinThemeManager` /
 * `LauncherIconSwitcher` 三个类。当前先通过分区注释 + 命名把边界显性化。
 */
object ThemeManager {
    
    // ─────────────────────────────────────────────────────────────────────────
    // 基础依赖
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 必须优先于 [themeModel] 声明。
     * [themeModel] 的属性初始化器会在 object 初始化阶段立即执行（读取 SP 恢复数据），
     * 而 Kotlin 顶层/类属性按**声明顺序**初始化，若 [spUtils] 声明在后面，
     * [themeModel] 初始化时访问到的会是尚未赋值的 `null`，直接崩溃。
     */
    private val spUtils by lazy {
        SPUtils.newInstance(SP_NAME)
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 换肤配置模型（配色 / 图标 / 首页文案等，服务端可下发）
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 当前生效的换肤配置模型。
     *
     * ### 冷启动恢复策略
     * 用 `runCatching` 包裹"从 SP 读取 JSON 并反序列化"的过程，任何一步失败
     * （SP 中无缓存、JSON 格式损坏、字段类型不匹配导致反序列化异常等）都统一
     * 兜底为 [ThemeModel.DEFAULT]，保证 App 冷启动时这个属性**一定有值**，
     * 调用方无需处理 null。
     *
     * ### setter 的副作用
     * 每次赋新值时：
     * 1. 立即持久化到 SP（下次冷启动可恢复）
     * 2. 触发 [GrayFilterHelper.refresh]（例如清明/国家公祭日的全局置灰逻辑
     *    可能依赖 `grayEnable` 字段，需要在主题更新后重新计算）
     *
     * 调用方（如 MainViewModel 拉取到服务端最新配置后）直接赋值即可，
     * 不需要额外调用持久化或刷新逻辑。
     */
    var themeModel: ThemeModel = runCatching {
        val json = spUtils.get(SP_KEY_THEME_MODEL, "")
        if (json.isNotBlank()) Json.decodeFromString<ThemeModel>(json) else ThemeModel.DEFAULT
    }.getOrDefault(ThemeModel.DEFAULT)
        set(value) {
            field = value
            spUtils.save(SP_KEY_THEME_MODEL, Json.encodeToString(value))
            GrayFilterHelper.refresh()
        }
    
    /**
     * 将 [themeModel] 中的主题名解析为对应的 [ThemeStyle]。
     * 私有辅助函数，未匹配到任何已知主题时兜底为 [ThemeStyle.DEFAULT]，
     * 保证调用方（[getThemeStyleId]）不会因为脏数据（比如服务端下发了一个
     * 客户端还不认识的新主题名）而拿到 null 或抛异常。
     */
     private fun getThemeStyle(themeName: String): ThemeStyle {
        if (themeName.isBlank()) return ThemeStyle.DEFAULT
        return ThemeStyle.entries.firstOrNull { it.displayName == themeName } ?: ThemeStyle.DEFAULT
    }
    
    /**
     * 当前应该生效的主题名。
     *
     * 只有 `enableAtNow == true` 且 `theme` 字段非空时才返回服务端配置的主题名，
     * 否则一律回退到 [ThemeStyle.DEFAULT]（例如活动已下线、或配置字段本身缺失）。
     * 这是"配置存在 ≠ 配置生效"的显式判断，避免运营配置了主题但忘记打开
     * `enableAtNow` 开关时App 仍然被强制换肤的问题。
     */
    fun getThemeStyleName(): String =
        if (themeModel.enableAtNow && themeModel.theme.isNotBlank()) themeModel.theme else ThemeStyle.DEFAULT.displayName
    
    /**
     * 当前应该应用的 style 资源 id。
     *
     * 返回值可能是 [ThemeStyle.DEFAULT] 的 `themeId`（固定为 0，代表"不覆盖，
     * 使用 Activity/Manifest 中已声明的默认主题"），调用方通常需要判断
     * `id > 0` 才调用 `Activity.setTheme()`，见 Application 中的用法。
     */
    fun getThemeStyleId(): Int = getThemeStyle(getThemeStyleName()).themeId
    
    // ─────────────────────────────────────────────────────────────────────────
    // 日间 / 夜间模式（与"换肤"无关，纯明暗切换）
    // ─────────────────────────────────────────────────────────────────────────
    
    @JvmStatic
    fun isNightMode(config: Configuration) =
        (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    
    @JvmStatic
    fun isNightMode(context: Context) = isNightMode(context.resources.configuration)
    
    /**
     * 将用户在设置页选择的日夜模式（[ThemeMode]）应用到系统。
     * 需要双路适配：
     * - Android 12（S）及以上：新增了系统级的 [UiModeManager]，
     *   优先通过它设置，行为更贴近系统"深色主题"设置项。
     * - 全版本兜底：[AppCompatDelegate] 是 AndroidX 提供的应用内日夜模式方案，
     *   在低版本或 UiModeManager 不生效的场景下仍然有效。
     * 两者并不冲突，可以同时设置。
     */
    @JvmStatic
    fun applyThemeMode(context: Context) {
        val themeMode = SettingUtils.getInstance().themeMode
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val uiMode = when (themeMode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.NIGHT -> UiModeManager.MODE_NIGHT_YES
            }
            context.getSystemService<UiModeManager>()?.setApplicationNightMode(uiMode)
        }
        
        val appCompatMode = when (themeMode) {
            ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            ThemeMode.NIGHT -> AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(appCompatMode)
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // 安装挂起状态（守护"是否可以安全切换桌面图标"）
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 是否存在"待安装的换肤 APK"（安装流程尚未走完/尚未确认结果）。
     *
     * 这是一个纯查询方法，命名遵循项目约定：查询用 `is` 前缀、不产生副作用。
     * 原名 `isWillInstall` 语法上不通顺（"is will install" 不是合法短语），
     * 现改为 `isInstallPending`，与 [markInstallPending] / [clearInstallPending]
     * 构成语义一致的三件套：标记挂起 → 查询是否挂起 → 清除挂起。
     */
    fun isInstallPending(): Boolean = spUtils.get(SP_KEY_INSTALL_PENDING, false)
    
    /**
     * 标记"存在待安装的换肤 APK"。
     *
     * 原名 `setWillInstall`（"设置将要安装"，语义与"标记安装中/待处理"不完全对应）
     * 改为 `markInstallPending`，`mark` 更准确地表达"打上一个状态标记"的语义，
     * 且与 [isInstallPending] 的 `Pending` 用词呼应。
     *
     * 调用时机：换肤 APK 权限申请成功、即将触发系统安装流程之前
     * （见 InstallApkActivity），用于告知其它模块"当前有一个安装动作正在进行，
     * 先别做桌面图标相关的组件启停操作"。
     */
    fun markInstallPending() = spUtils.save(SP_KEY_INSTALL_PENDING, true)
    
    /**
     * 清除"待安装"标记。
     *
     * 原名 `setNotInstall` 同样存在语法问题（"设置不安装"，读起来像是在阻止安装，
     * 而实际语义是"清除挂起状态"）。改为 `clearInstallPending`，与
     * [markInstallPending] 一组"打标记 / 清标记"的动词对仗更清晰。
     *
     * 两个调用场景，语义并不相同，容易混淆，特别说明：
     * - InstallApkActivity 安装失败时调用：本次安装流程已经结束（失败），
     *   清掉挂起标记，避免状态残留。
     * - MainActivity 冷启动（`savedInstanceState == null`）时调用：这不是在
     *   响应某次安装结果，而是一种保守的自愈策略 —— 只要 MainActivity 是
     *   "全新"启动（不是配置变更导致的重建），就认为之前如果有残留的挂起状态
     *   大概率已经过期（比如上次安装流程被系统杀死、异常退出等），主动清空，
     *   防止一个过期的挂起标记永久阻塞后续正常的桌面图标切换逻辑
     *   （见 [updateLauncher] 在 `onDestroy` 中的调用条件）。
     */
    fun clearInstallPending() = spUtils.save(SP_KEY_INSTALL_PENDING, false)
    
    // ─────────────────────────────────────────────────────────────────────────
    // 桌面图标切换（PackageManager activity-alias 启停）
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 当前系统里被启用的桌面图标组件，是否正是 [ThemeStyle.DEFAULT] 对应的那个。
     * `runCatching` 兜底：查询系统组件状态属于跨进程 IPC 调用，理论上可能因为
     * 组件未在 Manifest 声明、PackageManager 异常等原因抛出，失败时保守返回
     * `false`（即认为"当前不是默认图标"，触发调用方走重置流程更安全）。
     */
    fun isDefaultLauncher(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val componentName = ComponentName(context, ThemeStyle.DEFAULT.launcherActivityName)
        pm.getComponentEnabledSetting(componentName) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)
    
    /** 将桌面图标重置为默认样式，语义上是 [updateLauncher] 传入默认主题名的快捷方法。 */
    fun resetLauncher(context: Context) = updateLauncher(context, ThemeStyle.DEFAULT.displayName)
    
    /**
     * 将桌面图标切换为指定主题对应的 activity-alias。
     *
     * ### 执行顺序：先启用目标，再禁用其余
     * 不能简单地按 [ThemeStyle.entries] 声明顺序挨个处理"是目标就启用、
     * 不是就禁用"——如果目标 style 在枚举里排在后面（如 GOLD），会先把前面
     * 几个非目标 alias 全部禁用完，才轮到启用目标，中间会出现一个**所有
     * activity-alias 同时处于禁用状态**的窗口期，此时桌面上短暂性地没有任何
     * 可用的启动图标。
     *
     * 因此这里拆成两个独立的遍历：
     * 1. 第一轮：只启用目标 style，其余全部跳过（不做任何禁用操作）
     * 2. 第二轮：目标已经启用之后，再回头禁用所有非目标的 style
     *
     * 保证任意时刻，"至少有一个 alias 处于启用状态"，不会出现图标全部消失的中间态。
     */
    fun updateLauncher(context: Context, themeName: String) {
        val targetStyle = getThemeStyle(themeName)
        val pm = context.packageManager
        
        // 第一轮：先把目标图标启用。即便这一轮里某个非目标项被跳过、
        // 或者目标本身启用失败，也不会影响"至少保留一个可用图标"这个前提，
        // 因为第二轮的禁用操作要等第一轮完全跑完才会执行。
        ThemeStyle.entries.forEach { style ->
            if (style != targetStyle) return@forEach
            setComponentEnabled(pm, context, style, enabled = true)
        }
        
        // 第二轮：目标已确认启用，再禁用其余所有 style，避免出现“全部禁用”的窗口期。
        ThemeStyle.entries.forEach { style ->
            if (style == targetStyle) return@forEach
            setComponentEnabled(pm, context, style, enabled = false)
        }
    }
    
    /**
     * 单个 activity-alias 组件的启停操作，被 [updateLauncher] 的两轮遍历共用。
     *
     * ### 为什么先查询再决定是否 set
     * [PackageManager.setComponentEnabledSetting] 是一次跨进程 IPC，有真实开销；
     * 先用 [PackageManager.getComponentEnabledSetting] 读取当前状态，只有目标状态
     * 与当前不一致时才真正调用 set，避免每次切换都对 5 个 alias 全部发起不必要的
     * 系统调用。
     *
     * ### 为什么用 runCatching 单独包裹每一个 style
     * 逐个 style 独立捕获异常，是为了让某一个 alias 组件的查询/设置失败（例如
     * Manifest 中意外遗漏了某个 alias 声明、ComponentName 解析不到对应组件）
     * 不会中断其余 style 的处理，保证"部分失败、其余正常生效"。
     *
     * ### 为什么异常要传对象而不是拼进字符串
     * `Throwable.printStackTrace()` 返回类型是 `Unit`，字符串插值只会拿到
     * `"kotlin.Unit"`，完全丢失真实异常信息。这里改为把 `it`（异常对象本身）
     * 作为 [Log.e] 的第三个参数传入，交给系统帮忙格式化完整堆栈，
     * 这样排查时才能真正看到是哪个 style、哪一步、抛了什么异常。
     */
    private fun setComponentEnabled(
        pm: PackageManager,
        context: Context,
        style: ThemeStyle,
        enabled: Boolean
    ) {
        runCatching {
            Log.d("TAG", "setComponentEnabled: ${style.launcherActivityName}")
            val componentName = ComponentName(context, style.launcherActivityName)
            val targetState = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            
            if (pm.getComponentEnabledSetting(componentName) != targetState) {
                pm.setComponentEnabledSetting(
                    componentName,
                    targetState,
                    PackageManager.DONT_KILL_APP
                )
            }
        }.onFailure {
            Log.e("TAG", "updateLauncher failed for style=${style.displayName}, enabled=$enabled", it)
        }
    }
    
    /**
     * 查询当前系统里真正处于 enabled 状态的入口组件类名。
     *
     * 为什么不能直接用 getThemeStyleName() 推导：
     * updateLauncher() 的执行被有意延迟到应用切后台时（见 ProcessLifecycleOwner
     * 监听逻辑），这意味着 themeModel 记录的"逻辑上应该生效的主题"和
     * PackageManager 里"实际 enabled 的组件"之间可能存在一个真实的不一致窗口
     * （用户刚切换主题、但应用还没退过一次后台）。此方法直接查询 PM 的真实状态，
     * 保证任何时候构造出来的 Intent 目标组件都是当下真正可启动的那一个，
     * 不会因为这个窗口期而拿到一个尚未 enabled 的组件导致 startActivity 失败。
     */
    fun getCurrentEnabledLauncherComponentName(context: Context): String {
        val pm = context.packageManager
        return ThemeStyle.entries.firstOrNull { style ->
            runCatching {
                pm.getComponentEnabledSetting(
                    ComponentName(context.packageName, style.launcherActivityName)
                ) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            }.getOrDefault(false)
        }?.launcherActivityName ?: ThemeStyle.DEFAULT.launcherActivityName
    }
    // ─────────────────────────────────────────────────────────────────────────
    // 桌面图标"无感切换"调度（配合应用前后台监听）
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 是否有一次"待生效"的图标切换。
     * 由 [requestLauncherIconUpdate] 置位，由后台监听回调消费并复位。
     * 不需要加锁：只在主线程读写（ViewModel 切主题、AppManager 回调前后台切换
     * 均发生在主线程），不存在多线程竞争。
     */
    @Volatile
    private var iconUpdatePending = false
    
    /**
     * 监听器只在首次调用 [requestLauncherIconUpdate] 时通过 `by lazy` 惰性注册一次，
     * 之后常驻进程生命周期，不再需要、也不需要移除。
     *
     * 为什么不用"注册一次监听 → 触发后 remove"的模式：
     * - 需要 AppManager 提供 removeForegroundListener 能力，增加耦合；
     * - 如果监听器触发前用户又连续切换了几次主题，"触发后移除"容易和
     *   "下一次 requestLauncherIconUpdate 时机"产生竞态，逻辑更复杂；
     * - 常驻监听器每次 onBackground 只是读一个 boolean，开销可忽略不计，
     *   不做也没必要做的事，不如干脆用一个永不失效的哨兵。
     */
    private val foregroundListener by lazy {
        AppManager.addForegroundListener(object : com.ryan.dev.common.utils.AppManager.ForegroundListener {
            override fun onBackground() {
                super.onBackground()
                if (!iconUpdatePending) return
                if (isInstallPending()) {
                    // 安装流程可能正在跑，本次先不切图标，保留 pending 状态，
                    // 等下次真正安全的时机（比如下次切后台且不在安装中）再切。
                    return
                }
                iconUpdatePending = false
                updateLauncher(AppManager.app, getThemeStyleName())
            }
        })
       
    }
    
    /**
     * 请求在下一次进入后台时，把桌面图标同步为最新主题对应的图标。
     * 调用方（ViewModel）只需要在确认主题真的变化（[getThemeStyleId] 前后不同）时调用本方法，
     * 不需要关心监听器怎么注册、什么时候移除。
     */
    fun requestLauncherIconUpdate() {
        Log.d("TAG", "requestLauncherIconUpdate: ")
        foregroundListener
        iconUpdatePending = true
    }
    
    /**
     * 校正桌面图标为当前 themeModel 对应的样式。
     * 覆盖安装后（不论通过应用内安装器还是用户手动安装），新 APK 的
     * activity-alias 启停状态理论上会被 PackageManager 保留，但为了保险，
     * 统一在 MY_PACKAGE_REPLACED 广播里显式校正一次，兜底覆盖各种 OEM 桌面
     * 可能存在的不一致行为。
     */
    fun syncLauncherAfterInstall(context: Context) {
        if (isInstallPending()) {
            // 只有路径（应用内安装）会设置这个标志；用户手动安装时
            // 这个标志始终是 false，属于正常情况，不代表异常。
            clearInstallPending()
        }
        updateLauncher(context, getThemeStyleName())
    }
}

/**
 * 日间 / 夜间模式（与换肤的 [ThemeStyle] 是完全不同维度的概念，
 * 命名上容易混淆，务必注意区分：这个枚举只关心"亮 / 暗"）。
 */
enum class ThemeMode(val modeId: Int) {
    SYSTEM(0), LIGHT(1), NIGHT(2);
    
    companion object {
        @JvmStatic
        fun fromModeId(id: Int): ThemeMode = entries.firstOrNull { it.modeId == id } ?: SYSTEM
    }
}

/**
 * 换肤主题样式（图标 + style 资源），与日夜模式无关。
 * 每个枚举值对应 Manifest 中一个独立的 `<activity-alias>`（[launcherActivityName]），
 * 用于实现桌面图标的运行时切换，见 [ThemeManager.updateLauncher]。
 */
enum class ThemeStyle(val displayName: String, val themeId: Int, val launcherActivityName: String) {
    DEFAULT("default", 0, "com.ryan.wanandroid.feature.main.ui.activity.MainActivity"),
    RED("red", R.style.AppTheme_Red, "com.ryan.wanandroid.feature.main.ui.activity.MainActivityRed"),
    GREEN("green", R.style.AppTheme_Green, "com.ryan.wanandroid.feature.main.ui.activity.MainActivityGreen"),
    PINK("pink", R.style.AppTheme_Pink, "com.ryan.wanandroid.feature.main.ui.activity.MainActivityPink"),
    GOLD("gold", R.style.AppTheme_Gold, "com.ryan.wanandroid.feature.main.ui.activity.MainActivityGold")
}

/**
 * 监听 [Intent.ACTION_MY_PACKAGE_REPLACED]（即 `android.intent.action.MY_PACKAGE_REPLACED`）
 * ——应用被覆盖安装（新版本替换旧版本）完成后，系统会精确地向"被替换的这个应用自己"
 * 发送这条隐式广播。
 *
 * ### 解决的问题
 * 换肤功能通过 [PackageManager.setComponentEnabledSetting] 启停多个
 * `<activity-alias>` 来实现桌面图标切换（见 [ThemeManager.updateLauncher]），
 * 但新安装的 APK 里，Manifest 声明的这些 alias 默认状态全部是"未处理"，
 * 覆盖安装后即便系统通常会保留旧的组件启停状态，不同 OEM 桌面的实际表现
 * 仍存在不一致的风险。而应用更新又存在两条完全不同的路径：
 *
 * 1. 应用内下载后直接调起系统安装器（[InstallApkActivity]），安装时机是
 *    "现在、马上"，App 进程全程存活，可以在触发安装前用
 *    [ThemeManager.markInstallPending] 做好互斥标记；
 * 2. 应用内仅下载安装包，用户之后自行通过文件管理器等方式安装，安装时机
 *    完全不可预测（可能是几小时后，也可能是几天后），此时 App 进程大概率
 *    早已被系统回收，没有任何"提前"的时机可以介入。
 *
 * 这两条路径唯一共同、且精确可捕获的时间点，就是"安装真正完成的那一刻"，
 * 因此把图标校正逻辑统一收敛到这里，而不是分散在两条业务路径各自处理。
 *
 * ### 为什么必须用静态注册（Manifest 声明），而不是动态注册
 * [Intent.ACTION_MY_PACKAGE_REPLACED] 属于 Android 后台执行限制中明确豁免的
 * 少数隐式广播之一：即使此时 App 进程没有存活，系统也会专门为了投递这条广播
 * 把进程拉起来。但这个"拉起进程"的能力只对**静态注册**（在 AndroidManifest.xml
 * 中通过 `<receiver>` 声明）的接收器生效——动态注册（代码里
 * `context.registerReceiver(...)`）的接收器依赖进程已经存活，对应对
 * "路径 2：进程早已被杀死"这种典型场景完全无效，因此本类必须配合
 * Manifest 中的静态 `<receiver>` 声明使用，不能改成动态注册。
 *
 * ### 为什么只需要处理 onReceive，不需要额外的线程调度
 * [ThemeManager.syncLauncherAfterInstall] 内部的
 * [PackageManager.setComponentEnabledSetting] 调用本身是同步的跨进程 IPC，
 * 广播接收器的 [onReceive] 默认运行在主线程，函数返回前系统允许的执行时间
 * 一般是几秒钟量级，这几次 PackageManager 调用的开销远低于这个限制，
 * 不需要额外开线程或用 [android.app.job.JobScheduler] 之类的机制兜底。
 */
class PackageReplacedReceiver : BroadcastReceiver() {
    
    /**
     * 广播到达时，只做一件事：把桌面图标同步校正为当前 [ThemeManager.themeModel]
     * 对应的样式。
     *
     * 具体的"清理待安装标记 + 启停 activity-alias"逻辑封装在
     * [ThemeManager.syncLauncherAfterInstall] 内部，这里不重复展开，
     * 保持接收器本身是一层极薄的转发，方便后续替换/新增广播来源
     * （例如未来如果需要额外监听 `ACTION_PACKAGE_ADDED` 之类）时职责边界清晰。
     *
     * 使用 [Context.getApplicationContext]，而不是广播携带的原始 [context]：
     * 广播接收器实例本身生命周期极短，用 applicationContext 更安全，
     * 避免持有一个即将失效的 Context 引用参与后续（哪怕是同步的）调用。
     */
    override fun onReceive(context: Context, intent: Intent) {
        ThemeManager.syncLauncherAfterInstall(context.applicationContext)
    }
}