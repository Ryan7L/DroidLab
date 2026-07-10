package com.ryan.wanandroid.module.main.ui.activity

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.drawable.toDrawable
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.viewpager.widget.ViewPager
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.common.utils.ActivityStackManager
import com.ryan.devdroid.common.utils.ResUtils
import com.ryan.devdroid.common.utils.ThemeManager
import com.ryan.devdroid.data.local.WanDb
import com.ryan.devdroid.data.local.entity.BookmarkEntity
import com.ryan.devdroid.data.local.entity.ReadingRecordEntity
import com.ryan.devdroid.data.repository.MainRepository
import com.ryan.devdroid.domain.model.ThemeModel
import com.ryan.devdroid.ui.trending.ui.TrendingFragment
import com.ryan.wanandroid.R
import com.ryan.wanandroid.core.adapter.FixedFragmentPagerAdapter
import com.ryan.wanandroid.databinding.ActivityMainBinding
import com.ryan.wanandroid.event.BannerAutoSwitchEnableEvent
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.event.HomeActionBarEvent
import com.ryan.wanandroid.module.main.ui.fragment.MainFragment
import com.ryan.wanandroid.module.main.vm.MainViewModel
import com.ryan.wanandroid.utils.RecommendManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

open class MainActivity : AppCompatActivity() {
    
    private val vb: ActivityMainBinding by viewBinding(ActivityMainBinding::inflate)
    
    private val vm: MainViewModel by viewModels {
        viewModelFactory {
            initializer {
                MainViewModel(MainRepository())
            }
        }
    }
    
    companion object {
        /**
         * 启动"主页"。
         *
         * ### 为什么不能用 Intent(context, MainActivity::class.java)
         * 换肤功能下，MainActivity 本身只是 5 个可切换入口组件之一（DEFAULT 皮肤），
         * 红/绿/金/粉四种皮肤下，真正 enabled 的组件其实是 MainActivityRed/Green/Gold/Pink，
         * 而 MainActivity 自身此时是 disabled 状态。
         *
         * 如果硬编码 Intent(context, MainActivity::class.java)，在非默认皮肤下这行代码
         * 会尝试启动一个已被禁用的组件，直接抛出 ActivityNotFoundException。
         *
         * 因此必须动态查询 PackageManager 当前真正 enabled 的那个组件，构造对应的
         * ComponentName 来启动 —— 而不是依赖 ThemeManager.getThemeStyleName() 逻辑上
         * "应该"是哪个皮肤，因为 updateLauncher() 的实际生效被有意延迟到应用切后台时
         * 才执行（见 ThemeManager 内 ProcessLifecycleOwner 监听逻辑），逻辑状态和
         * PackageManager 的真实启用状态之间可能存在窗口期不一致。
         */
        fun start(context: Context) {
            val componentName = ComponentName(
                context.packageName,
                ThemeManager.getCurrentEnabledLauncherComponentName(context)
            )
            context.startActivity(Intent().setComponent(componentName))
        }
    }
    
    private lateinit var pagerAdapter: FixedFragmentPagerAdapter
    private val startupCoordinator = MainStartupCoordinator(this)
    
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            ThemeManager.clearInstallPending()
        }
        initWindowConfig()
        setContentView(vb.root)
        initViews()
        loadData()
        observeData()
        
    }
    
    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                
                addObserver(this)
            }
        }
    }
    
    private fun initWindowConfig() {
        window.setBackgroundDrawable(
            ResUtils.getThemeColor(this, R.attr.colorBackground).toDrawable()
        )
    }
    
    private fun initViews() {
        vb.vp.offscreenPageLimit = 1
        pagerAdapter = FixedFragmentPagerAdapter(supportFragmentManager)
        vb.vp.adapter = pagerAdapter
        pagerAdapter.setFragmentList(TrendingFragment(), MainFragment.create())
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
        //TODO: TEST
        lifecycleScope.launch {
            val bookmarkList = mutableListOf<BookmarkEntity>()
            val readingRecordList = mutableListOf<ReadingRecordEntity>()
            repeat(100) {
                bookmarkList.add(
                    BookmarkEntity(
                        it.toString(), it.toString(), System.currentTimeMillis()
                    )
                )
                readingRecordList.add(
                    ReadingRecordEntity(
                        it.toString(),
                        it.toString(),
                        System.currentTimeMillis(),
                        System.currentTimeMillis(),
                        it
                    )
                )
            }
            WanDb.db().bookmarkDao().insertAll(
                bookmarkList
            )
            WanDb.db().readingRecordDao().insertAll(readingRecordList)
        }
    }
    
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> BannerAutoSwitchEnableEvent(false).post()
            MotionEvent.ACTION_UP -> BannerAutoSwitchEnableEvent(true).post()
        }
        return super.dispatchTouchEvent(ev)
    }
    
    private fun loadData() {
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
    }
    
    private fun addObserver(scope: CoroutineScope) {
        vm.appVersionEvent.collectIn(scope) {
            it.onSuccess { data ->
                startupCoordinator.onUpdateSuccess(data)
            }.onFailure {
                startupCoordinator.onUpdateFailed()
            }
        }
        vm.appVersionBetaEvent.collectIn(scope) {
            it.onSuccess { data ->
                startupCoordinator.onBetaUpdateSuccess(data)
            }.onFailure {
                startupCoordinator.onBetaUpdateFailed()
            }
        }
        vm.themeConfigState.collectIn(scope) {
            it.onSuccess { data ->
                getConfigSuccess(data)
            }
        }
        vm.themeChangedEvent.collectIn(scope) {
            ActivityStackManager.recreateAll()
        }
        vm.adEvent.collectIn(scope) {
            it.onSuccess { data -> startupCoordinator.onAdvertSuccess(data) }
                .onFailure { startupCoordinator.onAdvertFailed() }
        }
        vm.readLaterEvent.collectIn(scope) {
            it.onSuccess { data -> startupCoordinator.onReadLaterSuccess(data) }
                .onFailure { startupCoordinator.onReadLaterFailed() }
        }
    }
    
    private fun getConfigSuccess(themeModel: ThemeModel) {
        if (themeModel.enableAtNow) {
            HomeActionBarEvent(
                themeModel.homePageTitle,
                themeModel.actionBarBgColor,
                themeModel.actionBarBgImageUrl,
                themeModel.secondFloorBgImageUrl,
                themeModel.secondFloorBgImageBlurPercent
            ).postSticky()
        } else {
            HomeActionBarEvent().postSticky()
        }
    }
    
    internal fun containerForCoordinator() = vb.vp
    
    internal fun requestBetaUpdateForCoordinator() {
        vm.betaUpdate()
    }
}

//其他主题的空壳MainActivity
//由于采用的SplashScreen API 实现的开屏动画，而该框架是采用清单文件静态设置的 开屏文件，没法动态设置，导致只能采用多个Activity这种方案
//后续如果不需要使用 SplashScreen API实现开屏动画 可以选择采用 activity-alias标签(有几个主题就有几个activity-alias，用于承载不同的图标)
//如果连图标变化都不需要，就可以连activity-alias都取消，只保留MainActivity
class MainActivityRed : MainActivity()
class MainActivityGreen : MainActivity()
class MainActivityGold : MainActivity()
class MainActivityPink : MainActivity()
