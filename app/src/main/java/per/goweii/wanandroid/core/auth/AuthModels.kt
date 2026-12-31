package per.goweii.wanandroid.core.auth

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import per.goweii.wanandroid.core.network.error.BusinessException
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.data.remote.dto.wan.CoinInfoDto

/**
 * 本地持久化的用户会话快照。
 *
 * 登录或注册成功后立即写入 [user]，调用 `user/lg/userinfo/json` 刷新后补齐 [coinInfo] 与 [collectCount]。
 */
@Serializable
data class AuthSession(
    val user: AuthDto,
    val coinInfo: CoinInfoDto? = null,
    /** 收藏文章总数；首次登录时默认取 `user.collectIds.size`，刷新 `userinfo` 后以服务端统计为准。 */
    val collectCount: Int = user.collectIds.size,
    /** 会话快照最近一次写入时间戳（毫秒）。 */
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

/**
 * 全局响应式登录状态模型。
 */
sealed interface AuthState {
    /** 未登录 */
    data object LoggedOut : AuthState
    
    /** 已登录，携带当前会话快照 */
    // 仅用于进程内区分登录批次。刷新个人资料时保持不变，同账号重新登录也会更新。
    data class LoggedIn(val session: AuthSession, val generation: Long = 0) : AuthState
}

/** 仅在登录、退出或切换会话时刷新账号页面，普通资料更新不触发重载。 */
internal fun StateFlow<AuthState>.sessionChanges() =
    map { (it as? AuthState.LoggedIn)?.generation }
        .distinctUntilChanged()
        .drop(1)
        .map { it != null }

/**
 * 设备生物识别能力检测结果。
 */
enum class BiometricStatus {
    /** 设备支持强生物识别（如指纹/3D 人脸）且已录入，可直接使用 */
    AVAILABLE,
    
    /** 设备无生物识别硬件 */
    NO_HARDWARE,
    
    /** 生物识别硬件当前不可用 */
    HARDWARE_UNAVAILABLE,
    
    /** 设备支持硬件，但用户尚未在系统设置中录入指纹/生物信息 */
    NONE_ENROLLED,
    
    /** 系统需要安全更新后才支持强生物识别 */
    SECURITY_UPDATE_REQUIRED,
    
    /** 当前系统版本或硬件不支持强生物识别 */
    UNSUPPORTED,
}

/**
 * 生物识别认证失败语义分类，便于上层按场景引导（如重试、降级密码登录、重新开启）。
 */
enum class BiometricFailureReason {
    /** 硬件不可用或未录入生物信息 */
    NOT_AVAILABLE,
    
    /** 本地尚未开启或未保存加密凭证 */
    NOT_ENROLLED_LOCALLY,
    
    /** 用户主动取消或点击了负向按钮（如“使用密码登录”） */
    USER_CANCELED,
    
    /** 多次验证失败触发系统锁定 */
    LOCKOUT,
    
    /** 系统生物信息发生变化（如新增/删除指纹），Android Keystore 密钥已永久失效 */
    KEY_INVALIDATED,
    
    /** 加解密失败或系统返回其他错误 */
    CRYPTO_ERROR,
}

/**
 * 生物识别专用业务异常，可被 `AppResult.Error.throwable` 捕获并精细分支。
 */
class BiometricAuthException(
    val reason: BiometricFailureReason,
    displayMessage: String,
    cause: Throwable? = null,
) : BusinessException(
    displayMessage = displayMessage,
    code = reason.ordinal + BIOMETRIC_ERROR_CODE_OFFSET,
    cause = cause,
) {
    companion object {
        /** 生物识别错误码偏移量：将 [BiometricFailureReason.ordinal] 映射到 `-2000` 起始区间，避免与服务端错误码冲突。 */
        const val BIOMETRIC_ERROR_CODE_OFFSET = -2000
    }
}

/**
 * 系统生物识别弹窗文案配置（仅传给系统 `BiometricPrompt`，不构建自定义 UI）。
 *
 * @param confirmationRequired 为 `false` 时允许人脸等被动生物特征验证通过后直接返回，无需用户二次点按确认。
 */
data class BiometricPromptConfig(
    val title: String,
    val subtitle: String? = null,
    val description: String? = null,
    val negativeButtonText: String = "取消",
    val confirmationRequired: Boolean = false,
) {
    companion object {
        /** 开启生物识别登录时的默认系统弹窗配置。 */
        fun forEnable(): BiometricPromptConfig = BiometricPromptConfig(
            title = "开启生物识别登录",
            subtitle = "验证您的指纹或生物信息以加密保存登录凭证",
            negativeButtonText = "取消",
        )
        
        /** 生物识别快捷登录时的默认系统弹窗配置；传入非空 [username] 时会在副标题展示绑定账号。 */
        fun forLogin(username: String? = null): BiometricPromptConfig = BiometricPromptConfig(
            title = "生物识别登录",
            subtitle = username?.takeIf { it.isNotBlank() }?.let { "正在验证账号：$it" }
                ?: "验证指纹或生物信息以快速登录 WanAndroid",
            negativeButtonText = "使用密码登录",
        )
    }
}

/**
 * 受 Android Keystore 保护的加密凭证负载（仅在内存中瞬时存在，磁盘中始终以 AES-256-GCM 密文存储）。
 */
@Serializable
data class BiometricCredentials(
    val username: String,
    val password: String,
)
