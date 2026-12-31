package per.goweii.wanandroid.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import per.goweii.wanandroid.core.theme.recreate.RecreateAnimActivity
import per.goweii.wanandroid.ui.widget.CropImageView

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AnimationLifecycleTest {
    private fun setAnimationScale(scale: Float) {
        ReflectionHelpers.callStaticMethod<Unit>(
            ValueAnimator::class.java,
            "setDurationScale",
            ReflectionHelpers.ClassParameter.from(Float::class.javaPrimitiveType, scale),
        )
    }

    private fun CropImageView.animator(name: String): ValueAnimator? =
        ReflectionHelpers.getField(this, name)

    @Test
    fun disabledAnimationsApplyCropAndThemeImmediately() {
        setAnimationScale(0f)
        Robolectric.buildActivity(Activity::class.java).setup().use { host ->
            val activity = host.get()
            val view = CropImageView(activity)
            activity.setContentView(view)
            view.setImageBitmap(Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888))
            view.layout(0, 0, 8, 8)
            view.isAutoMove = true
            view.setCropPercent(0.25f, 0.75f)
            view.draw(Canvas())
            assertArrayEquals(floatArrayOf(0.25f, 0.75f), view.cropPercent, 0f)
            assertNull(view.animator("mAutoMoveAnim"))
            assertNull(view.animator("mSmoothMoveAnim"))

            var applied = false
            RecreateAnimActivity.launch(activity) { applied = true }
            assertTrue(applied)
            assertNull(shadowOf(activity).nextStartedActivity)
        }
    }

    @Test
    fun autoMoveWaitsForRedrawAndBothAnimatorsStopOnDetach() {
        setAnimationScale(1f)
        Robolectric.buildActivity(Activity::class.java).setup().use { host ->
            val parent = FrameLayout(host.get())
            host.get().setContentView(parent)
            val view = CropImageView(host.get())
            parent.addView(view)
            view.setImageBitmap(Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888))
            view.layout(0, 0, 8, 8)
            view.isAutoMove = true
            view.draw(Canvas())
            requireNotNull(view.animator("mAutoMoveAnim")).end()
            assertNull(view.animator("mAutoMoveAnim"))
            view.draw(Canvas())
            val auto = requireNotNull(view.animator("mAutoMoveAnim"))
            parent.removeView(view)
            assertFalse(auto.isStarted)
            assertNull(view.animator("mAutoMoveAnim"))

            parent.addView(view)
            view.setCropPercent(0.25f, 0.75f)
            val smooth = requireNotNull(view.animator("mSmoothMoveAnim"))
            parent.removeView(view)
            assertFalse(smooth.isStarted)
            assertNull(view.animator("mSmoothMoveAnim"))
            assertNull(view.animator("mAutoMoveAnim"))
        }
    }

    @Test
    fun interruptedTransitionReleasesScreenshotAndAllowsAnotherLaunch() {
        setAnimationScale(1f)
        Robolectric.buildActivity(Activity::class.java).setup().use { host ->
            val activity = host.get()
            repeat(2) { attempt ->
                var applied = false
                RecreateAnimActivity.launch(activity) { applied = true }
                val intent = shadowOf(activity).nextStartedActivity
                assertNotNull(intent)
                Robolectric.buildActivity(RecreateAnimActivity::class.java, intent).create().use { transition ->
                    val content = transition.get().findViewById<ViewGroup>(android.R.id.content)
                    val image = content.getChildAt(0) as ImageView
                    val bitmap = (image.drawable as BitmapDrawable).bitmap
                    if (attempt == 0) {
                        transition.start().resume().visible()
                        image.viewTreeObserver.dispatchOnPreDraw()
                        assertTrue(applied)
                        transition.pause().stop()
                        assertTrue(bitmap.isRecycled)
                    }
                    transition.destroy()
                    assertNull(image.drawable)
                    assertTrue(bitmap.isRecycled)
                }
            }
        }
    }
}
