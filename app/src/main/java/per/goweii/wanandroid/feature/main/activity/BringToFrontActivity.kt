package per.goweii.wanandroid.feature.main.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import per.goweii.wanandroid.ui.base.BaseActivity

/**
 * 将后台任务栈唤回前台的透明过渡 Activity。
 */
class BringToFrontActivity : BaseActivity() {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    override fun initView(savedInstanceState: Bundle?) {
        finish()
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, BringToFrontActivity::class.java))
        }
    }
}
