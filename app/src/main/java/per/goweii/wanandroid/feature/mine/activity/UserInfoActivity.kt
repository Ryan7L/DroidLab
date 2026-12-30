package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import android.content.Context
import per.goweii.wanandroid.core.auth.AuthState
import android.content.Intent
import android.os.Bundle
import androidx.core.view.isVisible
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.databinding.ActivityUserInfoBinding
import per.goweii.wanandroid.feature.login.activity.AuthActivity
import per.goweii.wanandroid.ui.toast.ToastMaker

/**
 * 个人资料详情页（M3 设计对齐版：居中头像与相机角标 + 公开资料/账号信息分组卡片 + 底部保存按钮；
 * 接口暂不支持的编辑类入口点击弹出 Toast 提示，保留点击复制 UID 能力）。
 */
class UserInfoActivity :
    BaseBindingActivity<ActivityUserInfoBinding>(ActivityUserInfoBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private var boundUserId: Int = -1

    override fun initView(savedInstanceState: Bundle?) {
        EdgeToEdgeUtils.applyContentInsets(binding.nsv)
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        binding.flAvatar.setOnClickListener {
            ToastMaker.showShort(getString(R.string.userinfo_unsupported_avatar))
        }
        binding.tvAvatarHint.setOnClickListener {
            copyUserId()
        }

        val showEditUnsupported: (android.view.View) -> Unit = {
            ToastMaker.showShort(getString(R.string.userinfo_unsupported_edit))
        }
        binding.llNickname.setOnClickListener(showEditUnsupported)
        binding.llBio.setOnClickListener(showEditUnsupported)
        binding.llTechStack.setOnClickListener(showEditUnsupported)
        binding.btnSave.setOnClickListener(showEditUnsupported)

        binding.llEmail.setOnClickListener {
            ToastMaker.showShort(getString(R.string.userinfo_unsupported_email))
        }
        binding.llGithub.setOnClickListener {
            ToastMaker.showShort(getString(R.string.userinfo_unsupported_github))
        }
        binding.llChangePwd.setOnClickListener {
            ToastMaker.showShort(getString(R.string.userinfo_unsupported_pwd))
        }
        binding.llUserId.setOnClickListener {
            copyUserId()
        }
    }

    override fun observeState() {
        collectWhenStarted(appContainer.authManager.authState) { state ->
            when (state) {
                is AuthState.LoggedIn -> {
                    val user = state.session.user
                    if (boundUserId != user.id) {
                        boundUserId = user.id
                        if (user.icon.isNotBlank()) {
                            binding.ivAvatarPlaceholder.isVisible = false
                            ImageLoader.userIcon(binding.civUserIcon, user.icon)
                        } else {
                            binding.ivAvatarPlaceholder.isVisible = true
                            binding.civUserIcon.setImageDrawable(null)
                        }
                    }

                    binding.tvAvatarHint.text = getString(R.string.userinfo_avatar_hint_fmt, user.id)
                    binding.tvNickname.text = user.displayName
                    binding.tvUserId.text = user.id.toString()

                    val hasEmail = user.email.isNotBlank()
                    binding.tvRowEmail.text = if (hasEmail) {
                        user.email
                    } else {
                        getString(R.string.userinfo_unbound)
                    }
                    binding.tvRowEmail.setTextColor(
                        themeColor(
                            if (hasEmail) {
                                com.google.android.material.R.attr.colorOnSurface
                            } else {
                                com.google.android.material.R.attr.colorOnSurfaceVariant
                            },
                        ),
                    )
                }

                AuthState.LoggedOut -> {
                    AuthActivity.startQuickLogin(this)
                    finish()
                }
            }
        }
    }

    private fun copyUserId() {
        val idText = binding.tvUserId.text?.toString().orEmpty()
        if (idText.isNotBlank()) {
            copyText(idText)
            ToastMaker.showShort(getString(R.string.copied))
        }
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, UserInfoActivity::class.java))
        }
    }
}
