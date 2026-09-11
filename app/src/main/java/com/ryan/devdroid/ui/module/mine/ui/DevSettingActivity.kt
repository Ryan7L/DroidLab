package com.ryan.devdroid.ui.module.mine.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.databinding.ActivityDevSettingBinding

class DevSettingActivity : AppCompatActivity() {
    
    companion object {
        fun start(context: Context) {
            context.startActivity(
                Intent(context, DevSettingActivity::class.java)
            )
        }
    }
    
    private val vb by viewBinding(ActivityDevSettingBinding::inflate)
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 开启边到边（Edge-to-Edge）模式，让页面内容延伸到系统栏（状态栏+导航栏）后面。
        // 调用后系统不再为系统栏预留空间，布局会铺满整个屏幕，
        // 同时根据主题自动设置系统栏图标颜色以保证可见性。
        // 必须在 setContentView() 之前调用。
        enableEdgeToEdge()
        setContentView(vb.root)
        applyInsets()
        initViews()
    }
    
    private fun initViews(){
        vb.languagePart.setOnItemClickListener {
        
        }
    }
    
    private fun applyInsets(){
        // 为 TitleBar 设置 WindowInsets 监听，单独处理顶部状态栏的避让。
        // 因为 enableEdgeToEdge() 让内容延伸到了状态栏后面，TitleBar 会被遮挡，
        // 所以需要把状态栏的高度加到 TitleBar 的 paddingTop 上，
        // 使 TitleBar 整体下移，紧贴在状态栏下方显示。
        // 这样 TitleBar 的背景色会延伸到状态栏区域，实现沉浸式状态栏效果。
        ViewCompat.setOnApplyWindowInsetsListener(vb.titleBar) { view, insets ->
            val statusBarInsets = insets.getInsets(
                WindowInsetsCompat.Type.statusBars()
            )
            view.setPadding(
                view.paddingLeft,
                statusBarInsets.top,
                view.paddingRight,
                view.paddingBottom
            )
            // 不消费 insets，返回给子 View 使用
            insets
        }
        
        // 为根布局设置 WindowInsets 监听，处理左右两侧的避让。
        // 与 TitleBar 的 Listener 分工：TitleBar 负责顶部状态栏，根布局负责左右两侧。
        // - left/right：横屏时避开刘海屏、打孔屏等系统栏
        // - top = 0：顶部由 TitleBar 单独处理，避免重复 padding
        // - bottom = 0：底部导航栏的避让交给最内层内容容器（settingList）处理，
        //   实现沉浸式滚动效果——内容可滚动到导航栏后面
        ViewCompat.setOnApplyWindowInsetsListener(vb.main) { view, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )
            view.setPadding(
                systemBars.left,
                0,
                systemBars.right,
                0
            )
            insets
        }
        
        // 沉浸式底部避让：将导航栏高度作为 padding 加到最内层内容容器上。
        // 配合 ScrollView 的 clipToPadding="false"，实现：
        // - 滚动时内容可以穿过导航栏区域（视觉更沉浸）
        // - 最后一项设置项始终在导航栏上方可见
        ViewCompat.setOnApplyWindowInsetsListener(vb.settingList) { view, insets ->
            val navBarInsets = insets.getInsets(
                WindowInsetsCompat.Type.navigationBars()
            )
            view.setPadding(
                view.paddingLeft,
                view.paddingTop,
                view.paddingRight,
                navBarInsets.bottom
            )
            insets
        }
    }
}