package com.ryan.wanandroid.common.widget

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.withStyledAttributes
import com.ryan.wanandroid.common.utils.ResUtils
import com.ryan.wanandroid.R

class SettingItemView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val titleView: TextView
    private val descriptionView: TextView
    private val valueView: TextView
    private val arrowView: ImageView

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(50)

        setPadding(dp(16), 0, dp(16), 0)

        setBackgroundResource(R.drawable.selector_color_surface_state)

        val textContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
        }

        titleView = TextView(context).apply {
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(ResUtils.getThemeColor(this, R.attr.colorTextSurface))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.text_content))
        }

        descriptionView = TextView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(5)
            }
            setTextColor(ResUtils.getThemeColor(this, R.attr.colorTextThird))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.text_notes))
            visibility = GONE
        }

        valueView = TextView(context).apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(5)
            }
            isSingleLine = true
            setTextColor(ResUtils.getThemeColor(this, R.attr.colorTextThird))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.text_notes))
        }

        arrowView = ImageView(context).apply {
            layoutParams = LayoutParams(dp(16), dp(16))
            setImageResource(R.drawable.ic_enter)
            setColorFilter(ResUtils.getThemeColor(this, R.attr.colorIconThird))
        }

        textContainer.addView(titleView)
        textContainer.addView(descriptionView)

        addView(textContainer)
        addView(valueView)
        addView(arrowView)

        context.withStyledAttributes(attrs, R.styleable.SettingItemView) {
            titleView.text = getText(R.styleable.SettingItemView_title)

            val desc = getText(R.styleable.SettingItemView_description)
            if (desc != null) {
                descriptionView.text = desc
                descriptionView.visibility = VISIBLE
            }

            valueView.text = getText(R.styleable.SettingItemView_value)

            arrowView.visibility = if (getBoolean(R.styleable.SettingItemView_showArrow, true)) {
                VISIBLE
            } else {
                GONE
            }
        }
    }

    fun setTitle(title: CharSequence?) {
        titleView.text = title
    }

    fun setDescription(description: CharSequence?) {
        descriptionView.text = description
        descriptionView.visibility = if (description.isNullOrEmpty()) GONE else VISIBLE
    }

    fun setValue(value: CharSequence?) {
        valueView.text = value
    }

    fun setShowArrow(show: Boolean) {
        arrowView.visibility = if (show) VISIBLE else GONE
    }

    fun getTitle(): CharSequence? = titleView.text

    fun getValue(): CharSequence? = valueView.text

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
