package per.goweii.wanandroid.feature.web

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.viewpager2.widget.ViewPager2
import com.crayon.web.reader.ReaderImageItem
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityReaderBinding
import per.goweii.wanandroid.databinding.ActivityWebBinding
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.feature.main.activity.MainActivity
import per.goweii.wanandroid.feature.main.dialog.ArticleShareDialog
import per.goweii.wanandroid.feature.main.dialog.WebDialog
import per.goweii.wanandroid.feature.reader.delegate.ReaderFloatIconsDelegate
import per.goweii.wanandroid.feature.reader.preview.CodePreviewActivity
import per.goweii.wanandroid.feature.reader.preview.ImagePreviewActivity
import per.goweii.wanandroid.feature.reader.preview.ZoomableImageView
import per.goweii.wanandroid.feature.web.delegate.WebAddressBarDelegate
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain

/** 使用本地图片和空文章，不执行实际分享、保存、收藏或网页提交。 */
class WebMotionTest {
    @Test
    fun addressAndReaderReverseWithoutResidualTransforms() = withMain {
        val inflater = LayoutInflater.from(ContextThemeWrapper(this, R.style.AppTheme_Normal))
        val web = ActivityWebBinding.inflate(inflater)
        addContentView(web.root, FrameLayout.LayoutParams(-1, -1))
        val bar = WebAddressBarDelegate(web, { "https://example.org/test" }, { "" }, {})
        bar.bindInputs()
        await { web.etTitle.width > 0 }
        val width = web.etTitle.width
        bar.animateRefreshSpin()
        web.etTitle.requestFocus()
        delay(45)
        web.root.requestFocus()
        web.etTitle.requestFocus()
        await { web.ivInto.alpha == 1f && !web.ivRefresh.isVisible }
        assertTrue(web.ivInto.isEnabled)
        assertEquals(width, web.etTitle.width)
        web.root.requestFocus()
        await { !web.ivInto.isVisible && web.ivRefresh.alpha == 1f }
        web.loadingBar.renderWebProgress(true, 15)
        web.loadingBar.renderWebProgress(false, 100)
        web.loadingBar.renderWebProgress(true, 8)
        delay(450)
        assertTrue(web.loadingBar.isVisible)
        assertEquals(1f, web.loadingBar.alpha, 0f)
        bar.settle()

        val reader = ActivityReaderBinding.inflate(inflater)
        addContentView(reader.root, FrameLayout.LayoutParams(-1, -1))
        val menu = ReaderFloatIconsDelegate(reader)
        await { menu.icons.all { it.container.height > 0 } }
        menu.toggle()
        delay(45)
        menu.toggle()
        delay(35)
        menu.toggle()
        await { menu.icons.all { it.container.alpha == 1f && it.container.isVisible } }
        menu.icons.forEachIndexed { i, icon ->
            assertEquals(-icon.container.height * (i + 1f), icon.container.translationY, 0.1f)
        }
        menu.showTip(menu.icons.last())
        menu.toggle()
        await { menu.icons.none { it.container.isVisible || it.tip.isVisible } }
        assertEquals(1f, reader.layoutReaderFloatBtn.rl.alpha, 0f)
    }

    @Test
    fun codeWrapAndFontControlsStayInSync() = withMain {
        withPreview(CodePreviewActivity.createIntent(this, "val text = 1", "kotlin")) {
            val wrap = findViewById<View>(R.id.btn_word_wrap)
            wrap.performClick()
            findViewById<View>(R.id.btn_font_increase).performClick()
            wrap.performClick()
            assertFalse(wrap.isSelected)
            await { findViewById<View>(R.id.tv_code_content).width > 0 }
        }
    }

    @Test
    fun galleryRestoresPullAndKeepsControlsHiddenAcrossPages() = withMain {
        val url = fixture()
        withPreview(ImagePreviewActivity.createIntent(this, List(2) { ReaderImageItem(url = url) })) {
            val pager = findViewById<ViewPager2>(R.id.vp_images)
            val bar = findViewById<View>(R.id.app_bar)
            val arrow = findViewById<View>(R.id.btn_next_image)
            val scrim = findViewById<View>(R.id.view_gallery_scrim)
            val pages = pager.getChildAt(0) as RecyclerView
            fun current() = pages.findViewHolderForAdapterPosition(pager.currentItem)
                ?.itemView?.findViewById<ZoomableImageView>(R.id.iv_full_image)
            await { current()?.drawable != null && pager.alpha == 1f }
            val image = checkNotNull(current())
            image.animateZoomTo(1.5f)
            delay(65)
            image.animateZoomTo(1f)
            await { image.currentScale == 1f }
            val start = SystemClock.uptimeMillis()
            fun touch(action: Int, y: Float) {
                val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, 120f, y, 0)
                image.onTouchEvent(event)
                event.recycle()
            }
            touch(MotionEvent.ACTION_DOWN, 120f)
            touch(MotionEvent.ACTION_MOVE, 200f)
            touch(MotionEvent.ACTION_MOVE, 240f)
            assertEquals(120f, pager.translationY, 1f)
            touch(MotionEvent.ACTION_CANCEL, 240f)
            await { pager.translationY == 0f && scrim.alpha == 1f && bar.alpha == 1f }
            image.onSingleTap?.invoke()
            await { !bar.isVisible }
            pager.setCurrentItem(1, false)
            await { current()?.drawable != null && pager.currentItem == 1 }
            assertFalse(arrow.isVisible)
            current()?.onSingleTap?.invoke()
            await { bar.alpha == 1f && arrow.isVisible }
            assertEquals(0.35f, arrow.alpha, 0.001f)
            findViewById<View>(R.id.btn_close).performClick()
            await { isFinishing }
        }
    }

    @Test
    fun webDialogAndQrCoverHandlePageChanges() = withMain {
        val dialog = WebDialog.create(this, null, listOf(ArticleModel(), ArticleModel(isCollect = true)), 0)
        dialog.show()
        await { dialog.view?.isLaidOut == true }
        val pager = dialog.requireView().findViewById<ViewPager2>(R.id.dialog_web_vp)
        pager.setCurrentItem(1, false)
        await { pager.currentItem == 1 }
        assertEquals(1f, dialog.requireView().findViewById<View>(R.id.dialog_web_iv_collect_icon).scaleX, 0f)
        dialog.dismiss()
        await { dialog.view == null }

        ArticleShareDialog.show(this, listOf(fixture()), "Sample", "", "https://example.org/")
        fun sheet() = supportFragmentManager.fragments.filterIsInstance<ArticleShareDialog>().firstOrNull()
        await { sheet()?.view?.isLaidOut == true }
        val share = checkNotNull(sheet())
        val list = share.requireView().findViewById<RecyclerView>(R.id.dialog_article_share_rv_covers)
        val cover = share.requireView().findViewById<View>(R.id.dialog_article_share_iv_cover)
        val export = share.requireView().findViewById<View>(R.id.dialog_article_share_ll_share)
        await { list.childCount >= 2 && export.isEnabled }
        list.getChildAt(1).performClick()
        assertFalse(export.isEnabled)
        list.getChildAt(0).performClick()
        list.getChildAt(1).performClick()
        await { export.isEnabled && cover.isVisible && cover.alpha == 1f && list.getChildAt(1).isSelected }
        list.getChildAt(0).performClick()
        await { export.isEnabled && !cover.isVisible && list.getChildAt(0).isSelected }
        share.dismiss()
    }

    private fun Activity.fixture(): String {
        val file = File(cacheDir, "web-motion-sample.png")
        val bitmap = Bitmap.createBitmap(160, 240, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xff4b83ae.toInt())
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file.absolutePath
    }

    private fun withMain(block: suspend MainActivity.() -> Unit) = runBlocking {
        val main = launchTestMain()
        withContext(Dispatchers.Main) {
            try {
                await { main.hasWindowFocus() }
                main.block()
            } finally {
                main.finish()
            }
        }
    }

    private suspend fun Activity.withPreview(intent: Intent, block: suspend Activity.() -> Unit) {
        val runner = InstrumentationRegistry.getInstrumentation()
        val monitor = runner.addMonitor(checkNotNull(intent.component).className, null, false)
        try {
            startActivity(intent)
            val page = withContext(Dispatchers.IO) { checkNotNull(runner.waitForMonitorWithTimeout(monitor, 15000)) }
            try {
                await { page.hasWindowFocus() }
                page.block()
            } finally {
                if (!page.isFinishing) page.finish()
            }
        } finally {
            runner.removeMonitor(monitor)
        }
    }

    private suspend fun await(condition: () -> Boolean) = withTimeout(10000) {
        while (!condition()) delay(16)
    }
}
