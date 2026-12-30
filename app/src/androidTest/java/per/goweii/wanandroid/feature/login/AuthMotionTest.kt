package per.goweii.wanandroid.feature.login

import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityAuthBinding
import per.goweii.wanandroid.feature.login.activity.AuthActivity
import per.goweii.wanandroid.ui.widget.MotionActionButton.State
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain
import kotlin.math.abs

class AuthMotionTest {
    @Test
    fun reverseModeAndRestoreFormAfterIme() = withAuth(::verifyMotion)

    private fun withAuth(block: suspend (AuthActivity, ActivityAuthBinding) -> Unit) = runBlocking {
        val runner = InstrumentationRegistry.getInstrumentation()
        val monitor = runner.addMonitor(AuthActivity::class.java.name, null, false)
        val main = launchTestMain()
        try {
            withContext(Dispatchers.Main) { AuthActivity.startPasswordLogin(main) }
            val activity = checkNotNull(runner.waitForMonitorWithTimeout(monitor, 10000) as? AuthActivity)
            withContext(Dispatchers.Main) {
                try {
                    val binding = ActivityAuthBinding.bind(activity.findViewById(R.id.root_auth))
                    block(activity, binding)
                } finally {
                    activity.finish()
                }
            }
        } finally {
            runner.removeMonitor(monitor)
            withContext(Dispatchers.Main) { main.finish() }
        }
    }

    private suspend fun verifyMotion(activity: AuthActivity, ui: ActivityAuthBinding) = with(ui) {
        val ime = WindowInsetsCompat.Type.ime()
        val keyboard = WindowInsetsControllerCompat(activity.window, root)
        fun keyboardVisible() = ViewCompat.getRootWindowInsets(root)?.isVisible(ime) == true
        awaitFrame { root.hasWindowFocus() && btnSkipGuest.alpha == 1f && btnSubmit.height > 0 }
        val loginTop = btnSubmit.top
        val expandedLogo = flLogoContainer.translationY
        val frames = mutableListOf<Pair<Float, Int>>()
        val capture = ViewTreeObserver.OnPreDrawListener {
            frames.add(abs(vSegIndicator.translationX) / vSegIndicator.width to btnSubmit.top - loginTop)
            true
        }
        root.viewTreeObserver.addOnPreDrawListener(capture)
        try {
            tvModeRegister.performClick()
            delay(70)
            tvModeLogin.performClick()
            delay(45)
            tvModeRegister.performClick()
            awaitFrame { revealConfirm.progress == 1f && !root.isLayoutRequested }
        } finally {
            root.viewTreeObserver.removeOnPreDrawListener(capture)
        }
        assertTrue(frames.isNotEmpty())
        frames.forEach { (progress, offset) ->
            assertEquals("indicator progress=$progress", progress * revealConfirm.height, offset.toFloat(), 1f)
        }
        assertEquals(loginTop + revealConfirm.height, btnSubmit.top)
        assertEquals(vSegIndicator.width.toFloat(), abs(vSegIndicator.translationX), 1f)
        assertEquals(activity.getString(R.string.auth_btn_register), btnSubmit.text.toString())

        etConfirmPassword.requestFocus()
        keyboard.show(ime)
        awaitKeyboard(ui, shown = true)
        fun assertSubmitVisible() {
            val location = IntArray(2)
            btnSubmit.getLocationInWindow(location)
            val bottom = location[1] + btnSubmit.height
            nsvAuth.getLocationInWindow(location)
            val visibleBottom = location[1] + nsvAuth.height - nsvAuth.paddingBottom
            assertTrue("Button bottom=$bottom, viewport bottom=$visibleBottom", bottom <= visibleBottom)
        }
        assertSubmitVisible()
        assertTrue(etConfirmPassword.hasFocus())
        tvModeLogin.performClick()
        awaitFrame { revealConfirm.visibility == View.GONE && btnSubmit.top == loginTop }
        assertTrue(etPassword.hasFocus())
        assertSubmitVisible()
        assertEquals(0f, vSegIndicator.translationX, 0f)
        assertEquals(activity.getString(R.string.auth_btn_login), btnSubmit.text.toString())
        keyboard.hide(ime)
        awaitFrame { !keyboardVisible() && nsvAuth.scrollY == 0 && llAuthContent.translationY == 0f }
        assertEquals(expandedLogo, flLogoContainer.translationY, 1f)
        assertEquals(1f, tvBrandName.alpha, 0.01f)
        awaitFrame { abs(vSegIndicator.scaleX - 1f) < 0.0001f }
        assertEquals(1f, vSegIndicator.scaleY, 0.001f)

        // 只驱动展示状态，不提交凭据。覆盖请求失败、重试和快速成功。
        val width = btnSubmit.width
        val label = btnSubmit.text
        val loading = activity.getString(R.string.loading)
        val success = activity.getString(R.string.auth_success)
        btnSubmit.show(State.LOADING, loading)
        assertTrue(!btnSubmit.isEnabled)
        assertEquals(loading, btnSubmit.contentDescription)
        awaitFrame { android.graphics.Color.alpha(btnSubmit.currentTextColor) == 0 }
        btnSubmit.show(State.IDLE)
        awaitFrame { android.graphics.Color.alpha(btnSubmit.currentTextColor) == 255 }
        assertTrue(btnSubmit.isEnabled)
        assertEquals(label, btnSubmit.text)
        btnSubmit.show(State.LOADING, loading)
        btnSubmit.show(State.SUCCESS, success)
        awaitFrame { android.graphics.Color.alpha(btnSubmit.currentTextColor) == 0 }
        assertEquals(success, btnSubmit.contentDescription)
        assertEquals(State.SUCCESS, btnSubmit.actionState)
        assertTrue(!btnSubmit.isEnabled)
        assertEquals(width, btnSubmit.width)
        assertEquals(loginTop, btnSubmit.top)
    }

    @Test
    fun registrationKeyboard() = withAuth { activity, ui ->
        with(ui) {
            val ime = WindowInsetsCompat.Type.ime()
            val keyboard = WindowInsetsControllerCompat(activity.window, root)
            awaitFrame { root.hasWindowFocus() && btnSkipGuest.alpha == 1f }
            tvModeRegister.performClick()
            awaitFrame { revealConfirm.progress == 1f && !root.isLayoutRequested }

            etAccount.requestFocus()
            keyboard.show(ime)
            awaitKeyboard(ui, shown = true)
            assertVisible(ui, tilAccount)
            // 某些系统在普通键盘与安全键盘间切换时会短暂上报零高度。
            // 允许为更高的键盘继续上移，但不能先落回原点、下一帧再抬起。
            val positions = mutableListOf(nsvAuth.scrollY)
            val capture = ViewTreeObserver.OnPreDrawListener {
                positions.add(nsvAuth.scrollY)
                true
            }
            root.viewTreeObserver.addOnPreDrawListener(capture)
            try {
                etAccount.onEditorAction(EditorInfo.IME_ACTION_NEXT)
                awaitKeyboard(ui, shown = true)
                assertTrue(etPassword.hasFocus())
                assertVisible(ui, tilPassword)
                etPassword.onEditorAction(EditorInfo.IME_ACTION_NEXT)
                awaitKeyboard(ui, shown = true)
                assertTrue(etConfirmPassword.hasFocus())
                assertVisible(ui, tilConfirmPassword)
                etAccount.requestFocus()
                awaitKeyboard(ui, shown = true)
                assertVisible(ui, tilAccount)
                etPassword.requestFocus()
                awaitKeyboard(ui, shown = true)
                assertVisible(ui, tilPassword)
            } finally {
                root.viewTreeObserver.removeOnPreDrawListener(capture)
            }
            val minPosition = minOf(positions.first(), positions.last())
            assertTrue("Unexpected rebound: $positions", positions.all { it >= minPosition - 1 })

            tvModeLogin.performClick()
            awaitFrame { revealConfirm.visibility == View.GONE }
            assertEquals(EditorInfo.IME_ACTION_DONE, etPassword.imeOptions and EditorInfo.IME_MASK_ACTION)
            tvModeRegister.performClick()
            awaitFrame { revealConfirm.progress == 1f && !root.isLayoutRequested }
            assertEquals(EditorInfo.IME_ACTION_NEXT, etPassword.imeOptions and EditorInfo.IME_MASK_ACTION)
            etPassword.onEditorAction(EditorInfo.IME_ACTION_DONE)
            awaitKeyboard(ui, shown = true)
            assertTrue(etConfirmPassword.hasFocus())
            assertVisible(ui, tilConfirmPassword)
            keyboard.hide(ime)
            awaitKeyboard(ui, shown = false)
            assertEquals(0, nsvAuth.scrollY)

            // 键盘弹出和模式切换重叠，之后中断一次收起。
            keyboard.show(ime)
            delay(90)
            tvModeLogin.performClick()
            delay(50)
            tvModeRegister.performClick()
            awaitKeyboard(ui, shown = true)
            assertVisible(ui, tilPassword)
            keyboard.hide(ime)
            delay(100)
            keyboard.show(ime)
            awaitKeyboard(ui, shown = true)
            assertVisible(ui, tilPassword)
            keyboard.hide(ime)
            awaitKeyboard(ui, shown = false)
            assertEquals(0, nsvAuth.scrollY)
        }
    }

    @Test
    fun registrationWithLimitedSpace() = withAuth { activity, ui ->
        with(ui) {
            awaitFrame { root.hasWindowFocus() && btnSkipGuest.alpha == 1f }
            tvModeRegister.performClick()
            awaitFrame { revealConfirm.progress == 1f && !root.isLayoutRequested }
            val ime = WindowInsetsCompat.Type.ime()
            val keyboard = WindowInsetsControllerCompat(activity.window, root)
            etAccount.requestFocus()
            keyboard.show(ime)
            awaitKeyboard(ui, shown = true)
            // 只缩小测试页面的可用区域，不修改设备分辨率、键盘或动画设置。
            val compactHeight = topBar.height + llMainContainer.paddingBottom + nsvAuth.paddingBottom +
                tilConfirmPassword.height + btnSubmit.height + (64 * root.resources.displayMetrics.density).toInt()
            llMainContainer.layoutParams = llMainContainer.layoutParams.apply { height = minOf(root.height, compactHeight) }
            awaitKeyboard(ui, shown = true)
            assertVisible(ui, tilAccount)
            etPassword.requestFocus()
            awaitKeyboard(ui, shown = true)
            assertVisible(ui, tilPassword)
            etConfirmPassword.requestFocus()
            awaitKeyboard(ui, shown = true)
            assertVisible(ui, tilConfirmPassword)
            keyboard.hide(ime)
            awaitKeyboard(ui, shown = false)
            assertEquals(0, nsvAuth.scrollY)
        }
    }

    private fun assertVisible(ui: ActivityAuthBinding, field: View) = with(ui) {
        val loc = IntArray(2)
        fun top(view: View): Int {
            view.getLocationInWindow(loc)
            return loc[1]
        }
        val ime = checkNotNull(ViewCompat.getRootWindowInsets(root)).getInsets(WindowInsetsCompat.Type.ime())
        val viewportTop = top(nsvAuth)
        val viewportBottom = minOf(root.height - ime.bottom, viewportTop + nsvAuth.height - nsvAuth.paddingBottom)
        val inputTop = top(field)
        val submitBottom = top(btnSubmit) + btnSubmit.height
        val margin = (16f * root.resources.displayMetrics.density).toInt()
        assertTrue("Input clipped at top", inputTop >= viewportTop)
        assertTrue("Input behind IME", inputTop + field.height <= viewportBottom)
        if (submitBottom - inputTop + 2 * margin <= viewportBottom - viewportTop) {
            assertTrue("Submit gap=${viewportBottom - submitBottom}", submitBottom + margin <= viewportBottom + 1)
        }
    }

    private suspend fun awaitKeyboard(ui: ActivityAuthBinding, shown: Boolean) = with(ui) {
        // 根 Insets 在动画开始时就可能是终值，等实际滚动和输入法高度一起稳定再检查。
        var lastBottom = -1
        var lastY = -1
        var stableSince = SystemClock.uptimeMillis()
        awaitFrame {
            val insets = ViewCompat.getRootWindowInsets(root)
            val bottom = insets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
            val y = nsvAuth.scrollY
            val ready = if (shown) {
                bottom > 0 && llMainContainer.paddingBottom + nsvAuth.paddingBottom >= bottom
            } else {
                bottom == 0 && nsvAuth.paddingBottom == 0
            }
            if (!ready || root.isLayoutRequested || lastBottom != bottom || lastY != y) {
                stableSince = SystemClock.uptimeMillis()
            }
            lastBottom = bottom
            lastY = y
            SystemClock.uptimeMillis() - stableSince >= 200
        }
    }

    private suspend fun awaitFrame(condition: () -> Boolean) {
        withTimeout(5000) { while (!condition()) delay(16) }
    }
}
