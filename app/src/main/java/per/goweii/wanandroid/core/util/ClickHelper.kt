package per.goweii.wanandroid.core.util

import android.view.View

/**
 * 防止连点，仅响应设置时长的第一次操作（原 `ClickHelper.java` 的 Kotlin 化）。
 */
object ClickHelper {
    private var DELAY = 500L
    private var lastTime = 0L
    private var viewIds: MutableList<Int>? = null
    private const val SAME_VIEW_SIZE = 10

    @JvmStatic
    fun setDelay(delay: Long) {
        DELAY = delay
    }

    @JvmStatic
    fun getDelay(): Long = DELAY

    @JvmStatic
    fun onlyFirstIgnoreView(target: View, callback: Callback) {
        val nowTime = System.currentTimeMillis()
        if (nowTime - lastTime > DELAY) {
            callback.onClick(target)
            lastTime = nowTime
        }
    }

    @JvmStatic
    fun onlyFirstSameView(target: View, callback: Callback) {
        val nowTime = System.currentTimeMillis()
        val id = target.id
        val ids = viewIds ?: ArrayList<Int>(SAME_VIEW_SIZE).also { viewIds = it }
        if (ids.contains(id)) {
            if (nowTime - lastTime > DELAY) {
                callback.onClick(target)
                lastTime = nowTime
            }
        } else {
            if (ids.size >= SAME_VIEW_SIZE) {
                ids.removeAt(0)
            }
            ids.add(id)
            callback.onClick(target)
            lastTime = nowTime
        }
    }

    interface Callback {
        fun onClick(view: View)
    }
}
