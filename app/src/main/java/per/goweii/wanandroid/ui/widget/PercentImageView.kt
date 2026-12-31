package per.goweii.wanandroid.ui.widget

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.withStyledAttributes
import per.goweii.wanandroid.R

/**
 * 按基准边百分比决定另一边尺寸的 ImageView。
 *
 * 由 `com.github.goweii:PercentImageView:1.0.2` 的 `PercentImageView.java` 本地 Kotlin 移植，
 * 用于摆脱该库对旧 `android.support` 的依赖（配合关闭 Jetifier）。
 */
class PercentImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AppCompatImageView(context, attrs, defStyleAttr) {
    
    private var mBasics: Int = BASICS_WIDTH
    private var mPercent: Float = 1.0f
    private var mWidthMeasureSize: Int = 0
    private var mHeightMeasureSize: Int = 0
    
    init {
        context.withStyledAttributes(attrs, R.styleable.PercentImageView) {
            mBasics = getInt(R.styleable.PercentImageView_piv_basics, BASICS_WIDTH)
            mPercent = getFloat(R.styleable.PercentImageView_piv_percent, 1.0f)
        }
    }
    
    fun setBasics(basics: Int) {
        if (mBasics == basics) {
            return
        }
        mBasics = basics
        resetNewSize()
    }
    
    fun setPercent(percent: Float) {
        if (mPercent == percent) {
            return
        }
        mPercent = percent
        resetNewSize()
    }
    
    fun setPercent(basics: Int, percent: Float) {
        if (mBasics == basics && mPercent == percent) {
            return
        }
        mBasics = basics
        mPercent = percent
        resetNewSize()
    }
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        mWidthMeasureSize = MeasureSpec.getSize(widthMeasureSpec)
        mHeightMeasureSize = MeasureSpec.getSize(heightMeasureSpec)
        val size = calculateNewSize()
        setMeasuredDimension(size[0], size[1])
    }
    
    private fun calculateNewSize(): IntArray {
        val size = intArrayOf(mWidthMeasureSize, mHeightMeasureSize)
        if (mBasics == BASICS_WIDTH) {
            size[1] = (mWidthMeasureSize * mPercent).toInt()
        } else if (mBasics == BASICS_HEIGHT) {
            size[0] = (mHeightMeasureSize * mPercent).toInt()
        }
        return size
    }
    
    private fun resetNewSize() {
        val size = calculateNewSize()
        layoutParams.width = size[0]
        layoutParams.height = size[1]
        requestLayout()
    }
    
    companion object {
        const val BASICS_WIDTH = 0
        const val BASICS_HEIGHT = 1
    }
}
