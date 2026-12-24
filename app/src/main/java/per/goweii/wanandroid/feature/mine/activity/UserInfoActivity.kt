package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import per.goweii.wanandroid.core.auth.AuthState
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.ActivityUserInfoBinding
import per.goweii.wanandroid.feature.login.activity.AuthActivity
import per.goweii.wanandroid.core.image.ImageLoader

/**
 * 个人资料详情页（Kotlin + MVVM + `AuthManager.authState` 响应式展示）。
 */
class UserInfoActivity :
    BaseBindingActivity<ActivityUserInfoBinding>(ActivityUserInfoBinding::inflate) {

    private var boundUserId: Int = -1

    override fun observeState() {
        collectWhenStarted(appContainer.authManager.authState) { state ->
            when (state) {
                is AuthState.LoggedIn -> {
                    val user = state.session.user
                    if (boundUserId != user.id) {
                        boundUserId = user.id
                        ImageLoader.userIcon(binding.civUserIcon, user.icon)
                        ImageLoader.userBlur(binding.ivBlur, "")
                    }
                    binding.tvUserName.text = user.displayName
                    binding.tvUserId.text = user.id.toString()
                }

                AuthState.LoggedOut -> {
                    AuthActivity.startQuickLogin(this)
                    finish()
                }
            }
        }
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, UserInfoActivity::class.java))
        }
    }
}
