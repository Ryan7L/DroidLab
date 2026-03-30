package com.ryan.wanandroid.module.main.ui.activity

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.graphics.drawable.toDrawable
import androidx.viewpager.widget.ViewPager
import com.ryan.droidlab.core.adapter.FixedFragmentPagerAdapter
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.permission.PermissionUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.dialog.UpdateDialog
import com.ryan.droidlab.utils.LogUtils
import com.ryan.droidlab.utils.ResUtils
import com.ryan.droidlab.utils.display.DisplayInfoUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.WanApp
import com.ryan.wanandroid.databinding.ActivityMainBinding
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.event.BannerAutoSwitchEnableEvent
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.event.HomeActionBarEvent
import com.ryan.wanandroid.module.explore.ExploreFragment
import com.ryan.wanandroid.module.main.model.AdvertBean
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.model.UpdateBean
import com.ryan.wanandroid.module.main.ui.fragment.MainFragment
import com.ryan.wanandroid.module.main.vm.MainViewModel
import com.ryan.wanandroid.ui.adapter.AdvertDialog
import com.ryan.wanandroid.ui.adapter.CopiedLinkDialog
import com.ryan.wanandroid.ui.adapter.DownloadDialog
import com.ryan.wanandroid.ui.adapter.PasswordDialog
import com.ryan.wanandroid.ui.adapter.PrivacyPolicyDialog
import com.ryan.wanandroid.utils.ADUtils
import com.ryan.wanandroid.utils.AppVersionUtils
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.CopiedTextProcessor
import com.ryan.wanandroid.utils.PredefinedTaskQueue          // ← 修改
import com.ryan.wanandroid.utils.RecommendManager
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.ThemeUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.wanpwd.WanPwdParser
import kotlinx.coroutines.CoroutineScope
import per.goweii.anylayer.Layer
import per.goweii.anylayer.notification.NotificationLayer
import per.goweii.anypermission.RequestListener
import per.goweii.anypermission.RuntimeRequester

open class MainActivity : BaseMvvmActivity() {

    override val vb: ActivityMainBinding by viewBinding(ActivityMainBinding::inflate)
    override val vm: MainViewModel by viewModels()

    companion object {
        private const val REQ_CODE_PERMISSION = 1

        // 任务名称常量，与 initTaskQueue() 中注册的顺序一一对应
        private const val TASK_PRIVACY      = "PrivacyPolicy"
        private const val TASK_UPDATE       = "Update"
        private const val TASK_UPDATE_BETA  = "BetaUpdate"
        private const val TASK_DOWNLOAD     = "Download"
        private const val TASK_POP_UP_AD    = "Advert"
        private const val TASK_PWD          = "WanPwd"
        private const val TASK_COPY         = "CopiedLink"
        private const val TASK_BOOKMARK     = "ReadLater"

        fun start(context: Context) {
            context.startActivity(Intent(context, MainActivity::class.java))
        }
    }

    private lateinit var pageAdapter: FixedFragmentPagerAdapter
    private var runtimeRequester: RuntimeRequester? = null
    private var copiedLinkDialog: CopiedLinkDialog? = null
    private var passwordDialog: PasswordDialog? = null

    /** 启动时按序展示弹窗的预定义任务队列 */
    private val taskQueue = PredefinedTaskQueue()

    // ─────────────────────────────────────────────────────────────────────────
    // 生命周期
    // ─────────────────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            LogUtils.d("ThemeUtils", "MainActivity onCreate setNotInstall")
            ThemeUtils.setNotInstall()
        }
    }

    override fun initWindowConfig() {
        super.initWindowConfig()
        window.setBackgroundDrawable(
            ResUtils.getThemeColor(this, R.attr.colorBackground).toDrawable()
        )
    }

    override fun initViews() {
        initViewPager()
        initTaskQueue()
        initCopiedTextProcessor()
        showPrivacyPolicyDialog()
        initBackPressedHandler()
    }

    override fun loadData() {
        vm.getConfig()
        vm.getAdvert()
        vm.update()
        // 延迟 500ms 待页面稳定后再读取稍后阅读数据
        window.decorView.postDelayed({ vm.getReadLaterArticle() }, 500L)
        RecommendManager.getInstance().load()
    }

    override fun onStart() {
        super.onStart()
        // 延迟 500ms 处理剪贴板，避免在 Activity 未完全可见时弹出弹窗
        vb.vp.postDelayed({ CopiedTextProcessor.instance.process() }, 500L)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !ThemeUtils.isWillInstall()) {
            ThemeUtils.updateLauncher(applicationContext, ConfigUtils.getInstance().getThemeName())
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        runtimeRequester?.onActivityResult(requestCode)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> BannerAutoSwitchEnableEvent(false).post()
            MotionEvent.ACTION_UP   -> BannerAutoSwitchEnableEvent(true).post()
        }
        return super.dispatchTouchEvent(ev)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 初始化
    // ─────────────────────────────────────────────────────────────────────────

    private fun initViewPager() {
        vb.vp.offscreenPageLimit = 1
        pageAdapter = FixedFragmentPagerAdapter(supportFragmentManager)
        vb.vp.adapter = pageAdapter
        pageAdapter.setFragmentList(ExploreFragment(), MainFragment.create())
        vb.vp.currentItem = 1
        vb.vp.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}
            override fun onPageSelected(position: Int) { CloseSecondFloorEvent().post() }
            override fun onPageScrollStateChanged(state: Int) {}
        })
    }

    /**
     * 按业务展示顺序向队列注册所有任务并启动。
     * 任务的执行体（runnable）由各自的数据回调或 [initCopiedTextProcessor] 注入。
     */
    private fun initTaskQueue() {
        listOf(
            TASK_PRIVACY,
            TASK_UPDATE,
            TASK_UPDATE_BETA,
            TASK_DOWNLOAD,
            TASK_POP_UP_AD,
            TASK_PWD,
            TASK_COPY,
            TASK_BOOKMARK
        ).forEach { name ->
            taskQueue.append(PredefinedTaskQueue.Task(name))   // ← 修改
        }
        taskQueue.start()                                       // ← 修改
    }

    private fun initBackPressedHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (vb.vp.currentItem == 1) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                } else {
                    vb.vp.currentItem = 1
                }
            }
        })
    }

    /**
     * 注册剪贴板处理器的三类回调：
     * - 链接：弹出链接弹窗，并跳过密码弹窗任务；
     * - 密码：弹出密码弹窗，并跳过链接弹窗任务；
     * - 忽略：两个任务均直接完成。
     */
    private fun initCopiedTextProcessor() {
        CopiedTextProcessor.instance
            .onLink {
                showCopiedLinkDialog(it)
                taskQueue.get(TASK_PWD).complete()             // ← 修改
            }
            .onPwd {
                showWanPwdDialog(it)
                taskQueue.get(TASK_COPY).complete()            // ← 修改
            }
            .onIgnored {
                completeTasks(TASK_COPY, TASK_PWD)
            }
    }

    private fun showPrivacyPolicyDialog() {
        taskQueue.get(TASK_PRIVACY).runnable { completion ->   // ← 修改
            PrivacyPolicyDialog.showIfFirst(this) { completion.complete() }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Observer
    // ─────────────────────────────────────────────────────────────────────────

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)

        vm.appVersionEvent.collectIn(scope){result->
            result.data.onSuccess {
                if (result.isBeta){
                    startBetaUpdate(it)
                }else{
                    startReleaseUpdate(it)
                }
            }.onFailure {
                if (result.isBeta){
                    completeTasks(TASK_UPDATE_BETA, TASK_DOWNLOAD)
                }else{
                    completeTasks(TASK_UPDATE, TASK_UPDATE_BETA, TASK_DOWNLOAD)
                }
            }
        }

        vm.adEvent.collectIn(scope) { result ->
            result.onSuccess { data -> showAd(data) }.onFailure {  completeTasks(TASK_POP_UP_AD) }
        }

        vm.themeState.collectIn(scope) { result ->
            result?.onSuccess { data -> applyActionBarConfig(data) }
        }

        vm.themeFoundEvent.collectIn(scope) {
            applyNewTheme()
        }

        vm.readLaterEvent.collectIn(scope) { result ->
            result.onSuccess { data -> showBookmarkNotification(data) }
                .onFailure { completeTasks(TASK_BOOKMARK) }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 更新
    // ─────────────────────────────────────────────────────────────────────────

    // ─────────────────────────────────────────────────────────────────────────
// 更新
// ─────────────────────────────────────────────────────────────────────────

    /**
     * 启动正式办更新
     *
     * @param data
     */
    private fun startReleaseUpdate(data: UpdateBean) {
        taskQueue.get(TASK_UPDATE).runnable { completion ->
            val shouldForce = AppVersionUtils.shouldForceUpdate(data)
            when {
                shouldForce || AppVersionUtils.shouldUpdate(data) -> {
                    // 正式更新与 Beta 更新互斥，直接跳过 Beta 任务
                    taskQueue.get(TASK_UPDATE_BETA).complete()
                    showUpdateDialog(
                        data = data,
                        isBeta = false,
                        onIgnore = { AppVersionUtils.ignore(it.version_code) },
                        onDismiss = { completeUpdateThenDownload(completion) }
                    )
                }
                !AppVersionUtils.isNewest(data) && UserUtils.getInstance().isLogin() -> {
                    // 当前非最新版且已登录，尝试检查 Beta 更新
                    vm.betaUpdate()
                    completion.complete()
                }
                else -> {
                    completeTasks(TASK_UPDATE_BETA, TASK_DOWNLOAD)
                    completion.complete()
                }
            }
        }
    }

    /**
     * 启动beta版更新
     *
     * @param data
     */
    private fun startBetaUpdate(data: UpdateBean) {
        taskQueue.get(TASK_UPDATE_BETA).runnable { completion ->
            val shouldForce = AppVersionUtils.shouldForceUpdate(data)
            if (shouldForce || AppVersionUtils.shouldUpdateBeta(data)) {
                showUpdateDialog(
                    data = data,
                    isBeta = true,
                    onIgnore = { AppVersionUtils.ignoreBeta(it.version_name, it.version_code) },
                    onDismiss = { completeUpdateThenDownload(completion) }
                )
            } else {
                completion.complete()
                taskQueue.get(TASK_DOWNLOAD).complete()
            }
        }
    }

    /**
     * 开始下载
     *
     * @param url
     * @param urlBackup
     * @param isForce
     */
    private fun startDownload(url: String, urlBackup: String, isForce: Boolean) {
        taskQueue.get(TASK_DOWNLOAD).runnable { completion ->
            runtimeRequester = PermissionUtils.request(
                object : RequestListener {
                    override fun onSuccess() {
                        DownloadDialog.with(this@MainActivity, isForce, url, urlBackup) {
                            completion.complete()
                        }
                    }
                    override fun onFailed() {
                        // 强制更新时持续重试申请权限，否则跳过下载任务
                        if (isForce) startDownload(url, urlBackup, isForce = true)
                        else completion.complete()
                    }
                },
                this,
                REQ_CODE_PERMISSION,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }

// ─────────────────────────────────────────────────────────────────────────
// 工具
// ─────────────────────────────────────────────────────────────────────────

    /**
     * 构建并展示更新弹窗。
     *
     * @param data       更新信息
     * @param isBeta     是否为 Beta 版本更新，true 时会调用 [UpdateDialog.setTest]
     * @param onIgnore   用户点击忽略时的回调，携带版本信息
     * @param onDismiss  弹窗关闭时的回调
     */
    private fun showUpdateDialog(
        data: UpdateBean,
        isBeta: Boolean,
        onIgnore: (UpdateBean) -> Unit,
        onDismiss: () -> Unit,
    ) {
        val shouldForce = AppVersionUtils.shouldForceUpdate(data)
        UpdateDialog.with(this)
            .apply { if (isBeta) setTest(true) }
            .setUrl(data.url).setUrlBackup(data.url_backup)
            .setVersionCode(data.version_code).setVersionName(data.version_name)
            .setForce(shouldForce).setDescription(data.desc).setTime(data.time)
            .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                    startDownload(url, urlBackup, isForce)
                }
                override fun onIgnore(versionName: String, versionCode: Int) {
                    onIgnore(data)
                }
            })
            .setOnDismissListener { onDismiss() }
            .show()
    }

    /**
     * 完成当前更新任务，并在用户未触发下载流程时自动完成下载任务，使队列继续推进。
     *
     * @param completion 当前更新任务的完成句柄
     */
    private fun completeUpdateThenDownload(completion: PredefinedTaskQueue.Completion) {
        completion.complete()
        if (!taskQueue.get(TASK_DOWNLOAD).isRunnable) {
            taskQueue.get(TASK_DOWNLOAD).complete()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 配置 / 主题
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 应用 ActionBar 配置
     *
     * @param configBean
     */
    private fun applyActionBarConfig(configBean: ConfigBean) {
        val event = if (configBean.isEnableAtNow()) {
            HomeActionBarEvent(
                configBean.homeTitle,
                configBean.actionBarBgColor,
                configBean.actionBarBgImageUrl,
                configBean.secondFloorBgImageUrl,
                configBean.secondFloorBgImageBlurPercent
            )
        } else {
            HomeActionBarEvent()
        }
        event.postSticky()
    }

    /**
     * 应用新主题
     *
     */
    private fun applyNewTheme() {
        WanApp.recreate()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 广告
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 显示广告
     *
     * @param advertBean
     */
    private fun showAd(advertBean: AdvertBean) {
        if (!ADUtils.getInstance().shouldShowAD(advertBean)) {
            // 不满足展示条件，直接跳过广告任务
            taskQueue.get(TASK_POP_UP_AD).complete()           // ← 修改
            return
        }
        taskQueue.get(TASK_POP_UP_AD).runnable { completion -> // ← 修改
            AdvertDialog(this).setAdvertBean(advertBean)
                .addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                    override fun onShow(layer: Layer) { ADUtils.getInstance().setAdShown() }
                    override fun onDismiss(layer: Layer) { completion.complete() }
                }).show()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 剪贴板弹窗
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 显示剪贴板弹窗
     *
     * @param link
     */
    private fun showCopiedLinkDialog(link: String) {
        // 链接变更时销毁旧弹窗，保证弹窗内容与当前剪贴板一致
        if (copiedLinkDialog?.link != link) {
            copiedLinkDialog?.dismiss()
            copiedLinkDialog = null
        }
        if (copiedLinkDialog == null) {
            copiedLinkDialog = CopiedLinkDialog(vb.vp, link)
        }

        val task = taskQueue.get(TASK_COPY)                    // ← 修改
        // 队列未完成且该任务未完成时，才通过队列任务驱动弹窗展示
        if (!taskQueue.isCompleted && !task.isCompleted) {     // ← 修改
            task.runnable { completion ->
                copiedLinkDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) { completion.complete() }
                })
                copiedLinkDialog?.show()
            }
        } else {
            // 队列已完成，直接展示弹窗无需回调
            copiedLinkDialog?.show()
        }
    }

    /**
     * 显示 玩口令 弹窗
     *
     * @param parser
     */
    private fun showWanPwdDialog(parser: WanPwdParser) {
        // 密码内容变更时销毁旧弹窗
        if (passwordDialog?.password != parser) {
            passwordDialog?.dismiss()
            passwordDialog = null
        }
        if (passwordDialog == null) {
            passwordDialog = PasswordDialog(this, parser)
        }

        val task = taskQueue.get(TASK_PWD)                     // ← 修改
        if (!taskQueue.isCompleted && !task.isCompleted) {     // ← 修改
            task.runnable { completion ->
                passwordDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) {
                        passwordDialog = null
                        completion.complete()
                    }
                })
                passwordDialog?.show()
            }
        } else {
            passwordDialog?.show()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 稍后阅读
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 显示书签提醒
     *
     * @param readLaterModel
     */
    private fun showBookmarkNotification(readLaterModel: ReadLaterModel) {
        taskQueue.get(TASK_BOOKMARK).runnable { completion ->  // ← 修改
            if (!SettingUtils.getInstance().isShowReadLaterNotification) {
                completion.complete()
                return@runnable
            }
            NotificationLayer(this)
                .setContentView(R.layout.dialog_read_later_notification)
                .addOnBindDataListener { layer ->
                    layer.requireView<View>(R.id.dialog_read_later_notification)
                        .setPadding(0, DisplayInfoUtils.getInstance().statusBarHeight, 0, 0)
                    layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_title).text =
                        getString(R.string.read_on_or_not)
                    layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_desc).text =
                        readLaterModel.title
                }
                .addOnClickToDismissListener(
                    { _, _ -> UrlOpenUtils.with(readLaterModel.link).open(this) },
                    R.id.dialog_read_later_notification_ll_content
                )
                .addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) { completion.complete() }
                }).show()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 工具
    // ─────────────────────────────────────────────────────────────────────────

    /** 批量完成队列中的多个任务，用于异常或不需要展示弹窗时快速跳过 */
    private fun completeTasks(vararg taskNames: String) {
        taskNames.forEach { taskQueue.get(it).complete() }     // ← 修改
    }
}