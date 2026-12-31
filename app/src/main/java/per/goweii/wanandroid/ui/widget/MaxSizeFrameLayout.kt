package per.goweii.wanandroid.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.core.content.withStyledAttributes
import per.goweii.wanandroid.R
import kotlin.math.min

/**
 * 支持 `android:maxWidth` 与 `android:maxHeight` 尺寸上限约束的轻量 [FrameLayout]
 * （用于替代原 `AnyLayer` 中的同名控件）。
 */
class MaxSizeFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {
    
    var maxWidth: Int = Int.MAX_VALUE
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }
    
    var maxHeight: Int = Int.MAX_VALUE
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }
    
    init {
        if (attrs != null) {
            context.withStyledAttributes(attrs, R.styleable.MaxSizeFrameLayout) {
                maxWidth = getDimensionPixelSize(
                    R.styleable.MaxSizeFrameLayout_android_maxWidth,
                    Int.MAX_VALUE,
                )
                maxHeight = getDimensionPixelSize(
                    R.styleable.MaxSizeFrameLayout_android_maxHeight,
                    Int.MAX_VALUE,
                )
            }
        }
    }
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val constrainedWidthSpec = constrainSpec(widthMeasureSpec, maxWidth)
        val constrainedHeightSpec = constrainSpec(heightMeasureSpec, maxHeight)
        super.onMeasure(constrainedWidthSpec, constrainedHeightSpec)
    }
    
    private fun constrainSpec(spec: Int, maxSize: Int): Int {
        if (maxSize <= 0 || maxSize == Int.MAX_VALUE) return spec
        val mode = MeasureSpec.getMode(spec)
        val size = MeasureSpec.getSize(spec)
        return when (mode) {
            MeasureSpec.EXACTLY -> MeasureSpec.makeMeasureSpec(
                min(size, maxSize),
                MeasureSpec.EXACTLY
            )
            
            MeasureSpec.AT_MOST -> MeasureSpec.makeMeasureSpec(
                min(size, maxSize),
                MeasureSpec.AT_MOST
            )
            
            else -> MeasureSpec.makeMeasureSpec(maxSize, MeasureSpec.AT_MOST)
        }
    }
}
