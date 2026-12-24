package per.goweii.wanandroid.feature.mine.activity

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.viewModels
import com.daimajia.swipe.SwipeLayout
import per.goweii.wanandroid.base.BaseBindingActivity
import per.goweii.wanandroid.data.remote.dto.developer.DeveloperInfoDto
import per.goweii.wanandroid.di.appContainer
import per.goweii.wanandroid.di.viewModelFactory
import per.goweii.wanandroid.domain.passcode.PasscodeType
import per.goweii.wanandroid.ext.collectWhenStarted
import per.goweii.wanandroid.image.CoilImageLoaderHelper
import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.permission.PermissionUtils
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.AppInfoUtils
import per.goweii.wanandroid.core.util.copyText
import per.goweii.wanandroid.core.util.joinQQGroup
import per.goweii.wanandroid.core.util.openQQChat
import per.goweii.wanandroid.core.util.openWechatQRCode
import per.goweii.wanandroid.core.util.openZFBScan
import per.goweii.wanandroid.core.util.randomLetter
import per.goweii.wanandroid.core.util.bitmap.BitmapUtils
import per.goweii.wanandroid.databinding.ActivityAboutMeBinding
import per.goweii.wanandroid.feature.mine.viewmodel.AboutMeUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.AboutMeViewModel
import per.goweii.wanandroid.utils.ImageLoader
import per.goweii.wanandroid.utils.UrlOpenUtils

/**
 * 关于作者页面（MVVM + [per.goweii.wanandroid.data.repository.DeveloperConfigRepository]）。
 */
class AboutMeActivity :
    BaseBindingActivity<ActivityAboutMeBinding>(ActivityAboutMeBinding::inflate) {

    private val viewModel by viewModels<AboutMeViewModel> {
        viewModelFactory { AboutMeViewModel(appContainer.developerConfigRepository) }
    }

    private var renderedInfo: DeveloperInfoDto? = null

    override fun initView(savedInstanceState: Bundle?) {
        binding.info.llGithub.setOnClickListener {
            UrlOpenUtils.with(binding.info.tvGithub.text.toString())
                .title(binding.info.tvName.text.toString())
                .open(this)
        }
        binding.info.llJianshu.setOnClickListener {
            UrlOpenUtils.with(binding.info.tvJianshu.text.toString())
                .title(binding.info.tvName.text.toString())
                .open(this)
        }
        binding.info.llQq.setOnClickListener { openQQChat() }
        binding.info.llQqGroup.setOnClickListener { openQQGroup() }
        binding.sponsor.pivZfbQrcode.setOnClickListener {
            requestStorageAndSave { info ->
                saveQrcode(info.alipayQrUrl, "${info.name}_zfb_qrcode_") {
                    this.openZFBScan()
                }
            }
        }
        binding.sponsor.pivWxQrcode.setOnClickListener {
            requestStorageAndSave { info ->
                saveQrcode(info.wechatQrUrl, "${info.name}_wx_qrcode_") {
                    this.openWechatQRCode()
                }
            }
        }
        binding.abc.rightView.setOnClickListener {
            val content = getString(R.string.your_friend_orders_you_a_coffee_for_two)
            val key = appContainer.passcodeParser.format(
                PasscodeType.ABOUT_AUTHOR,
                10.randomLetter(),
            )
            copyText(String.format(content, key))
            ToastMaker.showShort(getString(R.string.copied))
        }

        changeVisible(View.INVISIBLE, binding.info.civIcon, binding.info.tvName, binding.info.tvSign)
        changeVisible(
            View.GONE,
            binding.info.llGithub,
            binding.info.llJianshu,
            binding.info.llQq,
            binding.info.llQqGroup,
        )

        viewModel.loadDeveloperInfo()
        val uri = Router.getUriFrom(intent)
        if (uri?.getBooleanQueryParameter("second_floor", false) == true) {
            binding.sl.post {
                binding.sl.open(true, true, SwipeLayout.DragEdge.Bottom)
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
                is AboutMeUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    private fun renderDeveloperInfo(data: DeveloperInfoDto) {
        ImageLoader.image(binding.sponsor.pivZfbQrcode, data.alipayQrUrl)
        ImageLoader.image(binding.sponsor.pivWxQrcode, data.wechatQrUrl)
        CoilImageLoaderHelper.loadBitmap(
            context = this,
            data = data.avatar,
            allowHardware = false,
            onSuccess = {
                if (isFinishing || isDestroyed) return@loadBitmap
                ImageLoader.userIcon(binding.info.civIcon, data.avatar)
                ImageLoader.userBlur(binding.ivBlur, data.avatar)
                binding.ivBlur.alpha = 0f
                binding.ivBlur.post {
                    changeViewAlpha(binding.ivBlur, 0f, 1f, 600L)
                    changeViewSize(binding.ivBlur, 2f, 1f, 1000L)
                }
            },
        )

        val targets = mutableListOf<View>(binding.info.civIcon)
        if (data.name.isNotEmpty()) {
            binding.info.tvName.text = data.name
            targets += binding.info.tvName
        }
        if (data.desc.isNotEmpty()) {
            binding.info.tvSign.text = data.desc
            targets += binding.info.tvSign
        }
        if (data.githubUrl.isNotEmpty()) {
            binding.info.tvGithub.text = data.githubUrl
            targets += binding.info.llGithub
        }
        if (data.jianshuUrl.isNotEmpty()) {
            binding.info.tvJianshu.text = data.jianshuUrl
            targets += binding.info.llJianshu
        }
        if (data.qq.isNotEmpty()) {
            binding.info.tvQq.text = data.qq
            targets += binding.info.llQq
        }
        if (data.qqGroup.isNotEmpty()) {
            binding.info.tvQqGroup.text = data.qqGroup
            targets += binding.info.llQqGroup
        }
        binding.info.civIcon.post {
            changeViewSize(binding.info.civIcon, 0f, 1f, 300L)
            doDelayShowAnim(800L, 60L, targets)
        }
    }

    private fun openQQChat() {
        val info = viewModel.uiState.value.developerInfo ?: return
        if (AppInfoUtils.isAppInstalled(this, AppInfoUtils.PackageName.QQ)) {
            if (this.openQQChat(info.qq)) return
        }
        copyText(info.qq)
        ToastMaker.showShort(getString(R.string.copied))
    }

    private fun openQQGroup() {
        val info = viewModel.uiState.value.developerInfo ?: return
        if (AppInfoUtils.isAppInstalled(this, AppInfoUtils.PackageName.QQ)) {
            if (info.qqGroupKey.isNotEmpty() && this.joinQQGroup(info.qqGroupKey)) {
                return
            }
        }
        copyText(info.qqGroup)
        ToastMaker.showShort(getString(R.string.copied))
    }

    private fun requestStorageAndSave(action: (DeveloperInfoDto) -> Unit) {
        val info = viewModel.uiState.value.developerInfo ?: return
        PermissionUtils.requestStorage(this, object : PermissionUtils.PermissionCallback {
            override fun onGranted() {
                action(info)
            }

            override fun onDenied() = Unit
        })
    }

    private fun saveQrcode(url: String, prefix: String, onSaved: () -> Unit) {
        if (url.isBlank()) return
        CoilImageLoaderHelper.loadBitmap(
            context = this,
            data = url,
            allowHardware = false,
            onSuccess = { bitmap ->
                if (BitmapUtils.saveGallery(bitmap, prefix + System.currentTimeMillis())) {
                    ToastMaker.showShort(getString(R.string.save_successful))
                    onSaved()
                } else {
                    ToastMaker.showShort(getString(R.string.save_failed))
                }
            },
        )
    }

    private fun changeVisible(visible: Int, vararg views: View) {
        views.forEach { it.visibility = visible }
    }

    private fun changeViewSize(target: View, from: Float, to: Float, dur: Long) {
        ValueAnimator.ofFloat(from, to).apply {
            duration = dur
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                target.scaleX = f
                target.scaleY = f
            }
            start()
        }
    }

    private fun changeViewAlpha(target: View, from: Float, to: Float, dur: Long) {
        ObjectAnimator.ofFloat(target, "alpha", from, to).apply {
            duration = dur
            interpolator = DecelerateInterpolator()
            start()
        }
    }

    private fun doDelayShowAnim(dur: Long, delay: Long, targets: List<View>) {
        targets.forEachIndexed { index, target ->
            target.alpha = 0f
            val animatorY = ObjectAnimator.ofFloat(target, "translationY", 100f, 0f).apply {
                duration = dur
            }
            val animatorA = ObjectAnimator.ofFloat(target, "alpha", 0f, 1f).apply {
                duration = (dur * 0.618f).toLong()
            }
            AnimatorSet().apply {
                playTogether(animatorA, animatorY)
                interpolator = DecelerateInterpolator()
                startDelay = delay * index
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        target.visibility = View.VISIBLE
                    }
                })
                start()
            }
        }
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, AboutMeActivity::class.java))
        }
    }
}
