package com.ryan.wanandroid.module.main.ui.activity

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.graphics.drawable.toDrawable
import androidx.viewpager.widget.ViewPager
import com.ryan.devdroid.common.core.wanpwd.WanPwdParser
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.common.utils.ActivityStackManager
import com.ryan.devdroid.common.utils.PredefinedTaskQueen
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.dialog.UpdateDialog
import com.ryan.wanandroid.core.adapter.FixedFragmentPagerAdapter
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.core.permission.PermissionUtils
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
import com.ryan.wanandroid.utils.LogUtils
import com.ryan.wanandroid.utils.RecommendManager
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.ThemeUtils
import com.ryan.wanandroid.utils.UpdateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.UserUtils
import com.ryan.wanandroid.utils.display.DisplayInfoUtils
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

        private const val sTaskPrivacyPolicy = "PrivacyPolicy"
        private const val sTaskUpdate = "Update"
        private const val sTaskBetaUpdate = "BetaUpdate"
        private const val sTaskDownload = "Download"
        private const val sTaskAdvert = "Advert"
        private const val sTaskWanPwd = "WanPwd"
        private const val sTaskCopiedLink = "CopiedLink"
        private const val sTaskReadLater = "ReadLater"

        fun start(context: Context) {
            context.startActivity(Intent(context, MainActivity::class.java))
        }
    }

    private lateinit var mPagerAdapter: FixedFragmentPagerAdapter
    private var mRuntimeRequester: RuntimeRequester? = null
    private var mCopiedLinkDialog: CopiedLinkDialog? = null
    private var mPasswordDialog: PasswordDialog? = null

    private val mPredefinedTaskQueen = PredefinedTaskQueen()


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
        vb.vp.offscreenPageLimit = 1
        mPagerAdapter = FixedFragmentPagerAdapter(supportFragmentManager)
        vb.vp.adapter = mPagerAdapter
        mPagerAdapter.setFragmentList(ExploreFragment(), MainFragment.create())
        vb.vp.currentItem = 1
        vb.vp.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(
                position: Int,
                positionOffset: Float,
                positionOffsetPixels: Int
            ) {
            }

            override fun onPageSelected(position: Int) {
                CloseSecondFloorEvent().post()
            }

            override fun onPageScrollStateChanged(state: Int) {}
        })

        // 添加任务到队列并打印
        listOf(
            sTaskPrivacyPolicy,
            sTaskUpdate,
            sTaskBetaUpdate,
            sTaskDownload,
            sTaskAdvert,
            sTaskWanPwd,
            sTaskCopiedLink,
            sTaskReadLater
        ).forEach { name ->
            mPredefinedTaskQueen.append(PredefinedTaskQueen.Task(name))
        }
        mPredefinedTaskQueen.start()

        initCopiedTextProcessor()
        showPrivacyPolicyDialog()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (vb.vp.currentItem == 1) {
                    // 执行默认返回行为（关闭 Activity）
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                } else {
                    vb.vp.currentItem = 1
                }
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> BannerAutoSwitchEnableEvent(false).post()
            MotionEvent.ACTION_UP -> BannerAutoSwitchEnableEvent(true).post()
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun initCopiedTextProcessor() {
        CopiedTextProcessor.getInstance()
            .setProcessCallback(object : CopiedTextProcessor.ProcessCallback {
                override fun isLink(link: String) {
                    showCopiedLinkDialog(link)
                    mPredefinedTaskQueen.get(sTaskWanPwd).complete()
                }

                override fun isWanPwd(pwd: WanPwdParser) {
                    showWanPwdDialog(pwd)
                    mPredefinedTaskQueen.get(sTaskCopiedLink).complete()
                }

                override fun ignored() {
                    mPredefinedTaskQueen.get(sTaskCopiedLink).complete()
                    mPredefinedTaskQueen.get(sTaskWanPwd).complete()
                }
            })
    }

    private fun showPrivacyPolicyDialog() {
        mPredefinedTaskQueen.get(sTaskPrivacyPolicy).runnable { completion ->
            PrivacyPolicyDialog.showIfFirst(
                this
            ) { completion.complete() }
        }
    }

    override fun loadData() {
        vm.getConfig()
        vm.getAdvert()
        vm.update()
        window.decorView.postDelayed({
            vm.getReadLaterArticle()
        }, 500L)
        RecommendManager.getInstance().load()
    }

    override fun onStart() {
        super.onStart()
        vb.vp.postDelayed({
            CopiedTextProcessor.getInstance().process()
        }, 500L)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            if (!ThemeUtils.isWillInstall()) {
                ThemeUtils.updateLauncher(
                    applicationContext,
                    ConfigUtils.getInstance().getThemeName()
                )
            }
        }
    }

    private fun showCopiedLinkDialog(link: String) {
        // 先隐藏之前显示的不同的并且置空
        if (mCopiedLinkDialog != null) {
            if (!TextUtils.equals(mCopiedLinkDialog!!.link, link)) {
                mCopiedLinkDialog!!.dismiss()
                mCopiedLinkDialog = null
            }
        }
        // 没有复用的就重新创建
        if (mCopiedLinkDialog == null) {
            mCopiedLinkDialog = CopiedLinkDialog(vb.vp, link)
        }
        // 预定义任务是否完成？
        if (!mPredefinedTaskQueen.isCompleted) {
            val task = mPredefinedTaskQueen.get(sTaskCopiedLink)
            // 当前任务是否完成？
            if (!task.isCompleted) {
                // 当前任务没有完成，更新任务
                task.runnable { completion ->
                    mCopiedLinkDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                        override fun onPreDismiss(layer: Layer) {}
                        override fun onPostDismiss(layer: Layer) {
                            completion.complete()
                        }
                    })
                    mCopiedLinkDialog?.show()
                }
                return
            }
        }
        // 当前任务已完成，直接显示
        mCopiedLinkDialog?.show()
    }

    private fun showWanPwdDialog(parser: WanPwdParser) {
        // 先隐藏之前显示的不同的并且置空
        if (mPasswordDialog != null) {
            if (parser != mPasswordDialog!!.password) {
                mPasswordDialog!!.dismiss()
                mPasswordDialog = null
            }
        }
        // 没有复用的就重新创建
        if (mPasswordDialog == null) {
            mPasswordDialog = PasswordDialog(this, parser)
        }
        // 预定义任务是否完成？
        if (!mPredefinedTaskQueen.isCompleted) {
            val task = mPredefinedTaskQueen.get(sTaskWanPwd)
            // 当前任务是否完成？
            if (!task.isCompleted) {
                // 当前任务没有完成，更新任务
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
                return
            }
        }
        // 当前任务已完成，直接显示
        mPasswordDialog?.show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        mRuntimeRequester?.onActivityResult(requestCode)
    }


    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.updateEvent.collectIn(scope) {
            it.onSuccess { data ->
                updateSuccess(data)
            }.onFailure {
                updateFailed()
            }
        }
        vm.betaUpdateEvent.collectIn(scope) {
            it.onSuccess { data ->
                betaUpdateSuccess(data)
            }.onFailure {
                betaUpdateFailed()
            }
        }
        vm.adEvent.collectIn(scope) {
            it.onSuccess { data ->
                getAdvertSuccess(data)
            }.onFailure {
                getAdvertFailed()
            }
        }
        vm.configEvent.collectIn(scope) {
            it.onSuccess { data ->
                getConfigSuccess(data)
            }.onFailure { e ->
                getConfigFailed(e.message ?: "未知错误")
            }
        }
        vm.themeFoundEvent.collectIn(scope) {
            newThemeFounded()
        }
        vm.readLaterEvent.collectIn(scope) {
            it.onSuccess { data ->
                getReadLaterArticleSuccess(data)
            }.onFailure {
                getReadLaterArticleFailed()
            }
        }
    }

    private fun updateSuccess(data: UpdateBean) {
        val task = mPredefinedTaskQueen.get(sTaskUpdate)
        task.runnable { completion ->
            val shouldForce = UpdateUtils.getInstance().shouldForceUpdate(data)
            if (shouldForce || UpdateUtils.getInstance().shouldUpdate(data)) {
                mPredefinedTaskQueen.get(sTaskBetaUpdate).complete()
                UpdateDialog.with(this).setUrl(data.url).setUrlBackup(data.url_backup)
                    .setVersionCode(data.version_code).setVersionName(data.version_name)
                    .setForce(shouldForce).setDescription(data.desc).setTime(data.time)
                    .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                        override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                            download(url, urlBackup, isForce)
                        }

                        override fun onIgnore(versionName: String, versionCode: Int) {
                            UpdateUtils.getInstance().ignore(versionCode)
                        }
                    }).setOnDismissListener {
                        completion.complete()
                        if (!mPredefinedTaskQueen.get(sTaskDownload).isRunnable) {
                            mPredefinedTaskQueen.get(sTaskDownload).complete()
                        }
                    }.show()
            } else {
                if (!UpdateUtils.getInstance().isNewest(data) && UserUtils.getInstance()
                        .isLogin()
                ) {
                    vm.betaUpdate()
                } else {
                    mPredefinedTaskQueen.get(sTaskBetaUpdate).complete()
                    mPredefinedTaskQueen.get(sTaskDownload).complete()
                }
                completion.complete()
            }
        }
    }

    private fun updateFailed() {
        mPredefinedTaskQueen.get(sTaskUpdate).complete()
        mPredefinedTaskQueen.get(sTaskBetaUpdate).complete()
        mPredefinedTaskQueen.get(sTaskDownload).complete()
    }

    private fun betaUpdateSuccess(data: UpdateBean) {
        val task = mPredefinedTaskQueen.get(sTaskBetaUpdate)
        task.runnable { completion ->
            val shouldForce = UpdateUtils.getInstance().shouldForceUpdate(data)
            if (shouldForce || UpdateUtils.getInstance().shouldUpdateBeta(data)) {
                UpdateDialog.with(this).setTest(true).setUrl(data.url).setUrlBackup(data.url_backup)
                    .setVersionCode(data.version_code).setVersionName(data.version_name)
                    .setForce(shouldForce).setDescription(data.desc).setTime(data.time)
                    .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                        override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                            download(url, urlBackup, isForce)
                        }

                        override fun onIgnore(versionName: String, versionCode: Int) {
                            UpdateUtils.getInstance().ignoreBeta(versionName, versionCode)
                        }
                    }).setOnDismissListener {
                        completion.complete()
                        if (!mPredefinedTaskQueen.get(sTaskDownload).isRunnable) {
                            mPredefinedTaskQueen.get(sTaskDownload).complete()
                        }
                    }.show()
            } else {
                completion.complete()
                mPredefinedTaskQueen.get(sTaskDownload).complete()
            }
        }
    }

    private fun betaUpdateFailed() {
        mPredefinedTaskQueen.get(sTaskBetaUpdate).complete()
        mPredefinedTaskQueen.get(sTaskDownload).complete()
    }

    private fun download(url: String, urlBackup: String, isForce: Boolean) {
        val task = mPredefinedTaskQueen.get(sTaskDownload)
        task.runnable { completion ->
            mRuntimeRequester = PermissionUtils.request(
                object : RequestListener {
                    override fun onSuccess() {
                        DownloadDialog.with(
                            this@MainActivity, isForce, url, urlBackup
                        ) { completion.complete() }
                    }

                    override fun onFailed() {
                        if (isForce) {
                            download(url, urlBackup, true)
                        } else {
                            completion.complete()
                        }
                    }
                },
                this,
                REQ_CODE_PERMISSION,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }

    private fun getConfigSuccess(configBean: ConfigBean) {
        if (configBean.isEnableAtNow()) {
            HomeActionBarEvent(
                configBean.homeTitle,
                configBean.actionBarBgColor,
                configBean.actionBarBgImageUrl,
                configBean.secondFloorBgImageUrl,
                configBean.secondFloorBgImageBlurPercent
            ).postSticky()
        } else {
            HomeActionBarEvent().postSticky()
        }
    }

    private fun getConfigFailed(msg: String) {}

    private fun newThemeFounded() {
        ActivityStackManager.recreateAll()
    }

    private fun getAdvertSuccess(advertBean: AdvertBean) {
        if (!ADUtils.getInstance().shouldShowAD(advertBean)) {
            mPredefinedTaskQueen.get(sTaskAdvert).complete()
            return
        }
        mPredefinedTaskQueen.get(sTaskAdvert).runnable { completion ->
            AdvertDialog(this@MainActivity).setAdvertBean(advertBean)
                .addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                    override fun onShow(layer: Layer) {
                        ADUtils.getInstance().setAdShown()
                    }

                    override fun onDismiss(layer: Layer) {
                        completion.complete()
                    }
                }).show()
        }
    }

    private fun getAdvertFailed() {
        mPredefinedTaskQueen.get(sTaskAdvert).complete()
    }

    private fun getReadLaterArticleSuccess(readLaterModel: ReadLaterModel) {
        mPredefinedTaskQueen.get(sTaskReadLater).runnable { completion ->
            if (!SettingUtils.getInstance().isShowReadLaterNotification) {
                completion.complete()
                return@runnable
            }
            NotificationLayer(this@MainActivity).setContentView(R.layout.dialog_read_later_notification)
                .addOnBindDataListener { layer ->
                    val child = layer.requireView<View>(R.id.dialog_read_later_notification)
                    child.setPadding(0, DisplayInfoUtils.getInstance().statusBarHeight, 0, 0)
                    val tvTitle =
                        layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_title)
                    val tvDesc =
                        layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_desc)
                    tvTitle.text = getString(R.string.read_on_or_not)
                    tvDesc.text = readLaterModel.title
                }.addOnClickToDismissListener({ _, _ ->
                    UrlOpenUtils.with(readLaterModel.link).open(this)
                }, R.id.dialog_read_later_notification_ll_content)
                .addOnDismissListener(object : Layer.OnDismissListener {
                    override fun onPreDismiss(layer: Layer) {}
                    override fun onPostDismiss(layer: Layer) {
                        completion.complete()
                    }
                }).show()
        }
    }

    private fun getReadLaterArticleFailed() {
        mPredefinedTaskQueen.get(sTaskReadLater).complete()
    }
}