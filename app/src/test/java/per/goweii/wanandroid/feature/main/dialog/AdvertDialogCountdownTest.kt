package per.goweii.wanandroid.feature.main.dialog

import android.animation.ValueAnimator
import android.app.Application
import android.os.Looper
import androidx.fragment.app.FragmentActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AdvertDialogCountdownTest {

    @Test
    fun countdownIsIndependentOfSystemAnimatorDurationScale() {
        setAnimationScale(0f)
        try {
            Robolectric.buildActivity(FragmentActivity::class.java).setup().use { controller ->
                val activity = controller.get()
                AppManager.attach(activity.application)
                activity.setTheme(R.style.AppTheme)
                var dismissed = false
                val shown = AdvertDialog.show(
                    context = activity,
                    advert = AdvertDto(
                        duration = 3_000L,
                        imageUrl = "https://example.com/ad.png",
                    ),
                    onDismiss = { dismissed = true },
                )
                assertTrue(shown)
                shadowOf(Looper.getMainLooper()).idle()
                val dialog = activity.supportFragmentManager
                    .findFragmentByTag("AdvertDialog") as? AdvertDialog
                assertNotNull(dialog)

                // 系统动画被移除时，旧实现会在 0ms 内触发 onAnimationEnd 立即 dismiss。
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_000L))
                assertTrue(dialog!!.isAdded)
                assertFalse(dismissed)

                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2_500L))
                assertFalse(dialog.isAdded)
                assertTrue(dismissed)
            }
        } finally {
            setAnimationScale(1f)
        }
    }

    private fun setAnimationScale(scale: Float) {
        ReflectionHelpers.callStaticMethod<Unit>(
            ValueAnimator::class.java,
            "setDurationScale",
            ReflectionHelpers.ClassParameter.from(Float::class.javaPrimitiveType, scale),
        )
    }
}
