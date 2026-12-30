package per.goweii.wanandroid.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import per.goweii.wanandroid.core.log.AppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 当前活跃网络的传输类型。
 */
enum class NetworkTransportType {
    WIFI,
    CELLULAR,
    ETHERNET,
    VPN,
    OTHER,
    NONE,
}

/**
 * 网络连接状态快照。
 *
 * @property isConnected 网络是否可用（具备 INTERNET 能力）
 * @property isValidated 系统是否已校验外网连通性（国内部分模拟器/内网环境探测受限时可能为 false）
 * @property transportType 当前传输介质（Wi-Fi / 蜂窝移动 / 以太网 / VPN / 无网络）
 * @property isMetered 是否为按流量计费网络（移动数据或热点，可用于限制大文件离线预加载）
 * @property isVpn 当前网络是否叠加了 VPN 通道
 */
data class NetworkState(
    val isConnected: Boolean = false,
    val isValidated: Boolean = false,
    val transportType: NetworkTransportType = NetworkTransportType.NONE,
    val isMetered: Boolean = false,
    val isVpn: Boolean = false,
) {
    val isWifi: Boolean get() = isConnected && transportType == NetworkTransportType.WIFI
    val isCellular: Boolean get() = isConnected && transportType == NetworkTransportType.CELLULAR

    companion object {
        val Disconnected = NetworkState()
    }
}

/**
 * 应用级网络状态监控管理类（基于 ConnectivityManager DefaultNetworkCallback，适配 minSdk 24+）。
 *
 * 建议作为全局单例持有，在 Application.onCreate() 中调用 [start] 开启监听，
 * 业务层通过 [networkState]（StateFlow）响应式监听断网/重连与网络类型变化，
 * 或通过 [currentState] 同步获取当前网络状态。
 */
class NetworkMonitor(
    context: Context,
) {
    private val connectivityManager =
        requireNotNull(
            androidx.core.content.ContextCompat.getSystemService(
                context.applicationContext,
                ConnectivityManager::class.java,
            ),
        )

    private val isRegistered = AtomicBoolean(false)

    private val _networkState = MutableStateFlow(queryCurrentState())
    val networkState: StateFlow<NetworkState> = _networkState.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshState()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
        ) {
            updateState(resolveState(networkCapabilities))
        }

        override fun onLost(network: Network) {
            // Wi-Fi 切 5G 等场景下，onLost 触发时系统可能已切换到新默认网络，重新查询可避免误报短暂断网
            val activeNetwork = connectivityManager.activeNetwork
            if (activeNetwork == null || activeNetwork == network) {
                updateState(NetworkState.Disconnected)
            } else {
                refreshState()
            }
        }

        override fun onUnavailable() {
            updateState(NetworkState.Disconnected)
        }
    }

    /**
     * 开始监听系统默认网络变化（幂等，重复调用安全）。
     */
    fun start() {
        if (!isRegistered.compareAndSet(false, true)) return
        refreshState()
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        }.onFailure { throwable ->
            isRegistered.set(false)
            AppLogger.e("注册网络监听失败", throwable, tag = TAG)
        }
    }

    /**
     * 停止监听网络变化（通常全局单例无需调用，如在局部作用域使用则应在释放时调用）。
     */
    fun stop() {
        if (!isRegistered.compareAndSet(true, false)) return
        runCatching {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        }.onFailure { throwable ->
            AppLogger.w("注销网络监听失败", throwable, tag = TAG)
        }
    }

    /**
     * 同步获取当前实时网络状态，并刷新 [networkState]。
     */
    fun currentState(): NetworkState = queryCurrentState().also(::updateState)

    fun isConnected(): Boolean = currentState().isConnected

    private fun refreshState() {
        updateState(queryCurrentState())
    }

    private fun updateState(newState: NetworkState) {
        if (_networkState.value != newState) {
            _networkState.value = newState
            AppLogger.d("网络状态变更: $newState", tag = TAG)
        }
    }

    private fun queryCurrentState(): NetworkState {
        val activeNetwork = connectivityManager.activeNetwork ?: return NetworkState.Disconnected
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: return NetworkState.Disconnected
        return resolveState(capabilities)
    }

    private fun resolveState(capabilities: NetworkCapabilities): NetworkState {
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return NetworkState.Disconnected

        val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        val isVpn = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        // 优先反映底层物理传输介质；VPN 叠加在 Wi-Fi/蜂窝之上时通过 isVpn 单独标记
        val transportType = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransportType.ETHERNET
            isVpn -> NetworkTransportType.VPN
            else -> NetworkTransportType.OTHER
        }

        return NetworkState(
            isConnected = true,
            isValidated = isValidated,
            transportType = transportType,
            isMetered = isMetered,
            isVpn = isVpn,
        )
    }

    private companion object {
        const val TAG = "NetworkMonitor"
    }
}
