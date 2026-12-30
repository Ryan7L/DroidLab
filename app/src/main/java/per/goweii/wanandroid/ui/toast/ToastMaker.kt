package per.goweii.wanandroid.ui.toast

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
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.runtime.ActivityStackManager
import java.lang.ref.WeakReference

/**
 * 统一 Toast 工具类（M3 反色胶囊样式，对齐 `m3_snackbar/screen.png`）：
 * - 前台存在活跃 Activity 时，在栈顶窗口居中叠加 M3 `colorSurfaceInverse` 胶囊浮层并自动防叠层覆盖；
 * - 无活跃前台窗口时自动回退至系统原生 [Toast.makeText]。
 */
object ToastMaker {

    private const val DURATION_SHORT_MS = 2000L
    private const val ANIM_DURATION_MS = 160L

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
            .inflate(R.layout.layout_toast, decorView, false)
        toastView.findViewById<TextView>(R.id.tv_toast_msg)?.text = message
        toastView.isClickable = false
        toastView.isFocusable = false
        toastView.alpha = 0f
        toastView.scaleX = 0.94f
        toastView.scaleY = 0.94f

        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER,
        )
        decorView.addView(toastView, lp)
        currentOverlayRef = WeakReference(toastView)

        toastView.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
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
