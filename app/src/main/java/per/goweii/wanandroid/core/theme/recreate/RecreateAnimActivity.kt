package per.goweii.wanandroid.core.theme.recreate

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnPreDraw
import androidx.core.view.drawToBitmap
import per.goweii.wanandroid.ui.motion.UiMotion

class RecreateAnimActivity : AppCompatActivity() {
    companion object {
        // 截图只在启动到 onCreate 之间暂存，过渡期间由页面独占。
        private var pendingSource: RecreateSource? = null
        private var animating = false
        
        internal fun launch(activity: Activity, action: Runnable) {
            if (pendingSource != null || animating) {
                return
            }
            
            if (!UiMotion(activity).enabled) {
                action.run()
                return
            }
            val decorView = activity.window.decorView
            if (!decorView.isLaidOut || decorView.width == 0 || decorView.height == 0) {
                action.run()
                return
            }
            val source = RecreateSource(decorView.drawToBitmap(), action)
            val intent = Intent(activity, RecreateAnimActivity::class.java)
            pendingSource = source
            try {
                activity.startActivity(intent)
            } catch (error: RuntimeException) {
                pendingSource = null
                source.recycle()
                throw error
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
        }
    }
    
    private var source: RecreateSource? = null
    private var imageView: ImageView? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        enableEdgeToEdge()
        
        val current = pendingSource
        if (current == null) {
            finish()
            return
        }
        pendingSource = null
        animating = true
        source = current
        
        val overlay = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_XY
            setImageBitmap(current.bitmap)
        }
        imageView = overlay
        setContentView(overlay)
        overlay.doOnPreDraw {
            if (source == null || isFinishing) return@doOnPreDraw
            current.action.run()
            overlay.post {
                imageView?.post { doAnim() }
            }
        }
    }
    
    private fun doAnim() {
        val imageView = imageView ?: return
        val motion = UiMotion(this)
        imageView.animate()
            .setDuration(motion.medium)
            .setInterpolator(motion.standard)
            .alpha(0F)
            .withEndAction {
                finish()
                releaseSource()
            }
            .start()
    }
    
    override fun onStop() {
        super.onStop()
        if (source != null) {
            if (!isFinishing) finish()
            releaseSource()
        }
    }
    
    override fun onDestroy() {
        releaseSource()
        super.onDestroy()
    }
    
    private fun releaseSource() {
        val current = source ?: return
        source = null
        imageView?.animate()?.cancel()
        imageView?.setImageDrawable(null)
        imageView = null
        animating = false
        current.recycle()
    }
    
    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
