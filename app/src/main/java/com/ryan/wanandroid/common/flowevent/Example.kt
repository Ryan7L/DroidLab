package com.ryan.wanandroid.common.flowevent


// ─────────────────────────────────────────────────────────────────────────────
// 具体业务 Bus 实现示例
// ─────────────────────────────────────────────────────────────────────────────

// ══════════════════════════════════════════════════════
// 登录 Bus（普通事件）
// ══════════════════════════════════════════════════════

sealed class LoginEvent : FlowEvent {
    /** 未登录（触发跳转登录页） */
    data object NotLogin : LoginEvent()

    /** Token 过期（携带 HTTP 状态码） */
    data class TokenExpired(val code: Int) : LoginEvent()

    /** 被强制下线（携带原因） */
    data class ForceLogout(val reason: String) : LoginEvent()

    /** 登录成功（携带用户 ID） */
    data class LoginSuccess(val userId: String) : LoginEvent()
}

object LoginEventBus : NormalEventBus<LoginEvent>(tag = "LoginBus") {
    fun notLogin()                     = tryPost(LoginEvent.NotLogin)
    fun tokenExpired(code: Int)        = tryPost(LoginEvent.TokenExpired(code))
    fun forceLogout(reason: String)    = tryPost(LoginEvent.ForceLogout(reason))
    fun loginSuccess(userId: String)   = tryPost(LoginEvent.LoginSuccess(userId))
}


// ══════════════════════════════════════════════════════
// 网络状态 Bus（粘性事件，新订阅者立刻知道当前网络状态）
// ══════════════════════════════════════════════════════

sealed class NetworkEvent : StickyEvent {
    data object Connected    : NetworkEvent()
    data object Disconnected : NetworkEvent()
    data class  Changed(val type: String) : NetworkEvent()
}

object NetworkEventBus : StickyEventBus<NetworkEvent>(tag = "NetworkBus") {
    fun connected()              = tryPost(NetworkEvent.Connected)
    fun disconnected()           = tryPost(NetworkEvent.Disconnected)
    fun changed(type: String)    = tryPost(NetworkEvent.Changed(type))
}


// ══════════════════════════════════════════════════════
// Toast / 全局弹窗 Bus
// ══════════════════════════════════════════════════════

sealed class ToastEvent : FlowEvent {
    data class Show(val message: String, val duration: Int = 0) : ToastEvent()
}

object ToastEventBus : NormalEventBus<ToastEvent>() {
    fun show(message: String, duration: Int = 0) =
        tryPost(ToastEvent.Show(message, duration))
}


// ─────────────────────────────────────────────────────────────────────────────
// 使用示例
// ─────────────────────────────────────────────────────────────────────────────

/*
// ══════════════════════════════════════
// Activity 中订阅
// ══════════════════════════════════════

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 方式一：按具体事件类型订阅（最推荐）
        collectEvent<LoginEvent.NotLogin>(LoginEventBus) {
            startActivity(Intent(this, LoginActivity::class.java))
        }

        collectEvent<LoginEvent.ForceLogout>(LoginEventBus) { event ->
            showDialog("你的账号已在其他设备登录：${event.reason}")
        }

        // 方式二：订阅整个 sealed class，在 when 里处理
        collectOn(LoginEventBus.events) { event ->
            when (event) {
                is LoginEvent.NotLogin       -> navigateToLogin()
                is LoginEvent.TokenExpired   -> refreshToken(event.code)
                is LoginEvent.ForceLogout    -> showForceLogoutDialog(event.reason)
                is LoginEvent.LoginSuccess   -> loadUserInfo(event.userId)
            }
        }

        // 方式三：带条件过滤
        collectOn(LoginEventBus.onWhen<LoginEvent.TokenExpired> { it.code == 401 }) {
            refreshToken(it.code)
        }

        // 方式四：粘性事件订阅（立刻收到最后一条网络状态）
        collectEvent<NetworkEvent.Disconnected>(NetworkEventBus) {
            showNoNetworkBanner()
        }

        // 方式五：使用全局注册表（无需定义 Bus 对象）
        collectGlobalEvent<LoginEvent.NotLogin> {
            navigateToLogin()
        }

        // 方式六：指定生命周期状态（RESUMED 时才收事件）
        collectEvent<ToastEvent.Show>(ToastEventBus, state = Lifecycle.State.RESUMED) {
            Toast.makeText(this, it.message, it.duration).show()
        }
    }
}


// ══════════════════════════════════════
// ViewModel 中订阅
// ══════════════════════════════════════

class MainViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState = _uiState.asStateFlow()

    init {
        // ViewModel 内订阅，跟随 ViewModel 生命周期
        collectEvent<LoginEvent.LoginSuccess>(LoginEventBus) { event ->
            loadUserProfile(event.userId)
        }

        collectEvent<NetworkEvent>(NetworkEventBus) { event ->
            _uiState.update { it.copy(isOnline = event is NetworkEvent.Connected) }
        }

        // 使用 onMap 简化取值
        collectOn(LoginEventBus.onMap<LoginEvent.TokenExpired, Int> { it.code }) { code ->
            handleExpiredCode(code)
        }
    }
}


// ══════════════════════════════════════
// 发送事件（任意位置）
// ══════════════════════════════════════

// 网络拦截器中（非协程）
class AuthInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        when (response.code) {
            401  -> LoginEventBus.tokenExpired(401)
            403  -> LoginEventBus.forceLogout("权限不足")
        }
        return response
    }
}

// 协程中（挂起发送）
suspend fun doLogout() {
    clearLocalData()
    LoginEventBus.post(LoginEvent.ForceLogout("主动退出"))  // 挂起，等待被消费
}

// 使用全局注册表发送
FlowBusRegistry.tryPost(LoginEvent.NotLogin)

// 查询粘性事件最后值（判断当前网络状态）
val isConnected = NetworkEventBus.lastEvent() is NetworkEvent.Connected

// 调试：查看当前订阅者数量
Log.d("Debug", "LoginBus 订阅者数量：${LoginEventBus.subscriberCount}")
*/