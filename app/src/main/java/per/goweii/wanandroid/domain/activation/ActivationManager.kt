package per.goweii.wanandroid.domain.activation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.app.runtime.AppManager

/**
 * 激活操作结果。
 */
sealed interface ActivationResult {
    /** 激活成功 */
    data object Success : ActivationResult

    /** 当前未登录，无法绑定激活码 */
    data object NotLoggedIn : ActivationResult

    /** 激活码与当前账号不匹配或格式非法 */
    data object InvalidCode : ActivationResult
}

/**
 * 应用激活码管理器（替代原 `CDKeyUtils`）。
 *
 * 与 [AuthManager] 联动：
 * - 未登录时明确拒绝读取与写入激活码（修复原实现未登录返回 `userId = "0"` 的边界隐患）；
 * - 校验激活码时强校验 `record.userId == currentUserId`，切换账号后不会沿用上一账号激活态；
 * - 暴露响应式 [isActivated]，并在登出时自动重置内存态。
 */
class ActivationManager(
    private val authManager: AuthManager,
    private val store: ActivationStore,
    private val codec: ActivationCodeCodec = HmacActivationCodeCodec(),
) {

    private val _isActivated = MutableStateFlow(computeActivatedState())

    /** 当前登录账号是否已激活的响应式状态流。 */
    val isActivated: StateFlow<Boolean> = _isActivated.asStateFlow()

    init {
        authManager.registerLogoutCleaner {
            _isActivated.value = false
        }
    }

    /** 同步检查当前登录账号是否处于已激活状态，同时刷新 [isActivated]。 */
    fun isCurrentUserActivated(): Boolean {
        val activated = computeActivatedState()
        _isActivated.value = activated
        return activated
    }

    /**
     * 为当前登录账号校验并保存激活码。
     *
     * 校验前会规范化输入（去首尾空白并转大写）；未登录或校验失败时不会写入本地存储。
     */
    fun activate(code: String): ActivationResult {
        if (!authManager.isLoggedIn) {
            _isActivated.value = false
            return ActivationResult.NotLoggedIn
        }
        val currentUserId = authManager.userId.toString()
        val normalizedCode = code.trim().uppercase()
        if (!codec.verify(currentUserId, normalizedCode)) {
            return ActivationResult.InvalidCode
        }
        store.save(ActivationRecord(userId = currentUserId, code = normalizedCode))
        _isActivated.value = true
        return ActivationResult.Success
    }

    /** 读取当前登录账号已保存的激活码（未登录或账号不匹配时返回 null）。 */
    fun getSavedCode(): String? {
        if (!authManager.isLoggedIn) return null
        val currentUserId = authManager.userId.toString()
        val record = store.load() ?: return null
        return record.code.takeIf { record.userId == currentUserId }
    }

    /** 为指定用户 ID 生成激活码。 */
    fun generateCode(targetUserId: String): String = codec.generate(targetUserId)

    /** 校验指定用户 ID 与激活码是否匹配。 */
    fun verifyCode(userId: String, code: String): Boolean = codec.verify(userId, code)

    /** 主动同步一次激活态（例如登录成功后或换号后调用）。 */
    fun refreshState() {
        _isActivated.value = computeActivatedState()
    }

    /** 清除本地保存的激活记录。 */
    fun clear() {
        store.clear()
        _isActivated.value = false
    }

    private fun computeActivatedState(): Boolean {
        if (!authManager.isLoggedIn) return false
        val currentUserId = authManager.userId.toString()
        val savedCode = getSavedCode() ?: return false
        return codec.verify(currentUserId, savedCode)
    }

    companion object {
        @Volatile
        private var instance: ActivationManager? = null

        /** 获取全局 [ActivationManager] 单例。 */
        fun getInstance(): ActivationManager = instance ?: synchronized(this) {
            instance ?: ActivationManager(
                authManager = AuthManager.getInstance(),
                store = SharedPrefsActivationStore(AppManager.app),
            ).also { instance = it }
        }
    }
}
