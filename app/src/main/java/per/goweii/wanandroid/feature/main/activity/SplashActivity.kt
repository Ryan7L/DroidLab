package per.goweii.wanandroid.feature.main.activity

import android.os.Bundle
import per.goweii.wanandroid.ui.base.BaseActivity
import per.goweii.wanandroid.R

/**
 * 冷启动过渡页（直接路由进入 [MainActivity]）。
 */
class SplashActivity : BaseActivity() {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    override fun initView(savedInstanceState: Bundle?) {
        MainActivity.start(this)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.zoom_small_in, R.anim.zoom_small_out)
    }
}
