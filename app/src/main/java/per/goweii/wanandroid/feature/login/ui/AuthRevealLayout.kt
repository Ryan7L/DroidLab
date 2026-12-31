package per.goweii.wanandroid.feature.login.ui

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import kotlin.math.roundToInt

/** 保持确认密码框的自然高度，只改变可见区域，连同上边距一起收放。 */
class AuthRevealLayout(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {
    var progress = 0f
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        setMeasuredDimension(measuredWidth, (measuredHeight * progress).roundToInt())
    }
}
