package per.goweii.wanandroid.domain.passcode

import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.domain.activation.ActivationManager
import per.goweii.wanandroid.domain.activation.ActivationResult

/**
 * 口令跳转意图。
 *
 * 领域层只声明「去往哪里」，由应用启动阶段向 [PasscodeNavigator] 注入具体跳转实现，
 * 避免领域层反向依赖具体 Activity / Router。
 */
sealed interface PasscodeTarget {
    /** 打开网页或应用内路由链接 */
    data class Web(val url: String) : PasscodeTarget
    
    /** 打开指定用户主页 */
    data class UserProfile(val userId: Int) : PasscodeTarget
    
    /** 唤起 QQ 联系指定号码 */
    data class QqContact(val qqNumber: String) : PasscodeTarget
    
    /** 打开关于作者页 */
    data object AboutAuthor : PasscodeTarget
    
    /** 打开设置/更新页（亦作为 [Passcode.Unknown] 的版本升级兜底目标） */
    data object Settings : PasscodeTarget
}

/**
 * 口令跳转执行通道（由 App 启动阶段注入）。
 */
object PasscodeNavigator {
    @Volatile
    var navigate: ((PasscodeTarget) -> Unit)? = null
    
    /** 派发一次口令跳转；若尚未注入 [navigate] 处理器则返回 `false`。 */
    fun go(target: PasscodeTarget): Boolean {
        val navigationHandler = navigate ?: return false
        navigationHandler(target)
        return true
    }
}

/**
 * 口令执行结果（UI 层可根据返回的密封结果统一弹多语言 Toast 或复制剪贴板）。
 */
sealed interface PasscodeExecutionResult {
    /** 已成功派发页面/外部应用跳转 */
    data class Navigated(val target: PasscodeTarget) : PasscodeExecutionResult
    
    /** 激活码兑换成功 */
    data object Activated : PasscodeExecutionResult
    
    /** 开发者成功生成激活码口令（由 UI 层执行剪贴板复制与提示） */
    data class ActivationCodeGenerated(
        val targetUserId: String,
        val activationCode: String,
        val passcodeText: String,
    ) : PasscodeExecutionResult
    
    /** 执行失败（携带结构化原因与默认兜底文案） */
    data class Failed(
        val reason: FailureReason,
        val message: String,
    ) : PasscodeExecutionResult
    
    /** 口令执行失败的结构化原因分类。 */
    enum class FailureReason {
        /** 需要登录但当前未登录 */
        NOT_LOGGED_IN,
        
        /** 当前账号无权执行该口令（如非开发者账号触发激活码生成） */
        PERMISSION_DENIED,
        
        /** 口令负载为空或格式非法 */
        INVALID_CONTENT,
        
        /** 激活码校验不通过或与当前账号不匹配 */
        INVALID_ACTIVATION_CODE,
        
        /** [PasscodeNavigator.navigate] 尚未初始化 */
        NAVIGATOR_NOT_CONFIGURED,
    }
}

/**
 * 口令执行器：将解析出的 [Passcode] 派发到导航通道或 [ActivationManager]。
 */
class PasscodeExecutor(
    private val authManager: AuthManager = AuthManager.getInstance(),
    private val activationManager: ActivationManager,
    private val parser: PasscodeParser = PasscodeParser.Default,
    private val navigator: (PasscodeTarget) -> Boolean = PasscodeNavigator::go,
) {
    
    /**
     * 校验负载有效性并执行对应口令动作，返回无 UI 副作用的 [PasscodeExecutionResult]。
     */
    fun execute(passcode: Passcode): PasscodeExecutionResult = when (passcode) {
        is Passcode.WebLink -> {
            if (passcode.url.isBlank()) {
                PasscodeExecutionResult.Failed(
                    PasscodeExecutionResult.FailureReason.INVALID_CONTENT,
                    "网页链接为空",
                )
            } else {
                dispatchNavigation(PasscodeTarget.Web(passcode.url))
            }
        }
        
        is Passcode.UserProfile -> {
            if (!passcode.isValidUserId) {
                PasscodeExecutionResult.Failed(
                    PasscodeExecutionResult.FailureReason.INVALID_CONTENT,
                    "无效的用户 ID",
                )
            } else {
                dispatchNavigation(PasscodeTarget.UserProfile(passcode.userId))
            }
        }
        
        is Passcode.QqContact -> {
            if (passcode.qqNumber.isBlank()) {
                PasscodeExecutionResult.Failed(
                    PasscodeExecutionResult.FailureReason.INVALID_CONTENT,
                    "无效的 QQ 号",
                )
            } else {
                dispatchNavigation(PasscodeTarget.QqContact(passcode.qqNumber))
            }
        }
        
        Passcode.AboutAuthor -> dispatchNavigation(PasscodeTarget.AboutAuthor)
        
        is Passcode.RedeemActivationCode -> executeRedeem(passcode.code)
        
        is Passcode.GenerateActivationCode -> executeGenerate(passcode.targetUserId)
        
        is Passcode.Unknown -> dispatchNavigation(PasscodeTarget.Settings)
    }
    
    private fun executeRedeem(activationCode: String): PasscodeExecutionResult =
        when (activationManager.activate(activationCode)) {
            ActivationResult.Success -> PasscodeExecutionResult.Activated
            ActivationResult.NotLoggedIn -> PasscodeExecutionResult.Failed(
                PasscodeExecutionResult.FailureReason.NOT_LOGGED_IN,
                "请先登录后再使用激活码",
            )
            
            ActivationResult.InvalidCode -> PasscodeExecutionResult.Failed(
                PasscodeExecutionResult.FailureReason.INVALID_ACTIVATION_CODE,
                "激活码无效或与当前账号不匹配",
            )
        }
    
    private fun executeGenerate(targetUserId: String): PasscodeExecutionResult {
        if (!authManager.isLoggedIn) {
            return PasscodeExecutionResult.Failed(
                PasscodeExecutionResult.FailureReason.NOT_LOGGED_IN,
                "请先登录后再使用该功能",
            )
        }
        val configuredDeveloperUserId = parser.config.developerUserId
        if (configuredDeveloperUserId.isBlank() || authManager.userId.toString() != configuredDeveloperUserId) {
            return PasscodeExecutionResult.Failed(
                PasscodeExecutionResult.FailureReason.PERMISSION_DENIED,
                "该功能仅对开发者账号开放",
            )
        }
        val normalizedTargetUserId = targetUserId.trim()
        if (normalizedTargetUserId.isEmpty()) {
            return PasscodeExecutionResult.Failed(
                PasscodeExecutionResult.FailureReason.INVALID_CONTENT,
                "目标用户 ID 不能为空",
            )
        }
        val activationCode = activationManager.generateCode(normalizedTargetUserId)
        val passcodeText =
            parser.format(PasscodeType.ACTIVATION_CODE, activationCode, urlEncode = false)
        return PasscodeExecutionResult.ActivationCodeGenerated(
            targetUserId = normalizedTargetUserId,
            activationCode = activationCode,
            passcodeText = passcodeText,
        )
    }
    
    private fun dispatchNavigation(target: PasscodeTarget): PasscodeExecutionResult =
        if (navigator(target)) {
            PasscodeExecutionResult.Navigated(target)
        } else {
            PasscodeExecutionResult.Failed(
                PasscodeExecutionResult.FailureReason.NAVIGATOR_NOT_CONFIGURED,
                "口令导航通道尚未配置",
            )
        }
}
