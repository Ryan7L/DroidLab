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
import com.ryan.wanandroid.module.main.dialog.AdvertDialog
import com.ryan.wanandroid.module.main.dialog.CopiedLinkDialog
import com.ryan.wanandroid.module.main.dialog.DownloadDialog
import com.ryan.wanandroid.module.main.dialog.PasswordDialog
import com.ryan.wanandroid.module.main.dialog.PrivacyPolicyDialog
import com.ryan.wanandroid.module.main.model.AdvertBean
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.model.UpdateBean
import com.ryan.wanandroid.module.main.ui.fragment.MainFragment
import com.ryan.wanandroid.module.main.vm.MainViewModel
import com.ryan.wanandroid.utils.ADUtils
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.CopiedTextProcessor
import com.ryan.wanandroid.utils.PredefinedTaskQueen
import com.ryan.wanandroid.utils.RecommendManager
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.ThemeUtils
import com.ryan.wanandroid.utils.UpdateUtils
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

        private const val TASK_PRIVACY = "PrivacyPolicy"
        private const val TASK_UPDATE        = "Update"
        private const val TASK_UPDATE_BETA    = "BetaUpdate"
        private const val TASK_DOWNLOAD      = "Download"
        private const val TASK_POP_UP_AD        = "Advert"
        private const val TASK_PWD        = "WanPwd"
        private const val TASK_COPY    = "CopiedLink"
        private const val TASK_BOOKMARK     = "ReadLater"

        fun start(context: Context) {
            context.startActivity(Intent(context, MainActivity::class.java))
        }
    }

    private lateinit var mPagerAdapter: FixedFragmentPagerAdapter
    private var mRuntimeRequester: RuntimeRequester? = null
    private var mCopiedLinkDialog: CopiedLinkDialog? = null
    private var mPasswordDialog: PasswordDialog? = null

    private val mPredefinedTaskQueen = PredefinedTaskQueen()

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
        vb.vp.postDelayed({ CopiedTextProcessor.getInstance().process() }, 500L)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !ThemeUtils.isWillInstall()) {
            ThemeUtils.updateLauncher(applicationContext, ConfigUtils.getInstance().getThemeName())
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        mRuntimeRequester?.onActivityResult(requestCode)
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
        mPagerAdapter = FixedFragmentPagerAdapter(supportFragmentManager)
        vb.vp.adapter = mPagerAdapter
        mPagerAdapter.setFragmentList(ExploreFragment(), MainFragment.create())
        vb.vp.currentItem = 1
        vb.vp.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}
            override fun onPageSelected(position: Int) { CloseSecondFloorEvent().post() }
            override fun onPageScrollStateChanged(state: Int) {}
        })
    }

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
            mPredefinedTaskQueen.append(PredefinedTaskQueen.Task(name))
        }
        mPredefinedTaskQueen.start()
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

    private fun initCopiedTextProcessor() {
        CopiedTextProcessor.getInstance()
            .setProcessCallback(object : CopiedTextProcessor.ProcessCallback {
                override fun isLink(link: String) {
                    showCopiedLinkDialog(link)
                    mPredefinedTaskQueen.get(TASK_PWD).complete()
                }

                override fun isWanPwd(pwd: WanPwdParser) {
                    showWanPwdDialog(pwd)
                    mPredefinedTaskQueen.get(TASK_COPY).complete()
                }

                override fun ignored() {
                    completeTasks(TASK_COPY, TASK_PWD)
                }
            })
    }

    private fun showPrivacyPolicyDialog() {
        mPredefinedTaskQueen.get(TASK_PRIVACY).runnable { completion ->
            PrivacyPolicyDialog.showIfFirst(this) { completion.complete() }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Observer
    // ─────────────────────────────────────────────────────────────────────────

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)

        vm.updateEvent.collectIn(scope) { result ->
            result
                .onSuccess { data -> updateSuccess(data) }
                .onFailure { updateFailed() }
        }

        vm.betaUpdateEvent.collectIn(scope) { result ->
            result
                .onSuccess { data -> betaUpdateSuccess(data) }
                .onFailure { betaUpdateFailed() }
        }

        vm.adEvent.collectIn(scope) { result ->
            result
                .onSuccess { data -> getAdvertSuccess(data) }
                .onFailure { getAdvertFailed() }
        }

        vm.configState.collectIn(scope) { result ->
            result?.onSuccess { data -> getConfigSuccess(data) }
        }

        vm.themeFoundEvent.collectIn(scope) {
            newThemeFounded()
        }

        vm.readLaterEvent.collectIn(scope) { result ->
            result
                .onSuccess { data -> getReadLaterArticleSuccess(data) }
                .onFailure { getReadLaterArticleFailed() }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 更新
    // ─────────────────────────────────────────────────────────────────────────

    private fun updateSuccess(data: UpdateBean) {
        mPredefinedTaskQueen.get(TASK_UPDATE).runnable { completion ->
            val shouldForce = UpdateUtils.getInstance().shouldForceUpdate(data)
            if (shouldForce || UpdateUtils.getInstance().shouldUpdate(data)) {
                mPredefinedTaskQueen.get(TASK_UPDATE_BETA).complete()
                UpdateDialog.with(this)
                    .setUrl(data.url)
                    .setUrlBackup(data.url_backup)
                    .setVersionCode(data.version_code)
                    .setVersionName(data.version_name)
                    .setForce(shouldForce)
                    .setDescription(data.desc)
                    .setTime(data.time)
                    .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                        override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                            download(url, urlBackup, isForce)
                        }
                        override fun onIgnore(versionName: String, versionCode: Int) {
                            UpdateUtils.getInstance().ignore(versionCode)
                        }
                    })
                    .setOnDismissListener {
                        completion.complete()
                        if (!mPredefinedTaskQueen.get(TASK_DOWNLOAD).isRunnable) {
                            mPredefinedTaskQueen.get(TASK_DOWNLOAD).complete()
                        }
                    }
                    .show()
            } else {
                if (!UpdateUtils.getInstance().isNewest(data) && UserUtils.getInstance().isLogin()) {
                    vm.betaUpdate()
                } else {
                    completeTasks(TASK_UPDATE_BETA, TASK_DOWNLOAD)
                }
                completion.complete()
            }
        }
    }

    private fun updateFailed() {
        completeTasks(TASK_UPDATE, TASK_UPDATE_BETA, TASK_DOWNLOAD)
    }

    private fun betaUpdateSuccess(data: UpdateBean) {
        mPredefinedTaskQueen.get(TASK_UPDATE_BETA).runnable { completion ->
            val shouldForce = UpdateUtils.getInstance().shouldForceUpdate(data)
            if (shouldForce || UpdateUtils.getInstance().shouldUpdateBeta(data)) {
                UpdateDialog.with(this)
                    .setTest(true)
                    .setUrl(data.url)
                    .setUrlBackup(data.url_backup)
                    .setVersionCode(data.version_code)
                    .setVersionName(data.version_name)
                    .setForce(shouldForce)
                    .setDescription(data.desc)
                    .setTime(data.time)
                    .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                        override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                            download(url, urlBackup, isForce)
                        }
                        override fun onIgnore(versionName: String, versionCode: Int) {
                            UpdateUtils.getInstance().ignoreBeta(versionName, versionCode)
                        }
                    })
                    .setOnDismissListener {
                        completion.complete()
                        if (!mPredefinedTaskQueen.get(TASK_DOWNLOAD).isRunnable) {
                            mPredefinedTaskQueen.get(TASK_DOWNLOAD).complete()
                        }
                    }
                    .show()
            } else {
                completion.complete()
                mPredefinedTaskQueen.get(TASK_DOWNLOAD).complete()
            }
        }
    }

    private fun betaUpdateFailed() {
        completeTasks(TASK_UPDATE_BETA, TASK_DOWNLOAD)
    }

    private fun download(url: String, urlBackup: String, isForce: Boolean) {
        mPredefinedTaskQueen.get(TASK_DOWNLOAD).runnable { completion ->
            mRuntimeRequester = PermissionUtils.request(
                object : RequestListener {
                    override fun onSuccess() {
                        DownloadDialog.with(this@MainActivity, isForce, url, urlBackup) {
                            completion.complete()
                        }
                    }
                    override fun onFailed() {
                        if (isForce) download(url, urlBackup, true)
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
    // 配置 / 主题
    // ─────────────────────────────────────────────────────────────────────────

    private fun getConfigSuccess(configBean: ConfigBean) {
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

    private fun newThemeFounded() {
        WanApp.recreate()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 广告
    // ─────────────────────────────────────────────────────────────────────────

    private fun getAdvertSuccess(advertBean: AdvertBean) {
        if (!ADUtils.getInstance().shouldShowAD(advertBean)) {
            mPredefinedTaskQueen.get(TASK_POP_UP_AD).complete()
            return
        }
        mPredefinedTaskQueen.get(TASK_POP_UP_AD).runnable { completion ->
            AdvertDialog(this).setAdvertBean(advertBean)
                .addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                    override fun onShow(layer: Layer) { ADUtils.getInstance().setAdShown() }
                    override fun onDismiss(layer: Layer) { completion.complete() }
                })
                .show()
        }
    }

    private fun getAdvertFailed() {
        mPredefinedTaskQueen.get(TASK_POP_UP_AD).complete()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 剪贴板弹窗
    // ─────────────────────────────────────────────────────────────────────────

    private fun showCopiedLinkDialog(link: String) {
        // 链接不同时销毁旧弹窗
        if (mCopiedLinkDialog?.link != link) {
            mCopiedLinkDialog?.dismiss()
            mCopiedLinkDialog = null
        }
        if (mCopiedLinkDialog == null) {
            mCopiedLinkDialog = CopiedLinkDialog(vb.vp, link)
        }

        val task = mPredefinedTaskQueen.get(TASK_COPY)
        if (!mPredefinedTaskQueen.isCompleted && !task.isCompleted) {
            task.runnable { completion ->
                mCopiedLinkDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) { completion.complete() }
                })
                mCopiedLinkDialog?.show()
            }
        } else {
            mCopiedLinkDialog?.show()
        }
    }

    private fun showWanPwdDialog(parser: WanPwdParser) {
        // 密码不同时销毁旧弹窗
        if (mPasswordDialog?.password != parser) {
            mPasswordDialog?.dismiss()
            mPasswordDialog = null
        }
        if (mPasswordDialog == null) {
            mPasswordDialog = PasswordDialog(this, parser)
        }

        val task = mPredefinedTaskQueen.get(TASK_PWD)
        if (!mPredefinedTaskQueen.isCompleted && !task.isCompleted) {
            task.runnable { completion ->
                mPasswordDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) {
                        mPasswordDialog = null
                        completion.complete()
                    }
                })
                mPasswordDialog?.show()
            }
        } else {
            mPasswordDialog?.show()
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 稍后阅读
    // ─────────────────────────────────────────────────────────────────────────

    private fun getReadLaterArticleSuccess(readLaterModel: ReadLaterModel) {
        mPredefinedTaskQueen.get(TASK_BOOKMARK).runnable { completion ->
            if (!SettingUtils.getInstance().isShowReadLaterNotification) {
                completion.complete()
                return@runnable
            }
            NotificationLayer(this)
                .setContentView(R.layout.dialog_read_later_notification)
                .addOnBindDataListener { layer ->
                    layer.requireView<View>(R.id.dialog_read_later_notification)
                        .setPadding(0, DisplayInfoUtils.getInstance().statusBarHeight, 0, 0)
                    layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_title)
                        .text = getString(R.string.read_on_or_not)
                    layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_desc)
                        .text = readLaterModel.title
                }
                .addOnClickToDismissListener(
                    { _, _ -> UrlOpenUtils.with(readLaterModel.link).open(this) },
                    R.id.dialog_read_later_notification_ll_content
                )
                .addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) { completion.complete() }
                })
                .show()
        }
    }

    private fun getReadLaterArticleFailed() {
        mPredefinedTaskQueen.get(TASK_BOOKMARK).complete()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 工具
    // ─────────────────────────────────────────────────────────────────────────

    /** 批量完成任务队列中的多个任务 */
    private fun completeTasks(vararg taskNames: String) {
        taskNames.forEach { mPredefinedTaskQueen.get(it).complete() }
    }
}