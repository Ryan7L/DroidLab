package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.R
import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.domain.passcode.PasscodeType
import per.goweii.wanandroid.data.remote.dto.developer.DeveloperInfoDto
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import android.view.animation.DecelerateInterpolator
import android.view.View
import android.animation.ValueAnimator
import android.animation.ObjectAnimator
import android.animation.AnimatorSet
import android.animation.AnimatorListenerAdapter
import android.content.Context
import android.animation.Animator
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.doOnLayout
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.permission.PermissionHelper
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.ext.PACKAGE_QQ
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.core.ext.copyText
import per.goweii.wanandroid.core.ext.joinQQGroup
import per.goweii.wanandroid.core.ext.openQQChat
import per.goweii.wanandroid.core.ext.openWechatQRCode
import per.goweii.wanandroid.core.ext.openZFBScan
import per.goweii.wanandroid.core.ext.randomLetter
import per.goweii.wanandroid.databinding.ActivityAboutAuthorBinding
import per.goweii.wanandroid.feature.mine.viewmodel.AboutAuthorUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.AboutAuthorViewModel
import per.goweii.wanandroid.ui.motion.UiMotion

/**
 * 开发者信息页面（M3 设计对齐版：单页整合名片、主页/博客/QQ/反馈邮箱与支付宝/微信赞赏二维码，保留玩口令复制与扫码赞赏功能）。
 */
class AboutAuthorActivity :
    BaseBindingActivity<ActivityAboutAuthorBinding>(ActivityAboutAuthorBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private val viewModel by viewModels<AboutAuthorViewModel> {
        viewModelFactory { AboutAuthorViewModel(appContainer.developerConfigRepository) }
    }

    private var renderedInfo: DeveloperInfoDto? = null

    override fun initView(savedInstanceState: Bundle?) {
        EdgeToEdgeUtils.applyContentInsets(binding.nsv)
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        binding.btnWatchword.setOnClickListener {
            val content = getString(R.string.your_friend_orders_you_a_coffee_for_two)
            val key = appContainer.passcodeParser.format(
                PasscodeType.ABOUT_AUTHOR,
                10.randomLetter(),
            )
            copyText(String.format(content, key))
            ToastMaker.showShort(getString(R.string.copied))
        }

        binding.llGithub.setOnClickListener {
            val url = renderedInfo?.githubUrl.orEmpty()
            if (url.isNotBlank()) {
                UrlOpener.with(url)
                    .title(binding.tvName.text.toString())
                    .forceWeb()
                    .open(this)
            }
        }
        binding.llJianshu.setOnClickListener {
            val url = renderedInfo?.jianshuUrl.orEmpty()
            if (url.isNotBlank()) {
                UrlOpener.with(url)
                    .title(binding.tvName.text.toString())
                    .forceWeb()
                    .open(this)
            }
        }
        binding.llQq.setOnClickListener { openQQChat() }
        binding.llQqGroup.setOnClickListener { openQQGroup() }
        binding.llEmail.setOnClickListener { openOrCopyEmail() }

        binding.pivZfbQrcode.setOnClickListener {
            requestStorageAndSave { info ->
                saveQrcode(info.alipayQrUrl, "${info.name}_zfb_qrcode_") {
                    this.openZFBScan()
                }
            }
        }
        binding.pivWxQrcode.setOnClickListener {
            requestStorageAndSave { info ->
                saveQrcode(info.wechatQrUrl, "${info.name}_wx_qrcode_") {
                    this.openWechatQRCode()
                }
            }
        }

        viewModel.loadDeveloperInfo()

        val uri = Router.getUriFrom(intent)
        if (savedInstanceState == null && uri?.getBooleanQueryParameter("second_floor", false) == true) {
            binding.nsv.doOnLayout {
                val top = binding.cardSponsor.top
                if (UiMotion(this).enabled) binding.nsv.smoothScrollTo(0, top) else binding.nsv.scrollTo(0, top)
            }
        }
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            val info = state.developerInfo
            if (info != null && info != renderedInfo) {
                renderedInfo = info
                renderDeveloperInfo(info)
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is AboutAuthorUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    private fun renderDeveloperInfo(data: DeveloperInfoDto) {
        if (data.avatar.isNotBlank()) {
            binding.ivAvatarPlaceholder.isVisible = false
            ImageLoader.image(binding.civIcon, data.avatar)
        }
        if (data.alipayQrUrl.isNotBlank()) {
            ImageLoader.image(binding.pivZfbQrcode, data.alipayQrUrl)
        }
        if (data.wechatQrUrl.isNotBlank()) {
            ImageLoader.image(binding.pivWxQrcode, data.wechatQrUrl)
        }

        binding.tvName.text = data.name
        binding.tvSign.text = data.desc

        val showGithub = data.githubUrl.isNotEmpty()
        val showJianshu = data.jianshuUrl.isNotEmpty()
        val showQq = data.qq.isNotEmpty()
        val showQqGroup = data.qqGroup.isNotEmpty()

        binding.llGithub.isVisible = showGithub
        binding.tvGithub.text = formatDisplayUrl(data.githubUrl)
        binding.divGithub.isVisible = showGithub

        binding.llJianshu.isVisible = showJianshu
        binding.tvJianshu.text = formatDisplayUrl(data.jianshuUrl)
        binding.divJianshu.isVisible = showJianshu

        binding.llQq.isVisible = showQq
        binding.tvQq.text = data.qq
        binding.divQq.isVisible = showQq

        binding.llQqGroup.isVisible = showQqGroup
        binding.tvQqGroup.text = data.qqGroup
        binding.divQqGroup.isVisible = showQqGroup

        binding.tvEmail.text = data.email.takeIf { it.isNotBlank() }
            ?: getString(R.string.dev_email_pending)
    }

    private fun formatDisplayUrl(url: String): String =
        url.removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .trimEnd('/')

    private fun openOrCopyEmail() {
        val email = renderedInfo?.email?.trim().orEmpty()
        if (email.isEmpty()) {
            ToastMaker.showShort(getString(R.string.dev_email_not_configured))
            return
        }
        val mailIntent = Intent(Intent.ACTION_SENDTO, "mailto:$email".toUri())
        val launched = runCatching {
            startActivity(mailIntent)
            true
        }.getOrDefault(false)
        if (!launched) {
            copyText(email)
            ToastMaker.showShort(getString(R.string.copied))
        }
    }

    private fun openQQChat() {
        val info = viewModel.uiState.value.developerInfo ?: return
        if (AppManager.isAppInstalled(PACKAGE_QQ)) {
            if (this.openQQChat(info.qq)) return
        }
        copyText(info.qq)
        ToastMaker.showShort(getString(R.string.copied))
    }

    private fun openQQGroup() {
        val info = viewModel.uiState.value.developerInfo ?: return
        if (AppManager.isAppInstalled(PACKAGE_QQ)) {
            if (info.qqGroupKey.isNotEmpty() && this.joinQQGroup(info.qqGroupKey)) {
                return
            }
        }
        copyText(info.qqGroup)
        ToastMaker.showShort(getString(R.string.copied))
    }

    private fun requestStorageAndSave(action: (DeveloperInfoDto) -> Unit) {
        val info = viewModel.uiState.value.developerInfo ?: return
        PermissionHelper.requestStorage(this, object : PermissionHelper.PermissionCallback {
            override fun onGranted() {
                action(info)
            }

            override fun onDenied() = Unit
        })
    }

    private fun saveQrcode(url: String, prefix: String, onSaved: () -> Unit) {
        if (url.isBlank()) return
        ImageLoader.loadBitmap(
            context = this,
            data = url,
            allowHardware = false,
            onSuccess = { bitmap ->
                lifecycleScope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        BitmapUtils.saveGallery(bitmap, prefix + System.currentTimeMillis())
                    }
                    if (isFinishing || isDestroyed) return@launch
                    if (saved) {
                        ToastMaker.showShort(getString(R.string.save_successful))
                        onSaved()
                    } else {
                        ToastMaker.showShort(getString(R.string.save_failed))
                    }
                }
            },
        )
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, AboutAuthorActivity::class.java))
        }
    }
}
