package per.goweii.wanandroid.feature.main.dialog

import android.app.Application
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.widget.ViewPager2
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.feature.main.adapter.WebDialogPagerAdapter

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34], application = Application::class)
class WebDialogLifecycleTest {
    @Test
    fun returningToDialogResumesOnlyLivePreviews() {
        Robolectric.buildActivity(FragmentActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            AppManager.attach(activity.application)
            activity.setTheme(R.style.AppTheme)
            val dialog = WebDialog.create(activity, "https://example.com/article")
            dialog.showNow(activity.supportFragmentManager, "preview")
            val pager = dialog.requireView().findViewById<ViewPager2>(R.id.dialog_web_vp)
            val adapter = pager.adapter as WebDialogPagerAdapter
            fun bindPreview() = adapter.createViewHolder(pager, 0).also { adapter.bindViewHolder(it, 0) }

            val current = bindPreview()
            val web = requireNotNull(current.host?.webView)
            assertFalse(shadowOf(web).wasOnPauseCalled())
            controller.pause()
            assertTrue(shadowOf(web).wasOnPauseCalled())
            assertFalse(shadowOf(web).wasOnResumeCalled())

            val recycled = bindPreview()
            val oldWeb = requireNotNull(recycled.host?.webView)
            adapter.onViewRecycled(recycled)
            val pending = requireNotNull(bindPreview().host?.webView)
            assertTrue(shadowOf(pending).wasOnPauseCalled())
            controller.resume()
            assertSame(web, current.host?.webView)
            assertTrue(shadowOf(web).wasOnResumeCalled())
            assertTrue(shadowOf(pending).wasOnResumeCalled())
            assertTrue(shadowOf(oldWeb).wasDestroyCalled())
            assertFalse(shadowOf(oldWeb).wasOnResumeCalled())

            dialog.dismissNow()
            assertTrue(shadowOf(web).wasDestroyCalled())
            assertTrue(shadowOf(pending).wasDestroyCalled())
        }
    }
}
