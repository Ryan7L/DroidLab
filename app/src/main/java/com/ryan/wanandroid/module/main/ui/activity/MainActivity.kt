package com.ryan.wanandroid.module.main.ui.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.core.graphics.drawable.toDrawable
import androidx.viewpager.widget.ViewPager
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.common.utils.ActivityStackManager
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.wanandroid.R
import com.ryan.wanandroid.core.adapter.FixedFragmentPagerAdapter
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityMainBinding
import com.ryan.wanandroid.event.BannerAutoSwitchEnableEvent
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.event.HomeActionBarEvent
import com.ryan.wanandroid.module.explore.ExploreFragment
import com.ryan.wanandroid.module.main.model.ConfigBean
import com.ryan.wanandroid.module.main.ui.fragment.MainFragment
import com.ryan.wanandroid.module.main.vm.MainViewModel
import com.ryan.wanandroid.utils.ConfigUtils
import com.ryan.wanandroid.utils.RecommendManager
import com.ryan.wanandroid.utils.ThemeUtils
import kotlinx.coroutines.CoroutineScope

open class MainActivity : BaseMvvmActivity() {
    
    override val vb: ActivityMainBinding by viewBinding(ActivityMainBinding::inflate)
    
    override val vm: MainViewModel by viewModels()
    
    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, MainActivity::class.java))
        }
    }
    
    private lateinit var pagerAdapter: FixedFragmentPagerAdapter
    private val startupCoordinator = MainStartupCoordinator(this)
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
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
        pagerAdapter = FixedFragmentPagerAdapter(supportFragmentManager)
        vb.vp.adapter = pagerAdapter
        pagerAdapter.setFragmentList(ExploreFragment(), MainFragment.create())
        vb.vp.currentItem = 1
        vb.vp.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(
                position: Int, positionOffset: Float, positionOffsetPixels: Int
            ) {
            }
            
            override fun onPageSelected(position: Int) {
                CloseSecondFloorEvent().post()
            }
            
            override fun onPageScrollStateChanged(state: Int) {}
        })
        
        startupCoordinator.start()
        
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
    
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> BannerAutoSwitchEnableEvent(false).post()
            MotionEvent.ACTION_UP -> BannerAutoSwitchEnableEvent(true).post()
        }
        return super.dispatchTouchEvent(ev)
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
            startupCoordinator.processCopiedText()
        }, 500L)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        startupCoordinator.release()
        if (isFinishing) {
            if (!ThemeUtils.isWillInstall()) {
                ThemeUtils.updateLauncher(
                    applicationContext, ConfigUtils.getInstance().getThemeName()
                )
            }
        }
    }
    
    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.updateEvent.collectIn(scope) {
            it.onSuccess { data -> startupCoordinator.onUpdateSuccess(data) }
                .onFailure { startupCoordinator.onUpdateFailed() }
        }
        vm.betaUpdateEvent.collectIn(scope) {
            it.onSuccess { data -> startupCoordinator.onBetaUpdateSuccess(data) }
                .onFailure { startupCoordinator.onBetaUpdateFailed() }
        }
        vm.adEvent.collectIn(scope) {
            it.onSuccess { data -> startupCoordinator.onAdvertSuccess(data) }
                .onFailure { startupCoordinator.onAdvertFailed() }
        }
        vm.configEvent.collectIn(scope) {
            it.onSuccess { data -> getConfigSuccess(data) }.onFailure { getConfigFailed() }
        }
        vm.themeFoundEvent.collectIn(scope) {
            newThemeFounded()
        }
        vm.readLaterEvent.collectIn(scope) {
            it.onSuccess { data -> startupCoordinator.onReadLaterSuccess(data) }
                .onFailure { startupCoordinator.onReadLaterFailed() }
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
    
    private fun getConfigFailed() {}
    
    private fun newThemeFounded() {
        ActivityStackManager.recreateAll()
    }
    
    // ---- 供 MainStartupCoordinator 调用的最小暴露面 ----
    
    internal fun containerForCoordinator() = vb.vp
    
    internal fun requestBetaUpdateForCoordinator() {
        vm.betaUpdate()
    }
}