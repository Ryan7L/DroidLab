package com.ryan.wanandroid.ui.module.main.ui.activity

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
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.viewpager.widget.ViewPager
import com.ryan.droidlab.core.adapter.FixedFragmentPagerAdapter
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.base.mvvm.vm.UiEvent
import com.ryan.droidlab.core.base.mvvm.vm.dataOrNull
import com.ryan.droidlab.core.base.mvvm.vm.onData
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.base.mvvm.vm.result
import com.ryan.droidlab.core.base.mvvm.vm.tag
import com.ryan.droidlab.core.permission.PermissionUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.dialog.UpdateDialog
import com.ryan.droidlab.utils.ResUtils
import com.ryan.droidlab.utils.display.DisplayInfoUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.WanApp
import com.ryan.wanandroid.databinding.ActivityMainBinding
import com.ryan.wanandroid.event.BannerAutoSwitchEnableEvent
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.floweventBus.publishSticky
import com.ryan.wanandroid.ui.dialog.AdvertDialog
import com.ryan.wanandroid.ui.dialog.CopiedLinkDialog
import com.ryan.wanandroid.ui.dialog.DownloadDialog
import com.ryan.wanandroid.ui.dialog.PasswordDialog
import com.ryan.wanandroid.ui.dialog.PrivacyPolicyDialog
import com.ryan.wanandroid.ui.module.explore.ui.TrendingFragment
import com.ryan.wanandroid.ui.module.main.ui.fragment.MainFragment
import com.ryan.wanandroid.ui.module.main.vm.MainViewModel
import com.ryan.wanandroid.utils.AppVersionUtils
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.CopiedTextProcessor
import com.ryan.wanandroid.utils.RecommendManager
import com.ryan.wanandroid.utils.SettingUtils
import com.ryan.wanandroid.utils.StartupCommand
import com.ryan.wanandroid.utils.StartupTaskOrchestrator
import com.ryan.wanandroid.utils.ThemeUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.recreate_anim.RecreateAnimation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import per.goweii.anylayer.Layer
import per.goweii.anylayer.notification.NotificationLayer
import per.goweii.anypermission.RequestListener
import per.goweii.anypermission.RuntimeRequester

open class MainActivity : BaseMvvmActivity() {
    
    override val vb: ActivityMainBinding by viewBinding(ActivityMainBinding::inflate)
    override val vm: MainViewModel by viewModels()
    
    private lateinit var pageAdapter: FixedFragmentPagerAdapter
    private var runtimeRequester: RuntimeRequester? = null
    private var copiedLinkDialog: CopiedLinkDialog? = null
    private var passwordDialog: PasswordDialog? = null
    private lateinit var orchestrator: StartupTaskOrchestrator
    
    override fun initViews() {
        initViewPager()
        initBackPressedHandler()
        initCopiedTextProcessor()
    }
    
    override fun loadData() {
        vm.getConfig(true)
        vm.getAdvert(true)
        vm.update()
        window.decorView.postDelayed({ vm.getReadLaterArticle() }, 500L)
        RecommendManager.getInstance().load()
    }
    
    override fun onStart() {
        super.onStart()
        vb.vp.postDelayed({ CopiedTextProcessor.instance.process() }, 500L)
    }
    
    // ── Observer ───────────────────────────────────────────────────────────────
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        
        // Orchestrator 在 scope 建立后创建，保证命令能被收集到
        orchestrator = StartupTaskOrchestrator(scope).also { it.init() }
        
        
        // ① 订阅启动命令，集中分发到各 UI 方法
        orchestrator.commands.collectIn(scope) { command ->
            when (command) {
                is StartupCommand.ShowPrivacyPolicy -> showPrivacyPolicy(command.complete)
                
                is StartupCommand.ShowUpdateDialog -> showUpdateDialog(command)
                
                is StartupCommand.RequestPermissionAndDownload -> requestPermissionAndDownload(
                    command
                )
                
                is StartupCommand.ShowAdDialog -> showAdDialog(command)
                
                is StartupCommand.ShowCopiedLinkDialog -> showCopiedLinkDialog(command)
                
                is StartupCommand.ShowWanPwdDialog -> showWanPwdDialog(command)
                
                is StartupCommand.ShowBookmarkNotification -> showBookmarkNotification(command)
                
                StartupCommand.RequestBetaUpdate -> vm.betaUpdate()
            }
        }
        
        
        // ② 各 ViewModel 事件转交给 Orchestrator 处理
        vm.appUpdateEvent.collectIn(scope) {
            val isBeta = it.tag() == "true"
            orchestrator.onAppVersionResult(isBeta, it.result)
        }
        vm.splashAdEvent.collectIn(scope) {
            orchestrator.onAdResult(it.result)
        }
        vm.bookmarkEvent.collectIn(scope) {
            orchestrator.onReadLaterResult(it.result)
        }
        vm.dynamicThemeConfigEvent.collectIn(scope) {
            val data = it.dataOrNull()
            data?.let { d->
                d.publishSticky()
                val oldTheme = ConfigUtils.getInstance().theme
                ConfigUtils.getInstance().setConfig(d)
                val newTheme = ConfigUtils.getInstance().theme
                if(oldTheme != newTheme){
                    withContext(Dispatchers.Main){
                        WanApp.recreate()
                    }
                }
            }
        }
      
    }

    
    // ── UI 方法：每个只做一件事 ───────────────────────────────────────────────
    
    private fun showPrivacyPolicy(complete: () -> Unit) {
        PrivacyPolicyDialog.showIfFirst(this) { complete() }
    }
    
    private fun showUpdateDialog(cmd: StartupCommand.ShowUpdateDialog) {
        UpdateDialog.with(this).apply { if (cmd.isBeta) setTest(true) }.setUrl(cmd.data.url)
            .setUrlBackup(cmd.data.urlBackup).setVersionCode(cmd.data.versionCode)
            .setVersionName(cmd.data.versionName)
            .setForce(AppVersionUtils.shouldForceUpdate(cmd.data))
            .setDescription(cmd.data.description).setTime(cmd.data.publishTime)
            .setOnUpdateListener(object : UpdateDialog.OnUpdateListener {
                override fun onDownload(url: String, urlBackup: String, isForce: Boolean) {
                    cmd.onDownload(url, urlBackup, isForce)
                }
                
                override fun onIgnore(versionName: String, versionCode: Int) {
                    cmd.onIgnore(cmd.data)
                }
            }).setOnDismissListener { cmd.complete() }.show()
    }
    
    private fun requestPermissionAndDownload(cmd: StartupCommand.RequestPermissionAndDownload) {
        runtimeRequester = PermissionUtils.request(
            object : RequestListener {
                override fun onSuccess() {
                    DownloadDialog.with(this@MainActivity, cmd.isForce, cmd.url, cmd.urlBackup) {
                        cmd.complete()
                    }
                }
                
                override fun onFailed() {
                    if (cmd.isForce) cmd.onForceRetry(cmd.url, cmd.urlBackup)
                    else cmd.complete()
                }
            },
            this, REQ_CODE_PERMISSION,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE,
        )
    }
    
    private fun showAdDialog(cmd: StartupCommand.ShowAdDialog) {
        AdvertDialog(this).setAdModel(cmd.splashAdModel)
            .addOnVisibleChangeListener(object : Layer.OnVisibleChangedListener {
                override fun onShow(layer: Layer) {
                    cmd.onAdShown()
                }
                
                override fun onDismiss(layer: Layer) {
                    cmd.complete()
                }
            }).show()
    }
    
    private fun showCopiedLinkDialog(cmd: StartupCommand.ShowCopiedLinkDialog) {
        if (copiedLinkDialog?.link != cmd.link) {
            copiedLinkDialog?.dismiss()
            copiedLinkDialog = null
        }
        if (copiedLinkDialog == null) {
            copiedLinkDialog = CopiedLinkDialog(vb.vp, cmd.link)
        }
        if (cmd.awaitDismiss) {
            copiedLinkDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                override fun onPreDismiss(layer: Layer) {}
                override fun onPostDismiss(layer: Layer) {
                    cmd.complete()
                }
            })
        }
        copiedLinkDialog?.show()
    }
    
    private fun showWanPwdDialog(cmd: StartupCommand.ShowWanPwdDialog) {
        if (passwordDialog?.password != cmd.parser) {
            passwordDialog?.dismiss()
            passwordDialog = null
        }
        if (passwordDialog == null) {
            passwordDialog = PasswordDialog(this, cmd.parser)
        }
        if (cmd.awaitDismiss) {
            passwordDialog?.addOnDismissListener(object : Layer.OnDismissListener {
                override fun onPreDismiss(layer: Layer) {}
                override fun onPostDismiss(layer: Layer) {
                    passwordDialog = null
                    cmd.complete()
                }
            })
        }
        passwordDialog?.show()
    }
    
    private fun showBookmarkNotification(cmd: StartupCommand.ShowBookmarkNotification) {
        if (!SettingUtils.getInstance().isShowReadLaterNotification) {
            cmd.complete()
            return
        }
        NotificationLayer(this).setContentView(R.layout.dialog_read_later_notification)
            .addOnBindDataListener { layer ->
                layer.requireView<View>(R.id.dialog_read_later_notification)
                    .setPadding(0, DisplayInfoUtils.getInstance().statusBarHeight, 0, 0)
                layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_title).text =
                    getString(R.string.read_on_or_not)
                layer.requireView<TextView>(R.id.dialog_read_later_notification_tv_desc).text =
                    cmd.entity.title
            }.addOnClickToDismissListener(
                { _, _ -> UrlOpenUtils.with(cmd.entity.link).open(this) },
                R.id.dialog_read_later_notification_ll_content
            ).addOnDismissListener(object : Layer.OnDismissListener {
                override fun onPreDismiss(layer: Layer) {}
                override fun onPostDismiss(layer: Layer) {
                    cmd.complete()
                }
            }).show()
    }
    
    
    // ── 其余不变 ───────────────────────────────────────────────────────────────
    
    private fun initCopiedTextProcessor() {
        CopiedTextProcessor.instance.onLink { orchestrator.onCopiedLink(it) }
            .onPwd { orchestrator.onCopiedPwd(it) }.onIgnored { orchestrator.onCopiedIgnored() }
    }
    
    private fun initViewPager() {
        vb.vp.offscreenPageLimit = 1
        pageAdapter = FixedFragmentPagerAdapter(supportFragmentManager)
        vb.vp.adapter = pageAdapter
        pageAdapter.setFragmentList(TrendingFragment(), MainFragment.create())
        vb.vp.currentItem = 1
        vb.vp.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                CloseSecondFloorEvent().post()
            }
        })
    }
    
    private fun initBackPressedHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (vb.vp.currentItem == 1) {
                    isEnabled = false; onBackPressedDispatcher.onBackPressed()
                } else vb.vp.currentItem = 1
            }
        })
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        runtimeRequester?.onActivityResult(requestCode)
    }
    
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> BannerAutoSwitchEnableEvent(false).post()
            MotionEvent.ACTION_UP -> BannerAutoSwitchEnableEvent(true).post()
        }
        return super.dispatchTouchEvent(ev)
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) ThemeUtils.setNotInstall()
    }
    
    override fun initWindowConfig() {
        super.initWindowConfig()
        window.setBackgroundDrawable(
            ResUtils.getThemeColor(this, R.attr.colorBackground).toDrawable()
        )
    }
    
    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !ThemeUtils.isWillInstall()) ThemeUtils.updateLauncher(
            applicationContext, ConfigUtils.getInstance().getThemeName()
        )
    }
    
    companion object {
        private const val REQ_CODE_PERMISSION = 1
        fun start(context: Context) {
            context.startActivity(Intent(context, MainActivity::class.java))
        }
    }
}