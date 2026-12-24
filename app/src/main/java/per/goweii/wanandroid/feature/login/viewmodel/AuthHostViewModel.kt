package per.goweii.wanandroid.feature.login.viewmodel

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import per.goweii.wanandroid.ui.base.BaseViewModel

/**
 * 登录/注册宿主页面与子 Fragment 之间的单向交互指令。
 */
sealed interface AuthHostCommand {
    data object SwitchToLogin : AuthHostCommand
    data object SwitchToRegister : AuthHostCommand
    data class EyeAnim(val close: Boolean) : AuthHostCommand
    data class OnPasswordAuthSuccess(val username: String, val password: String) : AuthHostCommand
}

/**
 * [per.goweii.wanandroid.feature.login.activity.AuthActivity] 宿主共享 ViewModel，
 * 取代旧版子 Fragment 强转持有 `AuthActivity` 引用。
 */
class AuthHostViewModel : BaseViewModel() {

    private val _commands = Channel<AuthHostCommand>(Channel.BUFFERED)
    val commands: Flow<AuthHostCommand> = _commands.receiveAsFlow()

    fun switchToLogin() {
        _commands.trySend(AuthHostCommand.SwitchToLogin)
    }

    fun switchToRegister() {
        _commands.trySend(AuthHostCommand.SwitchToRegister)
    }

    fun doEyeAnim(close: Boolean) {
        _commands.trySend(AuthHostCommand.EyeAnim(close))
    }

    fun notifyPasswordAuthSuccess(username: String, password: String) {
        _commands.trySend(AuthHostCommand.OnPasswordAuthSuccess(username, password))
    }
}
