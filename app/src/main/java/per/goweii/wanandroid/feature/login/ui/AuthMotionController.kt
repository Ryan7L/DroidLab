package per.goweii.wanandroid.feature.login.ui

import android.animation.ValueAnimator
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.LinearInterpolator
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import com.google.android.material.textfield.TextInputLayout
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityAuthBinding
import per.goweii.wanandroid.ui.motion.InputMotion
import per.goweii.wanandroid.ui.motion.SegmentMotion
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.widget.MotionActionButton.State
import kotlin.math.abs

/** 登录页动效。表单高度与滑块共享展开进度，键盘和滚动共享同一份视觉位移。 */
internal class AuthMotionController(
    private val binding: ActivityAuthBinding,
) {
    private val density = binding.root.resources.displayMetrics.density
    private val keyboard = AuthKeyboardController(binding)
    val motion = UiMotion(binding.root.context)
    private val mascot = AuthMascotMotion(binding, motion)
    private val segment =
        SegmentMotion(binding.vSegIndicator, binding.tvModeLogin, binding.tvModeRegister)
    private val fields = listOf(binding.tilAccount, binding.tilPassword, binding.tilConfirmPassword)
        .associateWith { InputMotion(it, motion) }
    private var passwordShown = false
    private var confirmShown = false
    private val expression = ViewTreeObserver.OnPreDrawListener {
        // 保留 Material 原生密码切换和光标处理，只观察可见性变化。
        val password = binding.etPassword.transformationMethod !is PasswordTransformationMethod
        val confirm =
            binding.etConfirmPassword.transformationMethod !is PasswordTransformationMethod
        if (password != passwordShown) fields.getValue(binding.tilPassword)
            .passwordVisibilityChanged(password)
        if (confirm != confirmShown) fields.getValue(binding.tilConfirmPassword)
            .passwordVisibilityChanged(confirm)
        passwordShown = password
        confirmShown = confirm
        syncMascot(binding.root.hasWindowFocus())
        true
    }
    private val modeSpring = UiMotion.progressSpring(0f, ::renderMode)
    private var registerMode = false
    private var entranceAnimator: ValueAnimator? = null
    private var submitReady: Boolean? = null
    private var displayedRegister: Boolean? = null
    private var entranceScale = 1f
    private var entrance = 1f
    
    fun attach() {
        binding.root.viewTreeObserver.addOnPreDrawListener(expression)
        fields.forEach { (field, feedback) ->
            field.editText?.setOnFocusChangeListener { _, focused ->
                feedback.focusChanged(focused)
                if (focused) keyboard.onFormChanged()
            }
        }
        binding.rootAuth.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncFloatingLogo()
            segment.render(binding.revealConfirm.progress)
        }
        binding.nsvAuth.setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { _, _, _, _, _ -> syncFloatingLogo() },
        )
        keyboard.attach()
    }
    
    fun dispose() {
        modeSpring.cancel()
        entranceAnimator?.cancel()
        binding.root.viewTreeObserver.removeOnPreDrawListener(expression)
        fields.values.forEach { it.dispose() }
        mascot.dispose()
        binding.btnSubmit.animate().cancel()
        keyboard.dispose()
    }
    
    fun playEntranceIfNeeded() {
        if (!motion.enabled) return
        val groups = listOf(
            binding.flAuthMode,
            binding.llAuthForm,
            binding.cardQuickLogin,
            binding.btnSkipGuest
        )
        entrance = 0f
        binding.flLogoContainer.alpha = 0f
        groups.forEach { it.alpha = 0f }
        entranceAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = motion.long
            interpolator = LinearInterpolator()
            addUpdateListener {
                val phase = it.animatedFraction
                val time = (phase * motion.long / motion.medium).coerceAtMost(1f)
                entrance = motion.enter.getInterpolation(time)
                entranceScale = if (phase < 0.55f) {
                    0.85f + 0.18f * motion.standard.getInterpolation(phase / 0.55f)
                } else {
                    1.03f - 0.03f * motion.standard.getInterpolation((phase - 0.55f) / 0.45f)
                }
                syncFloatingLogo()
                groups.forEachIndexed { index, view ->
                    val delay = 0.08f + index * 0.06f
                    val progress =
                        motion.standard.getInterpolation(((time - delay) / 0.74f).coerceIn(0f, 1f))
                    view.alpha = progress
                    view.translationY = dp(8f) * (1f - progress)
                }
            }
            start()
        }
    }
    
    fun applyMode(isRegister: Boolean, animate: Boolean) {
        registerMode = isRegister
        // 展开首帧之前就允许 IME 的“下一步”将焦点交给确认框。
        if (isRegister) binding.revealConfirm.isVisible = true
        val initialProgress = binding.revealConfirm.progress
        val targetProgress = if (isRegister) 1f else 0f
        // 收起期间表单仍在画面中，但不再接收点击、焦点或无障碍操作。
        binding.tilConfirmPassword.isEnabled = isRegister
        binding.revealConfirm.importantForAccessibility = if (isRegister) {
            View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        } else {
            View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        if (!animate || !motion.enabled || !binding.root.isLaidOut) {
            modeSpring.cancel()
            renderMode(targetProgress)
            return
        }
        if (!modeSpring.isRunning) modeSpring.setStartValue(initialProgress).setStartVelocity(0f)
        modeSpring.animateToFinalPosition(targetProgress)
    }
    
    private fun renderMode(value: Float) {
        val progress = value.coerceIn(0f, 1f)
        binding.revealConfirm.isVisible = registerMode || progress > 0f
        binding.revealConfirm.progress = progress
        keyboard.onFormChanged()
        binding.tilConfirmPassword.alpha = ((progress - 0.12f) / 0.88f).coerceIn(0f, 1f)
        segment.render(value)
        val register = progress >= 0.5f
        if (displayedRegister != register) {
            displayedRegister = register
            binding.btnSubmit.setText(if (register) R.string.auth_btn_register else R.string.auth_btn_login)
        }
        binding.btnSubmit.labelOpacity = (abs(progress - 0.5f) * 5f).coerceAtMost(1f)
    }
    
    fun updateSubmitAlpha(ready: Boolean, animate: Boolean) {
        if (submitReady == ready) return
        submitReady = ready
        val alpha = if (ready) 1f else 0.72f
        if (animate && motion.enabled) {
            binding.btnSubmit.animate().alpha(alpha).setDuration(motion.short)
                .setInterpolator(motion.standard).start()
        } else {
            binding.btnSubmit.alpha = alpha
        }
    }
    
    fun showError(target: TextInputLayout? = null) {
        target?.let { fields.getValue(it).invalid() }
        mascot.shakeHead()
    }
    
    fun syncMascot(active: Boolean) {
        val state = binding.btnSubmit.actionState
        mascot.update(
            active = active,
            account = binding.etAccount.hasFocus(),
            concealed = binding.etPassword.hasFocus() || passwordShown ||
                    (binding.revealConfirm.isVisible && (binding.etConfirmPassword.hasFocus() || confirmShown)),
            busy = state == State.LOADING,
            success = state == State.SUCCESS,
        )
    }
    
    private fun syncFloatingLogo() {
        val logo = binding.flLogoContainer
        val bar = binding.flTopBarInner
        if (logo.height <= 0 || bar.height <= 0) return
        val expandedY = (binding.topBar.bottom + binding.vLogoSpacer.top).toFloat()
        val compactY = binding.topBar.paddingTop + (bar.height - logo.height) / 2f
        val range = (expandedY - compactY).coerceAtLeast(1f)
        val progress = (binding.nsvAuth.scrollY / range).coerceIn(0f, 1f)
        val eased = 1f - (1f - progress) * (1f - progress)
        logo.translationY = expandedY - range * progress
        logo.alpha = entrance
        val scale = entranceScale * (1f - 0.28f * eased)
        logo.scaleX = scale
        logo.scaleY = scale
        logo.elevation = dp(6f - 4f * eased)
        
        val fade = progress * progress * (3f - 2f * progress)
        val sub = (progress / 0.75f).coerceAtMost(1f)
        binding.tvBrandName.alpha = entrance * (1f - fade)
        binding.tvBrandSub.alpha = entrance * (1f - sub * sub * (3f - 2f * sub))
        binding.tvBrandName.translationY = dp(6f * (1f - entrance) - 8f * fade)
        binding.tvBrandSub.translationY = dp(6f * (1f - entrance) - 12f * fade)
    }
    
    private fun dp(value: Float): Float = value * density
}
