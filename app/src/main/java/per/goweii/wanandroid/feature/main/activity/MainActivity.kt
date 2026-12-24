package per.goweii.wanandroid.feature.main.activity

import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.viewpager.widget.ViewPager
import per.goweii.wanandroid.base.BaseBindingActivity
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.data.remote.dto.developer.GrayConfigDto
import per.goweii.wanandroid.data.remote.dto.developer.HomePageDto
import per.goweii.wanandroid.di.appContainer
import per.goweii.wanandroid.di.viewModelFactory
import per.goweii.wanandroid.domain.passcode.Passcode
import per.goweii.wanandroid.event.AppEvent
import per.goweii.wanandroid.event.AppEventBus
import per.goweii.wanandroid.ext.applySystemBarsPadding
import per.goweii.wanandroid.ext.collectWhenStarted
import per.goweii.wanandroid.R
import per.goweii.wanandroid.runtime.ActivityStackManager
import per.goweii.wanandroid.core.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.core.permission.PermissionUtils
import per.goweii.wanandroid.core.theme.LauncherIconManager
import per.goweii.wanandroid.core.theme.SkinManager
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ui.dialog.UpdateDialog
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.util.LogUtils
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.databinding.ActivityMainBinding
import per.goweii.wanandroid.feature.explore.ExploreFragment
import per.goweii.wanandroid.feature.main.dialog.AdvertDialog
import per.goweii.wanandroid.feature.main.dialog.CopiedLinkDialog
import per.goweii.wanandroid.feature.main.dialog.DownloadDialog
import per.goweii.wanandroid.feature.main.dialog.PasswordDialog
import per.goweii.wanandroid.feature.main.dialog.PrivacyPolicyDialog
import per.goweii.wanandroid.feature.main.fragment.MainFragment
import per.goweii.wanandroid.feature.main.model.AdvertBean
import per.goweii.wanandroid.feature.main.model.ConfigBean
import per.goweii.wanandroid.feature.main.viewmodel.MainStartupEvent
import per.goweii.wanandroid.feature.main.viewmodel.MainViewModel
import per.goweii.wanandroid.utils.ADUtils
import per.goweii.wanandroid.utils.ConfigUtils
import per.goweii.wanandroid.utils.CopiedTextProcessor
import per.goweii.wanandroid.utils.PredefinedTaskQueen
import per.goweii.wanandroid.utils.RecommendManager
import per.goweii.wanandroid.utils.SettingUtils
import per.goweii.wanandroid.utils.UpdateUtils
import per.goweii.wanandroid.utils.UrlOpenUtils

/**
 * 应用主容器 Activity（Kotlin + MVVM + [AppEventBus] + [PredefinedTaskQueen] 启动弹窗编排）。
 */
open class MainActivity :
    BaseBindingActivity<ActivityMainBinding>(ActivityMainBinding::inflate) {

    private val viewModel by viewModels<MainViewModel> {
        viewModelFactory {
            MainViewModel(
                developerConfigRepository = appContainer.developerConfigRepository,
                readLaterRepository = appContainer.readLaterRepository,
                authManager = appContainer.authManager,
            )
        }
    }

    private lateinit var pagerAdapter: FixedFragmentPagerAdapter
    private var copiedLinkDialog: CopiedLinkDialog? = null
    private var passwordDialog: PasswordDialog? = null
    private var readLaterBannerView: View? = null
    private val predefinedTaskQueen = PredefinedTaskQueen()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            LogUtils.d("LauncherIconManager", "MainActivity onCreate setNotInstall")
            LauncherIconManager.installationPending = false
        }
        window.setBackgroundDrawable(ColorDrawable(themeColor(android.R.attr.colorBackground)))
    }

    override fun initView(savedInstanceState: Bundle?) {
        binding.vp.offscreenPageLimit = 1
        pagerAdapter = FixedFragmentPagerAdapter(supportFragmentManager)
        binding.vp.adapter = pagerAdapter
        pagerAdapter.setFragmentList(ExploreFragment(), MainFragment.create())
        binding.vp.currentItem = 1
        binding.vp.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                refreshPageStatusIcons()
                AppEventBus.tryPost(AppEvent.CloseSecondFloor)
            }
        })

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.vp.currentItem == 1) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                } else {
                    binding.vp.currentItem = 1
                }
            }
        })

        predefinedTaskQueen.append(PredefinedTaskQueen.Task(TASK_PRIVACY_POLICY))
        predefinedTaskQueen.append(PredefinedTaskQueen.Task(TASK_UPDATE))
        predefinedTaskQueen.append(PredefinedTaskQueen.Task(TASK_BETA_UPDATE))
        predefinedTaskQueen.append(PredefinedTaskQueen.Task(TASK_DOWNLOAD))
        predefinedTaskQueen.append(PredefinedTaskQueen.Task(TASK_ADVERT))
        predefinedTaskQueen.append(PredefinedTaskQueen.Task(TASK_WAN_PWD))
        predefinedTaskQueen.append(PredefinedTaskQueen.Task(TASK_COPIED_LINK))
        predefinedTaskQueen.append(PredefinedTaskQueen.Task(TASK_READ_LATER))
        predefinedTaskQueen.start()

        initCopiedTextProcessor()
        showPrivacyPolicyDialog()

        viewModel.loadStartupTasks()
        RecommendManager.getInstance().load()
    }

    override fun onResume() {
        super.onResume()
        refreshPageStatusIcons()
    }

    private fun refreshPageStatusIcons() {
        val main = supportFragmentManager.fragments.filterIsInstance<MainFragment>().firstOrNull()
        if (main?.view != null) main.updateStatusIcons() else updateMainStatusIcons(null)
    }

    // 外层 ViewPager 的发现页没有底部 Tab，离屏首页加载完背景时也不能改变它的状态栏。
    fun updateMainStatusIcons(homeDark: Boolean?) {
        val dark = homeDark?.takeIf { binding.vp.currentItem == 1 }
            ?: EdgeToEdgeUtils.isLight(themeColor(R.attr.colorHeaderBackground))
        EdgeToEdgeUtils.setDarkStatusIcons(this, dark)
    }

    override fun observeState() {
        collectWhenStarted(viewModel.startupEvents) { event ->
            when (event) {
                is MainStartupEvent.ConfigLoaded -> applyRemoteConfig(event.homePage, event.grayConfig)
                is MainStartupEvent.AdvertLoaded -> handleAdvert(event.advert)
                is MainStartupEvent.StableUpdateLoaded -> handleStableUpdate(event.version)
                is MainStartupEvent.BetaUpdateLoaded -> handleBetaUpdate(event.version)
                is MainStartupEvent.ReadLaterLoaded -> handleReadLater(event.article)
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> AppEventBus.tryPost(AppEvent.BannerAutoSwitch(false))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> AppEventBus.tryPost(AppEvent.BannerAutoSwitch(true))
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onStart() {
        super.onStart()
        binding.vp.postDelayed({ CopiedTextProcessor.getInstance().process() }, 500L)
    }

    override fun onDestroy() {
        copiedLinkDialog?.dismiss()
        copiedLinkDialog = null
        dismissReadLaterBanner()
        super.onDestroy()
        if (isFinishing && !LauncherIconManager.installationPending) {
            LauncherIconManager.update(applicationContext, SkinManager.current())
        }
    }

    private fun initCopiedTextProcessor() {
        CopiedTextProcessor.getInstance().setProcessCallback(object : CopiedTextProcessor.ProcessCallback {
            override fun isLink(link: String) {
                showCopiedLinkDialog(link)
                predefinedTaskQueen.get(TASK_WAN_PWD).complete()
            }

            override fun isPasscode(passcode: Passcode) {
                showWanPwdDialog(passcode)
                predefinedTaskQueen.get(TASK_COPIED_LINK).complete()
            }

            override fun ignored() {
                predefinedTaskQueen.get(TASK_COPIED_LINK).complete()
                predefinedTaskQueen.get(TASK_WAN_PWD).complete()
            }
        })
    }

    private fun showPrivacyPolicyDialog() {
        predefinedTaskQueen.get(TASK_PRIVACY_POLICY).runnable { completion ->
            PrivacyPolicyDialog.showIfFirst(this) { completion.complete() }
        }
    }

    private fun applyRemoteConfig(homePage: HomePageDto?, grayConfig: GrayConfigDto?) {
        val oldSkin = SkinManager.current()
        val legacyConfig = ConfigBean().apply {
            isGrayFilter = grayConfig?.enable ?: false
            if (homePage != null) {
                enableAtDate = homePage.enableDateRanges
                homeTitle = homePage.homeTitle
                actionBarBgColor = homePage.toolbarBgColor
                actionBarBgImageUrl = homePage.toolbarBgUrl
                secondFloorBgImageUrl = homePage.secondFloorBgUrl
                secondFloorBgImageBlurPercent = homePage.secondFloorBgBlur.toFloat()
            }
        }
        ConfigUtils.getInstance().setConfig(legacyConfig)
        if (oldSkin != SkinManager.current()) {
            ActivityStackManager.recreateAll()
        }
    }

    private fun handleStableUpdate(data: AppVersionDto?) {
        if (data == null) {
            predefinedTaskQueen.get(TASK_UPDATE).complete()
            predefinedTaskQueen.get(TASK_BETA_UPDATE).complete()
            predefinedTaskQueen.get(TASK_DOWNLOAD).complete()
            return
        }
        predefinedTaskQueen.get(TASK_UPDATE).runnable { completion ->
            val updateUtils = UpdateUtils.getInstance()
            val shouldForce = updateUtils.shouldForceUpdate(
                data.forceUpdate,
                data.versionCode,
                data.versionName,
                data.lastForcedCode,
                data.lastForcedName,
            )
            if (shouldForce || updateUtils.shouldUpdate(data.versionCode, data.versionName)) {
                predefinedTaskQueen.get(TASK_BETA_UPDATE).complete()
                UpdateDialog.with(this)
                    .setUrl(data.downloadUrl)
                    .setUrlBackup(data.backupUrl)
                    .setVersionCode(data.versionCode)
                    .setVersionName(data.versionName)
                    .setForce(shouldForce)
                    .setDescription(data.description)
                    .setTime(data.releaseDate)
                    .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                        override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                            download(url, urlBackup, isForce)
                        }

                        override fun onIgnore(versionName: String, versionCode: Int) {
                            updateUtils.ignore(versionCode)
                        }
                    })
                    .setOnDismissListener {
                        completion.complete()
                        val downloadTask = predefinedTaskQueen.get(TASK_DOWNLOAD)
                        if (!downloadTask.isRunnable) {
                            downloadTask.complete()
                        }
                    }
                    .show()
            } else {
                if (!updateUtils.isNewest(data.versionCode, data.versionName) && appContainer.authManager.isLoggedIn) {
                    viewModel.checkBetaUpdate()
                } else {
                    predefinedTaskQueen.get(TASK_BETA_UPDATE).complete()
                    predefinedTaskQueen.get(TASK_DOWNLOAD).complete()
                }
                completion.complete()
            }
        }
    }

    private fun handleBetaUpdate(data: AppVersionDto?) {
        if (data == null) {
            predefinedTaskQueen.get(TASK_BETA_UPDATE).complete()
            predefinedTaskQueen.get(TASK_DOWNLOAD).complete()
            return
        }
        predefinedTaskQueen.get(TASK_BETA_UPDATE).runnable { completion ->
            val updateUtils = UpdateUtils.getInstance()
            val shouldForce = updateUtils.shouldForceUpdate(
                data.forceUpdate,
                data.versionCode,
                data.versionName,
                data.lastForcedCode,
                data.lastForcedName,
            )
            if (shouldForce || updateUtils.shouldUpdateBeta(data.versionCode, data.versionName)) {
                UpdateDialog.with(this)
                    .setTest(true)
                    .setUrl(data.downloadUrl)
                    .setUrlBackup(data.backupUrl)
                    .setVersionCode(data.versionCode)
                    .setVersionName(data.versionName)
                    .setForce(shouldForce)
                    .setDescription(data.description)
                    .setTime(data.releaseDate)
                    .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                        override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                            download(url, urlBackup, isForce)
                        }

                        override fun onIgnore(versionName: String, versionCode: Int) {
                            updateUtils.ignoreBeta(versionName, versionCode)
                        }
                    })
                    .setOnDismissListener {
                        completion.complete()
                        val downloadTask = predefinedTaskQueen.get(TASK_DOWNLOAD)
                        if (!downloadTask.isRunnable) {
                            downloadTask.complete()
                        }
                    }
                    .show()
            } else {
                completion.complete()
                predefinedTaskQueen.get(TASK_DOWNLOAD).complete()
            }
        }
    }

    private fun download(url: String, urlBackup: String, isForce: Boolean) {
        predefinedTaskQueen.get(TASK_DOWNLOAD).runnable { completion ->
            PermissionUtils.requestStorage(this, object : PermissionUtils.PermissionCallback {
                override fun onGranted() {
                    DownloadDialog.with(this@MainActivity, isForce, url, urlBackup) {
                        completion.complete()
                    }
                }

                override fun onDenied() {
                    if (isForce) {
                        download(url, urlBackup, true)
                    } else {
                        completion.complete()
                    }
                }
            })
        }
    }

    private fun handleAdvert(advertDto: AdvertDto?) {
        if (advertDto == null) {
            predefinedTaskQueen.get(TASK_ADVERT).complete()
            return
        }
        val advertBean = advertDto.toLegacyAdvertBean()
        if (!ADUtils.getInstance().shouldShowAD(advertBean)) {
            predefinedTaskQueen.get(TASK_ADVERT).complete()
            return
        }
        predefinedTaskQueen.get(TASK_ADVERT).runnable { completion ->
            val shown = AdvertDialog.show(
                context = this,
                advertBean = advertBean,
                onShow = { ADUtils.getInstance().setAdShown() },
                onDismiss = { completion.complete() },
            )
            if (!shown) {
                completion.complete()
            }
        }
    }

    private fun handleReadLater(readLaterModel: ReadLaterModel?) {
        if (readLaterModel == null) {
            predefinedTaskQueen.get(TASK_READ_LATER).complete()
            return
        }
        predefinedTaskQueen.get(TASK_READ_LATER).runnable { completion ->
            if (!SettingUtils.getInstance().isShowReadLaterNotification) {
                completion.complete()
                return@runnable
            }
            showReadLaterBanner(readLaterModel) {
                completion.complete()
            }
        }
    }

    private fun showReadLaterBanner(
        readLaterModel: ReadLaterModel,
        onDismiss: () -> Unit,
    ) {
        val decorView = window?.decorView as? FrameLayout
        if (decorView == null || isFinishing || isDestroyed) {
            onDismiss()
            return
        }
        dismissReadLaterBanner()

        val banner = LayoutInflater.from(this)
            .inflate(R.layout.dialog_read_later_notification, decorView, false)
        banner.applySystemBarsPadding(top = true, left = true, right = true)
        banner.findViewById<TextView>(R.id.dialog_read_later_notification_tv_title).text =
            getString(R.string.read_on_or_not)
        banner.findViewById<TextView>(R.id.dialog_read_later_notification_tv_desc).text =
            readLaterModel.title

        var finished = false
        val autoDismissRunnable = Runnable {
            if (!finished) {
                finished = true
                banner.animate()
                    .translationY(-banner.height.toFloat().coerceAtLeast(200f))
                    .alpha(0f)
                    .setDuration(220L)
                    .withEndAction {
                        (banner.parent as? ViewGroup)?.removeView(banner)
                        if (readLaterBannerView === banner) {
                            readLaterBannerView = null
                        }
                        onDismiss()
                    }
                    .start()
            }
        }

        banner.findViewById<View>(R.id.dialog_read_later_notification_ll_content).setOnClickListener {
            banner.removeCallbacks(autoDismissRunnable)
            if (!finished) {
                finished = true
                (banner.parent as? ViewGroup)?.removeView(banner)
                if (readLaterBannerView === banner) {
                    readLaterBannerView = null
                }
                UrlOpenUtils.with(readLaterModel.link).open(this)
                onDismiss()
            }
        }

        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL,
        )
        banner.alpha = 0f
        banner.translationY = -120f
        decorView.addView(banner, lp)
        readLaterBannerView = banner
        banner.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(260L)
            .start()
        banner.postDelayed(autoDismissRunnable, 4000L)
    }

    private fun dismissReadLaterBanner() {
        readLaterBannerView?.let { banner ->
            banner.animate().cancel()
            (banner.parent as? ViewGroup)?.removeView(banner)
        }
        readLaterBannerView = null
    }

    private fun showCopiedLinkDialog(link: String) {
        val current = copiedLinkDialog
        if (current != null && current.link != link) {
            current.dismiss()
            copiedLinkDialog = null
        }
        val dialog = copiedLinkDialog ?: CopiedLinkDialog(binding.vp, link).also {
            copiedLinkDialog = it
        }
        if (!predefinedTaskQueen.isCompleted) {
            val task = predefinedTaskQueen.get(TASK_COPIED_LINK)
            if (!task.isCompleted) {
                task.runnable { completion ->
                    dialog.setOnDismissListener {
                        copiedLinkDialog = null
                        completion.complete()
                    }
                    dialog.show()
                }
                return
            }
        }
        dialog.setOnDismissListener { copiedLinkDialog = null }
        dialog.show()
    }

    private fun showWanPwdDialog(passcode: Passcode) {
        val current = passwordDialog
        if (current != null && passcode != current.passcode) {
            current.dismissAllowingStateLoss()
            passwordDialog = null
        }
        if (!predefinedTaskQueen.isCompleted) {
            val task = predefinedTaskQueen.get(TASK_WAN_PWD)
            if (!task.isCompleted) {
                task.runnable { completion ->
                    passwordDialog = PasswordDialog.show(this, passcode) {
                        passwordDialog = null
                        completion.complete()
                    }
                    if (passwordDialog == null) {
                        completion.complete()
                    }
                }
                return
            }
        }
        passwordDialog = PasswordDialog.show(this, passcode) {
            passwordDialog = null
        }
    }

    private fun AdvertDto.toLegacyAdvertBean(): AdvertBean = AdvertBean().apply {
        showMode = when (displayMode) {
            1 -> AdvertBean.ShowMode.ONCE_OF_DAY.name
            2 -> AdvertBean.ShowMode.EVERY_TIME.name
            else -> AdvertBean.ShowMode.DO_NOT_SHOW.name
        }
        showAtDate = showDateRanges
        duration = this@toLegacyAdvertBean.duration.toInt()
        route = this@toLegacyAdvertBean.route
        image = imageUrl
    }

    companion object {
        private const val TASK_PRIVACY_POLICY = "PrivacyPolicy"
        private const val TASK_UPDATE = "Update"
        private const val TASK_BETA_UPDATE = "BetaUpdate"
        private const val TASK_DOWNLOAD = "Download"
        private const val TASK_ADVERT = "Advert"
        private const val TASK_WAN_PWD = "WanPwd"
        private const val TASK_COPIED_LINK = "CopiedLink"
        private const val TASK_READ_LATER = "ReadLater"

        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, MainActivity::class.java))
        }
    }
}
