package per.goweii.wanandroid.core.ui.toast

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import per.goweii.wanandroid.runtime.ActivityStackManager
import per.goweii.wanandroid.R
import java.lang.ref.WeakReference

/**
 * 统一 Toast 工具类：
 * - 前台存在活跃 Activity 时，直接在栈顶窗口居中叠加轻量浮层（复用 `basic_ui_toast.xml` 保留原有圆角阴影视觉，
 *   自动防叠层覆盖并在 2s 后淡出清理，彻底摆脱 `AnyLayer.toast()` 及 Android 11+ 自定义 Toast 限制）；
 * - 无活跃前台窗口时自动回退至系统原生 [Toast.makeText]。
 */
object ToastMaker {

    private const val DURATION_SHORT_MS = 2000L
    private const val ANIM_DURATION_MS = 160L
    private const val TOAST_ELEVATION_DP = 16f

    private lateinit var appContext: Context
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentOverlayRef: WeakReference<View>? = null
    private var dismissRunnable: Runnable? = null
    private var fallbackToast: Toast? = null

    @JvmStatic
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    @JvmStatic
    @Deprecated("Prefer showShort(getString(resId)) with a themed Context.")
    fun showShort(@StringRes message: Int) {
        if (!::appContext.isInitialized) return
        showShort(appContext.getString(message))
    }

    @JvmStatic
    fun showShort(message: CharSequence?) {
        if (message.isNullOrEmpty()) return
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { showShortInternal(message) }
        } else {
            showShortInternal(message)
        }
    }

    private fun showShortInternal(message: CharSequence) {
        removeCurrentOverlayImmediate()

        val activity = ActivityStackManager.topActivity
            ?.takeIf { !it.isFinishing && !it.isDestroyed }
        val decorView = activity?.window?.decorView as? FrameLayout
        if (activity == null || decorView == null || !decorView.isAttachedToWindow) {
            showSystemToast(message)
            return
        }

        val toastView = LayoutInflater.from(activity)
            .inflate(R.layout.basic_ui_toast, decorView, false)
        toastView.findViewById<TextView>(R.id.basic_ui_toast_msg)?.text = message
        toastView.isClickable = false
        toastView.isFocusable = false
        toastView.elevation = TOAST_ELEVATION_DP * activity.resources.displayMetrics.density
        toastView.alpha = 0f

        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER,
        )
        decorView.addView(toastView, lp)
        currentOverlayRef = WeakReference(toastView)

        toastView.animate()
            .alpha(1f)
            .setDuration(ANIM_DURATION_MS)
            .start()

        val runnable = Runnable {
            val activeView = currentOverlayRef?.get()
            if (activeView === toastView && toastView.parent is ViewGroup) {
                toastView.animate()
                    .alpha(0f)
                    .setDuration(ANIM_DURATION_MS)
                    .withEndAction {
                        (toastView.parent as? ViewGroup)?.removeView(toastView)
                        if (currentOverlayRef?.get() === toastView) {
                            currentOverlayRef = null
                        }
                    }
                    .start()
            }
        }
        dismissRunnable = runnable
        mainHandler.postDelayed(runnable, DURATION_SHORT_MS)
    }

    private fun removeCurrentOverlayImmediate() {
        dismissRunnable?.let { mainHandler.removeCallbacks(it) }
        dismissRunnable = null
        currentOverlayRef?.get()?.let { oldView ->
            oldView.animate().cancel()
            (oldView.parent as? ViewGroup)?.removeView(oldView)
        }
        currentOverlayRef = null
    }

    private fun showSystemToast(message: CharSequence) {
        if (!::appContext.isInitialized) return
        fallbackToast?.cancel()
        fallbackToast = Toast.makeText(appContext, message, Toast.LENGTH_SHORT).also { it.show() }
    }
}
