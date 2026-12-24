package per.goweii.wanandroid.core.util.listener

import android.view.View
import per.goweii.wanandroid.core.util.ClickHelper

/**
 * 防连点点击监听（原 `OnClickListener2.java` 的 Kotlin 化）。
 */
abstract class OnClickListener2 : View.OnClickListener {

    final override fun onClick(v: View) {
        ClickHelper.onlyFirstSameView(v, object : ClickHelper.Callback {
            override fun onClick(view: View) {
                onClick2(view)
            }
        })
    }

    abstract fun onClick2(v: View)
}
