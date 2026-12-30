package per.goweii.wanandroid.ui.motion

import android.content.res.ColorStateList
import android.widget.ImageButton
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor

/** 请求中保留用户选择的图标，降低不透明度。选中语义只反映已确认的状态。 */
internal fun ImageButton.renderArticleCollect(confirmed: Boolean, pending: Boolean?, animate: Boolean) {
    val checked = pending ?: confirmed
    isSelected = confirmed
    isEnabled = pending == null
    contentDescription = context.getString(if (confirmed) R.string.collected else R.string.collect)
    setImageResource(if (checked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border)
    imageTintList = ColorStateList.valueOf(
        themeColor(if (checked) androidx.appcompat.R.attr.colorError else com.google.android.material.R.attr.colorOnSurfaceVariant),
    )
    // 按压缩放由 press 独占，局部更新只改透明度，整行绑定直接复位。
    val target = if (isEnabled) 1f else 0.56f
    animate().cancel()
    if (animate && isLaidOut && isShown && alpha != target) {
        val motion = UiMotion(context)
        if (motion.enabled) {
            animate().alpha(target).setDuration(motion.short).setInterpolator(motion.standard).start()
            return
        }
    }
    alpha = target
    if (!animate) {
        isPressed = false
        jumpDrawablesToCurrentState()
    }
}
