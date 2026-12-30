package per.goweii.wanandroid.core.theme.recreate

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnPreDraw
import androidx.core.view.drawToBitmap
import per.goweii.wanandroid.ui.motion.UiMotion

class RecreateAnimActivity : AppCompatActivity() {
    companion object {
        private var recreateSource: RecreateSource? = null

        internal fun launch(activity: Activity, action: Runnable) {
            if (recreateSource != null) {
                return
            }

            if (!UiMotion(activity).enabled) {
                action.run()
                return
            }
            val window = activity.window
            val decorView = window.decorView
            val bitmap = decorView.drawToBitmap()

            recreateSource = RecreateSource(
                bitmap = bitmap,
                action = action,
            )

            val intent = Intent(activity, RecreateAnimActivity::class.java)
            activity.startActivity(intent)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                activity.overridePendingTransition(0, 0)
            }
        }
    }

    private var imageView: ImageView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        if (recreateSource == null) {
            finish()
            return
        }

        val recreateSource = recreateSource!!

        val imageView = ImageView(this)
        imageView.scaleType = ImageView.ScaleType.FIT_XY
        imageView.setImageBitmap(recreateSource.bitmap)

        this.imageView = imageView

        setContentView(imageView)

        imageView.doOnPreDraw {
            recreateSource.action.run()
            imageView.post {
                imageView.post {
                    doAnim(imageView)
                }
            }
        }
    }

    private fun doAnim(imageView: ImageView) {
        val motion = UiMotion(this)
        imageView.animate()
            .setDuration(motion.medium)
            .setInterpolator(motion.standard)
            .alpha(0F)
            .withEndAction {
                finish()
                recreateSource?.recycle()
                recreateSource = null
            }
            .start()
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
