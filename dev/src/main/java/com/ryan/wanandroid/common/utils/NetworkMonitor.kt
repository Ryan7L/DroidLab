package com.ryan.wanandroid.common.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.ryan.wanandroid.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// ─────────────────────────────────────────────
// 网络类型枚举
// 只关心「是什么类型」，不区分 4G/5G 等子类型
// 如需区分 5G，可通过 TelephonyManager 额外判断
// ─────────────────────────────────────────────
enum class NetworkType {
    WIFI,       // 无线局域网（WiFi）
    CELLULAR,   // 移动蜂窝网络（4G / 5G）
    OTHER,      // 其他类型（以太网、VPN、蓝牙网络等）
    NONE        // 无网络连接
}

// ─────────────────────────────────────────────
// 网络状态数据类
// 封装「是否联网」和「当前网络类型」两个维度
// 使用 data class 方便 StateFlow 做 equals 比对，
// 状态未变化时不会触发下游 collect
// ─────────────────────────────────────────────
data class NetworkState(
    val isConnected: Boolean,   // 是否有可用的互联网连接
    val networkType: NetworkType // 当前网络类型
) {
    companion object {
        // 无网络时的默认状态，避免每次都 new 对象
        val DISCONNECTED = NetworkState(
            isConnected = false,
            networkType = NetworkType.NONE
        )
    }
}

// ─────────────────────────────────────────────
// NetworkType 扩展属性：可读的中文标签
// 放在文件顶层，方便 UI 层直接使用
// 例：state.networkType.getLabel(context) → "WiFi"
// ─────────────────────────────────────────────
fun NetworkType.getLabel(context: Context): String = when (this) {
    NetworkType.WIFI     -> "WiFi"
    NetworkType.CELLULAR -> context.getString(R.string.network_cellular)
    NetworkType.OTHER    -> context.getString(R.string.network_other)
    NetworkType.NONE     -> context.getString(R.string.network_none)
}

// ─────────────────────────────────────────────
// NetworkMonitor
//
// 职责：全局监听网络状态变化，通过 StateFlow 对外暴露
// 生命周期：跟随 Application，在 App.onCreate() 注册，
//           App.onTerminate() 注销
//
// 最低支持 API 24，使用 registerDefaultNetworkCallback
// 自动跟随系统「默认网络」切换，无需广播兜底
// ─────────────────────────────────────────────
class NetworkMonitor(context: Context) {

    // ─────────────────────────────────────────
    // ConnectivityManager
    // 系统网络服务，所有网络查询和监听都通过它
    // 使用 Application Context 避免内存泄漏
    // ─────────────────────────────────────────
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    // ─────────────────────────────────────────
    // _networkState：内部可写状态
    //  - 初始值在构造时通过 getCurrentState() 同步获取
    //    确保注册监听前就有正确的初始网络状态
    //  - 只在本类内部修改，外部只读
    //
    // networkState：对外暴露的只读 StateFlow
    //  - UI 层通过 collect 感知变化
    //  - StateFlow 有「粘性」，新订阅者立即收到最新值
    // ─────────────────────────────────────────
    private val _networkState = MutableStateFlow(getCurrentState())
    val networkState: StateFlow<NetworkState> = _networkState.asStateFlow()

    // ─────────────────────────────────────────
    // isConnected：快速判断当前是否联网
    // 适合不需要 Flow 监听、只需一次性判断的场景
    // 例：发起网络请求前的前置检查
    // ─────────────────────────────────────────
    val isConnected: Boolean get() = _networkState.value.isConnected

    // ─────────────────────────────────────────
    // NetworkCallback：网络状态变化的核心回调
    //
    // 触发时机：
    //   onAvailable        → 有新网络可用（开启 WiFi、插网线等）
    //   onLost             → 某个网络断开（关闭 WiFi、信号丢失等）
    //   onCapabilitiesChanged → 网络能力变化（类型切换、带宽变化等）
    //
    // 注意：三个回调都可能在非主线程触发
    //       但 MutableStateFlow.value = xxx 是线程安全的，无需额外处理
    // ─────────────────────────────────────────
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {

        /**
         * 有新网络变为可用时回调
         * 此时网络刚连上，capabilities 可能还未完全就绪
         * 所以不传 capabilities，让 updateState() 重新查询最新状态
         */
        override fun onAvailable(network: Network) {
            updateState()
        }

        /**
         * 某个网络断开时回调
         * 注意：失去一个网络不代表完全断网
         * 例：WiFi 断开时可能自动切换到移动数据
         * 所以调用 updateState() 重新检查当前是否还有其他可用网络
         * 而不是直接设置为 DISCONNECTED
         */
        override fun onLost(network: Network) {
            updateState()
        }

        /**
         * 网络能力发生变化时回调，覆盖场景：
         *   - WiFi ↔ 移动数据 切换
         *   - 连上需要认证的 WiFi（此时 VALIDATED 未通过）
         *   - 网络从「无互联网」变为「有互联网」
         *
         * 直接传入最新的 capabilities 给 updateState()
         * 避免再次调用 getNetworkCapabilities() 多一次系统查询
         */
        override fun onCapabilitiesChanged(
            network: Network,
            capabilities: NetworkCapabilities
        ) {
            updateState(capabilities)
        }
    }

    // ─────────────────────────────────────────
    // register()：开始监听网络变化
    //
    // 使用 registerDefaultNetworkCallback（API 24+）
    // 相比 registerNetworkCallback 的优势：
    //   - 自动跟随系统「默认网络」（Default Network）
    //   - WiFi 和移动数据切换时能正确感知
    //   - 不需要手动构建 NetworkRequest
    //
    // 调用时机：App.onCreate()
    // ─────────────────────────────────────────
    fun register() {
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
    }

    // ─────────────────────────────────────────
    // unregister()：停止监听，释放系统资源
    //
    // 用 runCatching 兜底：
    //   如果 register() 未被调用就直接 unregister()
    //   系统会抛 IllegalArgumentException，runCatching 静默处理
    //
    // 调用时机：App.onTerminate()
    // ─────────────────────────────────────────
    fun unregister() {
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
    }

    // ─────────────────────────────────────────
    // updateState()：更新网络状态到 StateFlow
    //
    // @param capabilities 已有的网络能力对象（来自 onCapabilitiesChanged）
    //                     传入则直接解析，避免重复查询系统
    //                     不传则调用 getCurrentState() 重新查询
    // ─────────────────────────────────────────
    private fun updateState(capabilities: NetworkCapabilities? = null) {
        _networkState.value = capabilities?.toNetworkState() ?: getCurrentState()
    }

    // ─────────────────────────────────────────
    // getCurrentState()：主动查询当前网络状态
    //
    // 流程：
    //   1. activeNetwork → 获取当前默认网络对象（可能为 null）
    //   2. getNetworkCapabilities → 获取该网络的能力描述
    //   3. toNetworkState() → 解析为 NetworkState
    //   4. 任一步骤为 null → 返回 DISCONNECTED
    //
    // 使用场景：
    //   - 构造时获取初始状态
    //   - onAvailable / onLost 回调中重新查询
    // ─────────────────────────────────────────
    private fun getCurrentState(): NetworkState {
        val capabilities = connectivityManager.activeNetwork?.let {
            connectivityManager.getNetworkCapabilities(it)
        }
        return capabilities?.toNetworkState() ?: NetworkState.DISCONNECTED
    }

    // ─────────────────────────────────────────
    // NetworkCapabilities.toNetworkState()：解析网络能力
    //
    // 两个必要条件缺一不可：
    //
    // 1. NET_CAPABILITY_INTERNET
    //    该网络具备访问互联网的「能力」
    //    但不代表真的能上网（如连上路由器但路由器断网）
    //
    // 2. NET_CAPABILITY_VALIDATED（API 23+，minSdk 24 满足）
    //    系统已验证该网络「确实能访问互联网」
    //    通过向 connectivitycheck.gstatic.com 发送探测请求验证
    //    过滤掉：需要 Portal 认证的酒店 WiFi、局域网无外网等情况
    //
    // 网络类型判断优先级：WiFi > 移动数据 > 其他
    // 使用 when 而非 if-else，方便后续扩展（如 VPN、以太网单独处理）
    // ─────────────────────────────────────────
    private fun NetworkCapabilities.toNetworkState(): NetworkState {
        val isOnline = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        // 虽然有网络连接，但未通过互联网验证（如 Portal 认证 WiFi）
        if (!isOnline) return NetworkState.DISCONNECTED

        val type = when {
            hasTransport(NetworkCapabilities.TRANSPORT_WIFI)     -> NetworkType.WIFI
            hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
            else -> NetworkType.OTHER  // 以太网 / VPN / 蓝牙网络等
        }

        return NetworkState(isConnected = true, networkType = type)
    }
}